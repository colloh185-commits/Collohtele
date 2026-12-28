import SwiftUI

enum IosCampaignGoal: String, CaseIterable, Identifiable {
    case videoViews = "video_views"
    case likesComments = "likes_comments"
    case followers = "followers"
    case seriesFollowers = "series_followers"
    case getSales = "get_sales"
    case appInstalls = "app_installs"
    case websiteTraffic = "website_traffic"
    case bookings = "bookings"
    case applicationsForms = "applications_forms"
    case whatsappCall = "whatsapp_call"

    var id: String { rawValue }
    var title: String {
        switch self {
        case .videoViews: return "Video Views"
        case .likesComments: return "Likes & Comments"
        case .followers: return "Followers"
        case .seriesFollowers: return "Series Followers"
        case .getSales: return "Get Sales"
        case .appInstalls: return "App Installs"
        case .websiteTraffic: return "Website Traffic"
        case .bookings: return "Bookings"
        case .applicationsForms: return "Applications/Forms"
        case .whatsappCall: return "WhatsApp/Call"
        }
    }
    var systemImage: String {
        switch self {
        case .videoViews: return "play"
        case .likesComments: return "heart"
        case .followers: return "person.badge.plus"
        case .seriesFollowers: return "person.2"
        case .getSales: return "bag"
        case .appInstalls: return "arrow.down.to.line"
        case .websiteTraffic: return "cursorarrow"
        case .bookings: return "calendar"
        case .applicationsForms: return "doc.text"
        case .whatsappCall: return "phone.bubble"
        }
    }
}

struct IosCampaignTier: Identifiable, Decodable {
    let code: String
    let label: String
    let displayFormatted: String
    let unitAmountKesMinor: Int64
    let targetViewsMin: Int64
    let targetViewsMax: Int64
    let targetImpressionsMin: Int64
    let targetImpressionsMax: Int64
    let targetEngagementMin: Int64
    let targetEngagementMax: Int64
    let defaultDurationDays: Int
    var id: String { code }

    enum CodingKeys: String, CodingKey {
        case code, label
        case displayFormatted = "display_formatted"
        case unitAmountKesMinor = "unit_amount_kes_minor"
        case targetViewsMin = "target_views_min"
        case targetViewsMax = "target_views_max"
        case targetImpressionsMin = "target_impressions_min"
        case targetImpressionsMax = "target_impressions_max"
        case targetEngagementMin = "target_engagement_min"
        case targetEngagementMax = "target_engagement_max"
        case defaultDurationDays = "default_duration_days"
    }

    static let defaults: [IosCampaignTier] = [
        .init(code: "A", label: "Starter", displayFormatted: "KSh 100", unitAmountKesMinor: 10000, targetViewsMin: 1500, targetViewsMax: 2500, targetImpressionsMin: 2200, targetImpressionsMax: 3800, targetEngagementMin: 120, targetEngagementMax: 240, defaultDurationDays: 3),
        .init(code: "B", label: "Growth", displayFormatted: "KSh 250", unitAmountKesMinor: 25000, targetViewsMin: 3000, targetViewsMax: 4500, targetImpressionsMin: 4800, targetImpressionsMax: 7200, targetEngagementMin: 300, targetEngagementMax: 520, defaultDurationDays: 5),
        .init(code: "C", label: "Boost", displayFormatted: "KSh 500", unitAmountKesMinor: 50000, targetViewsMin: 6000, targetViewsMax: 9500, targetImpressionsMin: 9500, targetImpressionsMax: 15000, targetEngagementMin: 650, targetEngagementMax: 1100, defaultDurationDays: 7),
        .init(code: "D", label: "Pro", displayFormatted: "KSh 1,000", unitAmountKesMinor: 100000, targetViewsMin: 13000, targetViewsMax: 20000, targetImpressionsMin: 20000, targetImpressionsMax: 32000, targetEngagementMin: 1400, targetEngagementMax: 2400, defaultDurationDays: 10),
        .init(code: "E", label: "Max", displayFormatted: "KSh 2,000", unitAmountKesMinor: 200000, targetViewsMin: 28000, targetViewsMax: 45000, targetImpressionsMin: 42000, targetImpressionsMax: 68000, targetEngagementMin: 3000, targetEngagementMax: 5200, defaultDurationDays: 14),
    ]
}

struct TelefamIosCampaignsView: View {
    @Environment(\.dismiss) private var dismiss
    @State private var selectedGoal: IosCampaignGoal = .videoViews
    @State private var contentSource: String = "posts"
    @State private var tiers: [IosCampaignTier] = IosCampaignTier.defaults
    @State private var selectedTierCode: String = "A"
    @State private var pasteUrlDraft: String = ""
    @State private var pastedUrls: [String] = []
    @State private var seriesTitle: String = ""
    @State private var showGoalConfig: Bool = false
    @State private var showProviderSheet: Bool = false
    @State private var destinationUrl: String = ""
    @State private var phoneE164: String = ""
    @State private var appName: String = ""
    @State private var responseMode: String = "external_link"
    @State private var statusMessage: String? = nil
    @State private var errorMessage: String? = nil
    @State private var isAwaitingWebhook: Bool = false
    @State private var campaignStatus: String = "draft"

    private let accentRed = Color(red: 0.90, green: 0.00, blue: 0.14)
    private var selectedTier: IosCampaignTier {
        tiers.first(where: { $0.code == selectedTierCode }) ?? tiers[0]
    }
    private var itemCount: Int { max(1, pastedUrls.count) }
    private var totalKes: Int64 { (selectedTier.unitAmountKesMinor / 100) * Int64(itemCount) }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    HStack(spacing: 14) {
                        RoundedRectangle(cornerRadius: 16)
                            .fill(accentRed)
                            .frame(width: 54, height: 54)
                            .overlay(Image(systemName: "paperplane.fill").font(.title2).foregroundColor(.white))
                        VStack(alignment: .leading, spacing: 3) {
                            Text("Promote on Telefam").font(.headline.bold())
                            Text("Grow your content, reach more people").font(.subheadline).foregroundColor(.secondary)
                        }
                    }

                    // 10-goal 3-column grid
                    VStack(alignment: .leading, spacing: 10) {
                        Text("Campaign Goal").font(.headline.bold())
                        LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible()), GridItem(.flexible())], spacing: 10) {
                            ForEach(IosCampaignGoal.allCases) { goal in
                                let active = selectedGoal == goal
                                Button {
                                    selectedGoal = goal
                                } label: {
                                    VStack(spacing: 6) {
                                        Image(systemName: goal.systemImage).font(.system(size: 20))
                                        Text(goal.title).font(.caption.weight(active ? .bold : .medium)).multilineTextAlignment(.center).lineLimit(2)
                                    }
                                    .frame(maxWidth: .infinity, minHeight: 80)
                                    .background(active ? accentRed.opacity(0.10) : Color(.secondarySystemBackground))
                                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(active ? accentRed : Color(.separator), lineWidth: active ? 2 : 1))
                                    .clipShape(RoundedRectangle(cornerRadius: 14))
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                    .padding(14)
                    .background(Color(.secondarySystemGroupedBackground))
                    .clipShape(RoundedRectangle(cornerRadius: 18))

                    // Content Source Switcher
                    VStack(alignment: .leading, spacing: 10) {
                        Text("Select Content").font(.headline.bold())
                        Picker("Content", selection: $contentSource) {
                            Text("Your Posts").tag("posts")
                            Text("Series").tag("series")
                            Text("Paste Link").tag("paste_link")
                        }
                        .pickerStyle(.segmented)

                        if contentSource == "paste_link" {
                            HStack {
                                TextField("https://...", text: $pasteUrlDraft)
                                    .textFieldStyle(.roundedBorder)
                                    .textInputAutocapitalization(.never)
                                Button("Add") {
                                    let trimmed = pasteUrlDraft.trimmingCharacters(in: .whitespacesAndNewlines)
                                    if trimmed.hasPrefix("https://") && !pastedUrls.contains(trimmed) {
                                        pastedUrls.append(trimmed)
                                        pasteUrlDraft = ""
                                    }
                                }
                                .buttonStyle(.borderedProminent)
                                .tint(accentRed)
                            }
                            Text("\(pastedUrls.count) links selected").font(.caption).foregroundColor(.secondary)
                        } else if contentSource == "series" {
                            TextField("New Series title", text: $seriesTitle).textFieldStyle(.roundedBorder)
                        }
                    }

                    // 5 Admin-Editable Target Tiers
                    VStack(alignment: .leading, spacing: 10) {
                        Text("Choose Tier").font(.headline.bold())
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 10) {
                                ForEach(tiers) { tier in
                                    let active = selectedTierCode == tier.code
                                    Button {
                                        selectedTierCode = tier.code
                                    } label: {
                                        VStack(alignment: .leading, spacing: 4) {
                                            Text("\(tier.code) · \(tier.label)").font(.subheadline.bold())
                                            Text(tier.displayFormatted).font(.subheadline.bold()).foregroundColor(active ? accentRed : .primary)
                                            Text("Views: \(tier.targetViewsMin)–\(tier.targetViewsMax)").font(.caption2).foregroundColor(.secondary)
                                            Text("Impr: \(tier.targetImpressionsMin)–\(tier.targetImpressionsMax)").font(.caption2).foregroundColor(.secondary)
                                            Text("Eng: \(tier.targetEngagementMin)–\(tier.targetEngagementMax)").font(.caption2).foregroundColor(.secondary)
                                        }
                                        .padding(12)
                                        .frame(width: 152, alignment: .leading)
                                        .background(active ? accentRed.opacity(0.10) : Color(.secondarySystemGroupedBackground))
                                        .overlay(RoundedRectangle(cornerRadius: 14).stroke(active ? accentRed : Color(.separator), lineWidth: active ? 2 : 1))
                                        .clipShape(RoundedRectangle(cornerRadius: 14))
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }
                    }

                    if let statusMessage {
                        Text(statusMessage).font(.footnote.bold()).foregroundColor(.orange)
                    }
                    if let errorMessage {
                        Text(errorMessage).font(.footnote).foregroundColor(.red)
                    }

                    Button {
                        showGoalConfig = true
                    } label: {
                        Text("Continue · KSh \(totalKes)")
                            .font(.headline.bold())
                            .frame(maxWidth: .infinity, minHeight: 50)
                            .foregroundColor(.white)
                            .background(accentRed)
                            .clipShape(Capsule())
                    }
                }
                .padding(16)
            }
            .navigationTitle("Create campaign")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Close") { dismiss() }
                }
            }
            .sheet(isPresented: $showGoalConfig) {
                NavigationStack {
                    Form {
                        Section(selectedGoal.title) {
                            if selectedGoal == .getSales || selectedGoal == .websiteTraffic {
                                TextField("HTTPS Destination URL", text: $destinationUrl).textInputAutocapitalization(.never)
                            } else if selectedGoal == .appInstalls {
                                TextField("App Name", text: $appName)
                                TextField("App Store / Play Store URL", text: $destinationUrl).textInputAutocapitalization(.never)
                            } else if selectedGoal == .whatsappCall {
                                TextField("Phone (+254...)", text: $phoneE164)
                            } else if selectedGoal == .bookings || selectedGoal == .applicationsForms {
                                Picker("Mode", selection: $responseMode) {
                                    Text("External Link").tag("external_link")
                                    Text("In-App Form").tag("in_app_form")
                                }
                                if responseMode == "external_link" {
                                    TextField("HTTPS Form/Booking URL", text: $destinationUrl).textInputAutocapitalization(.never)
                                }
                            } else {
                                Text("Target Views: \(selectedTier.targetViewsMin * Int64(itemCount))–\(selectedTier.targetViewsMax * Int64(itemCount))")
                            }
                        }
                        Section {
                            Text("Total: \(itemCount) × \(selectedTier.displayFormatted) = KSh \(totalKes)")
                            Button("Pay with Paystack or PayPal") {
                                showGoalConfig = false
                                showProviderSheet = true
                            }
                            .foregroundColor(accentRed)
                            .bold()
                        }
                    }
                    .navigationTitle(selectedGoal.title)
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button("Back") { showGoalConfig = false }
                        }
                    }
                }
            }
            .confirmationDialog("Choose payment method", isPresented: $showProviderSheet) {
                Button("Paystack") {
                    isAwaitingWebhook = true
                    statusMessage = "Awaiting Paystack webhook verification · transitions to Under Review."
                    campaignStatus = "awaiting_payment"
                }
                Button("PayPal") {
                    isAwaitingWebhook = true
                    statusMessage = "Awaiting PayPal webhook verification · transitions to Under Review."
                    campaignStatus = "awaiting_payment"
                }
                Button("Cancel", role: .cancel) {}
            }
            .task {
                // Fetch live server-configured tiers
                guard let url = URL(string: "\(AppConfig.apiBaseURL)/v1/campaigns/tiers") else { return }
                struct TiersWrap: Decodable { let tiers: [IosCampaignTier] }
                if let (data, _) = try? await URLSession.shared.data(from: url),
                   let decoded = try? JSONDecoder().decode(TiersWrap.self, from: data),
                   !decoded.tiers.isEmpty {
                    tiers = decoded.tiers
                }
            }
        }
    }
}
