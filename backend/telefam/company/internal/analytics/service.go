package analytics

import (
	"bytes"
	"encoding/csv"
	"fmt"
	"math"
	"sort"
	"strconv"
	"strings"
	"sync"
	"time"
)

const (
	viewCooldownMs     int64 = 15_000
	exportCooldownMs   int64 = 10_000
	maxExportRows      int   = 500
	defaultPageSize    int   = 20
	maxPageSize        int   = 50
	completionRatioMin       = 0.90
)

type PostSnapshot struct {
	PostID       string
	AuthorUserID string
	Mode         string
	TitleSnippet string
	ThumbnailURL string
	ThemeID      string
	Views        int64
	Likes        int64
	Comments     int64
	Shares       int64
	Saves        int64
	Reposts      int64
	CreatedAtMs  int64
}

type FormatSlice struct {
	Mode       string  `json:"mode"`
	Label      string  `json:"label"`
	Reach      int64   `json:"reach"`
	Views      int64   `json:"views"`
	SharePct   float64 `json:"share_pct"`
	PostsCount int     `json:"posts_count"`
}

type SourceSlice struct {
	Source   string  `json:"source"`
	Label    string  `json:"label"`
	Reach    int64   `json:"reach"`
	SharePct float64 `json:"share_pct"`
}

type OverviewResponse struct {
	Success            bool          `json:"success"`
	Range              string        `json:"range"`
	TotalViews         int64         `json:"total_views"`
	UniqueReach        int64         `json:"unique_reach"`
	TotalEngagement    int64         `json:"total_engagement"`
	EngagementRatePct  float64       `json:"engagement_rate_pct"`
	TotalFollowers     int64         `json:"total_followers"`
	NetFollowerDelta   int64         `json:"net_follower_delta"`
	ViewsDeltaPct      *float64      `json:"views_delta_pct,omitempty"`
	ReachDeltaPct      *float64      `json:"reach_delta_pct,omitempty"`
	EngagementDeltaPct *float64      `json:"engagement_delta_pct,omitempty"`
	AvgWatchMs         int64         `json:"avg_watch_ms"`
	CompletionRatePct  float64       `json:"completion_rate_pct"`
	TotalPosts         int           `json:"total_posts"`
	HasActivity        bool          `json:"has_activity"`
	FormatBreakdown    []FormatSlice `json:"format_breakdown"`
	SourceBreakdown    []SourceSlice `json:"source_breakdown"`
	ServerEpochMs      int64         `json:"server_epoch_ms"`
}

type TimeseriesPoint struct {
	Date          string `json:"date"`
	Value         int64  `json:"value"`
	PreviousValue int64  `json:"previous_value"`
}

type TimeseriesResponse struct {
	Success       bool              `json:"success"`
	Range         string            `json:"range"`
	Metric        string            `json:"metric"`
	Total         int64             `json:"total"`
	PreviousTotal int64             `json:"previous_total"`
	DeltaPct      *float64          `json:"delta_pct,omitempty"`
	Points        []TimeseriesPoint `json:"points"`
	ServerEpochMs int64             `json:"server_epoch_ms"`
}

type PostAnalyticsItem struct {
	PostID            string  `json:"post_id"`
	Mode              string  `json:"mode"`
	TitleSnippet      string  `json:"title_snippet"`
	ThumbnailURL      string  `json:"thumbnail_url,omitempty"`
	ThemeID           string  `json:"theme_id,omitempty"`
	Views             int64   `json:"views"`
	Reach             int64   `json:"reach"`
	Likes             int64   `json:"likes"`
	Comments          int64   `json:"comments"`
	Shares            int64   `json:"shares"`
	Saves             int64   `json:"saves"`
	Reposts           int64   `json:"reposts"`
	Engagement        int64   `json:"engagement"`
	EngagementRatePct float64 `json:"engagement_rate_pct"`
	AvgWatchMs        int64   `json:"avg_watch_ms"`
	CompletionRatePct float64 `json:"completion_rate_pct"`
	RelativeScore     float64 `json:"relative_score"`
	CreatedAtMs       int64   `json:"created_at_ms"`
}

type PostsPageResponse struct {
	Success       bool                `json:"success"`
	Range         string              `json:"range"`
	Sort          string              `json:"sort"`
	Items         []PostAnalyticsItem `json:"items"`
	Page          int                 `json:"page"`
	PageSize      int                 `json:"page_size"`
	TotalPosts    int                 `json:"total_posts"`
	HasMore       bool                `json:"has_more"`
	ServerEpochMs int64               `json:"server_epoch_ms"`
}

type PostInsightsResponse struct {
	Success       bool              `json:"success"`
	Range         string            `json:"range"`
	Post          PostAnalyticsItem `json:"post"`
	ViewsSeries   []TimeseriesPoint `json:"views_series"`
	ReachSeries   []TimeseriesPoint `json:"reach_series"`
	Sources       []SourceSlice     `json:"sources"`
	ServerEpochMs int64             `json:"server_epoch_ms"`
}

type dailyBucket struct {
	views          int64
	uniqueReach    int64
	likes          int64
	comments       int64
	shares         int64
	saves          int64
	reposts        int64
	followsGained  int64
	followsLost    int64
	watchMsTotal   int64
	watchSamples   int64
	completedViews int64
	sources        map[string]int64
}

func (b *dailyBucket) engagement() int64 {
	return b.likes + b.comments + b.shares + b.saves + b.reposts
}

func (b *dailyBucket) addSource(src string, n int64) {
	if b.sources == nil {
		b.sources = make(map[string]int64)
	}
	b.sources[src] += n
}

type Service struct {
	mu              sync.RWMutex
	nowFn           func() time.Time
	creatorDaily    map[string]map[string]*dailyBucket
	postDaily       map[string]map[string]map[string]*dailyBucket
	dailyReachSeen  map[string]struct{}
	lastViewByKey   map[string]int64
	lastExportByUid map[string]int64
}

func NewService() *Service {
	return &Service{
		nowFn:           time.Now,
		creatorDaily:    make(map[string]map[string]*dailyBucket),
		postDaily:       make(map[string]map[string]map[string]*dailyBucket),
		dailyReachSeen:  make(map[string]struct{}),
		lastViewByKey:   make(map[string]int64),
		lastExportByUid: make(map[string]int64),
	}
}

func (s *Service) SetNowFunc(fn func() time.Time) {
	if fn != nil {
		s.mu.Lock()
		s.nowFn = fn
		s.mu.Unlock()
	}
}

func NormalizeRange(raw string) (string, bool) {
	switch strings.ToLower(strings.TrimSpace(raw)) {
	case "", "30d":
		return "30d", true
	case "7d":
		return "7d", true
	case "90d":
		return "90d", true
	case "all":
		return "all", true
	default:
		return "", false
	}
}

func NormalizeMetric(raw string) (string, bool) {
	switch strings.ToLower(strings.TrimSpace(raw)) {
	case "", "reach":
		return "reach", true
	case "views":
		return "views", true
	case "engagement":
		return "engagement", true
	case "followers":
		return "followers", true
	default:
		return "", false
	}
}

func NormalizeSort(raw string) (string, bool) {
	switch strings.ToLower(strings.TrimSpace(raw)) {
	case "", "reach":
		return "reach", true
	case "views":
		return "views", true
	case "likes":
		return "likes", true
	case "shares":
		return "shares", true
	case "comments":
		return "comments", true
	default:
		return "", false
	}
}

func NormalizeSource(raw string) string {
	switch strings.ToLower(strings.TrimSpace(raw)) {
	case "following":
		return "following"
	case "search":
		return "search"
	case "profile":
		return "profile"
	case "shared_link":
		return "shared_link"
	default:
		return "for_you"
	}
}

func (s *Service) CheckExportAllowed(userID string) bool {
	s.mu.Lock()
	defer s.mu.Unlock()
	nowMs := s.nowFn().UnixMilli()
	if prev, ok := s.lastExportByUid[userID]; ok && nowMs-prev < exportCooldownMs {
		return false
	}
	s.lastExportByUid[userID] = nowMs
	return true
}

// RecordPostEvent ingests a server-validated interaction event. Self-views are ignored
// and raw views are throttled per viewer/post cooldown window.
func (s *Service) RecordPostEvent(ownerUserID, viewerUserID, postID, action, source string, watchMs, durationMs int64) bool {
	if ownerUserID == "" || viewerUserID == "" || postID == "" || ownerUserID == viewerUserID {
		return false
	}
	act := strings.ToLower(strings.TrimSpace(action))
	normSource := NormalizeSource(source)

	s.mu.Lock()
	defer s.mu.Unlock()

	now := s.nowFn().UTC()
	nowMs := now.UnixMilli()
	dayKey := now.Format("2006-01-02")

	cd := s.ensureCreatorBucketLocked(ownerUserID, dayKey)
	pd := s.ensurePostBucketLocked(ownerUserID, postID, dayKey)

	markReach := func() {
		reachKey := ownerUserID + "|" + postID + "|" + viewerUserID + "|" + dayKey
		if _, exists := s.dailyReachSeen[reachKey]; !exists {
			s.dailyReachSeen[reachKey] = struct{}{}
			cd.uniqueReach++
			pd.uniqueReach++
			cd.addSource(normSource, 1)
			pd.addSource(normSource, 1)
		}
	}

	switch act {
	case "view":
		viewKey := viewerUserID + "|" + postID
		if prev, ok := s.lastViewByKey[viewKey]; ok && nowMs-prev < viewCooldownMs {
			return false
		}
		s.lastViewByKey[viewKey] = nowMs
		cd.views++
		pd.views++
		markReach()
		return true
	case "watch":
		if watchMs < 0 {
			watchMs = 0
		}
		if durationMs < 0 {
			durationMs = 0
		}
		if durationMs > 0 && watchMs > durationMs {
			watchMs = durationMs
		}
		cd.watchMsTotal += watchMs
		pd.watchMsTotal += watchMs
		cd.watchSamples++
		pd.watchSamples++
		if durationMs > 0 && float64(watchMs)/float64(durationMs) >= completionRatioMin {
			cd.completedViews++
			pd.completedViews++
		}
		markReach()
		return true
	case "like":
		cd.likes++
		pd.likes++
		markReach()
		return true
	case "comment":
		cd.comments++
		pd.comments++
		markReach()
		return true
	case "share":
		cd.shares++
		pd.shares++
		markReach()
		return true
	case "favourite", "save":
		cd.saves++
		pd.saves++
		markReach()
		return true
	case "repost":
		cd.reposts++
		pd.reposts++
		markReach()
		return true
	default:
		return false
	}
}

func (s *Service) RecordFollowEvent(targetUserID, actorUserID string, isFollow bool) bool {
	if targetUserID == "" || actorUserID == "" || targetUserID == actorUserID {
		return false
	}
	s.mu.Lock()
	defer s.mu.Unlock()
	dayKey := s.nowFn().UTC().Format("2006-01-02")
	cd := s.ensureCreatorBucketLocked(targetUserID, dayKey)
	if isFollow {
		cd.followsGained++
	} else {
		cd.followsLost++
	}
	return true
}

func (s *Service) BuildOverview(ownerUserID, rangeKey string, totalFollowers int64, posts []PostSnapshot) OverviewResponse {
	normRange, ok := NormalizeRange(rangeKey)
	if !ok {
		normRange = "30d"
	}

	s.mu.RLock()
	defer s.mu.RUnlock()

	now := s.nowFn().UTC()
	curDays, prevDays := s.windowDaysLocked(ownerUserID, normRange, now)

	var curSum, prevSum dailyBucket
	sourceTotals := map[string]int64{
		"for_you":     0,
		"following":   0,
		"search":      0,
		"profile":     0,
		"shared_link": 0,
	}

	creatorDays := s.creatorDaily[ownerUserID]
	for _, d := range curDays {
		if b := creatorDays[d]; b != nil {
			mergeBucket(&curSum, b)
			for k, v := range b.sources {
				sourceTotals[k] += v
			}
		}
	}
	for _, d := range prevDays {
		if b := creatorDays[d]; b != nil {
			mergeBucket(&prevSum, b)
		}
	}

	// Reconcile lifetime totals on "all" range against live post counters.
	formatViews := map[string]int64{"video": 0, "photos": 0, "text": 0}
	formatReach := map[string]int64{"video": 0, "photos": 0, "text": 0}
	formatCounts := map[string]int{"video": 0, "photos": 0, "text": 0}

	var liveViews, liveEngagement int64
	for _, p := range posts {
		mode := normalizeMode(p.Mode)
		formatCounts[mode]++
		liveViews += p.Views
		liveEngagement += p.Likes + p.Comments + p.Shares + p.Saves + p.Reposts

		pAgg := s.aggregatePostWindowLocked(ownerUserID, p.PostID, curDays)
		pViews := pAgg.views
		pReach := pAgg.uniqueReach
		if normRange == "all" {
			if p.Views > pViews {
				pViews = p.Views
			}
			if pReach == 0 && pViews > 0 {
				pReach = pViews
			}
		}
		formatViews[mode] += pViews
		formatReach[mode] += pReach
	}

	totalViews := curSum.views
	totalEngagement := curSum.engagement()
	uniqueReach := curSum.uniqueReach
	if normRange == "all" {
		if liveViews > totalViews {
			totalViews = liveViews
		}
		if liveEngagement > totalEngagement {
			totalEngagement = liveEngagement
		}
		if uniqueReach == 0 && totalViews > 0 {
			uniqueReach = totalViews
		}
	}

	engRate := 0.0
	if uniqueReach > 0 {
		engRate = round1(float64(totalEngagement) * 100.0 / float64(uniqueReach))
	} else if totalViews > 0 {
		engRate = round1(float64(totalEngagement) * 100.0 / float64(totalViews))
	}

	avgWatchMs := int64(0)
	completionRate := 0.0
	if curSum.watchSamples > 0 {
		avgWatchMs = curSum.watchMsTotal / curSum.watchSamples
		completionRate = round1(float64(curSum.completedViews) * 100.0 / float64(curSum.watchSamples))
	}

	var totalFormatBase int64
	for _, m := range []string{"video", "photos", "text"} {
		totalFormatBase += formatReach[m]
	}
	formats := make([]FormatSlice, 0, 3)
	for _, spec := range []struct{ mode, label string }{
		{"video", "Video"},
		{"photos", "Photos"},
		{"text", "Text"},
	} {
		pct := 0.0
		if totalFormatBase > 0 {
			pct = round1(float64(formatReach[spec.mode]) * 100.0 / float64(totalFormatBase))
		}
		formats = append(formats, FormatSlice{
			Mode:       spec.mode,
			Label:      spec.label,
			Reach:      formatReach[spec.mode],
			Views:      formatViews[spec.mode],
			SharePct:   pct,
			PostsCount: formatCounts[spec.mode],
		})
	}

	var totalSrc int64
	for _, v := range sourceTotals {
		totalSrc += v
	}
	sources := make([]SourceSlice, 0, 5)
	for _, spec := range []struct{ key, label string }{
		{"for_you", "For You"},
		{"following", "Following"},
		{"search", "Search"},
		{"profile", "Profile"},
		{"shared_link", "Shared Link"},
	} {
		v := sourceTotals[spec.key]
		pct := 0.0
		if totalSrc > 0 {
			pct = round1(float64(v) * 100.0 / float64(totalSrc))
		}
		sources = append(sources, SourceSlice{
			Source:   spec.key,
			Label:    spec.label,
			Reach:    v,
			SharePct: pct,
		})
	}
	sort.Slice(sources, func(i, j int) bool {
		if sources[i].Reach == sources[j].Reach {
			return sources[i].Label < sources[j].Label
		}
		return sources[i].Reach > sources[j].Reach
	})

	var viewsDelta, reachDelta, engDelta *float64
	if normRange != "all" {
		viewsDelta = computeDeltaPct(totalViews, prevSum.views)
		reachDelta = computeDeltaPct(uniqueReach, prevSum.uniqueReach)
		engDelta = computeDeltaPct(totalEngagement, prevSum.engagement())
	}

	hasActivity := totalViews > 0 || uniqueReach > 0 || totalEngagement > 0 || curSum.followsGained > 0 || curSum.followsLost > 0

	return OverviewResponse{
		Success:            true,
		Range:              normRange,
		TotalViews:         totalViews,
		UniqueReach:        uniqueReach,
		TotalEngagement:    totalEngagement,
		EngagementRatePct:  engRate,
		TotalFollowers:     totalFollowers,
		NetFollowerDelta:   curSum.followsGained - curSum.followsLost,
		ViewsDeltaPct:      viewsDelta,
		ReachDeltaPct:      reachDelta,
		EngagementDeltaPct: engDelta,
		AvgWatchMs:         avgWatchMs,
		CompletionRatePct:  completionRate,
		TotalPosts:         len(posts),
		HasActivity:        hasActivity,
		FormatBreakdown:    formats,
		SourceBreakdown:    sources,
		ServerEpochMs:      now.UnixMilli(),
	}
}

func (s *Service) BuildTimeseries(ownerUserID, rangeKey, metricKey string) TimeseriesResponse {
	normRange, ok := NormalizeRange(rangeKey)
	if !ok {
		normRange = "30d"
	}
	normMetric, ok := NormalizeMetric(metricKey)
	if !ok {
		normMetric = "reach"
	}

	s.mu.RLock()
	defer s.mu.RUnlock()

	now := s.nowFn().UTC()
	curDays, prevDays := s.windowDaysLocked(ownerUserID, normRange, now)
	creatorDays := s.creatorDaily[ownerUserID]

	points := make([]TimeseriesPoint, 0, len(curDays))
	var curTotal, prevTotal int64
	for idx, day := range curDays {
		curVal := metricValue(creatorDays[day], normMetric)
		prevVal := int64(0)
		if idx < len(prevDays) {
			prevVal = metricValue(creatorDays[prevDays[idx]], normMetric)
		}
		curTotal += curVal
		prevTotal += prevVal
		points = append(points, TimeseriesPoint{
			Date:          day,
			Value:         curVal,
			PreviousValue: prevVal,
		})
	}

	var delta *float64
	if normRange != "all" {
		delta = computeDeltaPct(curTotal, prevTotal)
	}

	return TimeseriesResponse{
		Success:       true,
		Range:         normRange,
		Metric:        normMetric,
		Total:         curTotal,
		PreviousTotal: prevTotal,
		DeltaPct:      delta,
		Points:        points,
		ServerEpochMs: now.UnixMilli(),
	}
}

func (s *Service) BuildPostsPage(ownerUserID, rangeKey, sortKey string, page, pageSize int, posts []PostSnapshot) PostsPageResponse {
	normRange, ok := NormalizeRange(rangeKey)
	if !ok {
		normRange = "30d"
	}
	normSort, ok := NormalizeSort(sortKey)
	if !ok {
		normSort = "reach"
	}
	if page < 1 {
		page = 1
	}
	if pageSize < 1 {
		pageSize = defaultPageSize
	}
	if pageSize > maxPageSize {
		pageSize = maxPageSize
	}

	s.mu.RLock()
	defer s.mu.RUnlock()

	now := s.nowFn().UTC()
	curDays, _ := s.windowDaysLocked(ownerUserID, normRange, now)

	items := make([]PostAnalyticsItem, 0, len(posts))
	for _, p := range posts {
		if p.AuthorUserID != ownerUserID {
			continue
		}
		items = append(items, s.buildPostItemLocked(ownerUserID, p, curDays, normRange))
	}

	sortPosts(items, normSort)

	maxScore := int64(0)
	if len(items) > 0 {
		maxScore = postSortMetric(items[0], normSort)
	}
	for i := range items {
		if maxScore > 0 {
			items[i].RelativeScore = math.Min(1.0, math.Max(0.0, float64(postSortMetric(items[i], normSort))/float64(maxScore)))
		}
	}

	total := len(items)
	start := (page - 1) * pageSize
	if start > total {
		start = total
	}
	end := start + pageSize
	if end > total {
		end = total
	}

	return PostsPageResponse{
		Success:       true,
		Range:         normRange,
		Sort:          normSort,
		Items:         items[start:end],
		Page:          page,
		PageSize:      pageSize,
		TotalPosts:    total,
		HasMore:       end < total,
		ServerEpochMs: now.UnixMilli(),
	}
}

func (s *Service) BuildPostInsights(ownerUserID, rangeKey string, post PostSnapshot) (PostInsightsResponse, bool) {
	if post.AuthorUserID != ownerUserID {
		return PostInsightsResponse{}, false
	}
	normRange, ok := NormalizeRange(rangeKey)
	if !ok {
		normRange = "30d"
	}

	s.mu.RLock()
	defer s.mu.RUnlock()

	now := s.nowFn().UTC()
	curDays, prevDays := s.windowDaysLocked(ownerUserID, normRange, now)
	item := s.buildPostItemLocked(ownerUserID, post, curDays, normRange)

	pMap := s.postDaily[ownerUserID][post.PostID]
	viewsSeries := make([]TimeseriesPoint, 0, len(curDays))
	reachSeries := make([]TimeseriesPoint, 0, len(curDays))
	srcTotals := map[string]int64{}

	for idx, d := range curDays {
		b := pMap[d]
		var prevB *dailyBucket
		if idx < len(prevDays) {
			prevB = pMap[prevDays[idx]]
		}
		viewsSeries = append(viewsSeries, TimeseriesPoint{
			Date:          d,
			Value:         metricValue(b, "views"),
			PreviousValue: metricValue(prevB, "views"),
		})
		reachSeries = append(reachSeries, TimeseriesPoint{
			Date:          d,
			Value:         metricValue(b, "reach"),
			PreviousValue: metricValue(prevB, "reach"),
		})
		if b != nil {
			for k, v := range b.sources {
				srcTotals[k] += v
			}
		}
	}

	var totalSrc int64
	for _, v := range srcTotals {
		totalSrc += v
	}
	sources := make([]SourceSlice, 0, 5)
	for _, spec := range []struct{ key, label string }{
		{"for_you", "For You"},
		{"following", "Following"},
		{"search", "Search"},
		{"profile", "Profile"},
		{"shared_link", "Shared Link"},
	} {
		v := srcTotals[spec.key]
		pct := 0.0
		if totalSrc > 0 {
			pct = round1(float64(v) * 100.0 / float64(totalSrc))
		}
		sources = append(sources, SourceSlice{
			Source:   spec.key,
			Label:    spec.label,
			Reach:    v,
			SharePct: pct,
		})
	}
	sort.Slice(sources, func(i, j int) bool { return sources[i].Reach > sources[j].Reach })

	return PostInsightsResponse{
		Success:       true,
		Range:         normRange,
		Post:          item,
		ViewsSeries:   viewsSeries,
		ReachSeries:   reachSeries,
		Sources:       sources,
		ServerEpochMs: now.UnixMilli(),
	}, true
}

// BuildSafeCSV exports up to maxExportRows of the creator's posts with strict
// CSV formula-injection neutralization (=, +, -, @, \t, \r).
func (s *Service) BuildSafeCSV(ownerUserID, rangeKey string, posts []PostSnapshot) ([]byte, error) {
	page := s.BuildPostsPage(ownerUserID, rangeKey, "reach", 1, maxExportRows, posts)
	var buf bytes.Buffer
	w := csv.NewWriter(&buf)
	if err := w.Write([]string{
		"post_id", "mode", "title", "reach", "views", "likes",
		"comments", "shares", "saves", "reposts", "engagement_rate_pct", "completion_rate_pct",
	}); err != nil {
		return nil, err
	}
	for _, it := range page.Items {
		if err := w.Write([]string{
			SanitizeCSVCell(it.PostID),
			SanitizeCSVCell(it.Mode),
			SanitizeCSVCell(it.TitleSnippet),
			strconv.FormatInt(it.Reach, 10),
			strconv.FormatInt(it.Views, 10),
			strconv.FormatInt(it.Likes, 10),
			strconv.FormatInt(it.Comments, 10),
			strconv.FormatInt(it.Shares, 10),
			strconv.FormatInt(it.Saves, 10),
			strconv.FormatInt(it.Reposts, 10),
			fmt.Sprintf("%.1f", it.EngagementRatePct),
			fmt.Sprintf("%.1f", it.CompletionRatePct),
		}); err != nil {
			return nil, err
		}
	}
	w.Flush()
	return buf.Bytes(), w.Error()
}

func SanitizeCSVCell(raw string) string {
	cleaned := strings.ReplaceAll(strings.ReplaceAll(raw, "\r", " "), "\n", " ")
	if cleaned == "" {
		return ""
	}
	switch cleaned[0] {
	case '=', '+', '-', '@', '\t', '\r':
		return "'" + cleaned
	default:
		return cleaned
	}
}

func (s *Service) ensureCreatorBucketLocked(ownerID, dayKey string) *dailyBucket {
	byDay, ok := s.creatorDaily[ownerID]
	if !ok {
		byDay = make(map[string]*dailyBucket)
		s.creatorDaily[ownerID] = byDay
	}
	b := byDay[dayKey]
	if b == nil {
		b = &dailyBucket{}
		byDay[dayKey] = b
	}
	return b
}

func (s *Service) ensurePostBucketLocked(ownerID, postID, dayKey string) *dailyBucket {
	byPost, ok := s.postDaily[ownerID]
	if !ok {
		byPost = make(map[string]map[string]*dailyBucket)
		s.postDaily[ownerID] = byPost
	}
	byDay, ok := byPost[postID]
	if !ok {
		byDay = make(map[string]*dailyBucket)
		byPost[postID] = byDay
	}
	b := byDay[dayKey]
	if b == nil {
		b = &dailyBucket{}
		byDay[dayKey] = b
	}
	return b
}

func (s *Service) windowDaysLocked(ownerID, normRange string, now time.Time) (curDays []string, prevDays []string) {
	today := time.Date(now.Year(), now.Month(), now.Day(), 0, 0, 0, 0, time.UTC)
	if normRange == "all" {
		daysMap := s.creatorDaily[ownerID]
		if len(daysMap) == 0 {
			return generateDays(today, 30), nil
		}
		earliest := today
		for d := range daysMap {
			if parsed, err := time.Parse("2006-01-02", d); err == nil && parsed.Before(earliest) {
				earliest = parsed
			}
		}
		span := int(today.Sub(earliest).Hours()/24) + 1
		if span < 7 {
			span = 7
		}
		if span > 365 {
			span = 365
		}
		return generateDays(today, span), nil
	}

	n := 30
	switch normRange {
	case "7d":
		n = 7
	case "90d":
		n = 90
	}
	curDays = generateDays(today, n)
	prevEnd := today.AddDate(0, 0, -n)
	prevDays = generateDays(prevEnd, n)
	return curDays, prevDays
}

func (s *Service) aggregatePostWindowLocked(ownerID, postID string, days []string) dailyBucket {
	var out dailyBucket
	pMap := s.postDaily[ownerID][postID]
	for _, d := range days {
		if b := pMap[d]; b != nil {
			mergeBucket(&out, b)
		}
	}
	return out
}

func (s *Service) buildPostItemLocked(ownerID string, p PostSnapshot, curDays []string, normRange string) PostAnalyticsItem {
	agg := s.aggregatePostWindowLocked(ownerID, p.PostID, curDays)
	views := agg.views
	reach := agg.uniqueReach
	likes := agg.likes
	comments := agg.comments
	shares := agg.shares
	saves := agg.saves
	reposts := agg.reposts

	if normRange == "all" {
		if p.Views > views {
			views = p.Views
		}
		if p.Likes > likes {
			likes = p.Likes
		}
		if p.Comments > comments {
			comments = p.Comments
		}
		if p.Shares > shares {
			shares = p.Shares
		}
		if p.Saves > saves {
			saves = p.Saves
		}
		if p.Reposts > reposts {
			reposts = p.Reposts
		}
		if reach == 0 && views > 0 {
			reach = views
		}
	}

	eng := likes + comments + shares + saves + reposts
	engRate := 0.0
	if reach > 0 {
		engRate = round1(float64(eng) * 100.0 / float64(reach))
	} else if views > 0 {
		engRate = round1(float64(eng) * 100.0 / float64(views))
	}

	avgWatch := int64(0)
	completion := 0.0
	if agg.watchSamples > 0 {
		avgWatch = agg.watchMsTotal / agg.watchSamples
		completion = round1(float64(agg.completedViews) * 100.0 / float64(agg.watchSamples))
	}

	return PostAnalyticsItem{
		PostID:            p.PostID,
		Mode:              normalizeMode(p.Mode),
		TitleSnippet:      p.TitleSnippet,
		ThumbnailURL:      p.ThumbnailURL,
		ThemeID:           p.ThemeID,
		Views:             views,
		Reach:             reach,
		Likes:             likes,
		Comments:          comments,
		Shares:            shares,
		Saves:             saves,
		Reposts:           reposts,
		Engagement:        eng,
		EngagementRatePct: engRate,
		AvgWatchMs:        avgWatch,
		CompletionRatePct: completion,
		CreatedAtMs:       p.CreatedAtMs,
	}
}

func generateDays(end time.Time, count int) []string {
	out := make([]string, count)
	for i := 0; i < count; i++ {
		d := end.AddDate(0, 0, -(count - 1 - i))
		out[i] = d.Format("2006-01-02")
	}
	return out
}

func mergeBucket(dst, src *dailyBucket) {
	dst.views += src.views
	dst.uniqueReach += src.uniqueReach
	dst.likes += src.likes
	dst.comments += src.comments
	dst.shares += src.shares
	dst.saves += src.saves
	dst.reposts += src.reposts
	dst.followsGained += src.followsGained
	dst.followsLost += src.followsLost
	dst.watchMsTotal += src.watchMsTotal
	dst.watchSamples += src.watchSamples
	dst.completedViews += src.completedViews
}

func metricValue(b *dailyBucket, metric string) int64 {
	if b == nil {
		return 0
	}
	switch metric {
	case "views":
		return b.views
	case "engagement":
		return b.engagement()
	case "followers":
		return b.followsGained - b.followsLost
	default:
		return b.uniqueReach
	}
}

func computeDeltaPct(current, previous int64) *float64 {
	if previous == 0 {
		if current == 0 {
			return nil
		}
		v := 100.0
		return &v
	}
	v := round1(float64(current-previous) * 100.0 / float64(previous))
	return &v
}

func normalizeMode(raw string) string {
	switch strings.ToLower(strings.TrimSpace(raw)) {
	case "video":
		return "video"
	case "photos", "photo":
		return "photos"
	default:
		return "text"
	}
}

func postSortMetric(it PostAnalyticsItem, sortKey string) int64 {
	switch sortKey {
	case "views":
		return it.Views
	case "likes":
		return it.Likes
	case "shares":
		return it.Shares
	case "comments":
		return it.Comments
	default:
		return it.Reach
	}
}

func sortPosts(items []PostAnalyticsItem, sortKey string) {
	sort.Slice(items, func(i, j int) bool {
		vi := postSortMetric(items[i], sortKey)
		vj := postSortMetric(items[j], sortKey)
		if vi == vj {
			return items[i].CreatedAtMs > items[j].CreatedAtMs
		}
		return vi > vj
	})
}

func round1(v float64) float64 {
	return math.Round(v*10) / 10
}
