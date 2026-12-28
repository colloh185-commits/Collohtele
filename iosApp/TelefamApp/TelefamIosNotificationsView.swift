import SwiftUI

struct TelefamIosNotificationsView: View {
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.dismiss) private var dismiss
    @ObservedObject var store: TelefamIosFeedStore
    var onNotificationTap: (TelefamIosNotificationItem) -> Void

    @State private var selectedFilter: String = "all"
    @State private var showSettingsMenu: Bool = false

    private let filters: [(id: String, label: String, icon: String)] = [
        ("all", "All", "bell.fill"),
        ("likes", "Likes", "heart"),
        ("comments", "Comments", "bubble.left"),
        ("follows", "Follows", "person"),
        ("alerts", "Alerts", "shield"),
    ]

    private var filteredItems: [TelefamIosNotificationItem] {
        switch selectedFilter {
        case "likes":
            return store.notifications.filter { $0.kind == "like" || $0.kind == "likes_removed" }
        case "comments":
            return store.notifications.filter { $0.kind == "comment" || $0.kind == "reply" }
        case "follows":
            return store.notifications.filter { $0.kind == "follow" }
        case "alerts":
            return store.notifications.filter {
                ["video_removed", "likes_removed", "violation", "matched_video", "welcome", "system"].contains($0.kind)
            }
        default:
            return store.notifications
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            headerBar
            filterStrip
            Divider().background(TelefamPalette.border(colorScheme).opacity(0.6))

            if store.isLoadingNotifications && store.notifications.isEmpty {
                Spacer()
                TelefamIosTricolorSpinner(size: 40)
                Spacer()
            } else if let err = store.notificationsError, store.notifications.isEmpty {
                Spacer()
                TelefamIosNetworkErrorView(message: err) {
                    Task { await store.fetchNotifications(page: 1, append: false) }
                }
                Spacer()
            } else if filteredItems.isEmpty {
                Spacer()
                VStack(spacing: 12) {
                    Circle()
                        .fill(TelefamPalette.blush(colorScheme))
                        .frame(width: 56, height: 56)
                        .overlay(
                            Image(systemName: "bell")
                                .font(.system(size: 24, weight: .semibold))
                                .foregroundColor(TelefamPalette.crimson)
                        )
                    Text("No notifications yet")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                }
                Spacer()
            } else {
                ScrollView {
                    LazyVStack(spacing: 0) {
                        ForEach(filteredItems) { item in
                            notificationRow(item)
                                .onAppear {
                                    if item.notificationId == store.notifications.last?.notificationId && store.notificationsHasMore {
                                        Task { await store.loadMoreNotifications() }
                                    }
                                }
                        }

                        if store.isLoadingMoreNotifications {
                            ProgressView()
                                .tint(TelefamPalette.crimson)
                                .padding(.vertical, 14)
                        }
                    }
                }
            }
        }
        .background((colorScheme == .dark ? Color.black : TelefamPalette.background(colorScheme)).ignoresSafeArea())
        .confirmationDialog("Notifications", isPresented: $showSettingsMenu) {
            Button("Mark all read") {
                Task { await store.markNotificationsRead(markAll: true) }
            }
            Button("Cancel", role: .cancel) {}
        }
        .task {
            await store.fetchNotifications(page: 1, append: false)
        }
    }

    private var headerBar: some View {
        HStack(spacing: 10) {
            Button {
                dismiss()
            } label: {
                Image(systemName: "chevron.left")
                    .font(.system(size: 17, weight: .bold))
                    .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                    .frame(width: 44, height: 44)
            }
            .accessibilityLabel("Back")

            Text("Notifications")
                .font(.system(size: 23, weight: .heavy))
                .foregroundColor(TelefamPalette.textPrimary(colorScheme))

            Spacer()

            Button {
                showSettingsMenu = true
            } label: {
                Image(systemName: "gearshape")
                    .font(.system(size: 20, weight: .medium))
                    .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                    .frame(width: 44, height: 44)
            }
            .accessibilityLabel("Notification settings")
        }
        .padding(.horizontal, 10)
        .padding(.top, 6)
    }

    private var filterStrip: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(filters, id: \.id) { tab in
                    let active = selectedFilter == tab.id
                    Button {
                        withAnimation(.easeInOut(duration: 0.18)) {
                            selectedFilter = tab.id
                        }
                    } label: {
                        VStack(spacing: 4) {
                            HStack(spacing: 6) {
                                Image(systemName: tab.icon)
                                    .font(.system(size: 13, weight: .semibold))
                                Text(tab.label)
                                    .font(.system(size: 13.5, weight: active ? .bold : .semibold))
                            }
                            .foregroundColor(active ? .white : TelefamPalette.textPrimary(colorScheme))
                            .padding(.horizontal, 14)
                            .padding(.vertical, 8)
                            .background(active ? TelefamPalette.crimson : (colorScheme == .dark ? Color(white: 0.12) : Color.secondary.opacity(0.14)))
                            .clipShape(Capsule())

                            Capsule()
                                .fill(active ? TelefamPalette.crimson : Color.clear)
                                .frame(width: 40, height: 2)
                        }
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 8)
        }
    }

    private func notificationRow(_ item: TelefamIosNotificationItem) -> some View {
        Button {
            if !item.isRead {
                Task { await store.markNotificationsRead(ids: [item.notificationId], markAll: false) }
            }
            dismiss()
            onNotificationTap(item)
        } label: {
            HStack(alignment: .center, spacing: 12) {
                ZStack(alignment: .bottomTrailing) {
                    if item.kind == "welcome" {
                        Circle()
                            .fill(TelefamPalette.crimson)
                            .frame(width: 46, height: 46)
                            .overlay(
                                Image(systemName: "paperplane.fill")
                                    .font(.system(size: 20, weight: .semibold))
                                    .foregroundColor(.white)
                            )
                    } else {
                        let initials = String((item.actorFullName.isEmpty ? item.actorUsername : item.actorFullName).prefix(1)).uppercased()
                        TelefamIosRemoteImage(
                            urlString: store.authorizedURLString(item.actorAvatarUrl),
                            bearerToken: store.bearerToken,
                            deviceFingerprint: store.deviceFingerprint,
                            fallbackInitials: initials.isEmpty ? "T" : initials
                        )
                        .frame(width: 46, height: 46)
                        .clipShape(Circle())
                    }

                    if item.kind == "like" {
                        miniBadge(color: TelefamPalette.crimson, systemImage: "heart.fill")
                    } else if item.kind == "follow" {
                        miniBadge(color: Color(red: 0.11, green: 0.61, blue: 0.94), systemImage: "plus")
                    }
                }

                VStack(alignment: .leading, spacing: 2) {
                    let displayActor = item.actorUsername.isEmpty ? (item.actorFullName.isEmpty ? "Telefam" : item.actorFullName) : item.actorUsername
                    HStack(spacing: 4) {
                        Text(displayActor)
                            .font(.system(size: 14.5, weight: .bold))
                            .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                            .lineLimit(1)
                        if item.actorVerified || item.kind == "welcome" {
                            TelefamIosVerifiedSealIcon(size: 13)
                        }
                    }

                    Text(item.body.isEmpty ? item.title : item.body)
                        .font(.system(size: 13.5))
                        .foregroundColor(TelefamPalette.textPrimary(colorScheme).opacity(0.88))
                        .lineLimit(2)
                        .multilineTextAlignment(.leading)

                    Text(formatTelefamRelativeTime(item.createdAtMs))
                        .font(.system(size: 12))
                        .foregroundColor(TelefamPalette.textMuted(colorScheme))
                }

                Spacer(minLength: 6)

                if !item.isRead {
                    Circle()
                        .fill(TelefamPalette.crimson)
                        .frame(width: 8, height: 8)
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 11)
        }
        .buttonStyle(.plain)
    }

    private func miniBadge(color: Color, systemImage: String) -> some View {
        Circle()
            .fill(color)
            .frame(width: 18, height: 18)
            .overlay(
                Image(systemName: systemImage)
                    .font(.system(size: 9, weight: .bold))
                    .foregroundColor(.white)
            )
            .overlay(
                Circle()
                    .stroke(colorScheme == .dark ? Color.black : Color.white, lineWidth: 1.5)
            )
    }
}
