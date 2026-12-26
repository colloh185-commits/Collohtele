import SwiftUI
import UIKit

// MARK: - Telefam Home Custom Vector Icons (Crimson Emblem, Verified Seal, Lucide Controls)

struct TelefamIosPaperPlaneEmblem: View {
    var size: CGFloat = 38

    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: size * 0.28, style: .continuous)
                .fill(TelefamPalette.crimson)
                .frame(width: size, height: size)

            Canvas { ctx, sz in
                let w = sz.width
                let h = sz.height
                var p = Path()
                p.move(to: CGPoint(x: w * 0.88, y: h * 0.14))
                p.addLine(to: CGPoint(x: w * 0.10, y: h * 0.48))
                p.addLine(to: CGPoint(x: w * 0.42, y: h * 0.62))
                p.addLine(to: CGPoint(x: w * 0.58, y: h * 0.90))
                p.closeSubpath()
                ctx.fill(p, with: .color(.white))

                var fold = Path()
                fold.move(to: CGPoint(x: w * 0.42, y: h * 0.62))
                fold.addLine(to: CGPoint(x: w * 0.86, y: h * 0.16))
                ctx.stroke(fold, with: .color(TelefamPalette.crimson), style: StrokeStyle(lineWidth: w * 0.08, lineCap: .round))
            }
            .frame(width: size * 0.56, height: size * 0.56)
        }
    }
}

struct TelefamIosVerifiedSealIcon: View {
    var size: CGFloat = 16

    var body: some View {
        Canvas { ctx, sz in
            let w = sz.width
            let h = sz.height
            let cx = w / 2.0
            let cy = h / 2.0
            var seal = Path()
            let points = 16
            for i in 0..<points {
                let angle = (Double(i) * 2.0 * .pi / Double(points)) - .pi / 2.0
                let r = (i % 2 == 0) ? w * 0.48 : w * 0.38
                let pt = CGPoint(x: cx + CGFloat(cos(angle)) * r, y: cy + CGFloat(sin(angle)) * r)
                if i == 0 { seal.move(to: pt) } else { seal.addLine(to: pt) }
            }
            seal.closeSubpath()
            ctx.fill(seal, with: .color(TelefamPalette.crimson))

            var check = Path()
            check.move(to: CGPoint(x: w * 0.30, y: h * 0.52))
            check.addLine(to: CGPoint(x: w * 0.44, y: h * 0.66))
            check.addLine(to: CGPoint(x: w * 0.72, y: h * 0.36))
            ctx.stroke(check, with: .color(.white), style: StrokeStyle(lineWidth: w * 0.13, lineCap: .round, lineJoin: .round))
        }
        .frame(width: size, height: size)
    }
}

private struct TelefamIosGlobeGlyph: View {
    let color: Color
    var size: CGFloat = 13

    var body: some View {
        Canvas { ctx, sz in
            let w = sz.width
            let h = sz.height
            let st = max(1.1, w * 0.10)
            let style = StrokeStyle(lineWidth: st, lineCap: .round, lineJoin: .round)
            ctx.stroke(Path(ellipseIn: CGRect(x: w * 0.12, y: h * 0.12, width: w * 0.76, height: h * 0.76)), with: .color(color), style: style)
            ctx.stroke(Path(ellipseIn: CGRect(x: w * 0.31, y: h * 0.12, width: w * 0.38, height: h * 0.76)), with: .color(color), style: style)
            var eq = Path()
            eq.move(to: CGPoint(x: w * 0.13, y: h * 0.50))
            eq.addLine(to: CGPoint(x: w * 0.87, y: h * 0.50))
            ctx.stroke(eq, with: .color(color), style: style)
        }
        .frame(width: size, height: size)
    }
}

private struct TelefamIosLanguagesGlyph: View {
    let color: Color
    var size: CGFloat = 14

    var body: some View {
        Canvas { ctx, sz in
            let w = sz.width
            let h = sz.height
            let st = max(1.2, w * 0.095)
            let style = StrokeStyle(lineWidth: st, lineCap: .round, lineJoin: .round)
            var topBar = Path()
            topBar.move(to: CGPoint(x: w * 0.16, y: h * 0.25))
            topBar.addLine(to: CGPoint(x: w * 0.50, y: h * 0.25))
            topBar.move(to: CGPoint(x: w * 0.33, y: h * 0.14))
            topBar.addLine(to: CGPoint(x: w * 0.33, y: h * 0.25))
            topBar.move(to: CGPoint(x: w * 0.20, y: h * 0.28))
            topBar.addQuadCurve(to: CGPoint(x: w * 0.48, y: h * 0.64), control: CGPoint(x: w * 0.32, y: h * 0.56))
            ctx.stroke(topBar, with: .color(color), style: style)

            var aChar = Path()
            aChar.move(to: CGPoint(x: w * 0.52, y: h * 0.86))
            aChar.addLine(to: CGPoint(x: w * 0.68, y: h * 0.46))
            aChar.addLine(to: CGPoint(x: w * 0.84, y: h * 0.86))
            aChar.move(to: CGPoint(x: w * 0.58, y: h * 0.73))
            aChar.addLine(to: CGPoint(x: w * 0.78, y: h * 0.73))
            ctx.stroke(aChar, with: .color(color), style: style)
        }
        .frame(width: size, height: size)
    }
}

private struct TelefamIosShareForwardGlyph: View {
    let color: Color
    var size: CGFloat = 19

    var body: some View {
        Canvas { ctx, sz in
            let w = sz.width
            let h = sz.height
            let style = StrokeStyle(lineWidth: max(1.5, w * 0.09), lineCap: .round, lineJoin: .round)
            var p = Path()
            p.move(to: CGPoint(x: w * 0.86, y: h * 0.44))
            p.addLine(to: CGPoint(x: w * 0.56, y: h * 0.16))
            p.addLine(to: CGPoint(x: w * 0.56, y: h * 0.33))
            p.addCurve(to: CGPoint(x: w * 0.14, y: h * 0.80), control1: CGPoint(x: w * 0.26, y: h * 0.34), control2: CGPoint(x: w * 0.14, y: h * 0.54))
            p.addCurve(to: CGPoint(x: w * 0.56, y: h * 0.55), control1: CGPoint(x: w * 0.24, y: h * 0.62), control2: CGPoint(x: w * 0.36, y: h * 0.55))
            p.addLine(to: CGPoint(x: w * 0.56, y: h * 0.72))
            p.closeSubpath()
            ctx.stroke(p, with: .color(color), style: style)
        }
        .frame(width: size, height: size)
    }
}

// MARK: - Home Top Bar

struct TelefamIosHomeTopBar: View {
    @Environment(\.colorScheme) private var colorScheme
    let unreadNotificationsCount: Int
    let onSearchClick: () -> Void
    let onNotificationsClick: () -> Void
    let onContactsClick: () -> Void

    var body: some View {
        HStack(spacing: 10) {
            HStack(spacing: 10) {
                TelefamIosPaperPlaneEmblem(size: 38)
                HStack(spacing: 0) {
                    Text("Tele")
                        .font(.system(size: 24, weight: .bold))
                        .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                    Text("fam")
                        .font(.system(size: 24, weight: .bold))
                        .foregroundColor(TelefamPalette.crimson)
                }
            }

            Spacer()

            HStack(spacing: 10) {
                topCircleButton(systemIcon: "magnifyingglass", label: "Search", action: onSearchClick)

                ZStack(alignment: .topTrailing) {
                    topCircleButton(systemIcon: "bell", label: "Notifications", action: onNotificationsClick)
                    if unreadNotificationsCount > 0 {
                        Text(unreadNotificationsCount > 99 ? "99+" : "\(unreadNotificationsCount)")
                            .font(.system(size: 10, weight: .bold))
                            .foregroundColor(.white)
                            .padding(.horizontal, 5)
                            .frame(minWidth: 18, minHeight: 18)
                            .background(TelefamPalette.crimson)
                            .clipShape(Capsule())
                            .offset(x: 3, y: -3)
                    }
                }

                topCircleButton(systemIcon: "person.2", label: "Contacts", action: onContactsClick)
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 10)
        .background(TelefamPalette.background(colorScheme))
    }

    private func topCircleButton(systemIcon: String, label: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: systemIcon)
                .font(.system(size: 17, weight: .medium))
                .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                .frame(width: 44, height: 44)
                .background(TelefamPalette.surface(colorScheme))
                .clipShape(Circle())
                .overlay(Circle().stroke(TelefamPalette.border(colorScheme), lineWidth: 1))
        }
        .accessibilityLabel(label)
    }
}

// MARK: - Home Feed Screen

struct TelefamIosHomeFeedView: View {
    @Environment(\.colorScheme) private var colorScheme
    @ObservedObject var store: TelefamIosFeedStore
    @ObservedObject var settingsStore: TelefamIosSettingsStore
    let bottomChromePadding: CGFloat
    var onOpenAuthorProfile: (String) -> Void
    var onCommentClick: (TelefamIosFeedItem) -> Void
    var onEditOwnerPost: (TelefamIosFeedItem) -> Void
    var onTapHashtag: (String, TelefamIosPostMode) -> Void
    var onOpenPhotoGallery: ([String], Int) -> Void

    @State private var activeShareItem: TelefamIosFeedItem? = nil
    @State private var activeMoreItem: TelefamIosFeedItem? = nil
    @State private var privacyPostItem: TelefamIosFeedItem? = nil
    @State private var reportPostId: String? = nil

    private var visibleItems: [TelefamIosFeedItem] {
        let mutedIds = Set(settingsStore.mutedAccounts.map(\.userId))
        let blockedIds = Set(settingsStore.blockedAccounts.map(\.userId))
        let hiddenTopics = Set(
            settingsStore.bundle.contentPreferences.notInterestedTopics
                .map { $0.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() }
                .filter { !$0.isEmpty }
        )
        return store.activeHomeItems.filter { item in
            if item.mode == "video" { return false }
            if !item.isOwner && (mutedIds.contains(item.authorUserId) || blockedIds.contains(item.authorUserId)) {
                return false
            }
            if !hiddenTopics.isEmpty {
                let capLower = item.caption.lowercased()
                let textLower = item.textContent.lowercased()
                let tagsLower = item.hashtags.map { $0.lowercased() }
                for topic in hiddenTopics {
                    if capLower.contains(topic) || textLower.contains(topic) || tagsLower.contains(where: { $0.contains(topic) }) {
                        return false
                    }
                }
            }
            return true
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            filterRow

            if store.isLoadingHome && visibleItems.isEmpty {
                ScrollView {
                    LazyVStack(spacing: 12) {
                        ForEach(0..<3, id: \.self) { idx in
                            HomeSkeletonCard(withMedia: idx != 1)
                        }
                    }
                    .padding(.horizontal, 12)
                    .padding(.top, 4)
                    .padding(.bottom, bottomChromePadding + 16)
                    .frame(maxWidth: 640)
                }
                .frame(maxWidth: .infinity)
            } else if store.homeNetworkUnreachable && visibleItems.isEmpty {
                GeometryReader { geo in
                    ScrollView {
                        VStack {
                            TelefamIosNetworkErrorView(message: "Unable to reach server. Check your connection.") {
                                Task { await store.refreshHome() }
                            }
                            .padding(.bottom, bottomChromePadding)
                        }
                        .frame(maxWidth: .infinity, minHeight: geo.size.height)
                    }
                    .refreshable {
                        await store.refreshHome()
                    }
                }
            } else if visibleItems.isEmpty {
                GeometryReader { geo in
                    ScrollView {
                        VStack(spacing: 12) {
                            Circle()
                                .fill(TelefamPalette.blush(colorScheme))
                                .frame(width: 60, height: 60)
                                .overlay(
                                    Image(systemName: "house")
                                        .font(.system(size: 24, weight: .semibold))
                                        .foregroundColor(TelefamPalette.crimson)
                                )
                            Text("No posts yet")
                                .font(.system(size: 16.5, weight: .bold))
                                .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                            Button {
                                Task { await store.refreshHome() }
                            } label: {
                                Label("Refresh", systemImage: "arrow.clockwise")
                                    .font(.system(size: 14, weight: .semibold))
                                    .foregroundColor(.white)
                                    .padding(.horizontal, 20)
                                    .frame(height: 44)
                                    .background(TelefamPalette.crimson)
                                    .clipShape(Capsule())
                            }
                        }
                        .padding(.bottom, bottomChromePadding)
                        .frame(maxWidth: .infinity, minHeight: geo.size.height)
                    }
                    .refreshable {
                        await store.refreshHome()
                    }
                }
            } else {
                ScrollView {
                    LazyVStack(spacing: 12) {
                        ForEach(Array(visibleItems.enumerated()), id: \.element.postId) { idx, item in
                            HomePostCardView(
                                item: item,
                                store: store,
                                isExpanded: store.homeExpandedPostIds.contains(item.postId),
                                translation: store.homeTranslationsByPostId[item.postId],
                                onAuthorClick: { onOpenAuthorProfile(item.authorUserId) },
                                onMoreClick: { activeMoreItem = item },
                                onToggleReadMore: { store.toggleHomeReadMore(postId: item.postId) },
                                onTranslateClick: {
                                    let lang = Locale.current.language.languageCode?.identifier ?? "en"
                                    Task { await store.translatePost(postId: item.postId, targetLang: lang) }
                                },
                                onOpenPhotoAt: { photoIdx in
                                    onOpenPhotoGallery(item.photoUrls, photoIdx)
                                },
                                onTapHashtag: { tag in
                                    let mode = TelefamIosPostMode(rawValue: item.mode) ?? .text
                                    onTapHashtag(tag, mode)
                                },
                                onLikeClick: { store.toggleLike(postId: item.postId) },
                                onCommentClick: { onCommentClick(item) },
                                onShareClick: { activeShareItem = item },
                                onBookmarkClick: { store.toggleFavourite(postId: item.postId) }
                            )
                            .onAppear {
                                store.recordView(postId: item.postId)
                                store.preloadHomeImages(after: idx + 1, in: visibleItems)
                                if idx >= visibleItems.count - 4 && store.hasMoreHomeActive && !store.isLoadingMoreHome {
                                    Task { await store.loadMoreHome() }
                                }
                            }
                        }

                        if store.isLoadingMoreHome {
                            ProgressView()
                                .tint(TelefamPalette.crimson)
                                .padding(.vertical, 14)
                        }
                    }
                    .padding(.horizontal, 12)
                    .padding(.top, 4)
                    .padding(.bottom, bottomChromePadding + 18)
                    .frame(maxWidth: 640)
                }
                .frame(maxWidth: .infinity)
                .refreshable {
                    await store.refreshHome()
                }
            }
        }
        .background(TelefamPalette.background(colorScheme))
        .confirmationDialog("Share", isPresented: Binding(get: { activeShareItem != nil }, set: { if !$0 { activeShareItem = nil } }), presenting: activeShareItem) { item in
            Button("Share via apps") {
                store.recordShare(postId: item.postId)
                let link = store.sharePostURL(for: item.postId)
                let av = UIActivityViewController(activityItems: [link], applicationActivities: nil)
                UIApplication.shared.connectedScenes.compactMap { ($0 as? UIWindowScene)?.keyWindow?.rootViewController }.first?.present(av, animated: true)
            }
            Button("Copy link") {
                UIPasteboard.general.string = store.sharePostURL(for: item.postId).absoluteString
                store.recordShare(postId: item.postId)
                store.showToast("Link copied")
            }
            Button(item.isReposted ? "Remove repost" : "Repost") {
                store.toggleRepost(postId: item.postId)
            }
            Button("Cancel", role: .cancel) {}
        }
        .confirmationDialog("Options", isPresented: Binding(get: { activeMoreItem != nil }, set: { if !$0 { activeMoreItem = nil } }), presenting: activeMoreItem) { item in
            Button(item.isReposted ? "Remove repost" : "Repost") { store.toggleRepost(postId: item.postId) }
            if !item.isOwner {
                Button("Not interested") { store.notInterested(postId: item.postId) }
                Button("Mute @\(item.authorUsername)") {
                    Task {
                        await settingsStore.muteAccount(
                            userId: item.authorUserId,
                            fullName: item.authorFullName,
                            username: item.authorUsername,
                            avatarUrl: item.authorAvatarUrl
                        )
                        store.showToast("Muted @\(item.authorUsername)")
                    }
                }
                Button("Report") { reportPostId = item.postId }
            }
            if item.isOwner {
                Button("Edit post") { onEditOwnerPost(item) }
                let privLabel = item.privacy.lowercased() == "private" ? "Private" : (item.privacy.lowercased() == "friends" ? "Friends" : "Public")
                Button("Privacy: \(privLabel)") { privacyPostItem = item }
                Button("Delete post", role: .destructive) { Task { await store.deleteOwnerPost(postId: item.postId) } }
            } else {
                Button("Block @\(item.authorUsername)", role: .destructive) {
                    store.blockAuthor(postId: item.postId, authorUserId: item.authorUserId)
                    Task { await settingsStore.refreshBlockedAccounts() }
                }
            }
            Button("Cancel", role: .cancel) {}
        }
        .confirmationDialog("Post privacy", isPresented: Binding(get: { privacyPostItem != nil }, set: { if !$0 { privacyPostItem = nil } }), presenting: privacyPostItem) { item in
            Button("Public" + (item.privacy.lowercased() == "public" || item.privacy.isEmpty ? " (Current)" : "")) {
                Task { await store.updatePostPrivacy(postId: item.postId, privacy: "public") }
            }
            Button("Friends" + (item.privacy.lowercased() == "friends" ? " (Current)" : "")) {
                Task { await store.updatePostPrivacy(postId: item.postId, privacy: "friends") }
            }
            Button("Private — Move to Locked" + (item.privacy.lowercased() == "private" ? " (Current)" : "")) {
                Task { await store.updatePostPrivacy(postId: item.postId, privacy: "private") }
            }
            Button("Cancel", role: .cancel) {}
        }
        .confirmationDialog("Report", isPresented: Binding(get: { reportPostId != nil }, set: { if !$0 { reportPostId = nil } })) {
            ForEach(["Spam or misleading", "Harassment or unsafe content", "Duplicate or unauthorized re-upload", "Other"], id: \.self) { reason in
                Button(reason) {
                    if let pid = reportPostId {
                        store.reportPost(postId: pid, reason: reason)
                    }
                    reportPostId = nil
                }
            }
            Button("Cancel", role: .cancel) { reportPostId = nil }
        }
    }

    private var filterRow: some View {
        HStack(spacing: 8) {
            ForEach([TelefamIosFeedTab.forYou, TelefamIosFeedTab.following], id: \.self) { tab in
                let selected = store.activeHomeTab == tab
                Button {
                    store.activeHomeTab = tab
                    Task { await store.refreshHome(tab: tab) }
                } label: {
                    Text(tab.label)
                        .font(.system(size: 13, weight: selected ? .bold : .medium))
                        .foregroundColor(selected ? .white : TelefamPalette.textPrimary(colorScheme))
                        .padding(.horizontal, 14)
                        .padding(.vertical, 7)
                        .background(selected ? TelefamPalette.crimson : TelefamPalette.surfaceVariant(colorScheme))
                        .clipShape(Capsule())
                        .overlay(
                            Capsule().stroke(selected ? Color.clear : TelefamPalette.border(colorScheme), lineWidth: 1)
                        )
                }
            }
            Spacer()
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 6)
    }
}

private struct HomePostCardView: View {
    @Environment(\.colorScheme) private var colorScheme
    let item: TelefamIosFeedItem
    @ObservedObject var store: TelefamIosFeedStore
    let isExpanded: Bool
    let translation: TelefamIosPostTranslationState?
    let onAuthorClick: () -> Void
    let onMoreClick: () -> Void
    let onToggleReadMore: () -> Void
    let onTranslateClick: () -> Void
    let onOpenPhotoAt: (Int) -> Void
    let onTapHashtag: (String) -> Void
    let onLikeClick: () -> Void
    let onCommentClick: () -> Void
    let onShareClick: () -> Void
    let onBookmarkClick: () -> Void

    @State private var measuredRatio: CGFloat? = nil

    private var rawBody: String {
        if item.mode == "text" {
            return item.textContent.isEmpty ? item.caption : item.textContent
        } else {
            return item.caption.isEmpty ? item.textContent : item.caption
        }
    }

    private var hasTranslated: Bool {
        guard let t = translation else { return false }
        return !t.translatedText.isEmpty && !t.showOriginal
    }

    private var displayBody: String {
        hasTranslated ? (translation?.translatedText ?? rawBody) : rawBody
    }

    private var isPlainTextPost: Bool {
        item.mode != "text" || item.themeId == "plain" || item.themeId.isEmpty
    }

    private var isLongBody: Bool {
        isExpanded || displayBody.count > 140 || displayBody.filter { $0 == "\n" }.count >= 4
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            authorHeader

            if !displayBody.isEmpty {
                bodyTextSection
                readMoreAndTranslateRow
            }

            if !item.hashtags.isEmpty {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(item.hashtags, id: \.self) { tag in
                            let clean = tag.hasPrefix("#") ? String(tag.dropFirst()) : tag
                            Button {
                                onTapHashtag(clean)
                            } label: {
                                Text("#\(clean)")
                                    .font(.system(size: 13.5, weight: .semibold))
                                    .foregroundColor(TelefamPalette.crimson)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            }

            if item.mode == "photos" && !item.photoUrls.isEmpty {
                photosSection
            }

            footerActionsRow
        }
        .padding(.horizontal, 14)
        .padding(.top, 14)
        .padding(.bottom, 6)
        .background(TelefamPalette.surface(colorScheme))
        .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 18, style: .continuous)
                .stroke(TelefamPalette.border(colorScheme), lineWidth: 1)
        )
    }

    private var authorHeader: some View {
        HStack(spacing: 10) {
            Button(action: onAuthorClick) {
                let initials = String((item.authorFullName.isEmpty ? item.authorUsername : item.authorFullName).prefix(1)).uppercased()
                TelefamIosRemoteImage(
                    urlString: store.authorizedURLString(item.authorAvatarUrl),
                    bearerToken: store.bearerToken,
                    deviceFingerprint: store.deviceFingerprint,
                    fallbackInitials: initials.isEmpty ? "T" : initials
                )
                .frame(width: 44, height: 44)
                .clipShape(Circle())
            }
            .buttonStyle(.plain)

            Button(action: onAuthorClick) {
                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 6) {
                        Text(item.authorFullName.isEmpty ? item.authorUsername : item.authorFullName)
                            .font(.system(size: 15.5, weight: .bold))
                            .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                            .lineLimit(1)
                        if item.isVerifiedAuthor {
                            TelefamIosVerifiedSealIcon(size: 17)
                        }
                    }

                    HStack(spacing: 5) {
                        let priv = item.privacy.lowercased()
                        let privLabel = priv == "friends" ? "Friends" : (priv == "private" ? "Private" : "Public")
                        Text("\(formatTelefamRelativeTime(item.createdAtMs)) · \(privLabel)")
                            .font(.system(size: 12.5))
                            .foregroundColor(TelefamPalette.textMuted(colorScheme))
                            .lineLimit(1)
                        if priv == "friends" {
                            Image(systemName: "person.2")
                                .font(.system(size: 11))
                                .foregroundColor(TelefamPalette.textMuted(colorScheme))
                        } else if priv == "private" {
                            Image(systemName: "lock.fill")
                                .font(.system(size: 11))
                                .foregroundColor(TelefamPalette.textMuted(colorScheme))
                        } else {
                            TelefamIosGlobeGlyph(color: TelefamPalette.textMuted(colorScheme), size: 13)
                        }
                    }
                }
            }
            .buttonStyle(.plain)

            Spacer()

            Button(action: onMoreClick) {
                Image(systemName: "ellipsis")
                    .rotationEffect(.degrees(90))
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundColor(TelefamPalette.textMuted(colorScheme))
                    .frame(width: 44, height: 44)
            }
            .accessibilityLabel("More")
        }
    }

    @ViewBuilder
    private var bodyTextSection: some View {
        if !isPlainTextPost {
            let theme = TelefamIosPostTheme.all.first { $0.id == item.themeId } ?? TelefamIosPostTheme.all[1]
            let font = TelefamIosPostFont(rawValue: item.fontId) ?? .classic
            ZStack {
                LinearGradient(
                    colors: [Color(hex: theme.startHex), Color(hex: theme.endHex)],
                    startPoint: .topLeading,
                    endPoint: .bottomTrailing
                )
                Text(displayBody)
                    .font(font.swiftFont)
                    .foregroundColor(theme.isLightInk ? .white : Color(hex: 0x1C1F26))
                    .multilineTextAlignment(.center)
                    .lineLimit(isExpanded ? nil : 5)
                    .padding(.horizontal, 20)
                    .padding(.vertical, 24)
            }
            .frame(minHeight: 190)
            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        } else {
            Text(displayBody)
                .font(.system(size: 15.5))
                .lineSpacing(4)
                .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                .lineLimit(isExpanded ? nil : 4)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
    }

    private var readMoreAndTranslateRow: some View {
        VStack(alignment: .leading, spacing: 3) {
            HStack(spacing: 14) {
                if isLongBody {
                    Button(action: onToggleReadMore) {
                        Text(isExpanded ? "Read less" : "Read more")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundColor(TelefamPalette.crimson)
                            .padding(.vertical, 4)
                    }
                    .buttonStyle(.plain)
                }

                Button(action: onTranslateClick) {
                    HStack(spacing: 5) {
                        if translation?.isTranslating == true {
                            ProgressView()
                                .scaleEffect(0.7)
                                .tint(TelefamPalette.crimson)
                            Text("Translating...")
                                .font(.system(size: 12.5))
                                .foregroundColor(TelefamPalette.textMuted(colorScheme))
                        } else {
                            TelefamIosLanguagesGlyph(
                                color: hasTranslated ? TelefamPalette.crimson : TelefamPalette.textMuted(colorScheme),
                                size: 14
                            )
                            Text(hasTranslated ? "See original" : "Translate")
                                .font(.system(size: 12.5, weight: .semibold))
                                .foregroundColor(hasTranslated ? TelefamPalette.crimson : TelefamPalette.textMuted(colorScheme))
                        }
                    }
                    .padding(.vertical, 4)
                }
                .disabled(translation?.isTranslating == true)
                .buttonStyle(.plain)
            }

            if let err = translation?.errorMessage, !err.isEmpty {
                Text(err)
                    .font(.system(size: 11.5))
                    .foregroundColor(.red)
            }
        }
    }

    @ViewBuilder
    private var photosSection: some View {
        let count = item.photoUrls.count
        if count == 1, let firstUrl = item.photoUrls.first {
            let dim = item.photoSizes.first { $0.url == firstUrl } ?? item.photoSizes.first
            let w = (dim?.width ?? 0) > 0 ? dim!.width : item.width
            let h = (dim?.height ?? 0) > 0 ? dim!.height : item.height
            let ratio: CGFloat = {
                if w > 0 && h > 0 {
                    return computeTelefamAdaptiveAspectRatio(width: w, height: h)
                }
                return measuredRatio ?? 1.35
            }()

            TelefamIosRemoteImage(
                urlString: store.authorizedURLString(firstUrl),
                bearerToken: store.bearerToken,
                deviceFingerprint: store.deviceFingerprint,
                fallbackInitials: "",
                contentMode: .fill,
                onImageLoaded: { sz in
                    if w <= 0 || h <= 0, sz.width > 0, sz.height > 0 {
                        measuredRatio = min(2.15, max(0.65, sz.width / sz.height))
                    }
                }
            )
            .frame(maxWidth: .infinity)
            .aspectRatio(ratio, contentMode: .fit)
            .frame(maxHeight: 520)
            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
            .background(TelefamPalette.surfaceVariant(colorScheme))
            .contentShape(Rectangle())
            .onTapGesture { onOpenPhotoAt(0) }
        } else if count == 2 {
            HStack(spacing: 6) {
                ForEach(0..<2, id: \.self) { idx in
                    TelefamIosRemoteImage(
                        urlString: store.authorizedURLString(item.photoUrls[idx]),
                        bearerToken: store.bearerToken,
                        deviceFingerprint: store.deviceFingerprint,
                        fallbackInitials: "",
                        contentMode: .fill
                    )
                    .frame(maxWidth: .infinity)
                    .aspectRatio(0.95, contentMode: .fit)
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .onTapGesture { onOpenPhotoAt(idx) }
                }
            }
        } else if count == 3 {
            HStack(spacing: 6) {
                TelefamIosRemoteImage(
                    urlString: store.authorizedURLString(item.photoUrls[0]),
                    bearerToken: store.bearerToken,
                    deviceFingerprint: store.deviceFingerprint,
                    fallbackInitials: "",
                    contentMode: .fill
                )
                .frame(maxWidth: .infinity, maxHeight: 240)
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                .onTapGesture { onOpenPhotoAt(0) }

                VStack(spacing: 6) {
                    TelefamIosRemoteImage(
                        urlString: store.authorizedURLString(item.photoUrls[1]),
                        bearerToken: store.bearerToken,
                        deviceFingerprint: store.deviceFingerprint,
                        fallbackInitials: "",
                        contentMode: .fill
                    )
                    .frame(maxWidth: .infinity, maxHeight: 117)
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .onTapGesture { onOpenPhotoAt(1) }

                    TelefamIosRemoteImage(
                        urlString: store.authorizedURLString(item.photoUrls[2]),
                        bearerToken: store.bearerToken,
                        deviceFingerprint: store.deviceFingerprint,
                        fallbackInitials: "",
                        contentMode: .fill
                    )
                    .frame(maxWidth: .infinity, maxHeight: 117)
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .onTapGesture { onOpenPhotoAt(2) }
                }
                .frame(maxWidth: .infinity)
            }
            .frame(height: 240)
        } else {
            // > 3 photos: 4-column thumbnail strip with "+N" overlay on tile 4
            HStack(spacing: 6) {
                ForEach(0..<4, id: \.self) { idx in
                    ZStack {
                        TelefamIosRemoteImage(
                            urlString: store.authorizedURLString(item.photoUrls[idx]),
                            bearerToken: store.bearerToken,
                            deviceFingerprint: store.deviceFingerprint,
                            fallbackInitials: "",
                            contentMode: .fill
                        )
                        if idx == 3 && count > 4 {
                            Color.black.opacity(0.56)
                            Text("+\(count - 4)")
                                .font(.system(size: 18, weight: .bold))
                                .foregroundColor(.white)
                        }
                    }
                    .frame(maxWidth: .infinity)
                    .aspectRatio(0.92, contentMode: .fit)
                    .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                    .onTapGesture { onOpenPhotoAt(idx) }
                }
            }
        }
    }

    private var footerActionsRow: some View {
        HStack {
            footerActionButton(
                count: item.likesCount,
                active: item.isLiked,
                activeColor: Color(red: 0.90, green: 0.22, blue: 0.27),
                action: onLikeClick
            ) { tint in
                Image(systemName: item.isLiked ? "heart.fill" : "heart")
                    .font(.system(size: 18, weight: .medium))
                    .foregroundColor(tint)
            }

            Spacer()

            footerActionButton(
                count: item.commentsCount,
                active: false,
                activeColor: TelefamPalette.textPrimary(colorScheme),
                action: onCommentClick
            ) { tint in
                Image(systemName: "bubble.right")
                    .font(.system(size: 17.5, weight: .medium))
                    .foregroundColor(tint)
            }

            Spacer()

            footerActionButton(
                count: item.sharesCount,
                active: item.isReposted,
                activeColor: TelefamPalette.crimson,
                action: onShareClick
            ) { tint in
                TelefamIosShareForwardGlyph(color: tint, size: 19)
            }

            Spacer()

            footerActionButton(
                count: item.favouritesCount,
                active: item.isFavourited,
                activeColor: TelefamPalette.crimson,
                action: onBookmarkClick
            ) { tint in
                Image(systemName: item.isFavourited ? "bookmark.fill" : "bookmark")
                    .font(.system(size: 17.5, weight: .medium))
                    .foregroundColor(tint)
            }
        }
        .padding(.top, 2)
    }

    private func footerActionButton<Icon: View>(
        count: Int64,
        active: Bool,
        activeColor: Color,
        action: @escaping () -> Void,
        @ViewBuilder icon: (Color) -> Icon
    ) -> some View {
        let tint = active ? activeColor : TelefamPalette.textMuted(colorScheme)
        return Button(action: action) {
            HStack(spacing: 6) {
                icon(tint)
                Text(formatTelefamCompactCount(count))
                    .font(.system(size: 13.5, weight: .medium))
                    .foregroundColor(tint)
            }
            .padding(.horizontal, 6)
            .frame(minHeight: 44)
        }
        .buttonStyle(.plain)
    }
}

private struct HomeSkeletonCard: View {
    @Environment(\.colorScheme) private var colorScheme
    let withMedia: Bool
    @State private var shimmerOpacity: Double = 0.35

    var body: some View {
        let shimmer = TelefamPalette.surfaceVariant(colorScheme).opacity(shimmerOpacity)
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 10) {
                Circle().fill(shimmer).frame(width: 44, height: 44)
                VStack(alignment: .leading, spacing: 6) {
                    RoundedRectangle(cornerRadius: 6).fill(shimmer).frame(width: 130, height: 14)
                    RoundedRectangle(cornerRadius: 6).fill(shimmer).frame(width: 90, height: 11)
                }
                Spacer()
            }
            RoundedRectangle(cornerRadius: 6).fill(shimmer).frame(maxWidth: .infinity).frame(height: 14)
            RoundedRectangle(cornerRadius: 6).fill(shimmer).frame(width: 210, height: 14)
            if withMedia {
                RoundedRectangle(cornerRadius: 14).fill(shimmer).frame(maxWidth: .infinity).frame(height: 190)
            }
        }
        .padding(14)
        .background(TelefamPalette.surface(colorScheme))
        .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 18, style: .continuous)
                .stroke(TelefamPalette.border(colorScheme), lineWidth: 1)
        )
        .onAppear {
            withAnimation(.easeInOut(duration: 0.85).repeatForever(autoreverses: true)) {
                shimmerOpacity = 0.75
            }
        }
    }
}
