package telefam.company.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.Locale
import kotlin.math.roundToInt

private enum class DesktopDashRange(val apiKey: String, val label: String) {
  DAYS_7("7d", "7D"),
  DAYS_30("30d", "30D"),
  DAYS_90("90d", "90D"),
  ALL("all", "All"),
}

private enum class DesktopDashMetric(val apiKey: String, val label: String) {
  REACH("reach", "Reach"),
  VIEWS("views", "Views"),
  ENGAGEMENT("engagement", "Engagement"),
  FOLLOWERS("followers", "Followers"),
}

private enum class DesktopDashSort(val apiKey: String, val label: String) {
  REACH("reach", "Reach"),
  VIEWS("views", "Views"),
  LIKES("likes", "Likes"),
  SHARES("shares", "Shares"),
  COMMENTS("comments", "Comments"),
}

private data class DesktopDashFormatSlice(
  val mode: String,
  val label: String,
  val reach: Long,
  val sharePct: Double,
)

private data class DesktopDashSourceSlice(
  val source: String,
  val label: String,
  val reach: Long,
  val sharePct: Double,
)

private data class DesktopDashOverview(
  val totalViews: Long,
  val uniqueReach: Long,
  val totalEngagement: Long,
  val engagementRatePct: Double,
  val totalFollowers: Long,
  val viewsDeltaPct: Double?,
  val reachDeltaPct: Double?,
  val engagementDeltaPct: Double?,
  val hasActivity: Boolean,
  val formatBreakdown: List<DesktopDashFormatSlice>,
  val sourceBreakdown: List<DesktopDashSourceSlice>,
)

private data class DesktopDashPoint(val date: String, val value: Long)

private data class DesktopDashPost(
  val postId: String,
  val mode: String,
  val titleSnippet: String,
  val views: Long,
  val reach: Long,
  val likes: Long,
  val comments: Long,
  val shares: Long,
  val engagementRatePct: Double,
  val relativeScore: Float,
)

private data class DesktopDashInsights(
  val post: DesktopDashPost,
  val reachSeries: List<DesktopDashPoint>,
  val sources: List<DesktopDashSourceSlice>,
)

@Composable
fun DesktopDashboardOverlay(
  apiClient: DesktopApiClient,
  isDark: Boolean,
  reducedMotion: Boolean,
  onBack: () -> Unit,
  onOpenPost: (String) -> Unit,
  onToast: (String) -> Unit,
) {
  val scope = rememberCoroutineScope()
  val bg = if (isDark) Color(0xFF0E1014) else Color(0xFFF5F6F9)
  val cardBg = if (isDark) Color(0xFF171A21) else Color.White
  val border = if (isDark) Color(0xFF2B303C) else Color(0xFFECEEF3)
  val textPrimary = if (isDark) Color(0xFFF3F4F6) else Color(0xFF1A1C1E)
  val textMuted = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)
  val accent = Color(0xFFE11319)
  val teal = Color(0xFF0D9488)
  val amber = Color(0xFFD97706)

  val httpClient = remember {
    HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(12)).build()
  }

  var range by remember { mutableStateOf(DesktopDashRange.DAYS_30) }
  var metric by remember { mutableStateOf(DesktopDashMetric.REACH) }
  var sort by remember { mutableStateOf(DesktopDashSort.REACH) }
  var overview by remember { mutableStateOf<DesktopDashOverview?>(null) }
  var points by remember { mutableStateOf<List<DesktopDashPoint>>(emptyList()) }
  var posts by remember { mutableStateOf<List<DesktopDashPost>>(emptyList()) }
  var page by remember { mutableStateOf(1) }
  var hasMore by remember { mutableStateOf(false) }
  var isLoading by remember { mutableStateOf(true) }
  var errorMsg by remember { mutableStateOf<String?>(null) }
  var scrubIndex by remember { mutableStateOf<Int?>(null) }
  var selectedInsights by remember { mutableStateOf<DesktopDashInsights?>(null) }
  var isExporting by remember { mutableStateOf(false) }

  fun buildAuthedGet(pathWithQuery: String): HttpRequest? {
    val rawBase = apiClient.session.serverBaseUrl.trim().trimEnd('/')
    if (!DesktopSecurityGuard.isAllowedServerUrl(rawBase) || apiClient.session.accessToken.isBlank()) return null
    return HttpRequest.newBuilder(URI.create("$rawBase/$pathWithQuery"))
      .timeout(Duration.ofSeconds(15))
      .header("Authorization", "Bearer ${apiClient.session.accessToken}")
      .header("X-Telefam-Device-FP", apiClient.deviceFingerprint)
      .GET()
      .build()
  }

  fun fetchAll(targetRange: DesktopDashRange, targetMetric: DesktopDashMetric, targetSort: DesktopDashSort) {
    scope.launch {
      isLoading = overview == null
      errorMsg = null
      val result = withContext(Dispatchers.IO) {
        val ovReq = buildAuthedGet("v1/dashboard/overview?range=${targetRange.apiKey}")
        val tsReq = buildAuthedGet("v1/dashboard/timeseries?range=${targetRange.apiKey}&metric=${targetMetric.apiKey}")
        val psReq = buildAuthedGet("v1/dashboard/posts?range=${targetRange.apiKey}&sort=${targetSort.apiKey}&page=1&page_size=20")
        if (ovReq == null || tsReq == null || psReq == null) {
          return@withContext Triple<DesktopDashOverview?, List<DesktopDashPoint>, Pair<List<DesktopDashPost>, Boolean>?>(null, emptyList(), null)
        }
        val ovResp = runCatching { httpClient.send(ovReq, HttpResponse.BodyHandlers.ofString()) }.getOrNull()
        val parsedOv = if (ovResp != null && ovResp.statusCode() in 200..299) {
          val m = runCatching { DesktopJson.parseObject(ovResp.body()) }.getOrDefault(emptyMap())
          if (DesktopJson.bool(m, "success")) {
            DesktopDashOverview(
              totalViews = DesktopJson.long(m, "total_views"),
              uniqueReach = DesktopJson.long(m, "unique_reach"),
              totalEngagement = DesktopJson.long(m, "total_engagement"),
              engagementRatePct = DesktopJson.double(m, "engagement_rate_pct"),
              totalFollowers = DesktopJson.long(m, "total_followers"),
              viewsDeltaPct = (m["views_delta_pct"] as? Number)?.toDouble(),
              reachDeltaPct = (m["reach_delta_pct"] as? Number)?.toDouble(),
              engagementDeltaPct = (m["engagement_delta_pct"] as? Number)?.toDouble(),
              hasActivity = DesktopJson.bool(m, "has_activity"),
              formatBreakdown = DesktopJson.objList(m, "format_breakdown").map { f ->
                DesktopDashFormatSlice(
                  mode = DesktopJson.str(f, "mode"),
                  label = DesktopJson.str(f, "label"),
                  reach = DesktopJson.long(f, "reach"),
                  sharePct = DesktopJson.double(f, "share_pct"),
                )
              },
              sourceBreakdown = DesktopJson.objList(m, "source_breakdown").map { s ->
                DesktopDashSourceSlice(
                  source = DesktopJson.str(s, "source"),
                  label = DesktopJson.str(s, "label"),
                  reach = DesktopJson.long(s, "reach"),
                  sharePct = DesktopJson.double(s, "share_pct"),
                )
              },
            )
          } else null
        } else null

        val tsResp = runCatching { httpClient.send(tsReq, HttpResponse.BodyHandlers.ofString()) }.getOrNull()
        val parsedPts = if (tsResp != null && tsResp.statusCode() in 200..299) {
          val m = runCatching { DesktopJson.parseObject(tsResp.body()) }.getOrDefault(emptyMap())
          DesktopJson.objList(m, "points").map { pt ->
            DesktopDashPoint(date = DesktopJson.str(pt, "date"), value = DesktopJson.long(pt, "value"))
          }
        } else emptyList()

        val psResp = runCatching { httpClient.send(psReq, HttpResponse.BodyHandlers.ofString()) }.getOrNull()
        val parsedPosts = if (psResp != null && psResp.statusCode() in 200..299) {
          val m = runCatching { DesktopJson.parseObject(psResp.body()) }.getOrDefault(emptyMap())
          val list = DesktopJson.objList(m, "items").map { it ->
            DesktopDashPost(
              postId = DesktopJson.str(it, "post_id"),
              mode = DesktopJson.str(it, "mode"),
              titleSnippet = DesktopJson.str(it, "title_snippet"),
              views = DesktopJson.long(it, "views"),
              reach = DesktopJson.long(it, "reach"),
              likes = DesktopJson.long(it, "likes"),
              comments = DesktopJson.long(it, "comments"),
              shares = DesktopJson.long(it, "shares"),
              engagementRatePct = DesktopJson.double(it, "engagement_rate_pct"),
              relativeScore = DesktopJson.double(it, "relative_score").toFloat().coerceIn(0f, 1f),
            )
          }
          list to DesktopJson.bool(m, "has_more")
        } else null
        Triple(parsedOv, parsedPts, parsedPosts)
      }
      isLoading = false
      if (result.first != null) {
        overview = result.first
        points = result.second
        result.third?.let {
          posts = it.first
          hasMore = it.second
          page = 1
        }
      } else if (overview == null) {
        errorMsg = "Unable to load live analytics."
      }
    }
  }

  LaunchedEffect(Unit) {
    fetchAll(range, metric, sort)
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(bg)
      .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}),
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onBack),
          contentAlignment = Alignment.Center,
        ) {
          DesktopSvgIcon(DesktopIconKind.BACK_ARROW, textPrimary, 20.dp)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text("Dashboard", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = textPrimary)
        Spacer(modifier = Modifier.weight(1f))
        Surface(
          onClick = { fetchAll(range, metric, sort) },
          shape = CircleShape,
          color = cardBg,
          border = BorderStroke(1.dp, border),
          modifier = Modifier.height(40.dp),
        ) {
          Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
            Text("Refresh", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = textPrimary)
          }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
          onClick = {
            if (isExporting) return@Surface
            isExporting = true
            scope.launch {
              val csv = withContext(Dispatchers.IO) {
                val req = buildAuthedGet("v1/dashboard/export?range=${range.apiKey}&sort=${sort.apiKey}") ?: return@withContext null
                val resp = runCatching { httpClient.send(req, HttpResponse.BodyHandlers.ofString()) }.getOrNull()
                if (resp != null && resp.statusCode() in 200..299) resp.body() else null
              }
              isExporting = false
              if (!csv.isNullOrBlank()) {
                runCatching {
                  Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(csv), null)
                }
                onToast("CSV copied to clipboard")
              } else {
                onToast("Export unavailable")
              }
            }
          },
          shape = CircleShape,
          color = accent,
          modifier = Modifier.height(40.dp),
        ) {
          Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
            Text(if (isExporting) "Exporting..." else "Export CSV", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
          }
        }
      }

      Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
          modifier = Modifier.widthIn(max = 820.dp).fillMaxSize(),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              DesktopDashRange.entries.forEach { r ->
                val sel = range == r
                Surface(
                  onClick = {
                    if (range != r) {
                      range = r
                      scrubIndex = null
                      fetchAll(r, metric, sort)
                    }
                  },
                  shape = CircleShape,
                  color = if (sel) accent else cardBg,
                  border = if (sel) null else BorderStroke(1.dp, border),
                  modifier = Modifier.weight(1f).height(42.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(r.label, fontSize = 13.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.SemiBold, color = if (sel) Color.White else textPrimary)
                  }
                }
              }
            }
          }

          if (isLoading && overview == null) {
            item {
              Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accent)
              }
            }
          } else if (errorMsg != null && overview == null) {
            item {
              Surface(shape = RoundedCornerShape(18.dp), color = cardBg, border = BorderStroke(1.dp, border), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                  Text(errorMsg.orEmpty(), color = textMuted, fontSize = 14.sp)
                  Button(onClick = { fetchAll(range, metric, sort) }, colors = ButtonDefaults.buttonColors(containerColor = accent), shape = CircleShape) {
                    Text("Retry", color = Color.White, fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
          } else {
            val ov = overview
            if (ov != null) {
              item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                  DesktopKpiCard("Views", formatDesktopProfileCount(ov.totalViews), ov.viewsDeltaPct, cardBg, border, textPrimary, textMuted, teal, accent, Modifier.weight(1f))
                  DesktopKpiCard("Reach", formatDesktopProfileCount(ov.uniqueReach), ov.reachDeltaPct, cardBg, border, textPrimary, textMuted, teal, accent, Modifier.weight(1f))
                  DesktopKpiCard("Engagement", String.format(Locale.US, "%.1f%%", ov.engagementRatePct), ov.engagementDeltaPct, cardBg, border, textPrimary, textMuted, teal, accent, Modifier.weight(1f))
                  DesktopKpiCard("Followers", formatDesktopProfileCount(ov.totalFollowers), null, cardBg, border, textPrimary, textMuted, teal, accent, Modifier.weight(1f))
                }
              }

              if (!ov.hasActivity) {
                item {
                  Surface(shape = RoundedCornerShape(18.dp), color = cardBg, border = BorderStroke(1.dp, border), modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                      Text("No activity yet", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = textPrimary)
                    }
                  }
                }
              } else {
                item {
                  val lineColor = if (metric == DesktopDashMetric.REACH) teal else accent
                  Surface(shape = RoundedCornerShape(18.dp), color = cardBg, border = BorderStroke(1.dp, border), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        DesktopDashMetric.entries.forEach { m ->
                          val sel = metric == m
                          Surface(
                            onClick = {
                              if (metric != m) {
                                metric = m
                                scrubIndex = null
                                fetchAll(range, m, sort)
                              }
                            },
                            shape = CircleShape,
                            color = if (sel) lineColor else cardBg,
                            border = if (sel) null else BorderStroke(1.dp, border),
                          ) {
                            Text(m.label, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), fontSize = 12.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.SemiBold, color = if (sel) Color.White else textPrimary)
                          }
                        }
                      }
                      val activePt = scrubIndex?.let { points.getOrNull(it) }
                      if (activePt != null) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                          Text(activePt.date, fontSize = 12.sp, color = textMuted)
                          Text(formatDesktopProfileCount(activePt.value), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = lineColor)
                        }
                      }
                      Canvas(
                        modifier = Modifier
                          .fillMaxWidth()
                          .height(190.dp)
                          .pointerInput(points) {
                            detectHorizontalDragGestures(
                              onDragEnd = { scrubIndex = null },
                              onDragCancel = { scrubIndex = null },
                            ) { change, _ ->
                              if (points.isNotEmpty()) {
                                val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                scrubIndex = (frac * (points.size - 1)).roundToInt()
                              }
                            }
                          },
                      ) {
                        val w = size.width
                        val h = size.height
                        val gridColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
                        for (i in 0..3) {
                          val y = h * i / 3f
                          drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                        }
                        if (points.isEmpty()) return@Canvas
                        val maxVal = (points.maxOfOrNull { it.value } ?: 1L).coerceAtLeast(1L).toFloat()
                        val coords = points.mapIndexed { idx, pt ->
                          val x = if (points.size == 1) w / 2f else w * idx / (points.size - 1).toFloat()
                          val y = h - 8f - (h - 18f) * (pt.value.toFloat() / maxVal)
                          Offset(x, y)
                        }
                        val linePath = Path().apply {
                          moveTo(coords.first().x, coords.first().y)
                          for (i in 1 until coords.size) {
                            val midX = (coords[i - 1].x + coords[i].x) / 2f
                            cubicTo(midX, coords[i - 1].y, midX, coords[i].y, coords[i].x, coords[i].y)
                          }
                        }
                        val areaPath = Path().apply {
                          addPath(linePath)
                          lineTo(coords.last().x, h)
                          lineTo(coords.first().x, h)
                          close()
                        }
                        drawPath(areaPath, Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.28f), Color.Transparent)))
                        drawPath(linePath, lineColor, style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        scrubIndex?.let { idx ->
                          coords.getOrNull(idx)?.let { drawCircle(lineColor, radius = 6f, center = it) }
                        }
                      }
                    }
                  }
                }

                item {
                  Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Surface(shape = RoundedCornerShape(18.dp), color = cardBg, border = BorderStroke(1.dp, border), modifier = Modifier.weight(1f)) {
                      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Content", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = textPrimary)
                        ov.formatBreakdown.forEach { slice ->
                          val c = when (slice.mode) {
                            "video" -> accent
                            "photos" -> teal
                            else -> amber
                          }
                          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                              Text(slice.label, fontSize = 12.5.sp, color = textPrimary)
                              Text(String.format(Locale.US, "%.1f%%", slice.sharePct), fontSize = 12.sp, color = textMuted)
                            }
                            Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(border)) {
                              Box(modifier = Modifier.fillMaxWidth((slice.sharePct / 100.0).toFloat().coerceIn(0f, 1f)).height(6.dp).clip(CircleShape).background(c))
                            }
                          }
                        }
                      }
                    }
                    Surface(shape = RoundedCornerShape(18.dp), color = cardBg, border = BorderStroke(1.dp, border), modifier = Modifier.weight(1f)) {
                      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Sources", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = textPrimary)
                        ov.sourceBreakdown.forEach { slice ->
                          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                              Text(slice.label, fontSize = 12.5.sp, color = textPrimary)
                              Text(String.format(Locale.US, "%.1f%%", slice.sharePct), fontSize = 12.sp, color = textMuted)
                            }
                            Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(border)) {
                              Box(modifier = Modifier.fillMaxWidth((slice.sharePct / 100.0).toFloat().coerceIn(0f, 1f)).height(6.dp).clip(CircleShape).background(teal))
                            }
                          }
                        }
                      }
                    }
                  }
                }

                item {
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    DesktopDashSort.entries.forEach { s ->
                      val sel = sort == s
                      Surface(
                        onClick = {
                          if (sort != s) {
                            sort = s
                            fetchAll(range, metric, s)
                          }
                        },
                        shape = CircleShape,
                        color = if (sel) textPrimary else cardBg,
                        border = if (sel) null else BorderStroke(1.dp, border),
                      ) {
                        Text(s.label, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), fontSize = 12.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.SemiBold, color = if (sel) cardBg else textPrimary)
                      }
                    }
                  }
                }

                items(posts, key = { it.postId }) { post ->
                  Surface(
                    onClick = {
                      scope.launch {
                        val ins = withContext(Dispatchers.IO) {
                          val req = buildAuthedGet("v1/dashboard/posts/${post.postId}/insights?range=${range.apiKey}") ?: return@withContext null
                          val resp = runCatching { httpClient.send(req, HttpResponse.BodyHandlers.ofString()) }.getOrNull() ?: return@withContext null
                          if (resp.statusCode() !in 200..299) return@withContext null
                          val m = runCatching { DesktopJson.parseObject(resp.body()) }.getOrDefault(emptyMap())
                          val rPts = DesktopJson.objList(m, "reach_series").map { DesktopDashPoint(DesktopJson.str(it, "date"), DesktopJson.long(it, "value")) }
                          val srcs = DesktopJson.objList(m, "sources").map { DesktopDashSourceSlice(DesktopJson.str(it, "source"), DesktopJson.str(it, "label"), DesktopJson.long(it, "reach"), DesktopJson.double(it, "share_pct")) }
                          DesktopDashInsights(post = post, reachSeries = rPts, sources = srcs)
                        }
                        selectedInsights = ins
                      }
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, border),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(post.titleSnippet.ifBlank { post.mode.replaceFirstChar { it.uppercase() } }, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(formatDesktopProfileCount(post.reach), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = teal)
                      }
                      Box(modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(border)) {
                        Box(modifier = Modifier.fillMaxWidth(post.relativeScore.coerceAtLeast(0.02f)).height(4.dp).clip(CircleShape).background(teal))
                      }
                      Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("${formatDesktopProfileCount(post.views)} views", fontSize = 11.5.sp, color = textMuted)
                        Text("${formatDesktopProfileCount(post.likes)} likes", fontSize = 11.5.sp, color = textMuted)
                        Text("${formatDesktopProfileCount(post.shares)} shares", fontSize = 11.5.sp, color = textMuted)
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }

    val ins = selectedInsights
    if (ins != null) {
      Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).clickable { selectedInsights = null },
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = cardBg,
          border = BorderStroke(1.dp, border),
          modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth().padding(24.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}),
        ) {
          Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Post Insights", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = textPrimary)
            Text(ins.post.titleSnippet.ifBlank { ins.post.mode }, fontSize = 14.sp, color = textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
              DesktopKpiCard("Reach", formatDesktopProfileCount(ins.post.reach), null, bg, border, textPrimary, textMuted, teal, accent, Modifier.weight(1f))
              DesktopKpiCard("Views", formatDesktopProfileCount(ins.post.views), null, bg, border, textPrimary, textMuted, teal, accent, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
              Button(onClick = { selectedInsights = null }, colors = ButtonDefaults.buttonColors(containerColor = border), shape = CircleShape, modifier = Modifier.weight(1f)) {
                Text("Close", color = textPrimary)
              }
              Button(
                onClick = {
                  val pid = ins.post.postId
                  selectedInsights = null
                  onOpenPost(pid)
                },
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                shape = CircleShape,
                modifier = Modifier.weight(1f),
              ) {
                Text("View Post", color = Color.White, fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DesktopKpiCard(
  label: String,
  value: String,
  delta: Double?,
  cardBg: Color,
  border: Color,
  textPrimary: Color,
  textMuted: Color,
  teal: Color,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Surface(shape = RoundedCornerShape(16.dp), color = cardBg, border = BorderStroke(1.dp, border), modifier = modifier) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      if (delta != null) {
        val pos = delta >= 0.0
        val prefix = if (delta > 0.0) "+" else ""
        Text(
          text = String.format(Locale.US, "%s%.1f%%", prefix, delta),
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          color = if (pos) teal else accent,
        )
      }
      Text(value, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = textPrimary)
      Text(label, fontSize = 12.sp, color = textMuted)
    }
  }
}
