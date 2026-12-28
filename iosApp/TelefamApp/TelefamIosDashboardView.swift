import SwiftUI
import UIKit

enum IosDashboardRange: String, CaseIterable, Identifiable {
    case days7 = "7d"
    case days30 = "30d"
    case days90 = "90d"
    case all = "all"

    var id: String { rawValue }
    var label: String {
        switch self {
        case .days7: return "7D"
        case .days30: return "30D"
        case .days90: return "90D"
        case .all: return "All"
        }
    }
}

enum IosDashboardMetric: String, CaseIterable, Identifiable {
    case reach
    case views
    case engagement
    case followers

    var id: String { rawValue }
    var label: String {
        switch self {
        case .reach: return "Reach"
        case .views: return "Views"
        case .engagement: return "Engagement"
        case .followers: return "Followers"
        }
    }
}

enum IosDashboardPostSort: String, CaseIterable, Identifiable {
    case reach
    case views
    case likes
    case shares
    case comments

    var id: String { rawValue }
    var label: String {
        switch self {
        case .reach: return "Reach"
        case .views: return "Views"
        case .likes: return "Likes"
        case .shares: return "Shares"
        case .comments: return "Comments"
        }
    }
}

struct IosDashboardFormatSlice: Codable, Identifiable {
    let mode: String
    let label: String
    let reach: Int64
    let views: Int64
    let sharePct: Double
    let postsCount: Int

    var id: String { mode }

    enum CodingKeys: String, CodingKey {
        case mode, label, reach, views
        case sharePct = "share_pct"
        case postsCount = "posts_count"
    }
}

struct IosDashboardSourceSlice: Codable, Identifiable {
    let source: String
    let label: String
    let reach: Int64
    let sharePct: Double

    var id: String { source }

    enum CodingKeys: String, CodingKey {
        case source, label, reach
        case sharePct = "share_pct"
    }
}

struct IosDashboardOverviewDTO: Codable {
    let success: Bool
    let range: String
    let totalViews: Int64
    let uniqueReach: Int64
    let totalEngagement: Int64
    let engagementRatePct: Double
    let totalFollowers: Int64
    let netFollowerDelta: Int64
    let viewsDeltaPct: Double?
    let reachDeltaPct: Double?
    let engagementDeltaPct: Double?
    let avgWatchMs: Int64
    let completionRatePct: Double
    let totalPosts: Int
    let hasActivity: Bool
    let formatBreakdown: [IosDashboardFormatSlice]
    let sourceBreakdown: [IosDashboardSourceSlice]
    let serverEpochMs: Int64

    enum CodingKeys: String, CodingKey {
        case success, range
        case totalViews = "total_views"
        case uniqueReach = "unique_reach"
        case totalEngagement = "total_engagement"
        case engagementRatePct = "engagement_rate_pct"
        case totalFollowers = "total_followers"
        case netFollowerDelta = "net_follower_delta"
        case viewsDeltaPct = "views_delta_pct"
        case reachDeltaPct = "reach_delta_pct"
        case engagementDeltaPct = "engagement_delta_pct"
        case avgWatchMs = "avg_watch_ms"
        case completionRatePct = "completion_rate_pct"
        case totalPosts = "total_posts"
        case hasActivity = "has_activity"
        case formatBreakdown = "format_breakdown"
        case sourceBreakdown = "source_breakdown"
        case serverEpochMs = "server_epoch_ms"
    }
}

struct IosDashboardPointDTO: Codable, Identifiable {
    let date: String
    let value: Int64
    let previousValue: Int64

    var id: String { date }

    enum CodingKeys: String, CodingKey {
        case date, value
        case previousValue = "previous_value"
    }
}

struct IosDashboardTimeseriesDTO: Codable {
    let success: Bool
    let range: String
    let metric: String
    let total: Int64
    let previousTotal: Int64
    let deltaPct: Double?
    let points: [IosDashboardPointDTO]
    let serverEpochMs: Int64

    enum CodingKeys: String, CodingKey {
        case success, range, metric, total, points
        case previousTotal = "previous_total"
        case deltaPct = "delta_pct"
        case serverEpochMs = "server_epoch_ms"
    }
}

struct IosDashboardPostDTO: Codable, Identifiable {
    let postId: String
    let mode: String
    let titleSnippet: String
    let thumbnailUrl: String
    let themeId: String
    let views: Int64
    let reach: Int64
    let likes: Int64
    let comments: Int64
    let shares: Int64
    let saves: Int64
    let reposts: Int64
    let engagement: Int64
    let engagementRatePct: Double
    let avgWatchMs: Int64
    let completionRatePct: Double
    let relativeScore: Double
    let createdAtMs: Int64

    var id: String { postId }

    enum CodingKeys: String, CodingKey {
        case mode, views, reach, likes, comments, shares, saves, reposts, engagement
        case postId = "post_id"
        case titleSnippet = "title_snippet"
        case thumbnailUrl = "thumbnail_url"
        case themeId = "theme_id"
        case engagementRatePct = "engagement_rate_pct"
        case avgWatchMs = "avg_watch_ms"
        case completionRatePct = "completion_rate_pct"
        case relativeScore = "relative_score"
        case createdAtMs = "created_at_ms"
    }
}

struct IosDashboardPostsPageDTO: Codable {
    let success: Bool
    let range: String
    let sort: String
    let items: [IosDashboardPostDTO]
    let page: Int
    let pageSize: Int
    let totalPosts: Int
    let hasMore: Bool
    let serverEpochMs: Int64

    enum CodingKeys: String, CodingKey {
        case success, range, sort, items, page
        case pageSize = "page_size"
        case totalPosts = "total_posts"
        case hasMore = "has_more"
        case serverEpochMs = "server_epoch_ms"
    }
}

struct IosDashboardPostInsightsDTO: Codable {
    let success: Bool
    let range: String
    let post: IosDashboardPostDTO
    let viewsSeries: [IosDashboardPointDTO]
    let reachSeries: [IosDashboardPointDTO]
    let sources: [IosDashboardSourceSlice]
    let serverEpochMs: Int64

    enum CodingKeys: String, CodingKey {
        case success, range, post, sources
        case viewsSeries = "views_series"
        case reachSeries = "reach_series"
        case serverEpochMs = "server_epoch_ms"
    }
}

@MainActor
final class TelefamIosDashboardStore: ObservableObject {
    @Published var selectedRange: IosDashboardRange = .days30
    @Published var selectedMetric: IosDashboardMetric = .reach
    @Published var selectedSort: IosDashboardPostSort = .reach
    @Published var overview: IosDashboardOverviewDTO? = nil
    @Published var timeseries: IosDashboardTimeseriesDTO? = nil
    @Published var posts: [IosDashboardPostDTO] = []
    @Published var postsPage: Int = 1
    @Published var hasMorePosts: Bool = false
    @Published var isLoading: Bool = false
    @Published var isExporting: Bool = false
    @Published var isOffline: Bool = false
    @Published var errorMessage: String? = nil
    @Published var selectedInsights: IosDashboardPostInsightsDTO? = nil
    @Published var isInsightsLoading: Bool = false
    @Published var exportedCsv: String? = nil
    @Published var exportError: String? = nil

    private let baseURL: URL
    private let sessionStore: TelefamIosSessionStore

    init(baseURL: URL, sessionStore: TelefamIosSessionStore) {
        self.baseURL = baseURL
        self.sessionStore = sessionStore
    }

    private func authorizedRequest(path: String, query: [URLQueryItem]) -> URLRequest? {
        guard var comps = URLComponents(url: baseURL.appendingPathComponent(path), resolvingAgainstBaseURL: false) else { return nil }
        comps.queryItems = query
        guard let url = comps.url, !sessionStore.sessionToken.isEmpty else { return nil }
        var req = URLRequest(url: url, cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 15)
        req.setValue("Bearer \(sessionStore.sessionToken)", forHTTPHeaderField: "Authorization")
        req.setValue(sessionStore.deviceFingerprint, forHTTPHeaderField: "X-Telefam-Device-FP")
        return req
    }

    func loadAll(force: Bool = false) async {
        if force || overview == nil { isLoading = true }
        errorMessage = nil
        isOffline = false
        let range = selectedRange
        let metric = selectedMetric
        let sort = selectedSort

        defer { isLoading = false }
        guard let ovReq = authorizedRequest(path: "v1/dashboard/overview", query: [URLQueryItem(name: "range", value: range.rawValue)]),
              let tsReq = authorizedRequest(path: "v1/dashboard/timeseries", query: [
                  URLQueryItem(name: "range", value: range.rawValue),
                  URLQueryItem(name: "metric", value: metric.rawValue),
              ]),
              let psReq = authorizedRequest(path: "v1/dashboard/posts", query: [
                  URLQueryItem(name: "range", value: range.rawValue),
                  URLQueryItem(name: "sort", value: sort.rawValue),
                  URLQueryItem(name: "page", value: "1"),
                  URLQueryItem(name: "page_size", value: "20"),
              ]) else {
            isOffline = true
            if overview == nil { errorMessage = "Unable to connect to analytics." }
            return
        }

        do {
            async let ovCall = URLSession.shared.data(for: ovReq)
            async let tsCall = URLSession.shared.data(for: tsReq)
            async let psCall = URLSession.shared.data(for: psReq)
            let (ovRes, tsRes, psRes) = try await (ovCall, tsCall, psCall)

            if let http = ovRes.1 as? HTTPURLResponse, (200...299).contains(http.statusCode),
               let decoded = try? JSONDecoder().decode(IosDashboardOverviewDTO.self, from: ovRes.0), decoded.success {
                overview = decoded
            } else if overview == nil {
                errorMessage = "Failed to load dashboard."
            }

            if let http = tsRes.1 as? HTTPURLResponse, (200...299).contains(http.statusCode),
               let decoded = try? JSONDecoder().decode(IosDashboardTimeseriesDTO.self, from: tsRes.0), decoded.success {
                timeseries = decoded
            }

            if let http = psRes.1 as? HTTPURLResponse, (200...299).contains(http.statusCode),
               let decoded = try? JSONDecoder().decode(IosDashboardPostsPageDTO.self, from: psRes.0), decoded.success {
                posts = decoded.items
                postsPage = decoded.page
                hasMorePosts = decoded.hasMore
            }
        } catch {
            isOffline = true
            if overview == nil {
                errorMessage = "Network unavailable."
            }
        }
    }

    func loadTimeseriesOnly() async {
        let range = selectedRange
        let metric = selectedMetric
        guard let req = authorizedRequest(path: "v1/dashboard/timeseries", query: [
            URLQueryItem(name: "range", value: range.rawValue),
            URLQueryItem(name: "metric", value: metric.rawValue),
        ]) else { return }
        if let (data, resp) = try? await URLSession.shared.data(for: req),
           let http = resp as? HTTPURLResponse, (200...299).contains(http.statusCode),
           let decoded = try? JSONDecoder().decode(IosDashboardTimeseriesDTO.self, from: data), decoded.success {
            timeseries = decoded
        }
    }

    func loadPosts(page: Int, append: Bool) async {
        let range = selectedRange
        let sort = selectedSort
        guard let req = authorizedRequest(path: "v1/dashboard/posts", query: [
            URLQueryItem(name: "range", value: range.rawValue),
            URLQueryItem(name: "sort", value: sort.rawValue),
            URLQueryItem(name: "page", value: "\(max(1, page))"),
            URLQueryItem(name: "page_size", value: "20"),
        ]) else { return }
        if let (data, resp) = try? await URLSession.shared.data(for: req),
           let http = resp as? HTTPURLResponse, (200...299).contains(http.statusCode),
           let decoded = try? JSONDecoder().decode(IosDashboardPostsPageDTO.self, from: data), decoded.success {
            if append {
                var merged = posts
                for item in decoded.items where !merged.contains(where: { $0.postId == item.postId }) {
                    merged.append(item)
                }
                posts = merged
            } else {
                posts = decoded.items
            }
            postsPage = decoded.page
            hasMorePosts = decoded.hasMore
        }
    }

    func openPostInsights(postId: String) async {
        isInsightsLoading = true
        selectedInsights = nil
        defer { isInsightsLoading = false }
        guard let req = authorizedRequest(
            path: "v1/dashboard/posts/\(postId)/insights",
            query: [URLQueryItem(name: "range", value: selectedRange.rawValue)]
        ) else { return }
        if let (data, resp) = try? await URLSession.shared.data(for: req),
           let http = resp as? HTTPURLResponse, (200...299).contains(http.statusCode),
           let decoded = try? JSONDecoder().decode(IosDashboardPostInsightsDTO.self, from: data), decoded.success {
            selectedInsights = decoded
        }
    }

    func exportCsv() async {
        guard !isExporting else { return }
        isExporting = true
        exportError = nil
        exportedCsv = nil
        defer { isExporting = false }
        guard let req = authorizedRequest(path: "v1/dashboard/export", query: [
            URLQueryItem(name: "range", value: selectedRange.rawValue),
            URLQueryItem(name: "sort", value: selectedSort.rawValue),
        ]) else {
            exportError = "Unable to export."
            return
        }
        do {
            let (data, resp) = try await URLSession.shared.data(for: req)
            if let http = resp as? HTTPURLResponse {
                if http.statusCode == 429 {
                    exportError = "Wait a few seconds before exporting again."
                } else if (200...299).contains(http.statusCode), let text = String(data: data, encoding: .utf8), !text.isEmpty {
                    exportedCsv = text
                } else {
                    exportError = "Export failed."
                }
            }
        } catch {
            exportError = "Network unavailable."
        }
    }
}

struct TelefamIosDashboardView: View {
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.dismiss) private var dismiss
    @StateObject private var store: TelefamIosDashboardStore
    @State private var scrubIndex: Int? = nil
    @State private var showShareSheet: Bool = false

    let reducedMotion: Bool
    let onOpenPost: (String) -> Void

    init(
        baseURL: URL,
        sessionStore: TelefamIosSessionStore,
        reducedMotion: Bool,
        onOpenPost: @escaping (String) -> Void
    ) {
        _store = StateObject(wrappedValue: TelefamIosDashboardStore(baseURL: baseURL, sessionStore: sessionStore))
        self.reducedMotion = reducedMotion
        self.onOpenPost = onOpenPost
    }

    private var screenBg: Color { colorScheme == .dark ? TelefamPalette.darkBackground : Color(hex: 0xF5F6F9) }
    private var cardBg: Color { colorScheme == .dark ? TelefamPalette.darkSurface : .white }
    private var cardBorder: Color { colorScheme == .dark ? TelefamPalette.darkBorder : Color(hex: 0xECEEF3) }
    private var primaryText: Color { TelefamPalette.textPrimary(colorScheme) }
    private var mutedText: Color { TelefamPalette.textMuted(colorScheme) }
    private var accent: Color { colorScheme == .dark ? TelefamPalette.crimsonBright : TelefamPalette.crimson }
    private var teal: Color { Color(hex: 0x0D9488) }

    var body: some View {
        ZStack(alignment: .bottom) {
            VStack(spacing: 0) {
                headerBar
                ScrollView {
                    VStack(spacing: 14) {
                        rangePills
                        if store.isLoading && store.overview == nil {
                            ProgressView().tint(accent).frame(maxWidth: .infinity).padding(.vertical, 64)
                        } else if let err = store.errorMessage, store.overview == nil {
                            errorCard(err)
                        } else if let ov = store.overview {
                            kpiGrid(ov)
                            if ov.hasActivity {
                                trendCard
                                formatCard(ov)
                                sourcesCard(ov)
                                postsSection
                            } else {
                                emptyCard
                            }
                        }
                    }
                    .frame(maxWidth: 720)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 12)
                    .frame(maxWidth: .infinity)
                }
                .refreshable {
                    await store.loadAll(force: true)
                }
            }
            .background(screenBg.ignoresSafeArea())

            if let toast = store.exportError {
                Text(toast)
                    .font(.system(size: 13.5, weight: .semibold))
                    .foregroundColor(.white)
                    .padding(.horizontal, 18)
                    .padding(.vertical, 10)
                    .background(Color.black.opacity(0.86))
                    .clipShape(Capsule())
                    .padding(.bottom, 24)
            }
        }
        .task { await store.loadAll(force: true) }
        .onChange(of: store.exportedCsv) { newVal in
            if newVal != nil { showShareSheet = true }
        }
        .sheet(isPresented: $showShareSheet, onDismiss: { store.exportedCsv = nil }) {
            if let csv = store.exportedCsv {
                DashboardActivityShareSheet(items: [csv])
            }
        }
        .sheet(isPresented: Binding(
            get: { store.selectedInsights != nil || store.isInsightsLoading },
            set: { if !$0 { store.selectedInsights = nil; store.isInsightsLoading = false } }
        )) {
            insightsSheet
        }
    }

    private var headerBar: some View {
        HStack(spacing: 8) {
            Button { dismiss() } label: {
                Image(systemName: "arrow.left")
                    .font(.system(size: 19, weight: .semibold))
                    .foregroundColor(primaryText)
                    .frame(width: 48, height: 48)
            }
            .accessibilityLabel("Back")

            Text("Dashboard")
                .font(.system(size: 20, weight: .bold))
                .foregroundColor(primaryText)

            if store.isOffline {
                Image(systemName: "wifi.slash")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundColor(mutedText)
            }
            Spacer()

            Button { Task { await store.exportCsv() } } label: {
                if store.isExporting {
                    ProgressView().tint(accent).frame(width: 48, height: 48)
                } else {
                    Image(systemName: "square.and.arrow.up")
                        .font(.system(size: 18, weight: .semibold))
                        .foregroundColor(primaryText)
                        .frame(width: 48, height: 48)
                }
            }
            .accessibilityLabel("Export CSV")
        }
        .padding(.horizontal, 8)
        .padding(.vertical, 4)
    }

    private var rangePills: some View {
        HStack(spacing: 8) {
            ForEach(IosDashboardRange.allCases) { r in
                let selected = store.selectedRange == r
                Button {
                    guard store.selectedRange != r else { return }
                    store.selectedRange = r
                    scrubIndex = nil
                    Task { await store.loadAll(force: false) }
                } label: {
                    Text(r.label)
                        .font(.system(size: 13.5, weight: selected ? .bold : .semibold))
                        .foregroundColor(selected ? .white : primaryText)
                        .frame(maxWidth: .infinity)
                        .frame(height: 44)
                        .background(selected ? accent : cardBg)
                        .overlay(Capsule().stroke(selected ? .clear : cardBorder, lineWidth: 1))
                        .clipShape(Capsule())
                }
                .buttonStyle(.plain)
            }
        }
    }

    private func kpiGrid(_ ov: IosDashboardOverviewDTO) -> some View {
        let cols = [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)]
        return LazyVGrid(columns: cols, spacing: 10) {
            kpiCard("Views", value: formatTelefamProfileMetricCount(ov.totalViews), icon: "eye", tint: accent, delta: ov.viewsDeltaPct)
            kpiCard("Reach", value: formatTelefamProfileMetricCount(ov.uniqueReach), icon: "chart.line.uptrend.xyaxis", tint: teal, delta: ov.reachDeltaPct)
            kpiCard("Engagement", value: String(format: "%.1f%%", ov.engagementRatePct), icon: "heart", tint: Color(hex: 0xD97706), delta: ov.engagementDeltaPct)
            kpiCard("Followers", value: formatTelefamProfileMetricCount(ov.totalFollowers), icon: "person.2", tint: primaryText, delta: nil)
        }
    }

    private func kpiCard(_ label: String, value: String, icon: String, tint: Color, delta: Double?) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Image(systemName: icon).font(.system(size: 14, weight: .semibold)).foregroundColor(tint)
                Spacer()
                if let d = delta {
                    Text(String(format: "%@%.1f%%", d > 0 ? "+" : "", d))
                        .font(.system(size: 11, weight: .bold).monospacedDigit())
                        .foregroundColor(d >= 0 ? teal : accent)
                        .padding(.horizontal, 7)
                        .padding(.vertical, 3)
                        .background((d >= 0 ? teal : accent).opacity(0.14))
                        .clipShape(Capsule())
                }
            }
            Text(value)
                .font(.system(size: 22, weight: .heavy).monospacedDigit())
                .foregroundColor(primaryText)
            Text(label)
                .font(.system(size: 12.5, weight: .medium))
                .foregroundColor(mutedText)
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(cardBg)
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(cardBorder, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 16))
    }

    private var trendCard: some View {
        let points = store.timeseries?.points ?? []
        let lineColor = store.selectedMetric == .reach ? teal : accent
        return VStack(alignment: .leading, spacing: 12) {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(IosDashboardMetric.allCases) { m in
                        let selected = store.selectedMetric == m
                        Button {
                            guard store.selectedMetric != m else { return }
                            store.selectedMetric = m
                            scrubIndex = nil
                            Task { await store.loadTimeseriesOnly() }
                        } label: {
                            Text(m.label)
                                .font(.system(size: 12.5, weight: selected ? .bold : .semibold))
                                .foregroundColor(selected ? .white : primaryText)
                                .padding(.horizontal, 14)
                                .frame(height: 36)
                                .background(selected ? lineColor : cardBg)
                                .overlay(Capsule().stroke(selected ? .clear : cardBorder, lineWidth: 1))
                                .clipShape(Capsule())
                        }
                        .buttonStyle(.plain)
                        .frame(minHeight: 44)
                    }
                }
            }

            if let idx = scrubIndex, points.indices.contains(idx) {
                HStack {
                    Text(points[idx].date).font(.system(size: 12, weight: .medium)).foregroundColor(mutedText)
                    Spacer()
                    Text(formatTelefamProfileMetricCount(points[idx].value))
                        .font(.system(size: 14, weight: .bold).monospacedDigit())
                        .foregroundColor(lineColor)
                }
            }

            iosSplineChart(points: points, color: lineColor)
                .frame(height: 170)
                .contentShape(Rectangle())
                .gesture(
                    DragGesture(minimumDistance: 0)
                        .onChanged { value in
                            guard !points.isEmpty else { return }
                            let ratio = max(0, min(1, value.location.x / max(1, 320)))
                            scrubIndex = Int(round(ratio * Double(points.count - 1)))
                        }
                        .onEnded { _ in scrubIndex = nil }
                )
        }
        .padding(16)
        .background(cardBg)
        .overlay(RoundedRectangle(cornerRadius: 18).stroke(cardBorder, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 18))
    }

    private func iosSplineChart(points: [IosDashboardPointDTO], color: Color) -> some View {
        Canvas { ctx, size in
            let w = size.width
            let h = size.height
            let gridColor = colorScheme == .dark ? Color.white.opacity(0.08) : Color.black.opacity(0.06)
            for i in 0...3 {
                let y = h * CGFloat(i) / 3.0
                var g = Path()
                g.move(to: CGPoint(x: 0, y: y))
                g.addLine(to: CGPoint(x: w, y: y))
                ctx.stroke(g, with: .color(gridColor), lineWidth: 1)
            }
            guard !points.isEmpty else { return }
            let maxVal = max(1, Double(points.map(\.value).max() ?? 1))
            let coords: [CGPoint] = points.enumerated().map { idx, pt in
                let x = points.count == 1 ? w / 2 : w * CGFloat(idx) / CGFloat(points.count - 1)
                let y = h - 8 - (h - 18) * CGFloat(Double(pt.value) / maxVal)
                return CGPoint(x: x, y: y)
            }
            var strokePath = Path()
            strokePath.move(to: coords[0])
            for i in 1..<coords.count {
                let midX = (coords[i - 1].x + coords[i].x) / 2
                strokePath.addCurve(
                    to: coords[i],
                    control1: CGPoint(x: midX, y: coords[i - 1].y),
                    control2: CGPoint(x: midX, y: coords[i].y)
                )
            }
            var fillPath = strokePath
            fillPath.addLine(to: CGPoint(x: coords.last!.x, y: h))
            fillPath.addLine(to: CGPoint(x: coords.first!.x, y: h))
            fillPath.closeSubpath()

            ctx.fill(
                fillPath,
                with: .linearGradient(
                    Gradient(colors: [color.opacity(0.28), color.opacity(0.0)]),
                    startPoint: .zero,
                    endPoint: CGPoint(x: 0, y: h)
                )
            )
            ctx.stroke(strokePath, with: .color(color), style: StrokeStyle(lineWidth: 2.5, lineCap: .round, lineJoin: .round))

            if let idx = scrubIndex, coords.indices.contains(idx) {
                let c = coords[idx]
                ctx.fill(Path(ellipseIn: CGRect(x: c.x - 5, y: c.y - 5, width: 10, height: 10)), with: .color(color))
            }
        }
    }

    private func formatCard(_ ov: IosDashboardOverviewDTO) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Content").font(.system(size: 14, weight: .bold)).foregroundColor(primaryText)
            GeometryReader { geo in
                let total = max(1.0, ov.formatBreakdown.reduce(0.0) { $0 + Double(max(0, $1.reach)) })
                HStack(spacing: 2) {
                    ForEach(ov.formatBreakdown) { slice in
                        let frac = CGFloat(Double(max(0, slice.reach)) / total)
                        RoundedRectangle(cornerRadius: 4)
                            .fill(slice.mode == "video" ? accent : (slice.mode == "photos" ? teal : Color(hex: 0xD97706)))
                            .frame(width: max(4, geo.size.width * frac))
                    }
                }
            }
            .frame(height: 10)
            HStack(spacing: 14) {
                ForEach(ov.formatBreakdown) { s in
                    Text("\(s.label) \(String(format: "%.0f%%", s.sharePct))")
                        .font(.system(size: 12, weight: .medium).monospacedDigit())
                        .foregroundColor(mutedText)
                }
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(cardBg)
        .overlay(RoundedRectangle(cornerRadius: 18).stroke(cardBorder, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 18))
    }

    private func sourcesCard(_ ov: IosDashboardOverviewDTO) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Sources").font(.system(size: 14, weight: .bold)).foregroundColor(primaryText)
            ForEach(ov.sourceBreakdown) { s in
                VStack(spacing: 4) {
                    HStack {
                        Text(s.label).font(.system(size: 12.5, weight: .medium)).foregroundColor(primaryText)
                        Spacer()
                        Text("\(String(format: "%.1f%%", s.sharePct))")
                            .font(.system(size: 12, weight: .semibold).monospacedDigit())
                            .foregroundColor(mutedText)
                    }
                    GeometryReader { geo in
                        ZStack(alignment: .leading) {
                            Capsule().fill(cardBorder)
                            Capsule().fill(teal).frame(width: geo.size.width * CGFloat(max(0, min(1, s.sharePct / 100.0))))
                        }
                    }
                    .frame(height: 6)
                }
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(cardBg)
        .overlay(RoundedRectangle(cornerRadius: 18).stroke(cardBorder, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 18))
    }

    private var postsSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Posts").font(.system(size: 15, weight: .bold)).foregroundColor(primaryText)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(IosDashboardPostSort.allCases) { s in
                        let selected = store.selectedSort == s
                        Button {
                            guard store.selectedSort != s else { return }
                            store.selectedSort = s
                            Task { await store.loadPosts(page: 1, append: false) }
                        } label: {
                            Text(s.label)
                                .font(.system(size: 12.5, weight: selected ? .bold : .semibold))
                                .foregroundColor(selected ? .white : primaryText)
                                .padding(.horizontal, 14)
                                .frame(height: 36)
                                .background(selected ? primaryText : cardBg)
                                .overlay(Capsule().stroke(selected ? .clear : cardBorder, lineWidth: 1))
                                .clipShape(Capsule())
                        }
                        .buttonStyle(.plain)
                        .frame(minHeight: 44)
                    }
                }
            }
            ForEach(store.posts) { post in
                Button {
                    Task { await store.openPostInsights(postId: post.postId) }
                } label: {
                    VStack(alignment: .leading, spacing: 8) {
                        HStack {
                            Text(post.titleSnippet.isEmpty ? post.mode.capitalized : post.titleSnippet)
                                .font(.system(size: 14, weight: .semibold))
                                .foregroundColor(primaryText)
                                .lineLimit(1)
                            Spacer()
                            Text(formatTelefamProfileMetricCount(post.reach))
                                .font(.system(size: 14, weight: .bold).monospacedDigit())
                                .foregroundColor(teal)
                        }
                        GeometryReader { geo in
                            ZStack(alignment: .leading) {
                                Capsule().fill(cardBorder)
                                Capsule().fill(teal).frame(width: geo.size.width * CGFloat(max(0.02, min(1, post.relativeScore))))
                            }
                        }
                        .frame(height: 4)
                        HStack(spacing: 14) {
                            Text("\(formatTelefamProfileMetricCount(post.views)) views").font(.system(size: 11.5)).foregroundColor(mutedText)
                            Text("\(formatTelefamProfileMetricCount(post.likes)) likes").font(.system(size: 11.5)).foregroundColor(mutedText)
                            Text("\(formatTelefamProfileMetricCount(post.shares)) shares").font(.system(size: 11.5)).foregroundColor(mutedText)
                        }
                    }
                    .padding(14)
                    .background(cardBg)
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(cardBorder, lineWidth: 1))
                    .clipShape(RoundedRectangle(cornerRadius: 16))
                }
                .buttonStyle(.plain)
            }
            if store.hasMorePosts {
                Button("Load more") {
                    Task { await store.loadPosts(page: store.postsPage + 1, append: true) }
                }
                .font(.system(size: 13.5, weight: .semibold))
                .foregroundColor(accent)
                .frame(maxWidth: .infinity)
                .frame(height: 44)
                .background(cardBg)
                .overlay(Capsule().stroke(cardBorder, lineWidth: 1))
                .clipShape(Capsule())
            }
        }
    }

    private var emptyCard: some View {
        VStack(spacing: 10) {
            Image(systemName: "chart.bar").font(.system(size: 32)).foregroundColor(mutedText)
            Text("No activity yet").font(.system(size: 16, weight: .bold)).foregroundColor(primaryText)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 48)
        .background(cardBg)
        .overlay(RoundedRectangle(cornerRadius: 18).stroke(cardBorder, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 18))
    }

    private func errorCard(_ msg: String) -> some View {
        VStack(spacing: 12) {
            Image(systemName: "wifi.slash").font(.system(size: 30)).foregroundColor(accent)
            Text(msg).font(.system(size: 14, weight: .medium)).foregroundColor(mutedText)
            Button("Retry") {
                Task { await store.loadAll(force: true) }
            }
            .font(.system(size: 14, weight: .bold))
            .foregroundColor(.white)
            .padding(.horizontal, 24)
            .frame(height: 44)
            .background(accent)
            .clipShape(Capsule())
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 44)
        .background(cardBg)
        .overlay(RoundedRectangle(cornerRadius: 18).stroke(cardBorder, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 18))
    }

    private var insightsSheet: some View {
        VStack(spacing: 16) {
            if store.isInsightsLoading && store.selectedInsights == nil {
                ProgressView().tint(accent).padding(40)
            } else if let ins = store.selectedInsights {
                let p = ins.post
                Text("Post Insights").font(.system(size: 18, weight: .bold)).foregroundColor(primaryText)
                Text(p.titleSnippet.isEmpty ? p.mode.capitalized : p.titleSnippet)
                    .font(.system(size: 14, weight: .semibold)).foregroundColor(primaryText).lineLimit(2)
                HStack(spacing: 12) {
                    miniStat("Reach", formatTelefamProfileMetricCount(p.reach))
                    miniStat("Views", formatTelefamProfileMetricCount(p.views))
                    miniStat("Rate", String(format: "%.1f%%", p.engagementRatePct))
                }
                iosSplineChart(points: ins.reachSeries, color: teal).frame(height: 150)
                Button("View Post") {
                    store.selectedInsights = nil
                    dismiss()
                    onOpenPost(p.postId)
                }
                .font(.system(size: 15, weight: .bold))
                .foregroundColor(.white)
                .frame(maxWidth: .infinity)
                .frame(height: 48)
                .background(accent)
                .clipShape(Capsule())
            }
        }
        .padding(20)
        .background(cardBg.ignoresSafeArea())
        .presentationDetents([.medium, .large])
    }

    private func miniStat(_ label: String, _ value: String) -> some View {
        VStack(spacing: 2) {
            Text(label).font(.system(size: 11.5)).foregroundColor(mutedText)
            Text(value).font(.system(size: 16, weight: .bold).monospacedDigit()).foregroundColor(primaryText)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 10)
        .background(screenBg)
        .clipShape(RoundedRectangle(cornerRadius: 12))
    }
}

private struct DashboardActivityShareSheet: UIViewControllerRepresentable {
    let items: [Any]
    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: items, applicationActivities: nil)
    }
    func updateUIViewController(_ uiViewController: UIActivityViewController, context: Context) {}
}
