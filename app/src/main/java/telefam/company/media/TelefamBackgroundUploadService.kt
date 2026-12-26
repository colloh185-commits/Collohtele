package telefam.company.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.telefam.company.app.R
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ChunkSliceMeta(
  val index: Int,
  val offset: Long,
  val length: Int,
  val sha256Hex: String,
)

data class BackgroundUploadNotificationState(
  val active: Boolean = false,
  val title: String = "Posting your content...",
  val detail: String = "Uploading media",
  val progressPct: Int = 0,
  val indeterminate: Boolean = false,
)

/**
 * Foreground dataSync service that keeps chunked post uploads alive in the background
 * with live progress in the Android notification bar even after the app is backgrounded.
 */
class TelefamBackgroundUploadService : Service() {

  override fun onCreate() {
    super.onCreate()
    ensureChannel(this)
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_UPDATE -> {
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Posting your content..." }
        val detail = intent.getStringExtra(EXTRA_DETAIL).orEmpty().ifBlank { "Uploading media" }
        val pct = intent.getIntExtra(EXTRA_PROGRESS, 0).coerceIn(0, 100)
        val indet = intent.getBooleanExtra(EXTRA_INDETERMINATE, false)
        val notif = buildNotification(this, title, detail, pct, indet)
        startForegroundSafe(notif)
        _state.value = BackgroundUploadNotificationState(true, title, detail, pct, indet)
      }
      ACTION_COMPLETE -> {
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Post published" }
        val detail = intent.getStringExtra(EXTRA_DETAIL).orEmpty().ifBlank { "Done" }
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID_DONE, buildDoneNotification(this, title, detail))
        _state.value = BackgroundUploadNotificationState(false, title, detail, 100, false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf(startId)
      }
      ACTION_CANCEL -> {
        _state.value = BackgroundUploadNotificationState(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf(startId)
      }
    }
    return START_NOT_STICKY
  }

  override fun onBind(intent: Intent?): IBinder? = null

  private fun startForegroundSafe(notification: Notification) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      startForeground(
        NOTIFICATION_ID_ACTIVE,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
      )
    } else {
      startForeground(NOTIFICATION_ID_ACTIVE, notification)
    }
  }

  companion object {
    const val CHANNEL_ID = "telefam_post_uploads"
    const val NOTIFICATION_ID_ACTIVE = 4101
    const val NOTIFICATION_ID_DONE = 4102
    const val ACTION_UPDATE = "telefam.company.upload.ACTION_UPDATE"
    const val ACTION_COMPLETE = "telefam.company.upload.ACTION_COMPLETE"
    const val ACTION_CANCEL = "telefam.company.upload.ACTION_CANCEL"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_DETAIL = "extra_detail"
    const val EXTRA_PROGRESS = "extra_progress"
    const val EXTRA_INDETERMINATE = "extra_indeterminate"

    private val _state = MutableStateFlow(BackgroundUploadNotificationState())
    val state: StateFlow<BackgroundUploadNotificationState> = _state.asStateFlow()

    fun updateProgress(
      context: Context,
      title: String,
      detail: String,
      progressPct: Int,
      indeterminate: Boolean = false,
    ) {
      val intent = Intent(context, TelefamBackgroundUploadService::class.java).apply {
        action = ACTION_UPDATE
        putExtra(EXTRA_TITLE, title)
        putExtra(EXTRA_DETAIL, detail)
        putExtra(EXTRA_PROGRESS, progressPct)
        putExtra(EXTRA_INDETERMINATE, indeterminate)
      }
      runCatching { ContextCompat.startForegroundService(context, intent) }
    }

    fun markCompleted(context: Context, title: String = "Posted", detail: String = "Your post is live") {
      val intent = Intent(context, TelefamBackgroundUploadService::class.java).apply {
        action = ACTION_COMPLETE
        putExtra(EXTRA_TITLE, title)
        putExtra(EXTRA_DETAIL, detail)
      }
      runCatching { context.startService(intent) }
    }

    fun cancel(context: Context) {
      val intent = Intent(context, TelefamBackgroundUploadService::class.java).apply {
        action = ACTION_CANCEL
      }
      runCatching { context.startService(intent) }
    }

    fun ensureChannel(context: Context) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
          val channel = NotificationChannel(
            CHANNEL_ID,
            "Post Uploads",
            NotificationManager.IMPORTANCE_LOW,
          ).apply {
            description = "Shows progress while your Telefam posts upload"
            setShowBadge(false)
          }
          nm.createNotificationChannel(channel)
        }
      }
    }

    private fun buildNotification(
      context: Context,
      title: String,
      detail: String,
      progressPct: Int,
      indeterminate: Boolean,
    ): Notification {
      return NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(title)
        .setContentText(detail)
        .setOnlyAlertOnce(true)
        .setOngoing(true)
        .setProgress(100, progressPct, indeterminate)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .build()
    }

    private fun buildDoneNotification(
      context: Context,
      title: String,
      detail: String,
    ): Notification {
      return NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(title)
        .setContentText(detail)
        .setAutoCancel(true)
        .setOngoing(false)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .build()
    }

    /** Computes deterministic SHA-256 chunks for resumable chunked upload. */
    fun sliceFileIntoChunks(file: File, chunkSizeBytes: Int = 2 * 1024 * 1024): List<ChunkSliceMeta> {
      if (!file.exists() || file.length() <= 0L) return emptyList()
      val slices = mutableListOf<ChunkSliceMeta>()
      val buffer = ByteArray(chunkSizeBytes.coerceIn(64 * 1024, 8 * 1024 * 1024))
      var offset = 0L
      var idx = 0
      FileInputStream(file).use { fis ->
        while (true) {
          val read = fis.read(buffer)
          if (read <= 0) break
          val md = MessageDigest.getInstance("SHA-256")
          md.update(buffer, 0, read)
          val sha = md.digest().joinToString("") { "%02x".format(it) }
          slices.add(ChunkSliceMeta(idx, offset, read, sha))
          offset += read
          idx += 1
        }
      }
      return slices
    }
  }
}
