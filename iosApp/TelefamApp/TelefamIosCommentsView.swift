import PhotosUI
import SwiftUI
import UIKit

private let iosCmtCrimson = Color(red: 0.839, green: 0.098, blue: 0.129)
private let iosCmtGold = Color(red: 1.0, green: 0.847, blue: 0.290)

// MARK: - Lucide-style Canvas Vectors + Reusable Network Error View

enum IosCommentSvgKind {
    case chevronLeft
    case chatSmile
    case closeX
    case heart
    case heartFilled
    case moreDots
    case imagePhoto
    case stickerSmile
    case star
    case sendPlane
    case plus
    case copy
    case pencil
    case trash
    case pin
    case flag
    case translate
    case wifiOff
    case refresh
    case chevronDown
    case chevronUp
}

struct IosCommentLucideIcon: View {
    let kind: IosCommentSvgKind
    let color: Color
    var size: CGFloat = 18

    var body: some View {
        Canvas { ctx, sz in
            let w = sz.width
            let h = sz.height
            let lw = max(1.4, w * 0.09)
            let style = StrokeStyle(lineWidth: lw, lineCap: .round, lineJoin: .round)

            switch kind {
            case .chevronLeft:
                var p = Path()
                p.move(to: CGPoint(x: w * 0.62, y: h * 0.22))
                p.addLine(to: CGPoint(x: w * 0.34, y: h * 0.50))
                p.addLine(to: CGPoint(x: w * 0.62, y: h * 0.78))
                ctx.stroke(p, with: .color(color), style: style)

            case .chevronDown:
                var p = Path()
                p.move(to: CGPoint(x: w * 0.24, y: h * 0.38))
                p.addLine(to: CGPoint(x: w * 0.50, y: h * 0.64))
                p.addLine(to: CGPoint(x: w * 0.76, y: h * 0.38))
                ctx.stroke(p, with: .color(color), style: style)

            case .chevronUp:
                var p = Path()
                p.move(to: CGPoint(x: w * 0.24, y: h * 0.62))
                p.addLine(to: CGPoint(x: w * 0.50, y: h * 0.36))
                p.addLine(to: CGPoint(x: w * 0.76, y: h * 0.62))
                ctx.stroke(p, with: .color(color), style: style)

            case .closeX:
                var p1 = Path()
                p1.move(to: CGPoint(x: w * 0.24, y: h * 0.24))
                p1.addLine(to: CGPoint(x: w * 0.76, y: h * 0.76))
                var p2 = Path()
                p2.move(to: CGPoint(x: w * 0.76, y: h * 0.24))
                p2.addLine(to: CGPoint(x: w * 0.24, y: h * 0.76))
                ctx.stroke(p1, with: .color(color), style: style)
                ctx.stroke(p2, with: .color(color), style: style)

            case .chatSmile:
                var p = Path()
                p.move(to: CGPoint(x: w * 0.14, y: h * 0.50))
                p.addCurve(to: CGPoint(x: w * 0.86, y: h * 0.50), control1: CGPoint(x: w * 0.14, y: h * 0.20), control2: CGPoint(x: w * 0.86, y: h * 0.20))
                p.addCurve(to: CGPoint(x: w * 0.32, y: h * 0.78), control1: CGPoint(x: w * 0.86, y: h * 0.78), control2: CGPoint(x: w * 0.44, y: h * 0.82))
                p.addLine(to: CGPoint(x: w * 0.16, y: h * 0.86))
                p.addLine(to: CGPoint(x: w * 0.22, y: h * 0.68))
                p.closeSubpath()
                ctx.stroke(p, with: .color(color), style: style)
                ctx.fill(Path(ellipseIn: CGRect(x: w * 0.34, y: h * 0.40, width: w * 0.08, height: h * 0.08)), with: .color(color))
                ctx.fill(Path(ellipseIn: CGRect(x: w * 0.58, y: h * 0.40, width: w * 0.08, height: h * 0.08)), with: .color(color))
                var sm = Path()
                sm.move(to: CGPoint(x: w * 0.38, y: h * 0.58))
                sm.addCurve(to: CGPoint(x: w * 0.62, y: h * 0.58), control1: CGPoint(x: w * 0.45, y: h * 0.65), control2: CGPoint(x: w * 0.55, y: h * 0.65))
                ctx.stroke(sm, with: .color(color), style: style)

            case .heart, .heartFilled:
                var p = Path()
                p.move(to: CGPoint(x: w * 0.50, y: h * 0.84))
                p.addCurve(to: CGPoint(x: w * 0.18, y: h * 0.27), control1: CGPoint(x: w * 0.18, y: h * 0.62), control2: CGPoint(x: w * 0.10, y: h * 0.42))
                p.addCurve(to: CGPoint(x: w * 0.50, y: h * 0.30), control1: CGPoint(x: w * 0.25, y: h * 0.14), control2: CGPoint(x: w * 0.43, y: h * 0.16))
                p.addCurve(to: CGPoint(x: w * 0.82, y: h * 0.27), control1: CGPoint(x: w * 0.57, y: h * 0.16), control2: CGPoint(x: w * 0.75, y: h * 0.14))
                p.addCurve(to: CGPoint(x: w * 0.50, y: h * 0.84), control1: CGPoint(x: w * 0.90, y: h * 0.42), control2: CGPoint(x: w * 0.82, y: h * 0.62))
                p.closeSubpath()
                if kind == .heartFilled {
                    ctx.fill(p, with: .color(color))
                } else {
                    ctx.stroke(p, with: .color(color), style: style)
                }

            case .moreDots:
                let r = w * 0.075
                for cx in [0.22, 0.50, 0.78] {
                    ctx.fill(Path(ellipseIn: CGRect(x: w * cx - r, y: h * 0.50 - r, width: r * 2, height: r * 2)), with: .color(color))
                }

            case .imagePhoto:
                ctx.stroke(Path(roundedRect: CGRect(x: w * 0.14, y: h * 0.16, width: w * 0.72, height: h * 0.68), cornerRadius: w * 0.12), with: .color(color), style: style)
                ctx.fill(Path(ellipseIn: CGRect(x: w * 0.29, y: h * 0.30, width: w * 0.12, height: h * 0.12)), with: .color(color))
                var hill = Path()
                hill.move(to: CGPoint(x: w * 0.20, y: h * 0.74))
                hill.addLine(to: CGPoint(x: w * 0.44, y: h * 0.48))
                hill.addLine(to: CGPoint(x: w * 0.60, y: h * 0.64))
                hill.addLine(to: CGPoint(x: w * 0.70, y: h * 0.54))
                hill.addLine(to: CGPoint(x: w * 0.82, y: h * 0.74))
                ctx.stroke(hill, with: .color(color), style: style)

            case .stickerSmile:
                ctx.stroke(Path(ellipseIn: CGRect(x: w * 0.14, y: h * 0.14, width: w * 0.72, height: h * 0.72)), with: .color(color), style: style)
                ctx.fill(Path(ellipseIn: CGRect(x: w * 0.34, y: h * 0.37, width: w * 0.09, height: h * 0.09)), with: .color(color))
                ctx.fill(Path(ellipseIn: CGRect(x: w * 0.57, y: h * 0.37, width: w * 0.09, height: h * 0.09)), with: .color(color))
                var sm = Path()
                sm.move(to: CGPoint(x: w * 0.35, y: h * 0.58))
                sm.addCurve(to: CGPoint(x: w * 0.65, y: h * 0.58), control1: CGPoint(x: w * 0.44, y: h * 0.68), control2: CGPoint(x: w * 0.56, y: h * 0.68))
                ctx.stroke(sm, with: .color(color), style: style)

            case .star:
                let cx = w * 0.5
                let cy = h * 0.5
                let outer = w * 0.42
                let inner = w * 0.19
                var p = Path()
                for i in 0..<10 {
                    let a = (-.pi / 2.0) + Double(i) * (.pi / 5.0)
                    let rad = (i % 2 == 0) ? outer : inner
                    let pt = CGPoint(x: cx + CGFloat(cos(a)) * rad, y: cy + CGFloat(sin(a)) * rad)
                    if i == 0 { p.move(to: pt) } else { p.addLine(to: pt) }
                }
                p.closeSubpath()
                ctx.fill(p, with: .color(color))

            case .sendPlane:
                var p = Path()
                p.move(to: CGPoint(x: w * 0.16, y: h * 0.48))
                p.addLine(to: CGPoint(x: w * 0.86, y: h * 0.16))
                p.addLine(to: CGPoint(x: w * 0.62, y: h * 0.86))
                p.addLine(to: CGPoint(x: w * 0.46, y: h * 0.56))
                p.closeSubpath()
                ctx.fill(p, with: .color(color))

            case .plus:
                var p1 = Path()
                p1.move(to: CGPoint(x: w * 0.24, y: h * 0.50))
                p1.addLine(to: CGPoint(x: w * 0.76, y: h * 0.50))
                var p2 = Path()
                p2.move(to: CGPoint(x: w * 0.50, y: h * 0.24))
                p2.addLine(to: CGPoint(x: w * 0.50, y: h * 0.76))
                ctx.stroke(p1, with: .color(color), style: style)
                ctx.stroke(p2, with: .color(color), style: style)

            case .wifiOff:
                var arc = Path()
                arc.move(to: CGPoint(x: w * 0.18, y: h * 0.40))
                arc.addCurve(to: CGPoint(x: w * 0.82, y: h * 0.40), control1: CGPoint(x: w * 0.38, y: h * 0.22), control2: CGPoint(x: w * 0.62, y: h * 0.22))
                ctx.stroke(arc, with: .color(color), style: style)
                ctx.fill(Path(ellipseIn: CGRect(x: w * 0.44, y: h * 0.66, width: w * 0.12, height: h * 0.12)), with: .color(color))
                var slash = Path()
                slash.move(to: CGPoint(x: w * 0.18, y: h * 0.18))
                slash.addLine(to: CGPoint(x: w * 0.82, y: h * 0.82))
                ctx.stroke(slash, with: .color(color), style: style)

            case .refresh:
                ctx.stroke(Path(ellipseIn: CGRect(x: w * 0.20, y: h * 0.20, width: w * 0.60, height: h * 0.60)), with: .color(color), style: style)

            case .copy, .pencil, .trash, .pin, .flag, .translate:
                ctx.stroke(Path(ellipseIn: CGRect(x: w * 0.20, y: h * 0.20, width: w * 0.60, height: h * 0.60)), with: .color(color), style: style)
            }
        }
        .frame(width: size, height: size)
    }
}

struct TelefamIosNetworkErrorView: View {
    @Environment(\.colorScheme) private var colorScheme
    let message: String
    let onRetry: () -> Void

    var body: some View {
        VStack(spacing: 14) {
            ZStack {
                Circle()
                    .fill(iosCmtCrimson.opacity(0.14))
                    .frame(width: 64, height: 64)
                IosCommentLucideIcon(kind: .wifiOff, color: iosCmtCrimson, size: 28)
            }
            Text("No Internet Connection")
                .font(.system(size: 16.5, weight: .bold))
                .foregroundColor(TelefamPalette.textPrimary(colorScheme))
            Text(message)
                .font(.system(size: 13.5))
                .foregroundColor(TelefamPalette.textMuted(colorScheme))
                .multilineTextAlignment(.center)
                .padding(.horizontal, 28)
            Button(action: onRetry) {
                HStack(spacing: 6) {
                    Image(systemName: "arrow.clockwise")
                        .font(.system(size: 13.5, weight: .bold))
                    Text("Retry")
                        .font(.system(size: 14.5, weight: .semibold))
                }
                .foregroundColor(.white)
                .padding(.horizontal, 22)
                .frame(height: 44)
                .background(iosCmtCrimson)
                .clipShape(Capsule())
            }
        }
        .padding(24)
    }
}

// MARK: - Main Comments Sheet View

struct TelefamIosCommentsOverlayView: View {
    @Environment(\.colorScheme) private var colorScheme
    @ObservedObject var commentsStore: TelefamIosCommentsStore
    @ObservedObject var chatStore: TelefamIosChatStore
    @ObservedObject var starsStore: TelefamIosStarsStore
    var handleStarsModalInline: Bool = false
    var onOpenProfile: (String) -> Void

    @State private var selectedPhotoItem: PhotosPickerItem? = nil

    private var sheetBg: Color {
        colorScheme == .dark ? Color(red: 0.039, green: 0.035, blue: 0.039) : Color(red: 0.992, green: 0.984, blue: 0.984)
    }
    private var surfaceInputBg: Color {
        colorScheme == .dark ? Color(red: 0.094, green: 0.082, blue: 0.090) : Color(red: 0.957, green: 0.945, blue: 0.949)
    }
    private var borderCrimson: Color {
        iosCmtCrimson.opacity(colorScheme == .dark ? 0.52 : 0.35)
    }
    private var primaryText: Color {
        colorScheme == .dark ? .white : Color(red: 0.078, green: 0.086, blue: 0.098)
    }
    private var secondaryText: Color {
        colorScheme == .dark ? Color(white: 0.65) : Color(white: 0.42)
    }

    private var topLevelComments: [TelefamIosFeedComment] {
        commentsStore.comments.filter { $0.parentCommentId.isEmpty }
    }

    private var repliesByParent: [String: [TelefamIosFeedComment]] {
        Dictionary(grouping: commentsStore.comments.filter { !$0.parentCommentId.isEmpty }) { $0.parentCommentId }
    }

    var body: some View {
        ZStack(alignment: .bottom) {
            Color.black.opacity(0.45)
                .ignoresSafeArea()
                .onTapGesture { commentsStore.close() }

            VStack(spacing: 0) {
                headerBar
                Rectangle().fill(borderCrimson).frame(height: 0.8)
                bodyContent
                Rectangle().fill(borderCrimson).frame(height: 0.8)
                dockedComposer
            }
            .frame(maxWidth: .infinity)
            .frame(maxHeight: UIScreen.main.bounds.height * 0.86)
            .background(sheetBg)
            .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 24, style: .continuous)
                    .stroke(borderCrimson, lineWidth: 1)
            )
            .ignoresSafeArea(edges: .bottom)

            if let toast = commentsStore.toastMessage {
                Text(toast)
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundColor(.white)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 8)
                    .background(Color.black.opacity(0.84))
                    .clipShape(Capsule())
                    .padding(.bottom, 90)
                    .onAppear {
                        DispatchQueue.main.asyncAfter(deadline: .now() + 2.0) {
                            if commentsStore.toastMessage == toast { commentsStore.toastMessage = nil }
                        }
                    }
            }
        }
        .sheet(isPresented: $commentsStore.showStickerSheet) {
            GiflyMediaPickerSheet(
                chatStore: chatStore,
                accentColor: iosCmtCrimson,
                actionLabel: "Attach"
            ) { item, mediaType in
                commentsStore.attachGiflyMedia(item, mediaType: mediaType)
            }
        }
        .fullScreenCover(
            isPresented: Binding(
                get: { commentsStore.fullScreenMediaUrl != nil },
                set: { if !$0 { commentsStore.fullScreenMediaUrl = nil } }
            )
        ) {
            if let urlStr = commentsStore.fullScreenMediaUrl {
                IosCommentFullScreenMediaView(
                    urlOrPath: urlStr,
                    isTransparent: commentsStore.fullScreenMediaTransparent,
                    onClose: { commentsStore.fullScreenMediaUrl = nil }
                )
            }
        }
        .fullScreenCover(
            isPresented: Binding(
                get: { handleStarsModalInline && starsStore.currentRoute != nil },
                set: { if !$0 { starsStore.closeAll() } }
            )
        ) {
            TelefamIosStarsModalHost(
                starsStore: starsStore,
                chatStore: chatStore,
                onOpenSenderProfile: { uid in
                    starsStore.closeAll()
                    commentsStore.close()
                    onOpenProfile(uid)
                }
            )
        }
        .confirmationDialog(
            "Report comment",
            isPresented: Binding(
                get: { commentsStore.reportTargetComment != nil },
                set: { if !$0 { commentsStore.reportTargetComment = nil } }
            ),
            titleVisibility: .visible
        ) {
            if let target = commentsStore.reportTargetComment {
                ForEach(["Spam", "Harassment", "Hate speech", "Inappropriate media", "Scam"], id: \.self) { reason in
                    Button(reason, role: .destructive) {
                        commentsStore.submitReport(target, reason: reason)
                    }
                }
                Button("Cancel", role: .cancel) { commentsStore.reportTargetComment = nil }
            }
        }
        .onChange(of: selectedPhotoItem) { newItem in
            guard let item = newItem else { return }
            selectedPhotoItem = nil
            Task {
                if let data = try? await item.loadTransferable(type: Data.self) {
                    commentsStore.preparePhotoData(data, asSticker: false)
                }
            }
        }
    }

    private var headerBar: some View {
        HStack(spacing: 12) {
            Button { commentsStore.close() } label: {
                IosCommentLucideIcon(kind: .chevronLeft, color: primaryText, size: 19)
                    .frame(width: 36, height: 36)
                    .background(surfaceInputBg)
                    .clipShape(Circle())
            }

            IosCommentLucideIcon(kind: .chatSmile, color: primaryText, size: 24)

            VStack(alignment: .leading, spacing: 2) {
                Text("Comments")
                    .font(.system(size: 18, weight: .bold))
                    .foregroundColor(primaryText)
                HStack(spacing: 5) {
                    Text("\(formatTelefamCompactCount(commentsStore.totalComments)) comments")
                        .font(.system(size: 12))
                        .foregroundColor(secondaryText)
                    Circle().fill(iosCmtCrimson).frame(width: 6, height: 6)
                    if commentsStore.isOfflineCacheOnly {
                        Text("Offline")
                            .font(.system(size: 11, weight: .semibold))
                            .foregroundColor(iosCmtCrimson)
                    }
                }
            }

            Spacer()

            Button { commentsStore.close() } label: {
                IosCommentLucideIcon(kind: .closeX, color: iosCmtCrimson, size: 15)
                    .frame(width: 36, height: 36)
                    .background(iosCmtCrimson.opacity(0.20))
                    .clipShape(Circle())
                    .overlay(Circle().stroke(iosCmtCrimson.opacity(0.45), lineWidth: 1))
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 13)
    }

    @ViewBuilder
    private var bodyContent: some View {
        if commentsStore.networkUnreachable && topLevelComments.isEmpty {
            Spacer()
            TelefamIosNetworkErrorView(
                message: commentsStore.errorMessage ?? "Unable to connect to Telefam",
                onRetry: { commentsStore.retry() }
            )
            Spacer()
        } else if commentsStore.isLoading && topLevelComments.isEmpty {
            Spacer()
            ProgressView().tint(iosCmtCrimson)
            Spacer()
        } else if topLevelComments.isEmpty {
            Spacer()
            VStack(spacing: 8) {
                IosCommentLucideIcon(kind: .chatSmile, color: secondaryText, size: 34)
                Text("No comments yet")
                    .font(.system(size: 14.5, weight: .medium))
                    .foregroundColor(secondaryText)
            }
            Spacer()
        } else {
            let postIsOwner = commentsStore.activePost?.isOwner ?? false
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 14) {
                    ForEach(topLevelComments) { parent in
                        let children = repliesByParent[parent.commentId] ?? []
                        let isHidden = commentsStore.hiddenReplyThreadIds.contains(parent.commentId)
                        let isExpanded = commentsStore.expandedReplyThreadIds.contains(parent.commentId)
                        let visibleChildren = isHidden ? [] : (isExpanded ? children : Array(children.prefix(1)))
                        let totalReplies = max(parent.repliesCount, Int64(children.count))
                        let remaining = max(0, totalReplies - Int64(visibleChildren.count))

                        VStack(alignment: .leading, spacing: 10) {
                            IosCommentItemRow(
                                comment: parent,
                                postIsOwner: postIsOwner,
                                isNested: false,
                                showLineDown: !visibleChildren.isEmpty || (!isHidden && totalReplies > 0),
                                isTranslating: commentsStore.translatingCommentIds.contains(parent.commentId),
                                showOriginal: commentsStore.showingOriginalIds.contains(parent.commentId),
                                primaryText: primaryText,
                                secondaryText: secondaryText,
                                onReply: { commentsStore.replyingToComment = parent; commentsStore.editingComment = nil },
                                onLike: { commentsStore.toggleLike(parent) },
                                onFollow: { commentsStore.toggleFollowAuthor(parent) },
                                onPin: { commentsStore.togglePin(parent) },
                                onEdit: {
                                    commentsStore.editingComment = parent
                                    commentsStore.replyingToComment = nil
                                    commentsStore.composerText = parent.text
                                },
                                onDelete: { commentsStore.deleteComment(parent) },
                                onReport: { commentsStore.reportTargetComment = parent },
                                onTranslate: { commentsStore.toggleTranslate(parent) },
                                onOpenProfile: {
                                    commentsStore.close()
                                    onOpenProfile(parent.authorUserId)
                                },
                                onOpenMedia: { url, trans in
                                    commentsStore.fullScreenMediaUrl = url
                                    commentsStore.fullScreenMediaTransparent = trans
                                }
                            )

                            ForEach(visibleChildren) { rep in
                                IosCommentItemRow(
                                    comment: rep,
                                    postIsOwner: postIsOwner,
                                    isNested: true,
                                    showLineDown: false,
                                    isTranslating: commentsStore.translatingCommentIds.contains(rep.commentId),
                                    showOriginal: commentsStore.showingOriginalIds.contains(rep.commentId),
                                    primaryText: primaryText,
                                    secondaryText: secondaryText,
                                    onReply: { commentsStore.replyingToComment = parent; commentsStore.editingComment = nil },
                                    onLike: { commentsStore.toggleLike(rep) },
                                    onFollow: { commentsStore.toggleFollowAuthor(rep) },
                                    onPin: {},
                                    onEdit: {
                                        commentsStore.editingComment = rep
                                        commentsStore.replyingToComment = nil
                                        commentsStore.composerText = rep.text
                                    },
                                    onDelete: { commentsStore.deleteComment(rep) },
                                    onReport: { commentsStore.reportTargetComment = rep },
                                    onTranslate: { commentsStore.toggleTranslate(rep) },
                                    onOpenProfile: {
                                        commentsStore.close()
                                        onOpenProfile(rep.authorUserId)
                                    },
                                    onOpenMedia: { url, trans in
                                        commentsStore.fullScreenMediaUrl = url
                                        commentsStore.fullScreenMediaTransparent = trans
                                    }
                                )
                            }

                            let isLoadingReps = commentsStore.loadingReplyParentIds.contains(parent.commentId)
                            let hasMoreReps = commentsStore.hasMoreRepliesByParent[parent.commentId] ?? false
                            if totalReplies > 0 || !children.isEmpty {
                                HStack(spacing: 10) {
                                    if isLoadingReps {
                                        ProgressView().scaleEffect(0.75).tint(iosCmtCrimson)
                                        Text("Loading replies...")
                                            .font(.system(size: 11.5))
                                            .foregroundColor(secondaryText)
                                    } else if isHidden || remaining > 0 || hasMoreReps {
                                        let showCount = isHidden ? totalReplies : max(1, remaining)
                                        let word = (visibleChildren.isEmpty || isHidden) ? (showCount == 1 ? "reply" : "replies") : (showCount == 1 ? "more reply" : "more replies")
                                        Button { commentsStore.loadMoreReplies(parentCommentId: parent.commentId) } label: {
                                            HStack(spacing: 4) {
                                                Text("View \(showCount) \(word)")
                                                    .font(.system(size: 11.5, weight: .semibold))
                                                    .foregroundColor(iosCmtCrimson)
                                                IosCommentLucideIcon(kind: .chevronDown, color: iosCmtCrimson, size: 12)
                                            }
                                            .padding(.horizontal, 10)
                                            .padding(.vertical, 4)
                                            .background(iosCmtCrimson.opacity(0.14))
                                            .clipShape(Capsule())
                                            .overlay(Capsule().stroke(iosCmtCrimson.opacity(0.45), lineWidth: 0.8))
                                        }
                                    }
                                    if !isHidden && isExpanded && !children.isEmpty {
                                        Button { commentsStore.hideReplies(parentCommentId: parent.commentId) } label: {
                                            HStack(spacing: 3) {
                                                Text("Hide")
                                                    .font(.system(size: 11.5))
                                                    .foregroundColor(secondaryText)
                                                IosCommentLucideIcon(kind: .chevronUp, color: secondaryText, size: 12)
                                            }
                                        }
                                    }
                                }
                                .padding(.leading, 50)
                            }
                        }
                        .onAppear {
                            if parent.commentId == topLevelComments.last?.commentId {
                                commentsStore.loadMoreIfNeeded()
                            }
                        }
                    }

                    if commentsStore.isLoadingMore {
                        HStack {
                            Spacer()
                            ProgressView().tint(iosCmtCrimson)
                            Spacer()
                        }
                        .padding(.vertical, 8)
                    }
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 12)
            }
        }
    }

    private var dockedComposer: some View {
        VStack(spacing: 8) {
            if let edit = commentsStore.editingComment {
                HStack {
                    Text("Editing comment")
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundColor(iosCmtCrimson)
                    Spacer()
                    Button("Cancel") {
                        commentsStore.editingComment = nil
                        commentsStore.composerText = ""
                    }
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(secondaryText)
                }
            } else if let reply = commentsStore.replyingToComment {
                HStack {
                    Text("Replying to @\(reply.authorUsername)")
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundColor(iosCmtCrimson)
                    Spacer()
                    Button("Cancel") { commentsStore.replyingToComment = nil }
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundColor(secondaryText)
                }
            }

            if let p = commentsStore.pendingMedia {
                HStack(spacing: 10) {
                    ZStack {
                        if p.isPreparing {
                            ProgressView().tint(iosCmtCrimson)
                        } else if !p.localFilePath.isEmpty, let uiImg = UIImage(contentsOfFile: p.localFilePath) {
                            Image(uiImage: uiImg)
                                .resizable()
                                .scaledToFit()
                        } else {
                            TelefamIosAnimatedMediaView(urlString: p.mediaUrl)
                        }
                    }
                    .frame(width: 52, height: 52)
                    .background(p.transparentBg ? Color.clear : surfaceInputBg)
                    .clipShape(RoundedRectangle(cornerRadius: 10))

                    VStack(alignment: .leading, spacing: 4) {
                        Text(p.isPreparing ? "Processing media..." : (p.transparentBg ? "Transparent Sticker" : "Photo attached"))
                            .font(.system(size: 12.5, weight: .semibold))
                            .foregroundColor(primaryText)
                        if p.canToggleStickerCutout && !p.isPreparing {
                            Button { commentsStore.toggleStickerCutoutMode() } label: {
                                Text(p.transparentBg ? "Sticker Cutout ✓" : "Convert to Sticker")
                                    .font(.system(size: 11, weight: .semibold))
                                    .foregroundColor(iosCmtCrimson)
                                    .padding(.horizontal, 8)
                                    .padding(.vertical, 3)
                                    .background(p.transparentBg ? iosCmtCrimson.opacity(0.16) : Color.clear)
                                    .clipShape(Capsule())
                                    .overlay(Capsule().stroke(iosCmtCrimson.opacity(0.5), lineWidth: 0.9))
                            }
                        }
                    }

                    Spacer()

                    Button { commentsStore.pendingMedia = nil } label: {
                        IosCommentLucideIcon(kind: .closeX, color: iosCmtCrimson, size: 13)
                            .frame(width: 28, height: 28)
                            .background(iosCmtCrimson.opacity(0.16))
                            .clipShape(Circle())
                    }
                }
                .padding(8)
                .background(surfaceInputBg)
                .clipShape(RoundedRectangle(cornerRadius: 12))
            }

            if !commentsStore.canComment {
                Text("Comments are limited on this post")
                    .font(.system(size: 13))
                    .foregroundColor(secondaryText)
                    .frame(maxWidth: .infinity)
                    .frame(height: 42)
                    .background(surfaceInputBg)
                    .clipShape(Capsule())
                    .overlay(Capsule().stroke(borderCrimson, lineWidth: 0.9))
            } else {
                HStack(spacing: 8) {
                    PhotosPicker(selection: $selectedPhotoItem, matching: .images) {
                        IosCommentLucideIcon(kind: .imagePhoto, color: secondaryText, size: 19)
                            .frame(width: 38, height: 38)
                            .background(surfaceInputBg)
                            .clipShape(RoundedRectangle(cornerRadius: 10))
                            .overlay(RoundedRectangle(cornerRadius: 10).stroke(borderCrimson, lineWidth: 0.9))
                    }

                    Button { commentsStore.showStickerSheet = true } label: {
                        IosCommentLucideIcon(kind: .stickerSmile, color: secondaryText, size: 19)
                            .frame(width: 38, height: 38)
                            .background(surfaceInputBg)
                            .clipShape(RoundedRectangle(cornerRadius: 10))
                            .overlay(RoundedRectangle(cornerRadius: 10).stroke(borderCrimson, lineWidth: 0.9))
                    }

                    HStack(spacing: 6) {
                        TextField(
                            commentsStore.pendingMedia != nil ? "Add a caption..." : "Add a comment...",
                            text: $commentsStore.composerText
                        )
                        .font(.system(size: 14))
                        .foregroundColor(primaryText)

                        Button { commentsStore.openStarGiftFlow() } label: {
                            IosCommentLucideIcon(kind: .star, color: iosCmtGold, size: 20)
                                .frame(width: 30, height: 30)
                        }
                    }
                    .padding(.horizontal, 14)
                    .frame(height: 42)
                    .background(surfaceInputBg)
                    .clipShape(Capsule())
                    .overlay(Capsule().stroke(borderCrimson, lineWidth: 0.9))

                    let canSend = !commentsStore.composerText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || (commentsStore.pendingMedia != nil && commentsStore.pendingMedia?.isPreparing == false)
                    Button {
                        if canSend { commentsStore.submitComposer() }
                    } label: {
                        IosCommentLucideIcon(kind: .sendPlane, color: .white, size: 18)
                            .frame(width: 42, height: 42)
                            .background(canSend ? iosCmtCrimson : iosCmtCrimson.opacity(0.45))
                            .clipShape(Circle())
                    }
                    .disabled(!canSend)
                }
            }
        }
        .padding(.horizontal, 14)
        .padding(.top, 10)
        .padding(.bottom, 24)
        .background(sheetBg)
    }
}

// MARK: - Single Comment Row

private struct IosCommentItemRow: View {
    let comment: TelefamIosFeedComment
    let postIsOwner: Bool
    let isNested: Bool
    let showLineDown: Bool
    let isTranslating: Bool
    let showOriginal: Bool
    let primaryText: Color
    let secondaryText: Color
    let onReply: () -> Void
    let onLike: () -> Void
    let onFollow: () -> Void
    let onPin: () -> Void
    let onEdit: () -> Void
    let onDelete: () -> Void
    let onReport: () -> Void
    let onTranslate: () -> Void
    let onOpenProfile: () -> Void
    let onOpenMedia: (String, Bool) -> Void

    var body: some View {
        let indent = isNested ? CGFloat(min(3, max(1, comment.depth)) * 30) : 0
        HStack(alignment: .top, spacing: 10) {
            VStack(spacing: 4) {
                ZStack(alignment: .bottomTrailing) {
                    Button(action: onOpenProfile) {
                        if !comment.authorAvatarUrl.isEmpty, let u = URL(string: comment.authorAvatarUrl) {
                            AsyncImage(url: u) { img in
                                img.resizable().scaledToFill()
                            } placeholder: {
                                avatarFallback
                            }
                            .frame(width: isNested ? 32 : 38, height: isNested ? 32 : 38)
                            .clipShape(Circle())
                        } else {
                            avatarFallback
                        }
                    }
                    .buttonStyle(.plain)

                    if !comment.isOwnComment && !comment.isFollowingAuthor {
                        Button(action: onFollow) {
                            IosCommentLucideIcon(kind: .plus, color: .white, size: 9)
                                .frame(width: 16, height: 16)
                                .background(iosCmtCrimson)
                                .clipShape(Circle())
                                .overlay(Circle().stroke(Color.white, lineWidth: 1))
                        }
                        .offset(x: 2, y: 2)
                    }
                }

                if showLineDown && !isNested {
                    Rectangle()
                        .fill(iosCmtCrimson.opacity(0.45))
                        .frame(width: 1.5, height: 24)
                }
            }

            VStack(alignment: .leading, spacing: 4) {
                HStack(spacing: 5) {
                    Button(action: onOpenProfile) {
                        Text(comment.authorUsername.isEmpty ? comment.authorFullName : comment.authorUsername)
                            .font(.system(size: 13.5, weight: .bold))
                            .foregroundColor(primaryText)
                    }
                    .buttonStyle(.plain)

                    if comment.authorVerified {
                        Image(systemName: "checkmark.seal.fill")
                            .font(.system(size: 11.5))
                            .foregroundColor(iosCmtCrimson)
                    }

                    Text(formatRelTime(comment.createdAtMs))
                        .font(.system(size: 11.5))
                        .foregroundColor(secondaryText)

                    if comment.isPinned {
                        Text("Pinned")
                            .font(.system(size: 10, weight: .bold))
                            .foregroundColor(iosCmtCrimson)
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2)
                            .background(iosCmtCrimson.opacity(0.15))
                            .clipShape(Capsule())
                    }
                    if comment.isEdited {
                        Text("Edited")
                            .font(.system(size: 10.5))
                            .foregroundColor(secondaryText)
                    }
                    if comment.syncState == "pending" {
                        Image(systemName: "clock")
                            .font(.system(size: 10.5))
                            .foregroundColor(secondaryText)
                    }
                }

                if comment.starGiftAmount > 0 {
                    starGiftBadge
                }

                let shown = (!comment.translatedText.isEmpty && !showOriginal) ? comment.translatedText : comment.text
                if !shown.isEmpty {
                    Text(shown)
                        .font(.system(size: 14))
                        .foregroundColor(primaryText)
                }

                if isTranslating {
                    Text("Translating...")
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundColor(iosCmtCrimson)
                } else if !comment.translatedText.isEmpty {
                    Button(showOriginal ? "See translation" : "Show original", action: onTranslate)
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundColor(iosCmtCrimson)
                }

                let mediaSrc = comment.mediaUrl.isEmpty ? comment.localMediaPath : comment.mediaUrl
                if !mediaSrc.isEmpty {
                    let isStickerOrGif = comment.transparentBg || ["sticker", "gif", "clip"].contains(comment.mediaType)
                    Button {
                        onOpenMedia(mediaSrc, isStickerOrGif)
                    } label: {
                        mediaThumbView(src: mediaSrc, isStickerOrGif: isStickerOrGif)
                    }
                    .buttonStyle(.plain)
                }

                HStack(spacing: 14) {
                    Button(action: onLike) {
                        HStack(spacing: 4) {
                            IosCommentLucideIcon(
                                kind: comment.isLiked ? .heartFilled : .heart,
                                color: comment.isLiked ? iosCmtCrimson : secondaryText,
                                size: 15
                            )
                            Text(formatTelefamCompactCount(comment.likesCount))
                                .font(.system(size: 12, weight: .medium))
                                .foregroundColor(comment.isLiked ? iosCmtCrimson : secondaryText)
                        }
                    }
                    .buttonStyle(.plain)

                    Button(action: onReply) {
                        Text("Reply")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundColor(secondaryText)
                    }
                    .buttonStyle(.plain)

                    Spacer()

                    Menu {
                        if !comment.text.isEmpty {
                            Button {
                                UIPasteboard.general.string = comment.text
                            } label: {
                                Label("Copy", systemImage: "doc.on.doc")
                            }
                            Button {
                                onTranslate()
                            } label: {
                                Label(
                                    (!comment.translatedText.isEmpty && !showOriginal) ? "Show original" : "Translate",
                                    systemImage: "globe"
                                )
                            }
                        }
                        if postIsOwner && comment.parentCommentId.isEmpty {
                            Button {
                                onPin()
                            } label: {
                                Label(comment.isPinned ? "Unpin" : "Pin", systemImage: "pin")
                            }
                        }
                        if comment.isOwnComment {
                            if !comment.text.isEmpty {
                                Button(action: onEdit) {
                                    Label("Edit", systemImage: "pencil")
                                }
                            }
                            Button(role: .destructive, action: onDelete) {
                                Label("Delete", systemImage: "trash")
                            }
                        } else {
                            if postIsOwner {
                                Button(role: .destructive, action: onDelete) {
                                    Label("Delete", systemImage: "trash")
                                }
                            }
                            Button(role: .destructive, action: onReport) {
                                Label("Report", systemImage: "flag")
                            }
                        }
                    } label: {
                        IosCommentLucideIcon(kind: .moreDots, color: secondaryText, size: 16)
                            .frame(width: 28, height: 24)
                    }
                }
                .padding(.top, 2)
            }
        }
        .padding(.leading, indent)
    }

    private var avatarFallback: some View {
        let sz: CGFloat = isNested ? 32 : 38
        let name = comment.authorFullName.isEmpty ? comment.authorUsername : comment.authorFullName
        return Circle()
            .fill(iosCmtCrimson.opacity(0.18))
            .frame(width: sz, height: sz)
            .overlay(
                Text(String(name.prefix(1)).uppercased())
                    .font(.system(size: isNested ? 12 : 14, weight: .bold))
                    .foregroundColor(iosCmtCrimson)
            )
    }

    private var starGiftBadge: some View {
        let starSz: CGFloat = comment.starGiftAmount >= 10_000 ? 64 : (comment.starGiftAmount >= 1_000 ? 54 : (comment.starGiftAmount >= 100 ? 46 : 38))
        return HStack(spacing: 10) {
            TelefamIos3DAnimatedStar(size: starSz, starAmount: comment.starGiftAmount, animate3D: true, showSparkles: true)
            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 5) {
                    Text("Telefam")
                        .font(.system(size: 11, weight: .heavy))
                        .foregroundColor(iosCmtCrimson)
                    Text("\(IosStarsCatalog.formatComma(comment.starGiftAmount)) Stars")
                        .font(.system(size: 13, weight: .bold))
                        .foregroundColor(iosCmtGold)
                }
                if !comment.starGiftSenderName.isEmpty {
                    Text("From \(comment.starGiftSenderName)")
                        .font(.system(size: 11))
                        .foregroundColor(secondaryText)
                }
            }
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 7)
        .background(iosCmtCrimson.opacity(0.12))
        .clipShape(RoundedRectangle(cornerRadius: 14))
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(iosCmtGold.opacity(0.55), lineWidth: 1))
    }

    @ViewBuilder
    private func mediaThumbView(src: String, isStickerOrGif: Bool) -> some View {
        let sz: CGFloat = isStickerOrGif ? 112 : 156
        if FileManager.default.fileExists(atPath: src), let uiImg = UIImage(contentsOfFile: src) {
            Image(uiImage: uiImg)
                .resizable()
                .scaledToFit()
                .frame(maxWidth: sz, maxHeight: sz)
                .background(Color.clear)
                .clipShape(RoundedRectangle(cornerRadius: 12))
        } else if isStickerOrGif {
            TelefamIosAnimatedMediaView(urlString: src, cornerRadius: 0)
                .frame(width: sz, height: sz)
                .background(Color.clear)
        } else if let u = URL(string: src) {
            AsyncImage(url: u) { img in
                img.resizable().scaledToFit()
            } placeholder: {
                RoundedRectangle(cornerRadius: 12).fill(Color.white.opacity(0.08))
            }
            .frame(maxWidth: sz, maxHeight: sz)
            .clipShape(RoundedRectangle(cornerRadius: 12))
        }
    }

    private func formatRelTime(_ createdAtMs: Int64) -> String {
        guard createdAtMs > 0 else { return "now" }
        let diff = max(0, Int64(Date().timeIntervalSince1970 * 1000) - createdAtMs)
        let mins = diff / 60_000
        let hrs = diff / 3_600_000
        let days = diff / 86_400_000
        if mins < 1 { return "now" }
        if hrs < 1 { return "\(mins)m" }
        if days < 1 { return "\(hrs)h" }
        if days < 7 { return "\(days)d" }
        return "\(days / 7)w"
    }
}

private struct IosCommentFullScreenMediaView: View {
    let urlOrPath: String
    let isTransparent: Bool
    let onClose: () -> Void

    var body: some View {
        ZStack(alignment: .topTrailing) {
            Color.black.ignoresSafeArea()
            VStack {
                Spacer()
                if FileManager.default.fileExists(atPath: urlOrPath), let uiImg = UIImage(contentsOfFile: urlOrPath) {
                    Image(uiImage: uiImg)
                        .resizable()
                        .scaledToFit()
                        .padding(16)
                } else if isTransparent {
                    TelefamIosAnimatedMediaView(urlString: urlOrPath)
                        .frame(maxWidth: 320, maxHeight: 320)
                } else if let u = URL(string: urlOrPath) {
                    AsyncImage(url: u) { img in
                        img.resizable().scaledToFit()
                    } placeholder: {
                        ProgressView().tint(.white)
                    }
                    .padding(16)
                }
                Spacer()
            }

            Button(action: onClose) {
                Image(systemName: "xmark")
                    .font(.system(size: 16, weight: .bold))
                    .foregroundColor(.white)
                    .frame(width: 40, height: 40)
                    .background(Color.white.opacity(0.18))
                    .clipShape(Circle())
            }
            .padding(20)
        }
        .onTapGesture { onClose() }
    }
}
