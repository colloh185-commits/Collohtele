package telefam.company.data.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class DashboardFormatSliceDto(
  val mode: String = "text",
  val label: String = "",
  val reach: Long = 0L,
  val views: Long = 0L,
  @param:Json(name = "share_pct") val sharePct: Double = 0.0,
  @param:Json(name = "posts_count") val postsCount: Int = 0,
)

@JsonClass(generateAdapter = true)
data class DashboardSourceSliceDto(
  val source: String = "for_you",
  val label: String = "",
  val reach: Long = 0L,
  @param:Json(name = "share_pct") val sharePct: Double = 0.0,
)

@JsonClass(generateAdapter = true)
data class DashboardOverviewResponseDto(
  val success: Boolean = false,
  val range: String = "30d",
  @param:Json(name = "total_views") val totalViews: Long = 0L,
  @param:Json(name = "unique_reach") val uniqueReach: Long = 0L,
  @param:Json(name = "total_engagement") val totalEngagement: Long = 0L,
  @param:Json(name = "engagement_rate_pct") val engagementRatePct: Double = 0.0,
  @param:Json(name = "total_followers") val totalFollowers: Long = 0L,
  @param:Json(name = "net_follower_delta") val netFollowerDelta: Long = 0L,
  @param:Json(name = "views_delta_pct") val viewsDeltaPct: Double? = null,
  @param:Json(name = "reach_delta_pct") val reachDeltaPct: Double? = null,
  @param:Json(name = "engagement_delta_pct") val engagementDeltaPct: Double? = null,
  @param:Json(name = "avg_watch_ms") val avgWatchMs: Long = 0L,
  @param:Json(name = "completion_rate_pct") val completionRatePct: Double = 0.0,
  @param:Json(name = "total_posts") val totalPosts: Int = 0,
  @param:Json(name = "has_activity") val hasActivity: Boolean = false,
  @param:Json(name = "format_breakdown") val formatBreakdown: List<DashboardFormatSliceDto> = emptyList(),
  @param:Json(name = "source_breakdown") val sourceBreakdown: List<DashboardSourceSliceDto> = emptyList(),
  @param:Json(name = "server_epoch_ms") val serverEpochMs: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class DashboardTimeseriesPointDto(
  val date: String = "",
  val value: Long = 0L,
  @param:Json(name = "previous_value") val previousValue: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class DashboardTimeseriesResponseDto(
  val success: Boolean = false,
  val range: String = "30d",
  val metric: String = "reach",
  val total: Long = 0L,
  @param:Json(name = "previous_total") val previousTotal: Long = 0L,
  @param:Json(name = "delta_pct") val deltaPct: Double? = null,
  val points: List<DashboardTimeseriesPointDto> = emptyList(),
  @param:Json(name = "server_epoch_ms") val serverEpochMs: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class DashboardPostItemDto(
  @param:Json(name = "post_id") val postId: String = "",
  val mode: String = "text",
  @param:Json(name = "title_snippet") val titleSnippet: String = "",
  @param:Json(name = "thumbnail_url") val thumbnailUrl: String = "",
  @param:Json(name = "theme_id") val themeId: String = "crimson",
  val views: Long = 0L,
  val reach: Long = 0L,
  val likes: Long = 0L,
  val comments: Long = 0L,
  val shares: Long = 0L,
  val saves: Long = 0L,
  val reposts: Long = 0L,
  val engagement: Long = 0L,
  @param:Json(name = "engagement_rate_pct") val engagementRatePct: Double = 0.0,
  @param:Json(name = "avg_watch_ms") val avgWatchMs: Long = 0L,
  @param:Json(name = "completion_rate_pct") val completionRatePct: Double = 0.0,
  @param:Json(name = "relative_score") val relativeScore: Double = 0.0,
  @param:Json(name = "created_at_ms") val createdAtMs: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class DashboardPostsPageResponseDto(
  val success: Boolean = false,
  val range: String = "30d",
  val sort: String = "reach",
  val items: List<DashboardPostItemDto> = emptyList(),
  val page: Int = 1,
  @param:Json(name = "page_size") val pageSize: Int = 20,
  @param:Json(name = "total_posts") val totalPosts: Int = 0,
  @param:Json(name = "has_more") val hasMore: Boolean = false,
  @param:Json(name = "server_epoch_ms") val serverEpochMs: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class DashboardPostInsightsResponseDto(
  val success: Boolean = false,
  val range: String = "30d",
  val post: DashboardPostItemDto = DashboardPostItemDto(),
  @param:Json(name = "views_series") val viewsSeries: List<DashboardTimeseriesPointDto> = emptyList(),
  @param:Json(name = "reach_series") val reachSeries: List<DashboardTimeseriesPointDto> = emptyList(),
  val sources: List<DashboardSourceSliceDto> = emptyList(),
  @param:Json(name = "server_epoch_ms") val serverEpochMs: Long = 0L,
)
