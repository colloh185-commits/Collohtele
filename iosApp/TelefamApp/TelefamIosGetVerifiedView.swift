import SwiftUI
import UIKit

enum IosVerificationTier: String, CaseIterable, Identifiable, Codable {
    case none
    case basic
    case creator
    case pro

    var id: String { rawValue }

    var label: String {
        switch self {
        case .none: return "Regular Account"
        case .basic: return "Basic"
        case .creator: return "Creator"
        case .pro: return "Pro"
        }
    }

    var badgeLabel: String {
        switch self {
        case .none: return ""
        case .basic: return "Grey badge"
        case .creator: return "Red badge"
        case .pro: return "Gold badge"
        }
    }

    var badgeColors: (top: Color, bottom: Color) {
        switch self {
        case .basic:
            return (Color(red: 0.74, green: 0.77, blue: 0.82), Color(red: 0.42, green: 0.47, blue: 0.53))
        case .creator:
            return (Color(red: 1.0, green: 0.21, blue: 0.32), Color(red: 0.78, green: 0.0, blue: 0.11))
        case .pro:
            return (Color(red: 1.0, green: 0.87, blue: 0.43), Color(red: 0.84, green: 0.58, blue: 0.04))
        case .none:
            return (.clear, .clear)
        }
    }

    var statusPill: String {
        switch self {
        case .none: return "Regular Account"
        case .basic: return "Basic Verified"
        case .creator: return "Creator Verified"
        case .pro: return "Pro Verified"
        }
    }

    static func fromApi(_ raw: String?) -> IosVerificationTier {
        IosVerificationTier(rawValue: raw?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() ?? "") ?? .none
    }
}

struct IosVerificationTierQuote: Identifiable, Decodable {
    let code: String
    let label: String
    let badgeColor: String
    let isFree: Bool
    let neverExpires: Bool
    let isPopular: Bool
    let perks: [String]
    let version: Int64
    let monthlyFormatted: String
    let annualFormatted: String
    let annualSavePercent: Int
    let paystackMonthlyFormatted: String
    let paystackAnnualFormatted: String
    let payPalMonthlyFormatted: String
    let payPalAnnualFormatted: String

    var id: String { code }
    var tierEnum: IosVerificationTier { IosVerificationTier.fromApi(code) }

    enum CodingKeys: String, CodingKey {
        case code, label, perks, version
        case badgeColor = "badge_color"
        case isFree = "is_free"
        case neverExpires = "never_expires"
        case isPopular = "is_popular"
        case monthlyFormatted = "monthly_formatted"
        case annualFormatted = "annual_formatted"
        case annualSavePercent = "annual_save_percent"
        case paystackMonthlyFormatted = "paystack_monthly_formatted"
        case paystackAnnualFormatted = "paystack_annual_formatted"
        case payPalMonthlyFormatted = "paypal_monthly_formatted"
        case payPalAnnualFormatted = "paypal_annual_formatted"
    }

    static let defaults: [IosVerificationTierQuote] = [
        .init(
            code: "basic", label: "Basic", badgeColor: "grey", isFree: true, neverExpires: true, isPopular: false,
            perks: ["Verified Badge", "More Trust", "Profile Protection"], version: 1,
            monthlyFormatted: "Free", annualFormatted: "Free", annualSavePercent: 0,
            paystackMonthlyFormatted: "", paystackAnnualFormatted: "",
            payPalMonthlyFormatted: "", payPalAnnualFormatted: ""
        ),
        .init(
            code: "creator", label: "Creator", badgeColor: "red", isFree: false, neverExpires: false, isPopular: true,
            perks: ["Verified Badge", "Priority Support", "Monetization Access", "Advanced Features"], version: 1,
            monthlyFormatted: "KSh 499", annualFormatted: "KSh 2,999", annualSavePercent: 50,
            paystackMonthlyFormatted: "KSh 499", paystackAnnualFormatted: "KSh 2,999",
            payPalMonthlyFormatted: "KSh 499", payPalAnnualFormatted: "KSh 2,999"
        ),
        .init(
            code: "pro", label: "Pro", badgeColor: "gold", isFree: false, neverExpires: false, isPopular: false,
            perks: ["Verified Badge", "Priority Support", "Monetization Access", "Advanced Features", "Exclusive Perks"], version: 1,
            monthlyFormatted: "KSh 999", annualFormatted: "KSh 5,999", annualSavePercent: 50,
            paystackMonthlyFormatted: "KSh 999", paystackAnnualFormatted: "KSh 5,999",
            payPalMonthlyFormatted: "KSh 999", payPalAnnualFormatted: "KSh 5,999"
        ),
    ]
}

struct IosUserVerificationState: Decodable {
    let userId: String
    let verificationTier: String
    let badgeColor: String
    let applicationId: String
    let billingCycle: String
    let autoRenew: Bool
    let neverExpires: Bool
    let expiresAtMs: Int64

    var tierEnum: IosVerificationTier { IosVerificationTier.fromApi(verificationTier) }

    enum CodingKeys: String, CodingKey {
        case userId = "user_id"
        case verificationTier = "verification_tier"
        case badgeColor = "badge_color"
        case applicationId = "application_id"
        case billingCycle = "billing_cycle"
        case autoRenew = "auto_renew"
        case neverExpires = "never_expires"
        case expiresAtMs = "expires_at_ms"
    }

    static let empty = IosUserVerificationState(
        userId: "", verificationTier: "none", badgeColor: "none", applicationId: "",
        billingCycle: "none", autoRenew: false, neverExpires: false, expiresAtMs: 0
    )
}

struct IosVerificationApplication: Decodable {
    let applicationId: String
    let tierCode: String
    let billingCycle: String
    let status: String
    let paymentSettled: Bool
    let aiSummary: String
    let rejectionReason: String
    let autoRenew: Bool
    let expiresAtMs: Int64

    enum CodingKeys: String, CodingKey {
        case status
        case applicationId = "application_id"
        case tierCode = "tier_code"
        case billingCycle = "billing_cycle"
        case paymentSettled = "payment_settled"
        case aiSummary = "ai_summary"
        case rejectionReason = "rejection_reason"
        case autoRenew = "auto_renew"
        case expiresAtMs = "expires_at_ms"
    }
}

private struct IosVerificationOverviewResponse: Decodable {
    let state: IosUserVerificationState
    let application: IosVerificationApplication?
    let tiers: [IosVerificationTierQuote]
}

private struct IosVerificationIntentResponse: Decodable {
    let intentId: String
    let checkoutUrl: String
    let status: String
    enum CodingKeys: String, CodingKey {
        case status
        case intentId = "intent_id"
        case checkoutUrl = "checkout_url"
    }
}

struct IosVerificationBadge: View {
    let tier: IosVerificationTier
    var size: CGFloat = 16

    var body: some View {
        if tier != .none {
            let colors = tier.badgeColors
            ZStack {
                Image(systemName: "checkmark.seal.fill")
                    .resizable()
                    .scaledToFit()
                    .foregroundStyle(
                        LinearGradient(
                            colors: [colors.top, colors.bottom],
                            startPoint: .top,
                            endPoint: .bottom
                        )
                    )
            }
            .frame(width: size, height: size)
            .accessibilityLabel("\(tier.label) verified")
        }
    }
}

struct TelefamIosGetVerifiedView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.openURL) private var openURL

    let baseURL: URL
    let sessionStore: TelefamIosSessionStore
    let userFullName: String
    let userUsername: String
    let userAvatarUrl: String

    @State private var tiers: [IosVerificationTierQuote] = IosVerificationTierQuote.defaults
    @State private var userState: IosUserVerificationState = .empty
    @State private var activeApp: IosVerificationApplication? = nil
    @State private var selectedTier: IosVerificationTier = .creator
    @State private var selectedCycle: String = "monthly"
    @State private var isLoading: Bool = false
    @State private var isSubmitting: Bool = false
    @State private var showProviderSheet: Bool = false
    @State private var showCancelAlert: Bool = false
    @State private var isRenewMode: Bool = false
    @State private var showCaptureSheet: Bool = false
    @State private var docType: String = "national_id"
    @State private var errorMessage: String? = nil
    @State private var statusMessage: String? = nil

    private let accentRed = Color(red: 0.90, green: 0.00, blue: 0.14)
    private var screenBg: Color {
        colorScheme == .dark ? Color(red: 0.024, green: 0.027, blue: 0.035) : Color(red: 0.953, green: 0.961, blue: 0.976)
    }
    private var cardBg: Color {
        colorScheme == .dark ? Color(red: 0.067, green: 0.075, blue: 0.098) : .white
    }
    private var cardBorder: Color {
        colorScheme == .dark ? Color(red: 0.137, green: 0.153, blue: 0.196) : Color(red: 0.878, green: 0.898, blue: 0.933)
    }
    private var selectedQuote: IosVerificationTierQuote {
        tiers.first(where: { $0.tierEnum == selectedTier }) ?? tiers[0]
    }
    private var maxSavePercent: Int {
        tiers.filter { !$0.isFree }.map(\.annualSavePercent).max() ?? 0
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    heroCard

                    if let app = activeApp, app.status != "none", app.status != "draft" {
                        statusCard(app: app)
                    }

                    if let err = errorMessage, !err.isEmpty {
                        Text(err)
                            .font(.footnote)
                            .foregroundColor(accentRed)
                            .padding(12)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(accentRed.opacity(0.12))
                            .clipShape(RoundedRectangle(cornerRadius: 12))
                    }

                    if let msg = statusMessage, !msg.isEmpty {
                        Text(msg)
                            .font(.footnote)
                            .foregroundColor(.green)
                            .padding(12)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(Color.green.opacity(0.12))
                            .clipShape(RoundedRectangle(cornerRadius: 12))
                    }

                    VStack(alignment: .leading, spacing: 4) {
                        Text("Verification Tiers")
                            .font(.title3.bold())
                        Text("Choose the tier that fits your goals on Telefam.")
                            .font(.subheadline)
                            .foregroundColor(.secondary)
                    }

                    HStack(alignment: .top, spacing: 8) {
                        ForEach(tiers) { tier in
                            tierCard(tier)
                        }
                    }

                    if selectedTier != .basic {
                        VStack(alignment: .leading, spacing: 10) {
                            Text("Subscription Period")
                                .font(.headline.bold())

                            HStack(spacing: 4) {
                                periodButton(value: "monthly", label: "Monthly", badge: nil)
                                periodButton(
                                    value: "annual",
                                    label: "Annual",
                                    badge: (selectedQuote.annualSavePercent > 0 ? "Save \(selectedQuote.annualSavePercent)%" : (maxSavePercent > 0 ? "Save \(maxSavePercent)%" : nil))
                                )
                            }
                            .padding(4)
                            .background(cardBg)
                            .overlay(RoundedRectangle(cornerRadius: 16).stroke(cardBorder, lineWidth: 1))
                            .clipShape(RoundedRectangle(cornerRadius: 16))
                        }
                    }

                    Button {
                        if selectedTier == .basic {
                            Task { await applyBasicTier() }
                        } else {
                            isRenewMode = false
                            showProviderSheet = true
                        }
                    } label: {
                        HStack(spacing: 8) {
                            if isSubmitting {
                                ProgressView().tint(.white)
                            } else {
                                Image(systemName: "checkmark.shield")
                                Text(selectedTier == .basic ? "Apply & Verify" : "Subscribe & Verify")
                                    .fontWeight(.bold)
                            }
                        }
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity)
                        .frame(height: 54)
                        .background(accentRed)
                        .clipShape(Capsule())
                    }
                    .disabled(isSubmitting)

                    HStack(spacing: 8) {
                        Image(systemName: "lock")
                            .font(.caption)
                            .foregroundColor(.secondary)
                        Text("Payments are verified server-side via Paystack & PayPal webhooks.")
                            .font(.caption)
                            .foregroundColor(.secondary)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(12)
                    .background(cardBg)
                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(cardBorder, lineWidth: 1))
                    .clipShape(RoundedRectangle(cornerRadius: 14))
                }
                .padding(16)
            }
            .background(screenBg.ignoresSafeArea())
            .navigationTitle("Get Verified")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button { dismiss() } label: {
                        Image(systemName: "arrow.left")
                    }
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        Task { await loadOverview() }
                    } label: {
                        if isLoading { ProgressView() } else { Image(systemName: "arrow.clockwise") }
                    }
                }
            }
            .task { await loadOverview() }
            .sheet(isPresented: $showProviderSheet) {
                providerSheet
            }
            .sheet(isPresented: $showCaptureSheet) {
                captureInfoSheet
            }
            .alert("Cancel Verification?", isPresented: $showCancelAlert) {
                Button("Keep Badge", role: .cancel) {}
                Button("Confirm Cancel", role: .destructive) {
                    Task { await cancelVerification() }
                }
            } message: {
                Text(userState.neverExpires
                     ? "This removes your Grey Basic verification badge."
                     : "Auto-renewal stops. Your badge stays active until period expiry.")
            }
        }
    }

    private var heroCard: some View {
        HStack(spacing: 12) {
            ZStack(alignment: .bottomTrailing) {
                if let url = URL(string: userAvatarUrl), userAvatarUrl.hasPrefix("http") {
                    AsyncImage(url: url) { image in
                        image.resizable().scaledToFill()
                    } placeholder: {
                        Circle().fill(Color.gray.opacity(0.3))
                    }
                    .frame(width: 66, height: 66)
                    .clipShape(Circle())
                } else {
                    Circle()
                        .fill(Color.gray.opacity(0.25))
                        .frame(width: 66, height: 66)
                        .overlay(Text(String(userFullName.prefix(1)).uppercased()).font(.title2.bold()))
                }
                IosVerificationBadge(tier: userState.tierEnum == .none ? .basic : userState.tierEnum, size: 22)
            }

            VStack(alignment: .leading, spacing: 3) {
                Text(userFullName.isEmpty ? "Telefam Member" : userFullName)
                    .font(.headline.bold())
                    .lineLimit(1)
                Text("@\(userUsername.isEmpty ? "member" : userUsername)")
                    .font(.subheadline)
                    .foregroundColor(.secondary)
                    .lineLimit(1)
                Text(userState.tierEnum.statusPill)
                    .font(.caption.weight(.semibold))
                    .padding(.horizontal, 9)
                    .padding(.vertical, 4)
                    .background(Color.secondary.opacity(0.18))
                    .clipShape(Capsule())
            }
            Spacer()
            Image(systemName: "shield.checkered")
                .font(.system(size: 46))
                .foregroundColor(accentRed)
        }
        .padding(14)
        .background(cardBg)
        .overlay(RoundedRectangle(cornerRadius: 20).stroke(cardBorder, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 20))
    }

    private func tierCard(_ tier: IosVerificationTierQuote) -> some View {
        let isSelected = tier.tierEnum == selectedTier
        let price = tier.isFree ? "Free" : (selectedCycle == "annual" ? tier.annualFormatted : tier.monthlyFormatted)
        let border = isSelected ? (tier.tierEnum == .pro ? Color.yellow : (tier.tierEnum == .basic ? Color.gray : accentRed)) : cardBorder
        return VStack(spacing: 8) {
            IosVerificationBadge(tier: tier.tierEnum, size: 30)
            Text(tier.label).font(.subheadline.bold())
            Text(tier.tierEnum.badgeLabel).font(.caption2).foregroundColor(.secondary)
            VStack(alignment: .leading, spacing: 4) {
                ForEach(tier.perks, id: \.self) { perk in
                    HStack(spacing: 4) {
                        Image(systemName: "checkmark.circle.fill")
                            .font(.system(size: 10))
                            .foregroundColor(tier.tierEnum == .pro ? .yellow : (tier.tierEnum == .basic ? .gray : accentRed))
                        Text(perk).font(.system(size: 9.5)).lineLimit(2)
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            Spacer(minLength: 2)
            Text(price).font(.caption.bold())
            if !tier.isFree {
                Text(selectedCycle == "annual" ? "/ Year" : "/ Month")
                    .font(.caption2)
                    .foregroundColor(.secondary)
            }
            Button {
                selectedTier = tier.tierEnum
                if tier.tierEnum == .basic {
                    Task { await applyBasicTier() }
                } else {
                    isRenewMode = false
                    showProviderSheet = true
                }
            } label: {
                Text(tier.isFree ? "Apply" : "Subscribe")
                    .font(.caption.bold())
                    .foregroundColor(tier.tierEnum == .creator ? .white : .primary)
                    .frame(maxWidth: .infinity)
                    .frame(height: 36)
                    .background(tier.tierEnum == .creator ? accentRed : Color.clear)
                    .overlay(Capsule().stroke(tier.tierEnum == .creator ? Color.clear : border, lineWidth: 1))
                    .clipShape(Capsule())
            }
        }
        .padding(8)
        .frame(maxWidth: .infinity)
        .background(cardBg)
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(border, lineWidth: isSelected ? 1.6 : 1))
        .overlay(alignment: .top) {
            if tier.isPopular {
                Text("Most Popular")
                    .font(.system(size: 9, weight: .bold))
                    .foregroundColor(.white)
                    .padding(.horizontal, 7)
                    .padding(.vertical, 3)
                    .background(accentRed)
                    .clipShape(Capsule())
                    .offset(y: -10)
            }
        }
        .clipShape(RoundedRectangle(cornerRadius: 16))
        .onTapGesture { selectedTier = tier.tierEnum }
    }

    private func periodButton(value: String, label: String, badge: String?) -> some View {
        let active = selectedCycle == value
        return Button {
            selectedCycle = value
        } label: {
            HStack(spacing: 4) {
                Image(systemName: "calendar")
                Text(label).fontWeight(.bold)
                if let badge {
                    Text(badge)
                        .font(.system(size: 9.5, weight: .bold))
                        .padding(.horizontal, 6)
                        .padding(.vertical, 2)
                        .background(active ? Color.white.opacity(0.22) : accentRed)
                        .foregroundColor(.white)
                        .clipShape(Capsule())
                }
            }
            .font(.subheadline)
            .foregroundColor(active ? .white : .primary)
            .frame(maxWidth: .infinity)
            .frame(height: 44)
            .background(active ? accentRed : Color.clear)
            .clipShape(RoundedRectangle(cornerRadius: 12))
        }
    }

    private func statusCard(app: IosVerificationApplication) -> some View {
        let activeTier = userState.tierEnum != .none ? userState.tierEnum : IosVerificationTier.fromApi(app.tierCode)
        return VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 8) {
                IosVerificationBadge(tier: activeTier, size: 22)
                VStack(alignment: .leading, spacing: 2) {
                    Text(statusTitle(app.status, tier: activeTier)).font(.subheadline.bold())
                    Text(statusDetail(app)).font(.caption).foregroundColor(.secondary)
                }
            }
            HStack(spacing: 8) {
                if app.status == "awaiting_documents" {
                    Button("Verify Identity") { showCaptureSheet = true }
                        .buttonStyle(.borderedProminent)
                        .tint(accentRed)
                } else if app.status == "rejected" {
                    Button("Retry") { showCaptureSheet = true }
                        .buttonStyle(.borderedProminent)
                        .tint(accentRed)
                } else if app.status == "expired" {
                    Button("Renew") {
                        isRenewMode = true
                        showProviderSheet = true
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(accentRed)
                } else if app.status == "approved" {
                    if !userState.neverExpires {
                        Button("Renew") {
                            isRenewMode = true
                            showProviderSheet = true
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(accentRed)
                    }
                    Button("Cancel") { showCancelAlert = true }
                        .buttonStyle(.bordered)
                }
            }
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(cardBg)
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(cardBorder, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 16))
    }

    private var providerSheet: some View {
        NavigationStack {
            VStack(spacing: 14) {
                Text("Select Payment Provider")
                    .font(.headline.bold())
                Text("\(selectedCycle == "annual" ? selectedQuote.annualFormatted : selectedQuote.monthlyFormatted) · webhook verified")
                    .font(.subheadline)
                    .foregroundColor(.secondary)
                Button {
                    showProviderSheet = false
                    Task { await startCheckout(provider: "paystack") }
                } label: {
                    Text("Pay with Paystack")
                        .fontWeight(.bold)
                        .frame(maxWidth: .infinity, minHeight: 50)
                        .background(Color.blue.opacity(0.15))
                        .clipShape(RoundedRectangle(cornerRadius: 14))
                }
                Button {
                    showProviderSheet = false
                    Task { await startCheckout(provider: "paypal") }
                } label: {
                    Text("Pay with PayPal")
                        .fontWeight(.bold)
                        .frame(maxWidth: .infinity, minHeight: 50)
                        .background(Color.indigo.opacity(0.15))
                        .clipShape(RoundedRectangle(cornerRadius: 14))
                }
                Spacer()
            }
            .padding(20)
            .presentationDetents([.height(260)])
        }
    }

    private var captureInfoSheet: some View {
        NavigationStack {
            VStack(alignment: .leading, spacing: 14) {
                Text("Live Selfie & ID Verification")
                    .font(.headline.bold())
                Picker("Document", selection: $docType) {
                    Text("National ID").tag("national_id")
                    Text("Passport").tag("passport")
                    Text("Driver's License").tag("drivers_license")
                    Text("Residence Permit").tag("residence_permit")
                }
                .pickerStyle(.segmented)
                Text("Use the same live selfie and ID capture flow as account appeal. Gemini AI reviews submissions server-side with automatic admin fallback when unsure or unavailable.")
                    .font(.footnote)
                    .foregroundColor(.secondary)
                Spacer()
                Button("Close") { showCaptureSheet = false }
                    .buttonStyle(.borderedProminent)
                    .tint(accentRed)
                    .frame(maxWidth: .infinity)
            }
            .padding(20)
            .presentationDetents([.medium])
        }
    }

    private func statusTitle(_ status: String, tier: IosVerificationTier) -> String {
        switch status {
        case "awaiting_payment": return "Awaiting Payment Webhook"
        case "awaiting_documents": return "Ready for Selfie & ID"
        case "under_review": return "Under Review"
        case "manual_review": return "Manual Admin Review"
        case "approved": return "\(tier.label) Verified Active"
        case "rejected": return "Verification Rejected"
        case "expired": return "Verification Expired"
        case "cancelled": return "Verification Cancelled"
        default: return status.capitalized
        }
    }

    private func statusDetail(_ app: IosVerificationApplication) -> String {
        switch app.status {
        case "approved":
            if userState.neverExpires || app.tierCode == "basic" { return "Never expires." }
            let ms = userState.expiresAtMs > 0 ? userState.expiresAtMs : app.expiresAtMs
            if ms > 0 {
                let d = Date(timeIntervalSince1970: Double(ms) / 1000.0)
                let f = DateFormatter(); f.dateStyle = .medium
                return "Active until \(f.string(from: d))"
            }
            return "Active verification badge."
        case "manual_review":
            return app.aiSummary.isEmpty ? "Queued for manual admin review." : app.aiSummary
        case "rejected":
            return app.rejectionReason.isEmpty ? "Verification declined. Please retry." : app.rejectionReason
        default:
            return "Server-authoritative verification state."
        }
    }

    private func makeAuthedRequest(path: String, method: String = "GET", body: Data? = nil, idempotencyKey: String? = nil) -> URLRequest? {
        guard let token = sessionStore.accessToken, !token.isEmpty else { return nil }
        guard let url = URL(string: path, relativeTo: baseURL) else { return nil }
        var req = URLRequest(url: url)
        req.httpMethod = method
        req.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        if let idempotencyKey { req.setValue(idempotencyKey, forHTTPHeaderField: "Idempotency-Key") }
        req.httpBody = body
        return req
    }

    private func loadOverview() async {
        guard let req = makeAuthedRequest(path: "/v1/verification/overview") else { return }
        isLoading = true
        defer { isLoading = false }
        do {
            let (data, resp) = try await URLSession.shared.data(for: req)
            guard (resp as? HTTPURLResponse)?.statusCode == 200 else { return }
            let decoded = try JSONDecoder().decode(IosVerificationOverviewResponse.self, from: data)
            userState = decoded.state
            activeApp = decoded.application
            if !decoded.tiers.isEmpty { tiers = decoded.tiers }
        } catch {
            errorMessage = "Unable to refresh verification status."
        }
    }

    private func applyBasicTier() async {
        let payload = try? JSONSerialization.data(withJSONObject: ["tier_code": "basic", "billing_cycle": "none"])
        guard let req = makeAuthedRequest(path: "/v1/verification/applications", method: "POST", body: payload) else { return }
        isSubmitting = true
        errorMessage = nil
        defer { isSubmitting = false }
        do {
            let (data, resp) = try await URLSession.shared.data(for: req)
            guard let http = resp as? HTTPURLResponse, (200...299).contains(http.statusCode) else {
                errorMessage = "Unable to start verification."
                return
            }
            activeApp = try JSONDecoder().decode(IosVerificationApplication.self, from: data)
            showCaptureSheet = true
        } catch {
            errorMessage = "Network error while starting verification."
        }
    }

    private func startCheckout(provider: String) async {
        isSubmitting = true
        errorMessage = nil
        defer { isSubmitting = false }
        let key = "ver_\(UUID().uuidString.replacingOccurrences(of: "-", with: ""))"
        var appId = isRenewMode ? userState.applicationId : (activeApp?.applicationId ?? "")
        if !isRenewMode {
            let payload = try? JSONSerialization.data(withJSONObject: [
                "tier_code": selectedTier.rawValue,
                "billing_cycle": selectedCycle,
            ])
            guard let startReq = makeAuthedRequest(path: "/v1/verification/applications", method: "POST", body: payload) else { return }
            do {
                let (data, resp) = try await URLSession.shared.data(for: startReq)
                guard let http = resp as? HTTPURLResponse, (200...299).contains(http.statusCode) else {
                    errorMessage = "Unable to create application."
                    return
                }
                let app = try JSONDecoder().decode(IosVerificationApplication.self, from: data)
                activeApp = app
                appId = app.applicationId
            } catch {
                errorMessage = "Network error."
                return
            }
        }
        let path = isRenewMode ? "/v1/verification/renew/checkout" : "/v1/verification/applications/\(appId)/checkout"
        let body = try? JSONSerialization.data(withJSONObject: [
            "provider": provider,
            "idempotency_key": key,
            "expected_tier_version": selectedQuote.version,
        ])
        guard let checkoutReq = makeAuthedRequest(path: path, method: "POST", body: body, idempotencyKey: key) else { return }
        do {
            let (data, resp) = try await URLSession.shared.data(for: checkoutReq)
            if (resp as? HTTPURLResponse)?.statusCode == 409 {
                errorMessage = "Pricing updated. Reviewing latest rates."
                await loadOverview()
                return
            }
            guard let http = resp as? HTTPURLResponse, (200...299).contains(http.statusCode) else {
                errorMessage = "Checkout failed."
                return
            }
            let intent = try JSONDecoder().decode(IosVerificationIntentResponse.self, from: data)
            if let url = URL(string: intent.checkoutUrl), intent.checkoutUrl.hasPrefix("https://") {
                openURL(url)
            }
            statusMessage = "Waiting for server webhook confirmation."
        } catch {
            errorMessage = "Network error during checkout."
        }
    }

    private func cancelVerification() async {
        guard let req = makeAuthedRequest(path: "/v1/verification/cancel", method: "POST") else { return }
        do {
            let (data, resp) = try await URLSession.shared.data(for: req)
            if (resp as? HTTPURLResponse)?.statusCode == 200 {
                userState = try JSONDecoder().decode(IosUserVerificationState.self, from: data)
                statusMessage = "Verification cancelled."
                await loadOverview()
            }
        } catch {
            errorMessage = "Unable to cancel right now."
        }
    }
}
