package telefam.company.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.telefam.company.app.R
import telefam.company.app.TelefamMainActivity

/**
 * Validated allow-listed deep-link destinations for Telefam notifications.
 */
sealed class TelefamDeepLink {
  data object Notifications : TelefamDeepLink()
  data class Post(val postId: String, val commentId: String = "", val isReel: Boolean = false) : TelefamDeepLink()
  data class UserProfile(val userId: String) : TelefamDeepLink()
  data class Chat(val conversationId: String, val peerUserId: String = "") : TelefamDeepLink()
  data class MatchPreview(val claimId: String) : TelefamDeepLink()
  data class ModerationAppeal(val caseId: String) : TelefamDeepLink()
}

object TelefamDeepLinkRouter {
  private val safeIdRegex = Regex("^[A-Za-z0-9._-]{1,120}$")

  fun parse(rawUri: String?): TelefamDeepLink? {
    val clean = rawUri?.trim().orEmpty()
    if (clean.isBlank()) return null
    val uri = runCatching { Uri.parse(clean) }.getOrNull() ?: return null
    if (!uri.scheme.equals("telefam", ignoreCase = true)) return null
    val host = uri.host?.lowercase().orEmpty()
    val seg = uri.pathSegments.firstOrNull()?.trim().orEmpty()
    return when (host) {
      "notifications" -> TelefamDeepLink.Notifications
      "post" -> if (safeIdRegex.matches(seg)) {
        val cid = uri.getQueryParameter("commentId")?.takeIf { safeIdRegex.matches(it) }.orEmpty()
        TelefamDeepLink.Post(postId = seg, commentId = cid, isReel = false)
      } else null
      "reel" -> if (safeIdRegex.matches(seg)) {
        val cid = uri.getQueryParameter("commentId")?.takeIf { safeIdRegex.matches(it) }.orEmpty()
        TelefamDeepLink.Post(postId = seg, commentId = cid, isReel = true)
      } else null
      "user" -> if (safeIdRegex.matches(seg)) TelefamDeepLink.UserProfile(userId = seg) else null
      "chat" -> if (safeIdRegex.matches(seg)) {
        val peer = uri.getQueryParameter("peer")?.takeIf { safeIdRegex.matches(it) }.orEmpty()
        TelefamDeepLink.Chat(conversationId = seg, peerUserId = peer)
      } else null
      "match" -> if (safeIdRegex.matches(seg)) TelefamDeepLink.MatchPreview(claimId = seg) else null
      "moderation" -> {
        val caseId = uri.pathSegments.lastOrNull()?.takeIf { safeIdRegex.matches(it) }.orEmpty()
        TelefamDeepLink.ModerationAppeal(caseId = caseId)
      }
      else -> null
    }
  }
}

/**
 * Local OS notification fallback & channel manager for social, alert, and matched-video pushes.
 */
object TelefamPushNotificationHelper {
  const val CHANNEL_ACTIVITY = "telefam_activity"
  const val CHANNEL_ALERTS = "telefam_safety_alerts"
  const val EXTRA_DEEP_LINK = "telefam_extra_deep_link"

  fun ensureChannels(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val mgr = context.getSystemService(NotificationManager::class.java) ?: return
    val activityChannel = NotificationChannel(
      CHANNEL_ACTIVITY,
      context.getString(R.string.notif_channel_activity),
      NotificationManager.IMPORTANCE_DEFAULT,
    ).apply {
      description = context.getString(R.string.notif_channel_activity_desc)
    }
    val alertsChannel = NotificationChannel(
      CHANNEL_ALERTS,
      context.getString(R.string.notif_channel_alerts),
      NotificationManager.IMPORTANCE_HIGH,
    ).apply {
      description = context.getString(R.string.notif_channel_alerts_desc)
    }
    mgr.createNotificationChannel(activityChannel)
    mgr.createNotificationChannel(alertsChannel)
  }

  fun hasNotificationPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
    return ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.POST_NOTIFICATIONS,
    ) == PackageManager.PERMISSION_GRANTED
  }

  fun showLocalNotification(
    context: Context,
    notificationId: String,
    kind: String,
    title: String,
    body: String,
    deepLink: String,
  ) {
    if (!hasNotificationPermission(context)) return
    ensureChannels(context)
    val isAlert = kind == "violation" || kind == "video_removed" || kind == "matched_video"
    val channelId = if (isAlert) CHANNEL_ALERTS else CHANNEL_ACTIVITY

    val safeLink = deepLink.takeIf { TelefamDeepLinkRouter.parse(it) != null } ?: "telefam://notifications"
    val tapIntent = Intent(context, TelefamMainActivity::class.java).apply {
      action = Intent.ACTION_VIEW
      data = Uri.parse(safeLink)
      putExtra(EXTRA_DEEP_LINK, safeLink)
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val pending = PendingIntent.getActivity(
      context,
      notificationId.hashCode(),
      tapIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val builder = NotificationCompat.Builder(context, channelId)
      .setSmallIcon(android.R.drawable.ic_dialog_info)
      .setContentTitle(title.ifBlank { context.getString(R.string.app_name) })
      .setContentText(body)
      .setStyle(NotificationCompat.BigTextStyle().bigText(body))
      .setAutoCancel(true)
      .setContentIntent(pending)
      .setPriority(if (isAlert) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)

    runCatching {
      NotificationManagerCompat.from(context).notify(notificationId.hashCode(), builder.build())
    }
  }
}
