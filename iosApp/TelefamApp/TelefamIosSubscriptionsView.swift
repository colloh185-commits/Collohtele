import SwiftUI

struct IosSubscriptionPlanDTO: Codable {
    let cycle: String
    let base_kes_minor: Int64
    let display_currency: String
    let display_formatted: String
    let paystack_currency: String
    let paystack_formatted: String
    let paypal_currency: String
    let paypal_formatted: String
    let savings_percent: Int
    let is_popular: Bool
    let is_default_pricing: Bool
}

struct IosCreatorGoalDTO: Codable {
    let creator_id: String
    let monthly_amount_kes_minor: Int64
    let annual_amount_kes_minor: Int64
    let subscriber_goal: Int64
    let is_custom_goal: Bool
}

struct IosActiveSubscriptionDTO: Codable, Identifiable {
    var id: String { subscription_id }
    let subscription_id: String
    let creator_id: String
    let creator_name: String
    let creator_username: String
    let creator_avatar_url: String
    let plan_cycle: String
    let status: String
    let display_formatted: String
    let expires_at_ms: Int64
    let auto_renew: Bool
}

struct IosSubscriberRowDTO: Codable, Identifiable {
    var id: String { subscription_id }
    let subscription_id: String
    let subscriber_id: String
    let full_name: String
    let username: String
    let avatar_url: String
    let plan_cycle: String
    let status: String
    let paid_formatted: String
    let expires_at_ms: Int64
}

struct IosOwnerSubHubDTO: Codable {
    let goal: IosCreatorGoalDTO
    let monthly_plan: IosSubscriptionPlanDTO
    let annual_plan: IosSubscriptionPlanDTO
    let subscribers_count: Int64
    let stars_earned: Int64
    let total_earnings_formatted: String
    let goal_progress_percent: Int
}

struct IosSubscribersPageDTO: Codable {
    let items: [IosSubscriberRowDTO]
    let next_cursor: String
}

struct IosMySubscriptionsDTO: Codable {
    let items: [IosActiveSubscriptionDTO]
}

struct IosCreatorPublicPlansDTO: Codable {
    struct CreatorInfo: Codable {
        let user_id: String
        let full_name: String
        let username: String
        let bio: String
        let avatar_url: String
    }
    let creator: CreatorInfo
    let is_following: Bool
    let monthly_plan: IosSubscriptionPlanDTO
    let annual_plan: IosSubscriptionPlanDTO
    let active_subscription: IosActiveSubscriptionDTO?
}

struct IosCheckoutIntentDTO: Codable {
    let intent_id: String
    let reference: String
    let provider: String
    let status: String
    let checkout_url: String
    let settlement_formatted: String
}

struct IosIntentStatusDTO: Codable {
    let intent_id: String
    let status: String
    let active_subscription: IosActiveSubscriptionDTO?
}

private struct IosCrownSparklesBadge: View {
    var size: CGFloat = 92
    var reducedMotion: Bool = false
    @State private var pulse = false

    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 16)
                .fill(
                    RadialGradient(
                        colors: [Color(red: 0.89, green: 0.04, blue: 0.14).opacity(0.65), Color(red: 0.05, green: 0.03, blue: 0.04)],
                        center: .center,
                        startRadius: 4,
                        endRadius: size * 0.65
                    )
                )
            Ellipse()
                .stroke(Color(red: 1.0, green: 0.82, blue: 0.25), lineWidth: 2.5)
                .frame(width: size * 0.62, height: size * 0.16)
                .offset(y: size * 0.26)
                .shadow(color: Color.orange.opacity(0.75), radius: 6)
            Image(systemName: "crown.fill")
                .resizable()
                .scaledToFit()
                .frame(width: size * 0.56)
                .foregroundStyle(
                    LinearGradient(
                        colors: [Color(red: 1.0, green: 0.91, blue: 0.48), Color(red: 0.92, green: 0.61, blue: 0.05)],
                        startPoint: .top,
                        endPoint: .bottom
                    )
                )
                .offset(y: -size * 0.04)
            Circle()
                .fill(Color(red: 0.92, green: 0.06, blue: 0.18))
                .frame(width: size * 0.12, height: size * 0.12)
                .offset(y: size * 0.04)
            ForEach(0..<4, id: \.self) { idx in
                let offsets: [(CGFloat, CGFloat)] = [(-0.34, -0.28), (0.34, -0.24), (-0.30, 0.22), (0.34, 0.20)]
                Image(systemName: "sparkle")
                    .font(.system(size: size * 0.13))
                    .foregroundColor(Color(red: 1.0, green: 0.92, blue: 0.56))
                    .opacity(reducedMotion ? 0.85 : (pulse ? 1.0 : 0.25))
                    .offset(x: offsets[idx].0 * size, y: offsets[idx].1 * size)
            }
        }
        .frame(width: size, height: size)
        .onAppear {
            guard !reducedMotion else { return }
            withAnimation(.easeInOut(duration: 1.6).repeatForever(autoreverses: true)) {
                pulse = true
            }
        }
    }
}

private struct IosPaystackMark: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 2.5) {
            RoundedRectangle(cornerRadius: 2).fill(Color(red: 0.0, green: 0.76, blue: 0.97)).frame(width: 22, height: 4)
            RoundedRectangle(cornerRadius: 2).fill(Color(red: 0.0, green: 0.76, blue: 0.97)).frame(width: 22, height: 4)
            RoundedRectangle(cornerRadius: 2).fill(Color(red: 0.0, green: 0.76, blue: 0.97)).frame(width: 15, height: 4)
            RoundedRectangle(cornerRadius: 2).fill(Color(red: 0.0, green: 0.76, blue: 0.97)).frame(width: 9, height: 4)
        }
    }
}

private struct IosPayPalMark: View {
    var body: some View {
        ZStack {
            Text("P").font(.system(size: 20, weight: .black)).foregroundColor(Color(red: 0.0, green: 0.19, blue: 0.53)).offset(x: -3, y: -2)
            Text("P").font(.system(size: 20, weight: .black)).foregroundColor(Color(red: 0.0, green: 0.47, blue: 0.76).opacity(0.92)).offset(x: 3, y: 2)
        }
    }
}

struct TelefamIosOwnerSubscriptionView: View {
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.dismiss) private var dismiss

    let baseURL: URL
    let sessionStore: TelefamSessionStore
    var reducedMotion: Bool = false

    @State private var selectedTab: Int = 0 // 0 Subscribers, 1 Goals, 2 Analytics
    @State private var hub: IosOwnerSubHubDTO? = nil
    @State private var subscribers: [IosSubscriberRowDTO] = []
    @State private var mySubscriptions: [IosActiveSubscriptionDTO] = []
    @State private var showMySubsSheet = false
    @State private var isLoading = false
    @State private var isSavingGoal = false
    @State private var monthlyInput = "99"
    @State private var annualInput = "999"
    @State private var goalInput = "100"
    @State private var errorMsg: String? = nil
    @State private var statusMsg: String? = nil

    private var screenBg: Color {
        colorScheme == .dark ? Color(red: 0.027, green: 0.027, blue: 0.035) : Color(red: 0.953, green: 0.961, blue: 0.976)
    }
    private var cardBg: Color {
        colorScheme == .dark ? Color(red: 0.071, green: 0.075, blue: 0.094) : .white
    }
    private var cardBorder: Color {
        colorScheme == .dark ? Color.white.opacity(0.10) : Color(red: 0.894, green: 0.910, blue: 0.941)
    }
    private let accentRed = Color(red: 0.898, green: 0.035, blue: 0.141)

    var body: some View {
        ZStack {
            screenBg.ignoresSafeArea()
            VStack(spacing: 0) {
                HStack {
                    Button { dismiss() } label: {
                        Image(systemName: "arrow.left").font(.system(size: 19, weight: .semibold)).frame(width: 48, height: 48)
                    }
                    .foregroundColor(colorScheme == .dark ? .white : .black)
                    Text("Subscription").font(.system(size: 20, weight: .bold)).foregroundColor(colorScheme == .dark ? .white : .black)
                    Spacer()
                    Menu {
                        Button("My Subscriptions") {
                            showMySubsSheet = true
                            Task { await loadMySubscriptions() }
                        }
                    } label: {
                        Image(systemName: "ellipsis").rotationEffect(.degrees(90)).frame(width: 48, height: 48)
                    }
                    .foregroundColor(colorScheme == .dark ? .white : .black)
                }
                .padding(.horizontal, 6)

                ScrollView {
                    VStack(spacing: 14) {
                        if let errorMsg {
                            Text(errorMsg).font(.caption).foregroundColor(accentRed).padding(10).frame(maxWidth: .infinity).background(accentRed.opacity(0.14)).cornerRadius(12)
                        }
                        if let statusMsg {
                            Text(statusMsg).font(.caption).foregroundColor(.green).padding(10).frame(maxWidth: .infinity).background(Color.green.opacity(0.14)).cornerRadius(12)
                        }

                        HStack(spacing: 12) {
                            IosCrownSparklesBadge(size: 88, reducedMotion: reducedMotion)
                            VStack(alignment: .leading, spacing: 4) {
                                Text("Subscription").font(.system(size: 19, weight: .bold))
                                Text("Let your audience support you with subscriptions").font(.system(size: 12.5)).foregroundColor(.secondary)
                            }
                            Spacer()
                            Button("Create Goal") { selectedTab = 1 }
                                .font(.system(size: 13, weight: .bold))
                                .padding(.horizontal, 14).frame(height: 44)
                                .background(accentRed).foregroundColor(.white).clipShape(Capsule())
                        }
                        .padding(14).background(cardBg).overlay(RoundedRectangle(cornerRadius: 20).stroke(cardBorder)).cornerRadius(20)

                        HStack(spacing: 0) {
                            statCol(icon: "crown.fill", color: .yellow, value: "\(hub?.subscribers_count ?? 0)", label: "Subscribers")
                            Divider().frame(height: 54)
                            statCol(icon: "star.fill", color: .yellow, value: "\(hub?.stars_earned ?? 0)", label: "Stars Earned")
                            Divider().frame(height: 54)
                            statCol(icon: "chart.bar.fill", color: accentRed, value: hub?.total_earnings_formatted ?? "Ksh 0", label: "Total Earnings")
                        }
                        .padding(.vertical, 14).background(cardBg).overlay(RoundedRectangle(cornerRadius: 18).stroke(cardBorder)).cornerRadius(18)

                        HStack(spacing: 4) {
                            tabButton("Subscribers", idx: 0)
                            tabButton("Goals", idx: 1)
                            tabButton("Analytics", idx: 2)
                        }
                        .padding(4).background(cardBg).overlay(Capsule().stroke(cardBorder)).clipShape(Capsule())

                        if selectedTab == 0 {
                            if subscribers.isEmpty {
                                VStack(spacing: 10) {
                                    Image(systemName: "crown.fill").foregroundColor(accentRed).font(.system(size: 24))
                                    Image(systemName: "person.3.fill").foregroundColor(.secondary).font(.system(size: 40))
                                    Text("No Subscribers Yet").font(.system(size: 17, weight: .bold))
                                    Text("Start receiving subscriptions from your fans and grow your community.")
                                        .font(.system(size: 13)).foregroundColor(.secondary).multilineTextAlignment(.center)
                                }
                                .padding(28).frame(maxWidth: .infinity).background(cardBg).overlay(RoundedRectangle(cornerRadius: 20).stroke(cardBorder)).cornerRadius(20)
                            } else {
                                ForEach(subscribers) { row in
                                    HStack {
                                        VStack(alignment: .leading) {
                                            Text(row.full_name.isEmpty ? row.username : row.full_name).font(.system(size: 15, weight: .bold))
                                            Text("@\(row.username) · \(row.plan_cycle.capitalized)").font(.caption).foregroundColor(.secondary)
                                        }
                                        Spacer()
                                        Text(row.paid_formatted).font(.system(size: 14, weight: .bold))
                                    }
                                    .padding(14).background(cardBg).overlay(RoundedRectangle(cornerRadius: 16).stroke(cardBorder)).cornerRadius(16)
                                }
                            }
                        } else if selectedTab == 1 {
                            VStack(alignment: .leading, spacing: 12) {
                                Text("Subscription Goal & Pricing").font(.system(size: 17, weight: .bold))
                                HStack(spacing: 8) {
                                    ForEach([50, 100, 299], id: \.self) { preset in
                                        Button("KES \(preset)") { monthlyInput = "\(preset)" }
                                            .font(.caption.bold())
                                            .frame(maxWidth: .infinity, minHeight: 44)
                                            .background(monthlyInput == "\(preset)" ? accentRed : cardBg)
                                            .foregroundColor(monthlyInput == "\(preset)" ? .white : .primary)
                                            .overlay(Capsule().stroke(cardBorder)).clipShape(Capsule())
                                    }
                                }
                                TextField("Monthly KES (50–50,000)", text: $monthlyInput).keyboardType(.numberPad).textFieldStyle(.roundedBorder)
                                TextField("Annual KES (50–50,000)", text: $annualInput).keyboardType(.numberPad).textFieldStyle(.roundedBorder)
                                TextField("Subscriber goal", text: $goalInput).keyboardType(.numberPad).textFieldStyle(.roundedBorder)
                                Button(isSavingGoal ? "Saving…" : "Save Goal") { Task { await saveGoal() } }
                                    .disabled(isSavingGoal)
                                    .font(.system(size: 15, weight: .bold))
                                    .frame(maxWidth: .infinity, minHeight: 48)
                                    .background(accentRed).foregroundColor(.white).clipShape(Capsule())
                            }
                            .padding(16).background(cardBg).overlay(RoundedRectangle(cornerRadius: 18).stroke(cardBorder)).cornerRadius(18)
                        } else {
                            VStack(alignment: .leading, spacing: 8) {
                                Text("Subscription Analytics").font(.system(size: 17, weight: .bold))
                                Text(hub?.total_earnings_formatted ?? "Ksh 0").font(.system(size: 26, weight: .bold))
                                Text("Active subscribers: \(hub?.subscribers_count ?? 0)").font(.subheadline).foregroundColor(.secondary)
                            }
                            .padding(18).frame(maxWidth: .infinity, alignment: .leading).background(cardBg).overlay(RoundedRectangle(cornerRadius: 18).stroke(cardBorder)).cornerRadius(18)
                        }
                    }
                    .padding(14)
                }
            }
        }
        .sheet(isPresented: $showMySubsSheet) {
            NavigationStack {
                List {
                    if mySubscriptions.isEmpty {
                        Text("No active subscriptions").foregroundColor(.secondary)
                    } else {
                        ForEach(mySubscriptions) { sub in
                            HStack {
                                VStack(alignment: .leading) {
                                    Text(sub.creator_name.isEmpty ? sub.creator_username : sub.creator_name).font(.headline)
                                    Text("\(sub.plan_cycle.capitalized) · \(sub.status.capitalized)").font(.caption).foregroundColor(.secondary)
                                }
                                Spacer()
                                if sub.status == "active" {
                                    Button("Unsubscribe") { Task { await unsubscribe(sub.subscription_id) } }
                                        .foregroundColor(accentRed)
                                }
                            }
                        }
                    }
                }
                .navigationTitle("My Subscriptions")
            }
        }
        .task { await loadHub() }
    }

    private func statCol(icon: String, color: Color, value: String, label: String) -> some View {
        VStack(spacing: 4) {
            Image(systemName: icon).foregroundColor(color).font(.system(size: 18))
            Text(value).font(.system(size: 18, weight: .bold))
            Text(label).font(.caption).foregroundColor(.secondary)
        }
        .frame(maxWidth: .infinity)
    }

    private func tabButton(_ title: String, idx: Int) -> some View {
        Button { selectedTab = idx } label: {
            Text(title)
                .font(.system(size: 13.5, weight: selectedTab == idx ? .bold : .medium))
                .frame(maxWidth: .infinity, minHeight: 44)
                .background(selectedTab == idx ? accentRed : Color.clear)
                .foregroundColor(selectedTab == idx ? .white : .secondary)
                .clipShape(Capsule())
        }
    }

    private func authRequest(_ path: String, method: String = "GET", body: Data? = nil) -> URLRequest? {
        guard let token = sessionStore.accessToken, !token.isEmpty else { return nil }
        var req = URLRequest(url: baseURL.appendingPathComponent(path))
        req.httpMethod = method
        req.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        if body != nil { req.setValue("application/json", forHTTPHeaderField: "Content-Type") }
        req.httpBody = body
        return req
    }

    private func loadHub() async {
        guard let req = authRequest("v1/subscriptions/creator/me") else { return }
        isLoading = true
        defer { isLoading = false }
        if let (data, resp) = try? await URLSession.shared.data(for: req),
           let http = resp as? HTTPURLResponse, http.statusCode == 200,
           let decoded = try? JSONDecoder().decode(IosOwnerSubHubDTO.self, from: data) {
            hub = decoded
            monthlyInput = "\(decoded.goal.monthly_amount_kes_minor / 100)"
            annualInput = "\(decoded.goal.annual_amount_kes_minor / 100)"
            goalInput = "\(max(decoded.goal.subscriber_goal, 100))"
        }
        if let subReq = authRequest("v1/subscriptions/creator/me/subscribers"),
           let (data, _) = try? await URLSession.shared.data(for: subReq),
           let page = try? JSONDecoder().decode(IosSubscribersPageDTO.self, from: data) {
            subscribers = page.items
        }
    }

    private func saveGoal() async {
        guard let m = Int64(monthlyInput), let a = Int64(annualInput),
              m >= 50, m <= 50_000, a >= 50, a <= 50_000 else {
            errorMsg = "Prices must be between KES 50 and KES 50,000."
            return
        }
        let target = Int64(goalInput) ?? 0
        let payload = try? JSONSerialization.data(withJSONObject: [
            "monthly_amount_kes_minor": m * 100,
            "annual_amount_kes_minor": a * 100,
            "subscriber_goal": target,
        ])
        guard let req = authRequest("v1/subscriptions/creator/me/goal", method: "PUT", body: payload) else { return }
        isSavingGoal = true
        errorMsg = nil
        defer { isSavingGoal = false }
        if let (data, resp) = try? await URLSession.shared.data(for: req),
           let http = resp as? HTTPURLResponse, http.statusCode == 200,
           let decoded = try? JSONDecoder().decode(IosOwnerSubHubDTO.self, from: data) {
            hub = decoded
            statusMsg = "Subscription goal saved"
            selectedTab = 0
        } else {
            errorMsg = "Unable to save goal."
        }
    }

    private func loadMySubscriptions() async {
        guard let req = authRequest("v1/subscriptions/me"),
              let (data, _) = try? await URLSession.shared.data(for: req),
              let page = try? JSONDecoder().decode(IosMySubscriptionsDTO.self, from: data) else { return }
        mySubscriptions = page.items
    }

    private func unsubscribe(_ subId: String) async {
        guard let req = authRequest("v1/subscriptions/\(subId)/unsubscribe", method: "POST"),
              let (_, resp) = try? await URLSession.shared.data(for: req),
              let http = resp as? HTTPURLResponse, http.statusCode == 200 else { return }
        await loadMySubscriptions()
    }
}

struct TelefamIosVisitorSubscribeView: View {
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL

    let creatorId: String
    let baseURL: URL
    let sessionStore: TelefamSessionStore
    var reducedMotion: Bool = false

    @State private var plans: IosCreatorPublicPlansDTO? = nil
    @State private var selectedCycle: String = "monthly"
    @State private var showProviderSheet = false
    @State private var isLoading = true
    @State private var isAwaitingWebhook = false
    @State private var errorMsg: String? = nil
    @State private var statusMsg: String? = nil

    private let accentRed = Color(red: 0.898, green: 0.035, blue: 0.141)
    private var screenBg: Color {
        colorScheme == .dark ? Color(red: 0.027, green: 0.027, blue: 0.035) : Color(red: 0.953, green: 0.961, blue: 0.976)
    }
    private var cardBg: Color {
        colorScheme == .dark ? Color(red: 0.071, green: 0.075, blue: 0.094) : .white
    }

    var body: some View {
        ZStack {
            screenBg.ignoresSafeArea()
            VStack(spacing: 0) {
                HStack {
                    Button { dismiss() } label: {
                        Image(systemName: "arrow.left").font(.system(size: 19, weight: .semibold)).frame(width: 48, height: 48)
                    }
                    .foregroundColor(colorScheme == .dark ? .white : .black)
                    Text("Subscribe").font(.system(size: 20, weight: .bold))
                    Spacer()
                }
                .padding(.horizontal, 6)

                ScrollView {
                    VStack(spacing: 14) {
                        if let errorMsg { Text(errorMsg).font(.caption).foregroundColor(accentRed) }
                        if let statusMsg { Text(statusMsg).font(.caption).foregroundColor(.green) }

                        if let p = plans {
                            HStack(spacing: 12) {
                                VStack(alignment: .leading, spacing: 4) {
                                    Text("Subscribe to").font(.system(size: 19, weight: .bold)).foregroundColor(.white)
                                    Text(p.creator.full_name.isEmpty ? p.creator.username : p.creator.full_name)
                                        .font(.system(size: 19, weight: .bold)).foregroundColor(Color(red: 1, green: 0.28, blue: 0.36))
                                    Text("Get exclusive content, support my work and be part of the journey.")
                                        .font(.caption).foregroundColor(.white.opacity(0.85))
                                }
                                Spacer()
                                IosCrownSparklesBadge(size: 98, reducedMotion: reducedMotion)
                            }
                            .padding(14)
                            .background(LinearGradient(colors: [Color(red: 0.26, green: 0.02, blue: 0.04), Color(red: 0.71, green: 0.03, blue: 0.10)], startPoint: .leading, endPoint: .trailing))
                            .cornerRadius(20)

                            VStack(alignment: .leading, spacing: 12) {
                                perkRow("lock.fill", "Access exclusive content", .primary)
                                perkRow("star.fill", "Support the creator", .yellow)
                                perkRow("checkmark.seal.fill", "Get a special subscriber badge", accentRed)
                                perkRow("gift.fill", "Enjoy more perks", accentRed)
                            }
                            .padding(16).frame(maxWidth: .infinity, alignment: .leading).background(cardBg).cornerRadius(18)

                            if let active = p.active_subscription {
                                VStack(alignment: .leading, spacing: 8) {
                                    Text("\(active.plan_cycle.capitalized) Plan · \(active.status.capitalized)").font(.headline)
                                    Text(active.display_formatted).font(.title2.bold())
                                    HStack {
                                        if active.status == "active" {
                                            Button("Unsubscribe") { Task { await unsubscribe(active.subscription_id) } }
                                                .frame(maxWidth: .infinity, minHeight: 48)
                                                .overlay(Capsule().stroke(Color.gray.opacity(0.4)))
                                        }
                                        Button("Renew") { showProviderSheet = true }
                                            .frame(maxWidth: .infinity, minHeight: 48)
                                            .background(accentRed).foregroundColor(.white).clipShape(Capsule())
                                    }
                                }
                                .padding(16).background(cardBg).overlay(RoundedRectangle(cornerRadius: 18).stroke(accentRed, lineWidth: 1.5)).cornerRadius(18)
                            }

                            planCard(p.monthly_plan, title: "Monthly Subscription", cycle: "monthly", popular: true)
                            planCard(p.annual_plan, title: "Annual Subscription", cycle: "annual", popular: false)

                            if p.active_subscription == nil {
                                Button("Subscribe Now") { showProviderSheet = true }
                                    .font(.system(size: 16, weight: .bold))
                                    .frame(maxWidth: .infinity, minHeight: 52)
                                    .background(accentRed).foregroundColor(.white).clipShape(Capsule())
                            }

                            if isAwaitingWebhook {
                                HStack(spacing: 8) {
                                    ProgressView()
                                    Text("Awaiting provider confirmation").font(.caption)
                                }
                            }

                            HStack(spacing: 8) {
                                Text("Powered by").font(.caption).foregroundColor(.secondary)
                                IosPaystackMark()
                                Text("Paystack &").font(.caption.bold())
                                IosPayPalMark()
                                Text("PayPal").font(.caption.bold())
                            }
                            .padding(.top, 4)
                        } else if isLoading {
                            ProgressView().padding(32)
                        }
                    }
                    .padding(14)
                }
            }
        }
        .sheet(isPresented: $showProviderSheet) {
            VStack(spacing: 14) {
                Text("Select payment method").font(.headline)
                Button { Task { await startCheckout("paystack") } } label: {
                    HStack { IosPaystackMark(); Text("Paystack").bold(); Spacer() }
                        .padding().background(cardBg).cornerRadius(14)
                }
                Button { Task { await startCheckout("paypal") } } label: {
                    HStack { IosPayPalMark(); Text("PayPal").bold(); Spacer() }
                        .padding().background(cardBg).cornerRadius(14)
                }
                Spacer()
            }
            .padding(20)
            .presentationDetents([.height(260)])
        }
        .task { await loadPlans() }
    }

    private func perkRow(_ icon: String, _ title: String, _ tint: Color) -> some View {
        HStack(spacing: 12) {
            Image(systemName: icon).foregroundColor(tint).frame(width: 22)
            Text(title).font(.system(size: 15, weight: .medium))
        }
    }

    private func planCard(_ plan: IosSubscriptionPlanDTO, title: String, cycle: String, popular: Bool) -> some View {
        let selected = selectedCycle == cycle
        return Button { selectedCycle = cycle } label: {
            HStack {
                Image(systemName: cycle == "annual" ? "calendar.badge.clock" : "calendar").font(.title2).foregroundColor(accentRed)
                VStack(alignment: .leading, spacing: 2) {
                    Text(title).font(.system(size: 16, weight: .bold))
                    Text("\(plan.display_formatted) / \(cycle == "annual" ? "year" : "month")").font(.subheadline.bold())
                }
                Spacer()
                Image(systemName: selected ? "checkmark.circle.fill" : "circle").foregroundColor(selected ? accentRed : .secondary).font(.title3)
            }
            .padding(16)
            .background(cardBg)
            .overlay(RoundedRectangle(cornerRadius: 18).stroke(selected ? accentRed : Color.gray.opacity(0.25), lineWidth: selected ? 2 : 1))
            .cornerRadius(18)
            .overlay(alignment: .topTrailing) {
                if popular {
                    Text("Most Popular").font(.caption2.bold()).foregroundColor(.white)
                        .padding(.horizontal, 10).padding(.vertical, 4).background(accentRed).clipShape(Capsule())
                        .offset(x: -10, y: -10)
                }
            }
        }
        .foregroundColor(colorScheme == .dark ? .white : .black)
    }

    private func authRequest(_ path: String, method: String = "GET", body: Data? = nil, idemp: String? = nil) -> URLRequest? {
        guard let token = sessionStore.accessToken, !token.isEmpty else { return nil }
        var req = URLRequest(url: baseURL.appendingPathComponent(path))
        req.httpMethod = method
        req.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        if let idemp { req.setValue(idemp, forHTTPHeaderField: "Idempotency-Key") }
        if body != nil { req.setValue("application/json", forHTTPHeaderField: "Content-Type") }
        req.httpBody = body
        return req
    }

    private func loadPlans() async {
        guard let req = authRequest("v1/subscriptions/creators/\(creatorId)") else { isLoading = false; return }
        if let (data, resp) = try? await URLSession.shared.data(for: req),
           let http = resp as? HTTPURLResponse, http.statusCode == 200,
           let decoded = try? JSONDecoder().decode(IosCreatorPublicPlansDTO.self, from: data) {
            plans = decoded
        } else {
            errorMsg = "Unable to load subscription plans."
        }
        isLoading = false
    }

    private func startCheckout(_ provider: String) async {
        showProviderSheet = false
        let idemp = "sub_\(UUID().uuidString)"
        let payload = try? JSONSerialization.data(withJSONObject: [
            "creator_id": creatorId,
            "plan_cycle": selectedCycle,
            "provider": provider,
            "idempotency_key": idemp,
        ])
        guard let req = authRequest("v1/subscriptions/checkout", method: "POST", body: payload, idemp: idemp) else { return }
        if let (data, resp) = try? await URLSession.shared.data(for: req),
           let http = resp as? HTTPURLResponse, http.statusCode == 200,
           let intent = try? JSONDecoder().decode(IosCheckoutIntentDTO.self, from: data) {
            isAwaitingWebhook = true
            if let url = URL(string: intent.checkout_url), url.scheme?.lowercased() == "https" {
                openURL(url)
            }
            for _ in 0..<45 {
                try? await Task.sleep(nanoseconds: 4_000_000_000)
                if let stReq = authRequest("v1/subscriptions/intents/\(intent.intent_id)"),
                   let (stData, _) = try? await URLSession.shared.data(for: stReq),
                   let st = try? JSONDecoder().decode(IosIntentStatusDTO.self, from: stData) {
                    if st.status == "completed" {
                        isAwaitingWebhook = false
                        statusMsg = "Subscription confirmed!"
                        await loadPlans()
                        break
                    } else if st.status == "failed" || st.status == "expired" {
                        isAwaitingWebhook = false
                        errorMsg = "Payment did not complete."
                        break
                    }
                }
            }
        } else {
            errorMsg = "Unable to start checkout."
        }
    }

    private func unsubscribe(_ subId: String) async {
        guard let req = authRequest("v1/subscriptions/\(subId)/unsubscribe", method: "POST"),
              let (_, resp) = try? await URLSession.shared.data(for: req),
              let http = resp as? HTTPURLResponse, http.statusCode == 200 else { return }
        statusMsg = "Auto-renew cancelled. Access remains until expiry."
        await loadPlans()
    }
}
