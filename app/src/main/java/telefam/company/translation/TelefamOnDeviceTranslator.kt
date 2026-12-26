package telefam.company.translation

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentificationOptions
import com.google.mlkit.nl.languageid.LanguageIdentifier
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed class OnDeviceTranslationOutcome {
  data class Success(
    val translatedText: String,
    val detectedLang: String,
    val targetLang: String,
    val downloadedOnDemand: Boolean,
  ) : OnDeviceTranslationOutcome()

  data class Failed(val reason: String) : OnDeviceTranslationOutcome()
}

/**
 * Silent on-demand translator powered by ML Kit Language Identification & Translation.
 * Language models are ONLY downloaded in the background when the user explicitly requests
 * translation for a post/comment and the required language pack is not yet present on device.
 */
class TelefamOnDeviceTranslator(
  private val appContext: Context,
) {
  suspend fun translateOnDemand(
    text: String,
    targetLangTag: String,
    wifiOnlyDownloads: Boolean = false,
  ): OnDeviceTranslationOutcome = withContext(Dispatchers.IO) {
    val cleanText = text.trim()
    if (cleanText.isBlank()) {
      return@withContext OnDeviceTranslationOutcome.Failed("No text to translate")
    }

    val targetLang = resolveSupportedTranslateLang(targetLangTag) ?: TranslateLanguage.ENGLISH

    val sourceLang = runCatching { detectSourceLanguage(cleanText, targetLang) }.getOrNull()
      ?: return@withContext OnDeviceTranslationOutcome.Failed("Unable to detect text language")

    if (sourceLang.equals(targetLang, ignoreCase = true)) {
      return@withContext OnDeviceTranslationOutcome.Success(
        translatedText = cleanText,
        detectedLang = sourceLang,
        targetLang = targetLang,
        downloadedOnDemand = false,
      )
    }

    val modelManager = runCatching { RemoteModelManager.getInstance() }.getOrNull()
    val sourceModel = TranslateRemoteModel.Builder(sourceLang).build()
    val targetModel = TranslateRemoteModel.Builder(targetLang).build()
    val bothAlreadyAvailable = if (modelManager != null) {
      val srcReady = runCatching { modelManager.isModelDownloaded(sourceModel).awaitTask() }.getOrDefault(false)
      val dstReady = runCatching { modelManager.isModelDownloaded(targetModel).awaitTask() }.getOrDefault(false)
      srcReady && dstReady
    } else {
      false
    }

    val options = TranslatorOptions.Builder()
      .setSourceLanguage(sourceLang)
      .setTargetLanguage(targetLang)
      .build()
    val translator = runCatching { Translation.getClient(options) }.getOrElse {
      return@withContext OnDeviceTranslationOutcome.Failed("On-device translator unavailable")
    }

    try {
      if (!bothAlreadyAvailable) {
        val conditions = DownloadConditions.Builder().apply {
          if (wifiOnlyDownloads) requireWifi()
        }.build()
        translator.downloadModelIfNeeded(conditions).awaitTask()
      }
      val translated = translator.translate(cleanText).awaitTask().trim()
      if (translated.isBlank()) {
        OnDeviceTranslationOutcome.Failed("Empty translation result")
      } else {
        OnDeviceTranslationOutcome.Success(
          translatedText = translated,
          detectedLang = sourceLang,
          targetLang = targetLang,
          downloadedOnDemand = !bothAlreadyAvailable,
        )
      }
    } catch (t: Throwable) {
      OnDeviceTranslationOutcome.Failed(t.message ?: "Translation unavailable")
    } finally {
      runCatching { translator.close() }
    }
  }

  private suspend fun detectSourceLanguage(text: String, preferredTargetLang: String): String? {
    // Ensure applicationContext has been referenced cleanly for ML Kit initialization hooks if needed.
    appContext.packageName
    val identifier = LanguageIdentification.getClient(
      LanguageIdentificationOptions.Builder()
        .setConfidenceThreshold(0.35f)
        .build(),
    )
    return try {
      val tag = identifier.identifyLanguage(text).awaitTask()
      val resolved = if (tag != LanguageIdentifier.UNDETERMINED_LANGUAGE_TAG) {
        resolveSupportedTranslateLang(tag)
      } else {
        null
      }
      if (resolved != null) {
        resolved
      } else {
        val candidates = identifier.identifyPossibleLanguages(text).awaitTask()
        candidates
          .sortedByDescending { it.confidence }
          .firstNotNullOfOrNull { candidate ->
            val lang = resolveSupportedTranslateLang(candidate.languageTag)
            if (lang != null && !lang.equals(preferredTargetLang, ignoreCase = true)) lang else null
          }
          ?: candidates.firstNotNullOfOrNull { resolveSupportedTranslateLang(it.languageTag) }
      }
    } finally {
      runCatching { identifier.close() }
    }
  }

  companion object {
    fun resolveSupportedTranslateLang(rawTag: String): String? {
      val clean = rawTag.trim().replace('_', '-')
      if (clean.isBlank() || clean.equals(LanguageIdentifier.UNDETERMINED_LANGUAGE_TAG, ignoreCase = true)) {
        return null
      }
      TranslateLanguage.fromLanguageTag(clean)?.let { return it }
      val primary = clean.substringBefore('-').lowercase()
      return TranslateLanguage.fromLanguageTag(primary)
    }
  }
}

private suspend fun <T> Task<T>.awaitTask(): T =
  suspendCancellableCoroutine { cont ->
    addOnSuccessListener { result ->
      if (cont.isActive) cont.resume(result)
    }
    addOnFailureListener { exc ->
      if (cont.isActive) cont.resumeWithException(exc)
    }
    addOnCanceledListener {
      cont.cancel()
    }
  }
