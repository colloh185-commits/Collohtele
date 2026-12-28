package telefam.company.core

import java.util.Locale

enum class DashboardRange(val apiKey: String, val label: String) {
  DAYS_7("7d", "7D"),
  DAYS_30("30d", "30D"),
  DAYS_90("90d", "90D"),
  ALL("all", "All"),
}

enum class DashboardMetric(val apiKey: String, val label: String) {
  REACH("reach", "Reach"),
  VIEWS("views", "Views"),
  ENGAGEMENT("engagement", "Engagement"),
  FOLLOWERS("followers", "Followers"),
}

enum class DashboardPostSort(val apiKey: String, val label: String) {
  REACH("reach", "Reach"),
  VIEWS("views", "Views"),
  LIKES("likes", "Likes"),
  SHARES("shares", "Shares"),
  COMMENTS("comments", "Comments"),
}

data class DashboardFormatSlice(
  val mode: String,
  val label: String,
  val reach: Long,
  val views: Long,
  val sharePct: Double,
  val postsCount: Int,
)

data class DashboardSourceSlice(
  val source: String,
  val label: String,
  val reach: Long,
  val sharePct: Double,
)

data class DashboardOverview(
  val range: DashboardRange,
  val totalViews: Long,
  val uniqueReach: Long,
  val totalEngagement: Long,
  val engagementRatePct: Double,
  val totalFollowers: Long,
  val netFollowerDelta: Long,
  val viewsDeltaPct: Double?,
  val reachDeltaPct: Double?,
  val engagementDeltaPct: Double?,
  val avgWatchMs: Long,
  val completionRatePct: Double,
  val totalPosts: Int,
  val hasActivity: Boolean,
  val formatBreakdown: List<DashboardFormatSlice>,
  val sourceBreakdown: List<DashboardSourceSlice>,
  val serverEpochMs: Long,
)

data class DashboardTimeseriesPoint(
  val date: String,
  val value: Long,
  val previousValue: Long,
)

data class DashboardTimeseries(
  val range: DashboardRange,
  val metric: DashboardMetric,
  val total: Long,
  val previousTotal: Long,
  val deltaPct: Double?,
  val points: List<DashboardTimeseriesPoint>,
  val serverEpochMs: Long,
)

data class DashboardPostItem(
  val postId: String,
  val mode: String,
  val titleSnippet: String,
  val thumbnailUrl: String?,
  val themeId: String,
  val views: Long,
  val reach: Long,
  val likes: Long,
  val comments: Long,
  val shares: Long,
  val saves: Long,
  val reposts: Long,
  val engagement: Long,
  val engagementRatePct: Double,
  val avgWatchMs: Long,
  val completionRatePct: Double,
  val relativeScore: Float,
  val createdAtMs: Long,
)

data class DashboardPostsPage(
  val range: DashboardRange,
  val sort: DashboardPostSort,
  val items: List<DashboardPostItem>,
  val page: Int,
  val totalPosts: Int,
  val hasMore: Boolean,
  val serverEpochMs: Long,
)

data class DashboardPostInsights(
  val range: DashboardRange,
  val post: DashboardPostItem,
  val viewsSeries: List<DashboardTimeseriesPoint>,
  val reachSeries: List<DashboardTimeseriesPoint>,
  val sources: List<DashboardSourceSlice>,
  val serverEpochMs: Long,
)

data class DashboardScreenState(
  val isLoading: Boolean = false,
  val isRefreshing: Boolean = false,
  val isChartLoading: Boolean = false,
  val isPostsLoading: Boolean = false,
  val isExporting: Boolean = false,
  val selectedRange: DashboardRange = DashboardRange.DAYS_30,
  val selectedMetric: DashboardMetric = DashboardMetric.REACH,
  val selectedSort: DashboardPostSort = DashboardPostSort.REACH,
  val overview: DashboardOverview? = null,
  val timeseries: DashboardTimeseries? = null,
  val posts: List<DashboardPostItem> = emptyList(),
  val postsPage: Int = 1,
  val postsTotal: Int = 0,
  val hasMorePosts: Boolean = false,
  val networkUnreachable: Boolean = false,
  val isShowingStaleData: Boolean = false,
  val errorMessage: String? = null,
  val selectedPostInsights: DashboardPostInsights? = null,
  val isInsightsLoading: Boolean = false,
  val insightsError: String? = null,
  val exportCsvReady: String? = null,
  val exportError: String? = null,
)

sealed interface DashboardFetchResult<out T> {
  data class Success<T>(val data: T) : DashboardFetchResult<T>
  data class Error(val message: String, val offline: Boolean = false) : DashboardFetchResult<Nothing>
}

fun formatDashboardDuration(ms: Long): String {
  if (ms <= 0L) return "0s"
  val totalSec = ms / 1000L
  val min = totalSec / 60L
  val sec = totalSec % 60L
  return if (min > 0L) "${min}m ${sec}s" else "${sec}s"
}

fun formatDashboardPercent(value: Double): String {
  return String.format(Locale.US, "%.1f%%", value)
}

fun formatDashboardDelta(value: Double?): String? {
  if (value == null) return null
  val prefix = if (value > 0.0) "+" else ""
  return String.format(Locale.US, "%s%.1f%%", prefix, value)
}

fun formatShortChartDate(isoDate: String): String {
  val parts = isoDate.split("-")
  if (parts.size != 3) return isoDate
  val month = when (parts[1]) {
    "01" -> "Jan"
    "02" -> "Feb"
    "03" -> "Mar"
    "04" -> "Apr"
    "05" -> "May"
    "06" -> "Jun"
    "07" -> "Jul"
    "08" -> "Aug"
    "09" -> "Sep"
    "10" -> "Oct"
    "11" -> "Nov"
    "12" -> "Dec"
    else -> parts[1]
  }
  val day = parts[2].trimStart('0').ifBlank { "0" }
  return "$month $day"
}
