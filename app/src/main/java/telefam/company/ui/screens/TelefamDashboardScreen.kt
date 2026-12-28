package telefam.company.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.telefam.company.app.R
import telefam.company.core.DashboardMetric
import telefam.company.core.DashboardOverview
import telefam.company.core.DashboardPostInsights
import telefam.company.core.DashboardPostItem
import telefam.company.core.DashboardPostSort
import telefam.company.core.DashboardRange
import telefam.company.core.DashboardScreenState
import telefam.company.core.formatDashboardDelta
import telefam.company.core.formatDashboardDuration
import telefam.company.core.formatDashboardPercent
import telefam.company.core.formatProfileMetricCount
import telefam.company.ui.components.AnimatedDashboardCounter
import telefam.company.ui.components.DashboardFormatBreakdownBar
import telefam.company.ui.components.DashboardSkeletonLoader
import telefam.company.ui.components.DashboardSourceRankBars
import telefam.company.ui.components.DashboardSplineAreaChart
import telefam.company.ui.theme.InterFontFamily
import telefam.company.ui.theme.LocalTelefamDarkTheme
import telefam.company.ui.theme.TelefamCrimson
import telefam.company.ui.theme.TelefamCrimsonDarkMode
import telefam.company.ui.theme.TelefamDarkBg
import telefam.company.ui.theme.TelefamDarkBorder
import telefam.company.ui.theme.TelefamDarkSurface
import kotlin.math.abs

@Composable
fun TelefamDashboardScreen(
  state: DashboardScreenState,
  reducedMotion: Boolean,
  onBack: () -> Unit,
  onRefresh: () -> Unit,
  onSelectRange: (DashboardRange) -> Unit,
  onSelectMetric: (DashboardMetric) -> Unit,
  onSelectSort: (DashboardPostSort) -> Unit,
  onLoadMorePosts: () -> Unit,
  onOpenPostInsights: (String) -> Unit,
  onDismissPostInsights: () -> Unit,
  onExportCsv: () -> Unit,
  onConsumeExportCsv: () -> Unit,
  onOpenPost: (String) -> Unit,
) {
  BackHandler(enabled = true) {
    if (state.selectedPostInsights != null || state.isInsightsLoading) {
      onDismissPostInsights()
    } else {
      onBack()
    }
  }

  val context = LocalContext.current
  val isDark = LocalTelefamDarkTheme.current
  val screenBg = if (isDark) TelefamDarkBg else Color(0xFFF5F6F9)
  val cardBg = if (isDark) TelefamDarkSurface else Color.White
  val cardBorder = if (isDark) TelefamDarkBorder else Color(0xFFECEEF3)
  val textPrimary = if (isDark) Color(0xFFF3F4F6) else Color(0xFF1A1C1E)
  val textMuted = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)
  val accent = if (isDark) TelefamCrimsonDarkMode else TelefamCrimson
  val teal = Color(0xFF0D9488)
  val amber = Color(0xFFD97706)

  LaunchedEffect(state.exportCsvReady) {
    val csv = state.exportCsvReady ?: return@LaunchedEffect
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
      type = "text/csv"
      putExtra(Intent.EXTRA_SUBJECT, "Telefam Dashboard (${state.selectedRange.label})")
      putExtra(Intent.EXTRA_TEXT, csv)
    }
    runCatching {
      context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.cd_dashboard_export)))
    }.onFailure {
      Toast.makeText(context, context.getString(R.string.dashboard_export_failed), Toast.LENGTH_SHORT).show()
    }
    onConsumeExportCsv()
  }

  LaunchedEffect(state.exportError) {
    val err = state.exportError ?: return@LaunchedEffect
    Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
    onConsumeExportCsv()
  }

  val metricColor = when (state.selectedMetric) {
    DashboardMetric.REACH -> teal
    DashboardMetric.VIEWS -> accent
    DashboardMetric.ENGAGEMENT -> amber
    DashboardMetric.FOLLOWERS -> Color(0xFF6366F1)
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(screenBg)
      .pointerInput(Unit) { detectTapGestures { } },
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.statusBars)
        .navigationBarsPadding(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("dashboard_back_button")) {
          Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = textPrimary)
        }
        Spacer(modifier = Modifier.width(2.dp))
        Text(
          text = stringResource(R.string.dashboard_title),
          fontFamily = InterFontFamily,
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
          color = textPrimary,
          modifier = Modifier.weight(1f),
        )
        if (state.isShowingStaleData || state.networkUnreachable) {
          Surface(
            shape = CircleShape,
            color = amber.copy(alpha = if (isDark) 0.22f else 0.14f),
            modifier = Modifier.padding(end = 4.dp),
          ) {
            Text(
              text = stringResource(R.string.dashboard_offline_badge),
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold,
              color = amber,
              fontFamily = InterFontFamily,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
        }
        IconButton(
          onClick = onRefresh,
          enabled = !state.isRefreshing && !state.isLoading,
          modifier = Modifier.testTag("dashboard_refresh_button"),
        ) {
          if (state.isRefreshing) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = accent)
          } else {
            Icon(imageVector = Icons.Outlined.Refresh, contentDescription = stringResource(R.string.cd_dashboard_refresh), tint = textPrimary)
          }
        }
        IconButton(
          onClick = onExportCsv,
          enabled = !state.isExporting && state.overview != null,
          modifier = Modifier.testTag("dashboard_export_button"),
        ) {
          if (state.isExporting) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = accent)
          } else {
            Icon(imageVector = Icons.Outlined.FileDownload, contentDescription = stringResource(R.string.cd_dashboard_export), tint = textPrimary)
          }
        }
      }

      BoxWithConstraints(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
      ) {
        val isWide = maxWidth >= 840.dp

        LazyColumn(
          modifier = Modifier
            .widthIn(max = 1080.dp)
            .fillMaxSize()
            .testTag("dashboard_content_list"),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          item(key = "range_selector") {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              DashboardRange.entries.forEach { range ->
                val active = state.selectedRange == range
                Surface(
                  onClick = { onSelectRange(range) },
                  shape = CircleShape,
                  color = if (active) accent else cardBg,
                  border = BorderStroke(1.dp, if (active) accent else cardBorder),
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("dashboard_range_${range.apiKey}"),
                ) {
                  Text(
                    text = range.label,
                    fontFamily = InterFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (active) Color.White else textPrimary,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                  )
                }
              }
            }
          }

          if (state.isLoading && state.overview == null) {
            item(key = "skeleton") {
              DashboardSkeletonLoader(isDark = isDark, reducedMotion = reducedMotion)
            }
          } else if (state.overview == null && state.errorMessage != null) {
            item(key = "error_state") {
              DashboardErrorCard(message = state.errorMessage, isDark = isDark, accent = accent, onRetry = onRefresh)
            }
          } else {
            val ov = state.overview
            if (ov != null) {
              item(key = "kpi_grid") {
                DashboardKpiGrid(
                  overview = ov,
                  isWide = isWide,
                  isDark = isDark,
                  reducedMotion = reducedMotion,
                  cardBg = cardBg,
                  cardBorder = cardBorder,
                  textPrimary = textPrimary,
                  textMuted = textMuted,
                  accent = accent,
                  teal = teal,
                  amber = amber,
                )
              }

              item(key = "chart_card") {
                Surface(
                  shape = RoundedCornerShape(18.dp),
                  color = cardBg,
                  border = BorderStroke(1.dp, cardBorder),
                  modifier = Modifier.fillMaxWidth().testTag("dashboard_chart_card"),
                ) {
                  Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Text(
                        text = stringResource(R.string.dashboard_chart_title),
                        fontFamily = InterFontFamily,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                      )
                      val tsDelta = formatDashboardDelta(state.timeseries?.deltaPct)
                      if (tsDelta != null) {
                        DashboardDeltaBadge(label = tsDelta, isPositive = (state.timeseries?.deltaPct ?: 0.0) >= 0.0, isDark = isDark)
                      }
                    }

                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      DashboardMetric.entries.forEach { metric ->
                        val active = state.selectedMetric == metric
                        Surface(
                          onClick = { onSelectMetric(metric) },
                          shape = RoundedCornerShape(10.dp),
                          color = if (active) metricColor.copy(alpha = if (isDark) 0.24f else 0.13f) else Color.Transparent,
                          border = BorderStroke(1.dp, if (active) metricColor else cardBorder),
                          modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dashboard_metric_${metric.apiKey}"),
                        ) {
                          Text(
                            text = metric.label,
                            fontFamily = InterFontFamily,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (active) metricColor else textMuted,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                          )
                        }
                      }
                    }

                    if (state.isChartLoading) {
                      Box(modifier = Modifier.fillMaxWidth().height(196.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp, color = metricColor)
                      }
                    } else {
                      DashboardSplineAreaChart(
                        points = state.timeseries?.points.orEmpty(),
                        accentColor = metricColor,
                        isDark = isDark,
                        reducedMotion = reducedMotion,
                        chartDescription = stringResource(R.string.cd_dashboard_chart),
                      )
                    }
                  }
                }
              }

              item(key = "breakdowns") {
                if (isWide) {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    DashboardFormatCard(ov, cardBg, cardBorder, textPrimary, isDark, reducedMotion, Modifier.weight(1f))
                    DashboardSourcesCard(ov, cardBg, cardBorder, textPrimary, isDark, reducedMotion, Modifier.weight(1f))
                  }
                } else {
                  Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    DashboardFormatCard(ov, cardBg, cardBorder, textPrimary, isDark, reducedMotion, Modifier.fillMaxWidth())
                    DashboardSourcesCard(ov, cardBg, cardBorder, textPrimary, isDark, reducedMotion, Modifier.fillMaxWidth())
                  }
                }
              }

              if (!ov.hasActivity && state.posts.isEmpty()) {
                item(key = "empty_activity") {
                  Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier.fillMaxWidth().testTag("dashboard_empty_state"),
                  ) {
                    Column(
                      modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 20.dp),
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      Box(
                        modifier = Modifier
                          .size(56.dp)
                          .clip(RoundedCornerShape(16.dp))
                          .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.24f), accent.copy(alpha = 0.08f)))),
                        contentAlignment = Alignment.Center,
                      ) {
                        Icon(imageVector = Icons.Outlined.BarChart, contentDescription = null, tint = accent, modifier = Modifier.size(28.dp))
                      }
                      Text(
                        text = stringResource(R.string.dashboard_empty_title),
                        fontFamily = InterFontFamily,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                      )
                    }
                  }
                }
              }

              item(key = "posts_header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = stringResource(R.string.dashboard_top_posts_title),
                      fontFamily = InterFontFamily,
                      fontSize = 16.sp,
                      fontWeight = FontWeight.Bold,
                      color = textPrimary,
                    )
                    Text(
                      text = ov.totalPosts.toString(),
                      style = TextStyle(fontFamily = InterFontFamily, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = textMuted, fontFeatureSettings = "tnum"),
                    )
                  }
                  Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    DashboardPostSort.entries.forEach { sortOpt ->
                      val active = state.selectedSort == sortOpt
                      Surface(
                        onClick = { onSelectSort(sortOpt) },
                        shape = CircleShape,
                        color = if (active) (if (isDark) Color.White else Color(0xFF1A1C1E)) else cardBg,
                        border = BorderStroke(1.dp, if (active) Color.Transparent else cardBorder),
                        modifier = Modifier
                          .minimumInteractiveComponentSize()
                          .testTag("dashboard_sort_${sortOpt.apiKey}"),
                      ) {
                        Text(
                          text = sortOpt.label,
                          fontFamily = InterFontFamily,
                          fontSize = 12.5.sp,
                          fontWeight = FontWeight.SemiBold,
                          color = if (active) (if (isDark) Color(0xFF111318) else Color.White) else textMuted,
                          modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                      }
                    }
                  }
                }
              }

              items(state.posts, key = { it.postId }) { post ->
                DashboardPostRow(
                  post = post,
                  sort = state.selectedSort,
                  cardBg = cardBg,
                  cardBorder = cardBorder,
                  textPrimary = textPrimary,
                  textMuted = textMuted,
                  accent = accent,
                  teal = teal,
                  isDark = isDark,
                  onClick = { onOpenPostInsights(post.postId) },
                )
              }

              if (state.hasMorePosts) {
                item(key = "load_more") {
                  Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    OutlinedButton(
                      onClick = onLoadMorePosts,
                      enabled = !state.isPostsLoading,
                      shape = CircleShape,
                      modifier = Modifier.testTag("dashboard_load_more_button"),
                    ) {
                      if (state.isPostsLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                      } else {
                        Text(text = stringResource(R.string.dashboard_load_more), fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold)
                      }
                    }
                  }
                }
              }
            }
          }

          item(key = "bottom_space") {
            Spacer(modifier = Modifier.height(24.dp))
          }
        }
      }
    }

    AnimatedVisibility(
      visible = state.selectedPostInsights != null || state.isInsightsLoading,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      PostInsightsModalOverlay(
        insights = state.selectedPostInsights,
        isLoading = state.isInsightsLoading,
        error = state.insightsError,
        isDark = isDark,
        reducedMotion = reducedMotion,
        accent = accent,
        teal = teal,
        onClose = onDismissPostInsights,
        onViewPost = { postId ->
          onDismissPostInsights()
          onOpenPost(postId)
        },
      )
    }
  }
}

@Composable
private fun DashboardKpiGrid(
  overview: DashboardOverview,
  isWide: Boolean,
  isDark: Boolean,
  reducedMotion: Boolean,
  cardBg: Color,
  cardBorder: Color,
  textPrimary: Color,
  textMuted: Color,
  accent: Color,
  teal: Color,
  amber: Color,
) {
  val viewsDelta = formatDashboardDelta(overview.viewsDeltaPct)
  val reachDelta = formatDashboardDelta(overview.reachDeltaPct)
  val engDelta = formatDashboardDelta(overview.engagementDeltaPct)
  val followerDeltaLabel = if (overview.netFollowerDelta == 0L) {
    null
  } else {
    (if (overview.netFollowerDelta > 0L) "+" else "-") + formatProfileMetricCount(abs(overview.netFollowerDelta))
  }

  val cards = listOf(
    KpiSpec(stringResource(R.string.dashboard_kpi_views), overview.totalViews, viewsDelta, (overview.viewsDeltaPct ?: 0.0) >= 0.0, Icons.Outlined.Visibility, accent, "dashboard_kpi_views"),
    KpiSpec(stringResource(R.string.dashboard_kpi_reach), overview.uniqueReach, reachDelta, (overview.reachDeltaPct ?: 0.0) >= 0.0, Icons.AutoMirrored.Outlined.TrendingUp, teal, "dashboard_kpi_reach"),
    KpiSpec(stringResource(R.string.dashboard_kpi_engagement), overview.totalEngagement, engDelta ?: formatDashboardPercent(overview.engagementRatePct), (overview.engagementDeltaPct ?: overview.engagementRatePct) >= 0.0, Icons.Outlined.FavoriteBorder, amber, "dashboard_kpi_engagement"),
    KpiSpec(stringResource(R.string.dashboard_kpi_followers), overview.totalFollowers, followerDeltaLabel, overview.netFollowerDelta >= 0L, Icons.Outlined.Group, Color(0xFF6366F1), "dashboard_kpi_followers"),
  )

  if (isWide) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      cards.forEach { spec ->
        DashboardKpiCard(spec, reducedMotion, isDark, cardBg, cardBorder, textPrimary, textMuted, Modifier.weight(1f))
      }
    }
  } else {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        DashboardKpiCard(cards[0], reducedMotion, isDark, cardBg, cardBorder, textPrimary, textMuted, Modifier.weight(1f))
        DashboardKpiCard(cards[1], reducedMotion, isDark, cardBg, cardBorder, textPrimary, textMuted, Modifier.weight(1f))
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        DashboardKpiCard(cards[2], reducedMotion, isDark, cardBg, cardBorder, textPrimary, textMuted, Modifier.weight(1f))
        DashboardKpiCard(cards[3], reducedMotion, isDark, cardBg, cardBorder, textPrimary, textMuted, Modifier.weight(1f))
      }
    }
  }
}

private data class KpiSpec(
  val label: String,
  val value: Long,
  val delta: String?,
  val isPositive: Boolean,
  val icon: ImageVector,
  val tint: Color,
  val tag: String,
)

@Composable
private fun DashboardKpiCard(
  spec: KpiSpec,
  reducedMotion: Boolean,
  isDark: Boolean,
  cardBg: Color,
  cardBorder: Color,
  textPrimary: Color,
  textMuted: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = cardBg,
    border = BorderStroke(1.dp, cardBorder),
    modifier = modifier.testTag(spec.tag),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
          text = spec.label,
          fontFamily = InterFontFamily,
          fontSize = 12.sp,
          fontWeight = FontWeight.Medium,
          color = textMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Box(
          modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(spec.tint.copy(alpha = if (isDark) 0.20f else 0.11f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(imageVector = spec.icon, contentDescription = null, tint = spec.tint, modifier = Modifier.size(16.dp))
        }
      }
      AnimatedDashboardCounter(targetValue = spec.value, reducedMotion = reducedMotion, color = textPrimary, fontSize = 23.sp)
      if (spec.delta != null) {
        DashboardDeltaBadge(label = spec.delta, isPositive = spec.isPositive, isDark = isDark)
      } else {
        Spacer(modifier = Modifier.height(18.dp))
      }
    }
  }
}

@Composable
private fun DashboardDeltaBadge(label: String, isPositive: Boolean, isDark: Boolean) {
  val fg = if (isPositive) Color(0xFF15803D) else Color(0xFFDC2626)
  Surface(shape = CircleShape, color = fg.copy(alpha = if (isDark) 0.20f else 0.11f)) {
    Text(
      text = label,
      style = TextStyle(fontFamily = InterFontFamily, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = fg, fontFeatureSettings = "tnum"),
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
    )
  }
}

@Composable
private fun DashboardFormatCard(
  overview: DashboardOverview,
  cardBg: Color,
  cardBorder: Color,
  textPrimary: Color,
  isDark: Boolean,
  reducedMotion: Boolean,
  modifier: Modifier = Modifier,
) {
  Surface(shape = RoundedCornerShape(18.dp), color = cardBg, border = BorderStroke(1.dp, cardBorder), modifier = modifier) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text(text = stringResource(R.string.dashboard_format_title), fontFamily = InterFontFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = textPrimary)
      DashboardFormatBreakdownBar(slices = overview.formatBreakdown, isDark = isDark, reducedMotion = reducedMotion)
      if (overview.avgWatchMs > 0L) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text(
            text = "${stringResource(R.string.dashboard_avg_watch)}: ${formatDashboardDuration(overview.avgWatchMs)}",
            fontFamily = InterFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280),
          )
          Text(
            text = "${stringResource(R.string.dashboard_completion)}: ${formatDashboardPercent(overview.completionRatePct)}",
            fontFamily = InterFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280),
          )
        }
      }
    }
  }
}

@Composable
private fun DashboardSourcesCard(
  overview: DashboardOverview,
  cardBg: Color,
  cardBorder: Color,
  textPrimary: Color,
  isDark: Boolean,
  reducedMotion: Boolean,
  modifier: Modifier = Modifier,
) {
  Surface(shape = RoundedCornerShape(18.dp), color = cardBg, border = BorderStroke(1.dp, cardBorder), modifier = modifier) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text(text = stringResource(R.string.dashboard_sources_title), fontFamily = InterFontFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = textPrimary)
      DashboardSourceRankBars(sources = overview.sourceBreakdown, isDark = isDark, reducedMotion = reducedMotion)
    }
  }
}

@Composable
private fun DashboardPostRow(
  post: DashboardPostItem,
  sort: DashboardPostSort,
  cardBg: Color,
  cardBorder: Color,
  textPrimary: Color,
  textMuted: Color,
  accent: Color,
  teal: Color,
  isDark: Boolean,
  onClick: () -> Unit,
) {
  val trackBg = if (isDark) Color(0xFF252A36) else Color(0xFFECEEF3)
  val modeIcon = when (post.mode) {
    "video" -> Icons.Outlined.PlayArrow
    "photos" -> Icons.Outlined.Image
    else -> Icons.Outlined.TextFields
  }
  val primaryVal = when (sort) {
    DashboardPostSort.VIEWS -> post.views
    DashboardPostSort.LIKES -> post.likes
    DashboardPostSort.SHARES -> post.shares
    DashboardPostSort.COMMENTS -> post.comments
    DashboardPostSort.REACH -> post.reach
  }

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = cardBg,
    border = BorderStroke(1.dp, cardBorder),
    modifier = Modifier.fillMaxWidth().testTag("dashboard_post_row_${post.postId}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier.size(54.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
      ) {
        if (!post.thumbnailUrl.isNullOrBlank()) {
          AsyncImage(model = post.thumbnailUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
          Icon(imageVector = modeIcon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        }
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = post.titleSnippet.ifBlank { post.mode.replaceFirstChar { it.uppercase() } },
          fontFamily = InterFontFamily,
          fontSize = 13.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Box(modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(trackBg)) {
          if (post.relativeScore > 0f) {
            Box(
              modifier = Modifier
                .fillMaxWidth(post.relativeScore.coerceIn(0.04f, 1f))
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(if (sort == DashboardPostSort.REACH) teal else accent),
            )
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            text = "${formatProfileMetricCount(post.reach)} reach",
            style = TextStyle(fontFamily = InterFontFamily, fontSize = 11.5.sp, color = textMuted, fontFeatureSettings = "tnum"),
          )
          Text(
            text = "${formatProfileMetricCount(post.views)} views",
            style = TextStyle(fontFamily = InterFontFamily, fontSize = 11.5.sp, color = textMuted, fontFeatureSettings = "tnum"),
          )
        }
      }

      Column(horizontalAlignment = Alignment.End) {
        Text(
          text = formatProfileMetricCount(primaryVal),
          style = TextStyle(fontFamily = InterFontFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = textPrimary, fontFeatureSettings = "tnum"),
        )
        Text(text = sort.label, fontFamily = InterFontFamily, fontSize = 10.5.sp, color = textMuted)
      }
    }
  }
}

@Composable
private fun DashboardErrorCard(
  message: String,
  isDark: Boolean,
  accent: Color,
  onRetry: () -> Unit,
) {
  val cardBg = if (isDark) TelefamDarkSurface else Color.White
  val cardBorder = if (isDark) TelefamDarkBorder else Color(0xFFECEEF3)
  val textPrimary = if (isDark) Color(0xFFF3F4F6) else Color(0xFF1A1C1E)
  val textMuted = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = cardBg,
    border = BorderStroke(1.dp, cardBorder),
    modifier = Modifier.fillMaxWidth().testTag("dashboard_error_state"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(imageVector = Icons.Outlined.CloudOff, contentDescription = null, tint = accent, modifier = Modifier.size(34.dp))
      Text(text = stringResource(R.string.dashboard_error_title), fontFamily = InterFontFamily, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = textPrimary)
      Text(text = message, fontFamily = InterFontFamily, fontSize = 13.sp, color = textMuted)
      Button(
        onClick = onRetry,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = accent),
        modifier = Modifier.testTag("dashboard_retry_button"),
      ) {
        Text(text = stringResource(R.string.dashboard_retry), fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, color = Color.White)
      }
    }
  }
}

@Composable
private fun PostInsightsModalOverlay(
  insights: DashboardPostInsights?,
  isLoading: Boolean,
  error: String?,
  isDark: Boolean,
  reducedMotion: Boolean,
  accent: Color,
  teal: Color,
  onClose: () -> Unit,
  onViewPost: (String) -> Unit,
) {
  val sheetBg = if (isDark) Color(0xFF14171E) else Color.White
  val cardBg = if (isDark) Color(0xFF1C202A) else Color(0xFFF6F7FA)
  val border = if (isDark) TelefamDarkBorder else Color(0xFFE7EBF1)
  val textPrimary = if (isDark) Color(0xFFF3F4F6) else Color(0xFF1A1C1E)
  val textMuted = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color.Black.copy(alpha = 0.52f))
      .pointerInput(Unit) { detectTapGestures { onClose() } },
    contentAlignment = Alignment.BottomCenter,
  ) {
    Surface(
      shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
      color = sheetBg,
      border = BorderStroke(1.dp, border),
      modifier = Modifier
        .widthIn(max = 640.dp)
        .fillMaxWidth()
        .pointerInput(Unit) { detectTapGestures { } }
        .navigationBarsPadding()
        .testTag("dashboard_post_insights_sheet"),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = stringResource(R.string.dashboard_post_insights_title),
            fontFamily = InterFontFamily,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = textPrimary,
          )
          IconButton(onClick = onClose, modifier = Modifier.testTag("dashboard_insights_close")) {
            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cd_back), tint = textPrimary)
          }
        }

        if (isLoading && insights == null) {
          Box(modifier = Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = accent)
          }
        } else if (insights != null) {
          val p = insights.post
          Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
              modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.14f)),
              contentAlignment = Alignment.Center,
            ) {
              if (!p.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(model = p.thumbnailUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
              } else {
                Icon(Icons.Outlined.BarChart, contentDescription = null, tint = accent)
              }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = p.titleSnippet.ifBlank { p.mode.replaceFirstChar { it.uppercase() } },
                fontFamily = InterFontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${stringResource(R.string.dashboard_rate)}: ${formatDashboardPercent(p.engagementRatePct)}",
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                color = textMuted,
              )
            }
          }

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MiniStatBox(stringResource(R.string.dashboard_kpi_reach), formatProfileMetricCount(p.reach), cardBg, textPrimary, textMuted, Modifier.weight(1f))
            MiniStatBox(stringResource(R.string.dashboard_kpi_views), formatProfileMetricCount(p.views), cardBg, textPrimary, textMuted, Modifier.weight(1f))
            if (p.mode == "video") {
              MiniStatBox(stringResource(R.string.dashboard_completion), formatDashboardPercent(p.completionRatePct), cardBg, textPrimary, textMuted, Modifier.weight(1f))
            }
          }

          DashboardSplineAreaChart(
            points = insights.reachSeries,
            accentColor = teal,
            isDark = isDark,
            reducedMotion = reducedMotion,
            chartDescription = stringResource(R.string.cd_dashboard_chart),
          )

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            InteractionBadge(Icons.Outlined.FavoriteBorder, p.likes, textPrimary, textMuted)
            InteractionBadge(Icons.Outlined.ChatBubbleOutline, p.comments, textPrimary, textMuted)
            InteractionBadge(Icons.Outlined.Repeat, p.reposts, textPrimary, textMuted)
            InteractionBadge(Icons.Outlined.BookmarkBorder, p.saves, textPrimary, textMuted)
            InteractionBadge(Icons.Outlined.Share, p.shares, textPrimary, textMuted)
          }

          if (insights.sources.any { it.reach > 0L }) {
            DashboardSourceRankBars(sources = insights.sources, isDark = isDark, reducedMotion = reducedMotion)
          }

          Button(
            onClick = { onViewPost(p.postId) },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = accent),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("dashboard_insights_view_post"),
          ) {
            Text(text = stringResource(R.string.dashboard_view_post), fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, color = Color.White)
          }
        } else if (error != null) {
          Text(text = error, fontFamily = InterFontFamily, color = textMuted)
        }
      }
    }
  }
}

@Composable
private fun MiniStatBox(
  label: String,
  value: String,
  bg: Color,
  textPrimary: Color,
  textMuted: Color,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.clip(RoundedCornerShape(12.dp)).background(bg).padding(horizontal = 12.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(label, fontFamily = InterFontFamily, fontSize = 11.sp, color = textMuted, maxLines = 1)
    Text(
      value,
      style = TextStyle(fontFamily = InterFontFamily, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = textPrimary, fontFeatureSettings = "tnum"),
    )
  }
}

@Composable
private fun InteractionBadge(
  icon: ImageVector,
  count: Long,
  textPrimary: Color,
  textMuted: Color,
) {
  Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
    Icon(icon, contentDescription = null, tint = textMuted, modifier = Modifier.size(18.dp))
    Text(
      text = formatProfileMetricCount(count),
      style = TextStyle(fontFamily = InterFontFamily, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = textPrimary, fontFeatureSettings = "tnum"),
    )
  }
}
