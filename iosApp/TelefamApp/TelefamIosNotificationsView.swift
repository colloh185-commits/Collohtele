import SwiftUI

struct TelefamIosNotificationsView: View {
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.dismiss) private var dismiss
    @ObservedObject var store: TelefamIosFeedStore
    var onNotificationTap: (TelefamIosNotificationItem) -> Void

    var body: some View {
        VStack(spacing: 0) {
            headerBar
            Divider().background(TelefamPalette.border(colorScheme))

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
            } else if store.notifications.isEmpty {
                Spacer()
                VStack(spacing: 12) {
                    Circle()
                        .fill(TelefamPalette.blush(colorScheme))
                        .frame(width: 60, height: 60)
                        .overlay(
                            Image(systemName: "bell")
                                .font(.system(size: 24, weight: .semibold))
                                .foregroundColor(TelefamPalette.crimson)
                        )
                    Text("No notifications yet")
                        .font(.system(size: 16.5, weight: .bold))
                        .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                }
                Spacer()
            } else {
                ScrollView {
                    LazyVStack(spacing: 0) {
                        ForEach(store.notifications) { item in
                            notificationRow(item)
                                .onAppear {
                                    if item.notificationId == store.notifications.last?.notificationId && store.notificationsHasMore {
                                        Task { await store.loadMoreNotifications() }
                                    }
                                }
                            Divider().background(TelefamPalette.border(colorScheme).opacity(0.6))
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
        .background(TelefamPalette.background(colorScheme).ignoresSafeArea())
        .task {
            await store.fetchNotifications(page: 1, append: false)
        }
    }

    private var headerBar: some View {
        HStack(spacing: 10) {
            Button {
                dismiss()
            } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 16, weight: .bold))
                    .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                    .frame(width: 44, height: 44)
            }
            .accessibilityLabel("Close")

            Text("Notifications")
                .font(.system(size: 18.5, weight: .bold))
                .foregroundColor(TelefamPalette.textPrimary(colorScheme))

            Spacer()

            if store.unreadNotificationsCount > 0 {
                Button {
                    Task { await store.markNotificationsRead(markAll: true) }
                } label: {
                    Text("Mark all read")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundColor(TelefamPalette.crimson)
                        .padding(.horizontal, 12)
                        .frame(minHeight: 36)
                        .background(TelefamPalette.blush(colorScheme))
                        .clipShape(Capsule())
                }
            }
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 8)
        .background(TelefamPalette.surface(colorScheme))
    }

    private func notificationRow(_ item: TelefamIosNotificationItem) -> some View {
        Button {
            if !item.isRead {
                Task { await store.markNotificationsRead(ids: [item.notificationId], markAll: false) }
            }
            dismiss()
            onNotificationTap(item)
        } label: {
            HStack(alignment: .top, spacing: 12) {
                let initials = String((item.actorFullName.isEmpty ? item.actorUsername : item.actorFullName).prefix(1)).uppercased()
                TelefamIosRemoteImage(
                    urlString: store.authorizedURLString(item.actorAvatarUrl),
                    bearerToken: store.bearerToken,
                    deviceFingerprint: store.deviceFingerprint,
                    fallbackInitials: initials.isEmpty ? "T" : initials
                )
                .frame(width: 44, height: 44)
                .clipShape(Circle())

                VStack(alignment: .leading, spacing: 4) {
                    HStack(spacing: 5) {
                        Text(item.actorFullName.isEmpty ? (item.actorUsername.isEmpty ? "Telefam" : "@\(item.actorUsername)") : item.actorFullName)
                            .font(.system(size: 14.5, weight: .bold))
                            .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                            .lineLimit(1)
                        if item.actorVerified {
                            TelefamIosVerifiedSealIcon(size: 14)
                        }
                        Spacer(minLength: 4)
                        Text(formatTelefamRelativeTime(item.createdAtMs))
                            .font(.system(size: 12))
                            .foregroundColor(TelefamPalette.textMuted(colorScheme))
                    }

                    if !item.title.isEmpty {
                        Text(item.title)
                            .font(.system(size: 13.5, weight: .semibold))
                            .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                            .lineLimit(1)
                    }
                    if !item.body.isEmpty {
                        Text(item.body)
                            .font(.system(size: 13))
                            .foregroundColor(TelefamPalette.textMuted(colorScheme))
                            .lineLimit(2)
                            .multilineTextAlignment(.leading)
                    }
                }

                if !item.isRead {
                    Circle()
                        .fill(TelefamPalette.crimson)
                        .frame(width: 9, height: 9)
                        .padding(.top, 6)
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .background(item.isRead ? Color.clear : TelefamPalette.blush(colorScheme).opacity(0.45))
        }
        .buttonStyle(.plain)
    }
}
