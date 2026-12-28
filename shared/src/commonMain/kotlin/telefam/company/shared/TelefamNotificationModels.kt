package telefam.company.shared

enum class SharedNotificationFilter(val apiValue: String) {
  ALL("all"),
  LIKES("likes"),
  COMMENTS("comments"),
  FOLLOWS("follows"),
  ALERTS("alerts"),
}

data class SharedNotificationSummary(
  val notificationId: String,
  val kind: String,
  val actorDisplay: String,
  val groupCount: Int = 1,
  val targetMode: String = "post",
  val body: String = "",
  val mediaThumbnailUrl: String = "",
  val deepLink: String = "",
  val matchClaimId: String = "",
  val violationCaseId: String = "",
  val actorIsFollowing: Boolean = false,
  val isRead: Boolean = false,
  val createdAtMs: Long = 0L,
)

object SharedNotificationFormatter {
  fun formatHeadline(item: SharedNotificationSummary): String {
    val actor = item.actorDisplay.ifBlank { "Telefam" }
    val target = if (item.targetMode.equals("video", ignoreCase = true)) "video" else "post"
    return when (item.kind.lowercase()) {
      "welcome" -> "Welcome to Telefam!"
      "like" -> if (item.groupCount > 25) {
        "25+ liked your $target"
      } else if (item.groupCount > 1) {
        "$actor and ${item.groupCount - 1} others liked your $target"
      } else {
        "$actor liked your $target"
      }
      "comment", "reply" -> if (item.groupCount > 25) {
        "25+ commented on your $target"
      } else if (item.groupCount > 1) {
        "$actor and ${item.groupCount - 1} others commented on your $target"
      } else {
        "$actor commented on your $target"
      }
      "follow" -> "$actor started following you"
      "repost" -> "$actor reposted your $target"
      "matched_video" -> "$actor posted a video matching yours"
      "video_removed" -> "Video removed"
      "likes_removed" -> "Likes adjusted"
      "violation" -> "Violation notice"
      else -> item.body.ifBlank { actor }
    }
  }
}
