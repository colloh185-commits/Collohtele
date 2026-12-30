import AVFoundation
import CoreImage.CIFilterBuiltins
import SwiftUI
import UIKit

private let linkCrimson = Color(red: 0.902, green: 0.0, blue: 0.137)
private let linkOnlineGreen = Color(red: 0.133, green: 0.773, blue: 0.369)

struct IosDeviceLinkChallenge: Decodable {
    let challengeId: String
    let mode: String
    let qrPayload: String
    let linkCode: String
    let pollToken: String
    let status: String
    let ttlSeconds: Int
    let expiresAtMs: Int64

    enum CodingKeys: String, CodingKey {
        case challengeId = "challenge_id"
        case mode
        case qrPayload = "qr_payload"
        case linkCode = "link_code"
        case pollToken = "poll_token"
        case status
        case ttlSeconds = "ttl_seconds"
        case expiresAtMs = "expires_at_ms"
    }
}

struct IosDeviceLinkInfo: Decodable, Identifiable {
    var id: String { "\(deviceName)|\(platform)|\(ipMasked)" }
    let deviceName: String
    let platform: String
    let location: String
    let ipMasked: String

    enum CodingKeys: String, CodingKey {
        case deviceName = "device_name"
        case platform
        case location
        case ipMasked = "ip_masked"
    }
}

struct IosActiveLinkedDevice: Decodable, Identifiable {
    var id: String { deviceId }
    let deviceId: String
    let deviceName: String
    let platform: String
    let location: String
    let ipMasked: String
    let online: Bool
    let isCurrent: Bool
    let lastActiveMs: Int64

    enum CodingKeys: String, CodingKey {
        case deviceId = "device_id"
        case deviceName = "device_name"
        case platform
        case location
        case ipMasked = "ip_masked"
        case online
        case isCurrent = "is_current"
        case lastActiveMs = "last_active_ms"
    }
}

private struct IosDeviceLinkPreviewResponse: Decodable {
    let challengeId: String
    let status: String
    let targetDevice: IosDeviceLinkInfo

    enum CodingKeys: String, CodingKey {
        case challengeId = "challenge_id"
        case status
        case targetDevice = "target_device"
    }
}

private struct IosDeviceLinkStatusResponse: Decodable {
    let status: String
    let pendingDevice: IosDeviceLinkInfo?

    enum CodingKeys: String, CodingKey {
        case status
        case pendingDevice = "pending_device"
    }
}

private struct IosActiveDevicesResponse: Decodable {
    let devices: [IosActiveLinkedDevice]
}

private enum IosLinkStep {
    case hub, scanner, enterCode, confirmDevice, loginProgress, syncing, success
}

struct TelefamIosLinkDevicesView: View {
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.dismiss) private var dismiss

    let baseURL: URL
    let sessionStore: TelefamIosSessionStore

    @State private var step: IosLinkStep = .hub
    @State private var challenge: IosDeviceLinkChallenge? = nil
    @State private var remainingSeconds: Int = 600
    @State private var activeDevices: [IosActiveLinkedDevice] = []
    @State private var isLoading: Bool = false
    @State private var isSubmitting: Bool = false
    @State private var codeCopied: Bool = false
    @State private var codeInput: String = ""
    @State private var codeError: String? = nil
    @State private var bannerError: String? = nil
    @State private var bannerSuccess: String? = nil
    @State private var confirmChallengeId: String? = nil
    @State private var confirmDevice: IosDeviceLinkInfo? = nil
    @State private var selectedDevice: IosActiveLinkedDevice? = nil
    @State private var showLogoutAllConfirm: Bool = false
    @State private var syncProgress: Double = 0.0

    private let countdownTimer = Timer.publish(every: 1.0, on: .main, in: .common).autoconnect()
    private let pollTimer = Timer.publish(every: 2.5, on: .main, in: .common).autoconnect()

    private var screenBg: Color {
        colorScheme == .dark ? .black : Color(red: 0.953, green: 0.961, blue: 0.976)
    }
    private var cardBg: Color {
        colorScheme == .dark ? Color(red: 0.078, green: 0.078, blue: 0.09) : .white
    }
    private var cardBorder: Color {
        colorScheme == .dark ? Color(red: 0.145, green: 0.145, blue: 0.165) : Color(red: 0.894, green: 0.906, blue: 0.933)
    }
    private var primaryText: Color {
        colorScheme == .dark ? .white : Color(red: 0.059, green: 0.09, blue: 0.165)
    }
    private var mutedText: Color {
        colorScheme == .dark ? Color(red: 0.612, green: 0.639, blue: 0.686) : Color(red: 0.392, green: 0.455, blue: 0.545)
    }

    private var formattedCountdown: String {
        let clamped = max(0, remainingSeconds)
        if clamped == 600 { return "10 minutes" }
        return String(format: "%02d:%02d", clamped / 60, clamped % 60)
    }

    private var spacedLinkCode: String {
        guard let code = challenge?.linkCode, !code.isEmpty else { return "— — — — — — — —" }
        return code.uppercased().map { String($0) }.joined(separator: " ")
    }

    var body: some View {
        ZStack {
            screenBg.ignoresSafeArea()

            VStack(spacing: 0) {
                // Header
                HStack(spacing: 8) {
                    Button { dismiss() } label: {
                        Image(systemName: "arrow.left")
                            .font(.system(size: 19, weight: .semibold))
                            .foregroundColor(primaryText)
                            .frame(width: 48, height: 48)
                    }
                    .accessibilityLabel("Back")

                    Text("Link Devices")
                        .font(.system(size: 21, weight: .bold))
                        .foregroundColor(primaryText)

                    Spacer()

                    Button { Task { await refreshChallenge() } } label: {
                        Image(systemName: "arrow.clockwise")
                            .font(.system(size: 17, weight: .semibold))
                            .foregroundColor(mutedText)
                            .frame(width: 48, height: 48)
                    }
                    .accessibilityLabel("Refresh link code")
                }
                .padding(.horizontal, 8)

                ScrollView {
                    VStack(spacing: 14) {
                        if let bannerError, !bannerError.isEmpty {
                            feedbackBanner(text: bannerError, isError: true)
                        } else if let bannerSuccess, !bannerSuccess.isEmpty {
                            feedbackBanner(text: bannerSuccess, isError: false)
                        }

                        heroCard
                        qrSplitCard
                        orDivider
                        linkCodeCard
                        infoStripCard
                        activeDevicesSection
                        logoutAllRow
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 8)
                }
            }

            if step == .enterCode {
                enterCodeOverlay
            }
            if step == .confirmDevice, let info = confirmDevice {
                confirmDeviceOverlay(info: info)
            }
            if step == .loginProgress || step == .syncing || step == .success {
                statusOverlay
            }
        }
        .fullScreenCover(isPresented: Binding(get: { step == .scanner }, set: { if !$0 && step == .scanner { step = .hub } })) {
            IosQrScannerView(
                onClose: { step = .hub },
                onEnterCode: { step = .enterCode },
                onScanned: { payload in
                    step = .hub
                    Task { await previewLink(qrPayload: payload, linkCode: "") }
                }
            )
        }
        .alert(item: $selectedDevice) { dev in
            if dev.isCurrent {
                return Alert(
                    title: Text(dev.deviceName),
                    message: Text("\(dev.platform.capitalized) • \(dev.location)\nIP: \(dev.ipMasked)\nThis device"),
                    dismissButton: .default(Text("Close"))
                )
            }
            return Alert(
                title: Text(dev.deviceName),
                message: Text("\(dev.platform.capitalized) • \(dev.location)\nIP: \(dev.ipMasked)"),
                primaryButton: .destructive(Text("Log Out")) {
                    Task { await revokeDevice(dev) }
                },
                secondaryButton: .cancel()
            )
        }
        .alert("Log Out Other Devices?", isPresented: $showLogoutAllConfirm) {
            Button("Log Out All", role: .destructive) {
                Task { await logoutOtherDevices() }
            }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Every linked device except this one will be signed out immediately.")
        }
        .task {
            await refreshChallenge()
            await refreshActiveDevices()
        }
        .onReceive(countdownTimer) { _ in
            guard remainingSeconds > 0 else { return }
            remainingSeconds -= 1
            if remainingSeconds == 0 && step == .hub {
                Task { await refreshChallenge() }
            }
        }
        .onReceive(pollTimer) { _ in
            guard step == .hub, let ch = challenge else { return }
            Task { await pollChallenge(id: ch.challengeId, pollToken: ch.pollToken) }
        }
    }

    private func feedbackBanner(text: String, isError: Bool) -> some View {
        HStack(spacing: 10) {
            Image(systemName: isError ? "info.circle.fill" : "checkmark.circle.fill")
                .foregroundColor(isError ? linkCrimson : linkOnlineGreen)
            Text(text)
                .font(.system(size: 13))
                .foregroundColor(primaryText)
            Spacer()
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 10)
        .background(
            RoundedRectangle(cornerRadius: 14)
                .fill((isError ? linkCrimson : linkOnlineGreen).opacity(0.14))
        )
        .overlay(
            RoundedRectangle(cornerRadius: 14)
                .stroke((isError ? linkCrimson : linkOnlineGreen).opacity(0.45), lineWidth: 1)
        )
    }

    private var heroCard: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 8) {
                (Text("Link Your\n").foregroundColor(primaryText) + Text("Device").foregroundColor(linkCrimson))
                    .font(.system(size: 27, weight: .heavy))
                    .lineSpacing(2)
                Text("Scan the QR code or use the code below to log in to Telefam on other devices.")
                    .font(.system(size: 13))
                    .foregroundColor(mutedText)
            }
            Spacer()
            ZStack {
                RoundedRectangle(cornerRadius: 16)
                    .fill(
                        LinearGradient(
                            colors: [Color(red: 0.25, green: 0.02, blue: 0.06), Color(red: 0.08, green: 0.02, blue: 0.03)],
                            startPoint: .topTrailing,
                            endPoint: .bottomLeading
                        )
                    )
                HStack(spacing: 6) {
                    Image(systemName: "iphone")
                        .font(.system(size: 32, weight: .medium))
                        .foregroundColor(linkCrimson)
                    Image(systemName: "laptopcomputer")
                        .font(.system(size: 36, weight: .medium))
                        .foregroundColor(.white.opacity(0.92))
                }
            }
            .frame(width: 128, height: 104)
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(linkCrimson.opacity(0.45), lineWidth: 1))
        }
        .padding(16)
        .background(RoundedRectangle(cornerRadius: 22).fill(cardBg))
        .overlay(RoundedRectangle(cornerRadius: 22).stroke(cardBorder, lineWidth: 1))
    }

    private var qrSplitCard: some View {
        HStack(spacing: 14) {
            ZStack {
                RoundedRectangle(cornerRadius: 16).fill(Color.white)
                if let payload = challenge?.qrPayload, let img = generateQRImage(from: payload) {
                    Image(uiImage: img)
                        .interpolation(.none)
                        .resizable()
                        .scaledToFit()
                        .padding(10)
                } else {
                    ProgressView().tint(linkCrimson)
                }
            }
            .frame(width: 142, height: 142)

            Rectangle().fill(cardBorder).frame(width: 1, height: 120)

            VStack(spacing: 12) {
                Button {
                    bannerError = nil
                    step = .scanner
                } label: {
                    HStack(spacing: 8) {
                        Image(systemName: "qrcode.viewfinder")
                        Text("Scan QR Code").font(.system(size: 14, weight: .bold))
                    }
                    .foregroundColor(.white)
                    .frame(maxWidth: .infinity, minHeight: 48)
                    .background(Capsule().fill(linkCrimson))
                }
                Text("Open Telefam on another device and scan the code.")
                    .font(.system(size: 12.5))
                    .foregroundColor(mutedText)
                    .multilineTextAlignment(.center)
            }
        }
        .padding(16)
        .background(RoundedRectangle(cornerRadius: 22).fill(cardBg))
        .overlay(RoundedRectangle(cornerRadius: 22).stroke(cardBorder, lineWidth: 1))
    }

    private var orDivider: some View {
        HStack {
            Rectangle().fill(cardBorder).frame(height: 1)
            Text("OR")
                .font(.system(size: 12, weight: .bold))
                .foregroundColor(primaryText)
                .padding(.horizontal, 14)
                .padding(.vertical, 5)
                .background(Capsule().fill(cardBg))
                .overlay(Capsule().stroke(cardBorder, lineWidth: 1))
            Rectangle().fill(cardBorder).frame(height: 1)
        }
    }

    private var linkCodeCard: some View {
        VStack(spacing: 14) {
            HStack(spacing: 12) {
                ZStack {
                    RoundedRectangle(cornerRadius: 16).fill(colorScheme == .dark ? Color(red: 0.11, green: 0.11, blue: 0.13) : Color(red: 0.94, green: 0.95, blue: 0.97))
                    Image(systemName: "lock.shield")
                        .font(.system(size: 24, weight: .medium))
                        .foregroundColor(primaryText)
                }
                .frame(width: 56, height: 56)

                VStack(alignment: .leading, spacing: 3) {
                    Text("Your Link Code")
                        .font(.system(size: 12.5))
                        .foregroundColor(mutedText)
                    Text(spacedLinkCode)
                        .font(.system(size: 18, weight: .heavy, design: .monospaced))
                        .foregroundColor(primaryText)
                        .lineLimit(1)
                        .minimumScaleFactor(0.75)
                    HStack(spacing: 5) {
                        Image(systemName: "clock").font(.system(size: 12))
                        Text("Expires in \(formattedCountdown)").font(.system(size: 12))
                    }
                    .foregroundColor(mutedText)
                }

                Spacer()

                Button {
                    if let code = challenge?.linkCode, !code.isEmpty {
                        UIPasteboard.general.string = code
                        codeCopied = true
                        DispatchQueue.main.asyncAfter(deadline: .now() + 2.0) { codeCopied = false }
                    }
                } label: {
                    HStack(spacing: 6) {
                        Image(systemName: codeCopied ? "checkmark" : "doc.on.doc")
                        Text(codeCopied ? "Copied" : "Copy Code")
                    }
                    .font(.system(size: 13, weight: .bold))
                    .foregroundColor(.white)
                    .padding(.horizontal, 14)
                    .frame(minHeight: 48)
                    .background(Capsule().fill(codeCopied ? linkOnlineGreen : linkCrimson))
                }
            }

            Button {
                codeInput = ""
                codeError = nil
                step = .enterCode
            } label: {
                HStack(spacing: 10) {
                    Image(systemName: "keyboard")
                    Text("Enter Code Instead").font(.system(size: 14.5, weight: .bold))
                }
                .foregroundColor(primaryText)
                .frame(maxWidth: .infinity, minHeight: 48)
                .background(RoundedRectangle(cornerRadius: 14).fill(colorScheme == .dark ? Color(red: 0.04, green: 0.04, blue: 0.05) : .white))
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(linkCrimson, lineWidth: 1.5))
            }
        }
        .padding(16)
        .background(RoundedRectangle(cornerRadius: 22).fill(cardBg))
        .overlay(RoundedRectangle(cornerRadius: 22).stroke(cardBorder, lineWidth: 1))
    }

    private var infoStripCard: some View {
        HStack(spacing: 14) {
            Image(systemName: "info.circle")
                .font(.system(size: 21))
                .foregroundColor(primaryText)
            Text("You can also copy the code and open it on another device to link your account.")
                .font(.system(size: 13))
                .foregroundColor(mutedText)
            Spacer()
        }
        .padding(16)
        .background(RoundedRectangle(cornerRadius: 18).fill(cardBg))
        .overlay(RoundedRectangle(cornerRadius: 18).stroke(cardBorder, lineWidth: 1))
    }

    private var activeDevicesSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text("Active Devices").font(.system(size: 20, weight: .bold)).foregroundColor(primaryText)
                    Text("Devices currently linked to your account").font(.system(size: 13)).foregroundColor(mutedText)
                }
                Spacer()
            }

            VStack(spacing: 0) {
                if isLoading && activeDevices.isEmpty {
                    ProgressView().tint(linkCrimson).padding(.vertical, 24)
                } else if activeDevices.isEmpty {
                    Text("No active sessions found")
                        .font(.system(size: 13.5))
                        .foregroundColor(mutedText)
                        .padding(.vertical, 22)
                } else {
                    ForEach(Array(activeDevices.enumerated()), id: \.element.id) { idx, dev in
                        Button { selectedDevice = dev } label: {
                            HStack(spacing: 14) {
                                Image(systemName: ["macos", "windows", "linux", "desktop"].contains(dev.platform.lowercased()) ? "laptopcomputer" : "iphone")
                                    .font(.system(size: 24))
                                    .foregroundColor(primaryText)
                                    .frame(width: 36)
                                VStack(alignment: .leading, spacing: 3) {
                                    Text(dev.deviceName)
                                        .font(.system(size: 15.5, weight: .bold))
                                        .foregroundColor(primaryText)
                                    Text("\(dev.platform.capitalized) • \(dev.location)")
                                        .font(.system(size: 13))
                                        .foregroundColor(mutedText)
                                    HStack(spacing: 6) {
                                        Circle()
                                            .fill(dev.online ? linkOnlineGreen : mutedText)
                                            .frame(width: 8, height: 8)
                                        Text(dev.online ? "Online" : "Offline")
                                            .font(.system(size: 12, weight: dev.online ? .semibold : .regular))
                                            .foregroundColor(dev.online ? linkOnlineGreen : mutedText)
                                    }
                                }
                                Spacer()
                                Image(systemName: "chevron.right").foregroundColor(mutedText)
                            }
                            .padding(.horizontal, 18)
                            .padding(.vertical, 14)
                        }
                        if idx < activeDevices.count - 1 {
                            Divider().background(cardBorder).padding(.horizontal, 16)
                        }
                    }
                }
            }
            .frame(maxWidth: .infinity)
            .background(RoundedRectangle(cornerRadius: 20).fill(cardBg))
            .overlay(RoundedRectangle(cornerRadius: 20).stroke(cardBorder, lineWidth: 1))
        }
        .padding(.top, 4)
    }

    private var logoutAllRow: some View {
        Button { showLogoutAllConfirm = true } label: {
            HStack(spacing: 14) {
                Image(systemName: "rectangle.portrait.and.arrow.right")
                    .font(.system(size: 24, weight: .semibold))
                    .foregroundColor(linkCrimson)
                VStack(alignment: .leading, spacing: 2) {
                    Text("Log Out from All Devices")
                        .font(.system(size: 15.5, weight: .bold))
                        .foregroundColor(primaryText)
                    Text("Sign out from all devices except this one.")
                        .font(.system(size: 12.5))
                        .foregroundColor(mutedText)
                }
                Spacer()
                Image(systemName: "chevron.right").foregroundColor(mutedText)
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 16)
            .background(RoundedRectangle(cornerRadius: 20).fill(cardBg))
            .overlay(RoundedRectangle(cornerRadius: 20).stroke(cardBorder, lineWidth: 1))
        }
        .padding(.bottom, 20)
    }

    private var enterCodeOverlay: some View {
        ZStack {
            Color.black.opacity(0.68).ignoresSafeArea().onTapGesture { step = .hub }
            VStack(alignment: .leading, spacing: 16) {
                Text("Enter Link Code").font(.system(size: 19, weight: .bold)).foregroundColor(primaryText)
                TextField("7K9Q2F4B", text: $codeInput)
                    .textInputAutocapitalization(.characters)
                    .autocorrectionDisabled()
                    .font(.system(size: 18, weight: .bold, design: .monospaced))
                    .padding(14)
                    .background(RoundedRectangle(cornerRadius: 14).stroke(linkCrimson, lineWidth: 1.5))
                if let codeError {
                    Text(codeError).font(.system(size: 12.5)).foregroundColor(linkCrimson)
                }
                HStack(spacing: 10) {
                    Button("Cancel") { step = .hub }
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .foregroundColor(mutedText)
                        .background(RoundedRectangle(cornerRadius: 14).stroke(cardBorder, lineWidth: 1))
                    Button {
                        Task { await previewLink(qrPayload: "", linkCode: codeInput) }
                    } label: {
                        Text("Continue").fontWeight(.bold).foregroundColor(.white)
                            .frame(maxWidth: .infinity, minHeight: 48)
                            .background(RoundedRectangle(cornerRadius: 14).fill(linkCrimson))
                    }
                    .disabled(isSubmitting || codeInput.count < 8)
                }
            }
            .padding(22)
            .background(RoundedRectangle(cornerRadius: 24).fill(cardBg))
            .padding(.horizontal, 20)
        }
    }

    private func confirmDeviceOverlay(info: IosDeviceLinkInfo) -> some View {
        ZStack {
            Color.black.opacity(0.72).ignoresSafeArea()
            VStack(spacing: 16) {
                Image(systemName: "lock.shield.fill").font(.system(size: 36)).foregroundColor(linkCrimson)
                Text("Link New Device?").font(.system(size: 20, weight: .bold)).foregroundColor(primaryText)
                VStack(spacing: 6) {
                    Text(info.deviceName).font(.system(size: 16, weight: .bold)).foregroundColor(primaryText)
                    Text("\(info.platform.capitalized) • \(info.location)").font(.system(size: 13)).foregroundColor(mutedText)
                    if !info.ipMasked.isEmpty {
                        Text("IP: \(info.ipMasked)").font(.system(size: 12, design: .monospaced)).foregroundColor(mutedText)
                    }
                }
                .frame(maxWidth: .infinity)
                .padding(14)
                .background(RoundedRectangle(cornerRadius: 16).fill(cardBorder.opacity(0.35)))
                HStack(spacing: 10) {
                    Button("Cancel") { Task { await respondConfirm(approve: false) } }
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .foregroundColor(primaryText)
                        .background(RoundedRectangle(cornerRadius: 14).stroke(cardBorder, lineWidth: 1))
                    Button { Task { await respondConfirm(approve: true) } } label: {
                        Text("Link Device").fontWeight(.bold).foregroundColor(.white)
                            .frame(maxWidth: .infinity, minHeight: 48)
                            .background(RoundedRectangle(cornerRadius: 14).fill(linkCrimson))
                    }
                }
            }
            .padding(22)
            .background(RoundedRectangle(cornerRadius: 24).fill(cardBg))
            .padding(.horizontal, 20)
        }
    }

    private var statusOverlay: some View {
        ZStack {
            Color.black.opacity(0.78).ignoresSafeArea()
            VStack(spacing: 16) {
                if step == .success {
                    Image(systemName: "checkmark.circle.fill").font(.system(size: 48)).foregroundColor(linkOnlineGreen)
                    Text("Device Linked").font(.system(size: 21, weight: .bold)).foregroundColor(primaryText)
                    Button {
                        step = .hub
                        Task { await refreshActiveDevices(); await refreshChallenge() }
                    } label: {
                        Text("Done").fontWeight(.bold).foregroundColor(.white)
                            .frame(maxWidth: .infinity, minHeight: 48)
                            .background(RoundedRectangle(cornerRadius: 14).fill(linkCrimson))
                    }
                } else {
                    ProgressView().tint(linkCrimson)
                    Text(step == .loginProgress ? "Signing In" : "Syncing Device")
                        .font(.system(size: 19, weight: .bold)).foregroundColor(primaryText)
                    ProgressView(value: syncProgress).tint(linkCrimson)
                }
            }
            .padding(24)
            .background(RoundedRectangle(cornerRadius: 24).fill(cardBg))
            .padding(.horizontal, 24)
        }
    }

    private func makeRequest(path: String, method: String, body: [String: Any]? = nil) -> URLRequest? {
        guard let url = URL(string: path, relativeTo: baseURL) else { return nil }
        var req = URLRequest(url: url)
        req.httpMethod = method
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        if let token = sessionStore.accessToken, !token.isEmpty {
            req.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        }
        req.setValue(UIDevice.current.identifierForVendor?.uuidString ?? "ios_device", forHTTPHeaderField: "X-Telefam-Device-FP")
        req.setValue(UIDevice.current.name, forHTTPHeaderField: "X-Telefam-Device-Name")
        req.setValue("ios", forHTTPHeaderField: "X-Telefam-Platform")
        if let body {
            req.httpBody = try? JSONSerialization.data(withJSONObject: body)
        }
        return req
    }

    private func refreshChallenge() async {
        guard let req = makeRequest(path: "v1/devices/link/challenge", method: "POST", body: ["mode": "hub_qr"]) else { return }
        guard let (data, resp) = try? await URLSession.shared.data(for: req),
              let http = resp as? HTTPURLResponse else { return }
        if http.statusCode == 401 { sessionStore.clearSession(); dismiss(); return }
        if http.statusCode == 200, let decoded = try? JSONDecoder().decode(IosDeviceLinkChallenge.self, from: data) {
            challenge = decoded
            remainingSeconds = max(1, decoded.ttlSeconds)
        }
    }

    private func pollChallenge(id: String, pollToken: String) async {
        let encoded = pollToken.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? pollToken
        guard let req = makeRequest(path: "v1/devices/link/challenge/\(id)/status?poll_token=\(encoded)", method: "GET") else { return }
        guard let (data, resp) = try? await URLSession.shared.data(for: req),
              let http = resp as? HTTPURLResponse else { return }
        if http.statusCode == 401 { sessionStore.clearSession(); dismiss(); return }
        if http.statusCode == 200, let st = try? JSONDecoder().decode(IosDeviceLinkStatusResponse.self, from: data) {
            if st.status == "pending_confirmation", let dev = st.pendingDevice {
                confirmChallengeId = id
                confirmDevice = dev
                step = .confirmDevice
            } else if st.status == "synced" {
                step = .success
                await refreshActiveDevices()
            } else if st.status == "expired" {
                await refreshChallenge()
            }
        }
    }

    private func previewLink(qrPayload: String, linkCode: String) async {
        isSubmitting = true
        defer { isSubmitting = false }
        guard let req = makeRequest(path: "v1/devices/link/preview", method: "POST", body: ["qr_payload": qrPayload, "link_code": linkCode]) else { return }
        guard let (data, resp) = try? await URLSession.shared.data(for: req),
              let http = resp as? HTTPURLResponse else {
            bannerError = "Network unavailable."
            return
        }
        if http.statusCode == 200, let prev = try? JSONDecoder().decode(IosDeviceLinkPreviewResponse.self, from: data) {
            confirmChallengeId = prev.challengeId
            confirmDevice = prev.targetDevice
            step = .confirmDevice
        } else {
            codeError = "Code invalid or expired."
            bannerError = codeError
        }
    }

    private func respondConfirm(approve: Bool) async {
        guard let cid = confirmChallengeId else { return }
        guard let req = makeRequest(path: "v1/devices/link/respond", method: "POST", body: ["challenge_id": cid, "action": approve ? "approve" : "deny"]) else { return }
        guard let (_, resp) = try? await URLSession.shared.data(for: req),
              let http = resp as? HTTPURLResponse, http.statusCode == 200 else {
            step = .hub
            bannerError = "Unable to update link request."
            return
        }
        if !approve {
            step = .hub
            bannerSuccess = "Link request declined."
            return
        }
        step = .loginProgress; syncProgress = 0.35
        try? await Task.sleep(nanoseconds: 450_000_000)
        step = .syncing; syncProgress = 0.78
        try? await Task.sleep(nanoseconds: 650_000_000)
        step = .success; syncProgress = 1.0
        await refreshActiveDevices()
    }

    private func refreshActiveDevices() async {
        isLoading = true
        defer { isLoading = false }
        guard let req = makeRequest(path: "v1/devices/active", method: "GET") else { return }
        guard let (data, resp) = try? await URLSession.shared.data(for: req),
              let http = resp as? HTTPURLResponse else { return }
        if http.statusCode == 401 { sessionStore.clearSession(); dismiss(); return }
        if http.statusCode == 200, let decoded = try? JSONDecoder().decode(IosActiveDevicesResponse.self, from: data) {
            activeDevices = decoded.devices
        }
    }

    private func revokeDevice(_ dev: IosActiveLinkedDevice) async {
        guard let req = makeRequest(path: "v1/devices/\(dev.deviceId)", method: "DELETE") else { return }
        guard let (_, resp) = try? await URLSession.shared.data(for: req),
              let http = resp as? HTTPURLResponse, http.statusCode == 200 else { return }
        activeDevices.removeAll { $0.deviceId == dev.deviceId }
        bannerSuccess = "\(dev.deviceName) signed out."
    }

    private func logoutOtherDevices() async {
        guard let req = makeRequest(path: "v1/devices/logout-others", method: "POST") else { return }
        guard let (_, resp) = try? await URLSession.shared.data(for: req),
              let http = resp as? HTTPURLResponse, http.statusCode == 200 else { return }
        activeDevices.removeAll { !$0.isCurrent }
        bannerSuccess = "Logged out from other devices."
    }

    private func generateQRImage(from string: String) -> UIImage? {
        let context = CIContext()
        let filter = CIFilter.qrCodeGenerator()
        filter.message = Data(string.utf8)
        filter.correctionLevel = "M"
        guard let output = filter.outputImage else { return nil }
        let scaled = output.transformed(by: CGAffineTransform(scaleX: 10, y: 10))
        guard let cg = context.createCGImage(scaled, from: scaled.extent) else { return nil }
        return UIImage(cgImage: cg)
    }
}

private struct IosQrScannerView: View {
    let onClose: () -> Void
    let onEnterCode: () -> Void
    let onScanned: (String) -> Void
    @State private var torchOn: Bool = false

    var body: some View {
        ZStack {
            IosQrCameraRepresentable(torchOn: torchOn, onCodeDetected: onScanned)
                .ignoresSafeArea()

            RoundedRectangle(cornerRadius: 24)
                .stroke(linkCrimson, lineWidth: 3.5)
                .frame(width: 240, height: 240)

            VStack {
                HStack {
                    Button(action: onClose) {
                        Image(systemName: "arrow.left")
                            .foregroundColor(.white)
                            .frame(width: 48, height: 48)
                            .background(Circle().fill(Color.black.opacity(0.55)))
                    }
                    Text("Scan QR Code").font(.system(size: 19, weight: .bold)).foregroundColor(.white)
                    Spacer()
                    Button { torchOn.toggle() } label: {
                        Image(systemName: torchOn ? "bolt.fill" : "bolt.slash")
                            .foregroundColor(.white)
                            .frame(width: 48, height: 48)
                            .background(Circle().fill(torchOn ? linkCrimson : Color.black.opacity(0.55)))
                    }
                }
                .padding(.horizontal, 14)
                .padding(.top, 12)
                Spacer()
                Button(action: onEnterCode) {
                    HStack(spacing: 8) {
                        Image(systemName: "keyboard")
                        Text("Enter Code Instead").fontWeight(.bold)
                    }
                    .foregroundColor(.white)
                    .padding(.horizontal, 22)
                    .frame(minHeight: 48)
                    .background(Capsule().fill(Color.black.opacity(0.65)))
                    .overlay(Capsule().stroke(Color.white.opacity(0.3), lineWidth: 1))
                }
                .padding(.bottom, 32)
            }
        }
        .background(Color.black)
    }
}

private struct IosQrCameraRepresentable: UIViewControllerRepresentable {
    let torchOn: Bool
    let onCodeDetected: (String) -> Void

    func makeUIViewController(context: Context) -> QrScannerVC {
        let vc = QrScannerVC()
        vc.onCodeDetected = onCodeDetected
        return vc
    }

    func updateUIViewController(_ uiViewController: QrScannerVC, context: Context) {
        uiViewController.setTorch(torchOn)
    }

    final class QrScannerVC: UIViewController, AVCaptureMetadataOutputObjectsDelegate {
        var onCodeDetected: ((String) -> Void)?
        private let session = AVCaptureSession()
        private var previewLayer: AVCaptureVideoPreviewLayer?
        private var handled = false

        override func viewDidLoad() {
            super.viewDidLoad()
            view.backgroundColor = .black
            guard let device = AVCaptureDevice.default(for: .video),
                  let input = try? AVCaptureDeviceInput(device: device),
                  session.canAddInput(input) else { return }
            session.addInput(input)
            let output = AVCaptureMetadataOutput()
            if session.canAddOutput(output) {
                session.addOutput(output)
                output.setMetadataObjectsDelegate(self, queue: .main)
                output.metadataObjectTypes = [.qr]
            }
            let layer = AVCaptureVideoPreviewLayer(session: session)
            layer.videoGravity = .resizeAspectFill
            layer.frame = view.bounds
            view.layer.addSublayer(layer)
            previewLayer = layer
            DispatchQueue.global(qos: .userInitiated).async { [weak self] in
                self?.session.startRunning()
            }
        }

        override func viewDidLayoutSubviews() {
            super.viewDidLayoutSubviews()
            previewLayer?.frame = view.bounds
        }

        func setTorch(_ on: Bool) {
            guard let device = AVCaptureDevice.default(for: .video), device.hasTorch else { return }
            try? device.lockForConfiguration()
            device.torchMode = on ? .on : .off
            device.unlockForConfiguration()
        }

        func metadataOutput(_ output: AVCaptureMetadataOutput, didOutput metadataObjects: [AVMetadataObject], from connection: AVCaptureConnection) {
            guard !handled, let obj = metadataObjects.first as? AVMetadataMachineReadableCodeObject,
                  let value = obj.stringValue, !value.isEmpty else { return }
            handled = true
            UIImpactFeedbackGenerator(style: .medium).impactOccurred()
            session.stopRunning()
            onCodeDetected?(value)
        }
    }
}
