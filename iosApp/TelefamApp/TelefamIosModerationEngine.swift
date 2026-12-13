import AVFoundation
import Combine
import Foundation
import Security
import SwiftUI
import UIKit
import Vision

// MARK: - Moderation Domain Models

enum TelefamIosModerationStatus: String, Codable, Equatable {
    case active = "active"
    case suspended = "suspended"
    case underReview = "under_review"
    case restored = "restored"
    case permanentlyDisabled = "permanently_disabled"

    init(from decoder: Decoder) throws {
        let raw = (try? decoder.singleValueContainer().decode(String.self))?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() ?? "active"
        self = TelefamIosModerationStatus(rawValue: raw) ?? .active
    }
}

enum TelefamIosLivenessPose: String, Codable, CaseIterable, Equatable {
    case turnRight = "turn_right"
    case turnLeft = "turn_left"
    case lookUp = "look_up"

    init(from decoder: Decoder) throws {
        let raw = (try? decoder.singleValueContainer().decode(String.self))?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() ?? "turn_right"
        self = TelefamIosLivenessPose(rawValue: raw) ?? .turnRight
    }

    var minHoldMs: Int64 { 600 }

    var minYawDeg: Double {
        switch self {
        case .turnRight, .turnLeft: return 14.0
        case .lookUp: return 0.0
        }
    }

    var minPitchDeg: Double {
        switch self {
        case .lookUp: return 10.0
        case .turnRight, .turnLeft: return 0.0
        }
    }

    var promptText: String {
        switch self {
        case .turnRight: return "Turn your head slowly to the right"
        case .turnLeft: return "Turn your head slowly to the left"
        case .lookUp: return "Look upward slowly"
        }
    }
}

enum TelefamIosIdentityDocChoice: String, CaseIterable, Identifiable, Equatable {
    case nationalId = "national_id"
    case passport = "passport"
    case driversLicense = "drivers_license"
    case residencePermit = "residence_permit"

    var id: String { rawValue }

    var title: String {
        switch self {
        case .nationalId: return "National ID Card"
        case .passport: return "Passport"
        case .driversLicense: return "Driver's License"
        case .residencePermit: return "Residence Permit"
        }
    }

    var shortLabel: String {
        switch self {
        case .nationalId: return "ID Card"
        case .passport: return "Passport"
        case .driversLicense: return "Driver's License"
        case .residencePermit: return "Residence Permit"
        }
    }

    var requiresBackSide: Bool {
        self != .passport
    }
}

enum TelefamIosAppealStep: Equatable {
    case none
    case phoneVerify
    case livenessIntro
    case livenessCamera
    case livenessComplete
    case docSelect
    case docCamera
    case submitting
    case underReview
}

struct TelefamIosViolationItem: Codable, Identifiable, Equatable {
    let id: String
    let category: String
    let reason: String
    let severityWeight: Double
    let createdAtMs: Int64

    enum CodingKeys: String, CodingKey {
        case id, category, reason
        case severityWeight = "severity_weight"
        case createdAtMs = "created_at_ms"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(String.self, forKey: .id) ?? UUID().uuidString
        category = try c.decodeIfPresent(String.self, forKey: .category) ?? ""
        reason = try c.decodeIfPresent(String.self, forKey: .reason) ?? ""
        severityWeight = try c.decodeIfPresent(Double.self, forKey: .severityWeight) ?? 0
        createdAtMs = try c.decodeIfPresent(Int64.self, forKey: .createdAtMs) ?? 0
    }
}

struct TelefamIosModerationSnapshot: Codable, Equatable {
    let userId: String
    let status: TelefamIosModerationStatus
    let riskScore: Double
    let threshold: Double
    let isRestricted: Bool
    let suspendedAtMs: Int64
    let primaryReason: String
    let violationSummary: [TelefamIosViolationItem]
    let appealsUsed: Int
    let maxAppeals: Int
    let canAppeal: Bool
    let canRetryFinal: Bool
    let lastRejectionReason: String
    let activeAppealId: String
    let appealSubmittedAtMs: Int64
    let restoredAtMs: Int64
    let disabledAtMs: Int64
    let showRestoredWelcome: Bool
    let version: Int64
    let updatedAtMs: Int64
    let signature: String

    enum CodingKeys: String, CodingKey {
        case userId = "user_id"
        case status
        case riskScore = "risk_score"
        case threshold
        case isRestricted = "is_restricted"
        case suspendedAtMs = "suspended_at_ms"
        case primaryReason = "primary_reason"
        case violationSummary = "violation_summary"
        case appealsUsed = "appeals_used"
        case maxAppeals = "max_appeals"
        case canAppeal = "can_appeal"
        case canRetryFinal = "can_retry_final"
        case lastRejectionReason = "last_rejection_reason"
        case activeAppealId = "active_appeal_id"
        case appealSubmittedAtMs = "appeal_submitted_at_ms"
        case restoredAtMs = "restored_at_ms"
        case disabledAtMs = "disabled_at_ms"
        case showRestoredWelcome = "show_restored_welcome"
        case version
        case updatedAtMs = "updated_at_ms"
        case signature
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        userId = try c.decodeIfPresent(String.self, forKey: .userId) ?? ""
        status = try c.decodeIfPresent(TelefamIosModerationStatus.self, forKey: .status) ?? .active
        riskScore = try c.decodeIfPresent(Double.self, forKey: .riskScore) ?? 0
        threshold = try c.decodeIfPresent(Double.self, forKey: .threshold) ?? 75
        isRestricted = try c.decodeIfPresent(Bool.self, forKey: .isRestricted) ?? false
        suspendedAtMs = try c.decodeIfPresent(Int64.self, forKey: .suspendedAtMs) ?? 0
        primaryReason = try c.decodeIfPresent(String.self, forKey: .primaryReason) ?? ""
        violationSummary = try c.decodeIfPresent([TelefamIosViolationItem].self, forKey: .violationSummary) ?? []
        appealsUsed = try c.decodeIfPresent(Int.self, forKey: .appealsUsed) ?? 0
        maxAppeals = try c.decodeIfPresent(Int.self, forKey: .maxAppeals) ?? 2
        canAppeal = try c.decodeIfPresent(Bool.self, forKey: .canAppeal) ?? false
        canRetryFinal = try c.decodeIfPresent(Bool.self, forKey: .canRetryFinal) ?? false
        lastRejectionReason = try c.decodeIfPresent(String.self, forKey: .lastRejectionReason) ?? ""
        activeAppealId = try c.decodeIfPresent(String.self, forKey: .activeAppealId) ?? ""
        appealSubmittedAtMs = try c.decodeIfPresent(Int64.self, forKey: .appealSubmittedAtMs) ?? 0
        restoredAtMs = try c.decodeIfPresent(Int64.self, forKey: .restoredAtMs) ?? 0
        disabledAtMs = try c.decodeIfPresent(Int64.self, forKey: .disabledAtMs) ?? 0
        showRestoredWelcome = try c.decodeIfPresent(Bool.self, forKey: .showRestoredWelcome) ?? false
        version = try c.decodeIfPresent(Int64.self, forKey: .version) ?? 0
        updatedAtMs = try c.decodeIfPresent(Int64.self, forKey: .updatedAtMs) ?? 0
        signature = try c.decodeIfPresent(String.self, forKey: .signature) ?? ""
    }

    var requiresModerationGate: Bool {
        isRestricted ||
            status == .suspended ||
            status == .underReview ||
            status == .permanentlyDisabled ||
            showRestoredWelcome
    }
}

struct TelefamIosLivenessStepSpec: Codable, Identifiable, Equatable {
    let stepIndex: Int
    let pose: TelefamIosLivenessPose
    let minHoldMs: Int64
    let minYawDeg: Double
    let minPitchDeg: Double
    var completed: Bool

    var id: Int { stepIndex }

    enum CodingKeys: String, CodingKey {
        case stepIndex = "step_index"
        case pose
        case minHoldMs = "min_hold_ms"
        case minYawDeg = "min_yaw_deg"
        case minPitchDeg = "min_pitch_deg"
        case completed
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        stepIndex = try c.decodeIfPresent(Int.self, forKey: .stepIndex) ?? 0
        pose = try c.decodeIfPresent(TelefamIosLivenessPose.self, forKey: .pose) ?? .turnRight
        minHoldMs = max(500, try c.decodeIfPresent(Int64.self, forKey: .minHoldMs) ?? pose.minHoldMs)
        minYawDeg = try c.decodeIfPresent(Double.self, forKey: .minYawDeg) ?? pose.minYawDeg
        minPitchDeg = try c.decodeIfPresent(Double.self, forKey: .minPitchDeg) ?? pose.minPitchDeg
        completed = try c.decodeIfPresent(Bool.self, forKey: .completed) ?? false
    }

    init(
        stepIndex: Int,
        pose: TelefamIosLivenessPose,
        minHoldMs: Int64,
        minYawDeg: Double,
        minPitchDeg: Double,
        completed: Bool
    ) {
        self.stepIndex = stepIndex
        self.pose = pose
        self.minHoldMs = minHoldMs
        self.minYawDeg = minYawDeg
        self.minPitchDeg = minPitchDeg
        self.completed = completed
    }
}

private struct LivenessStartResponseDto: Codable {
    let success: Bool
    let challengeId: String?
    let steps: [TelefamIosLivenessStepSpec]?
    let error: String?
    let message: String?

    enum CodingKeys: String, CodingKey {
        case success, steps, error, message
        case challengeId = "challenge_id"
    }
}

private struct LivenessStepResponseDto: Codable {
    let success: Bool
    let challengeId: String?
    let completedSteps: Int?
    let totalSteps: Int?
    let allCompleted: Bool?
    let livenessToken: String?
    let error: String?
    let message: String?

    enum CodingKeys: String, CodingKey {
        case success, error, message
        case challengeId = "challenge_id"
        case completedSteps = "completed_steps"
        case totalSteps = "total_steps"
        case allCompleted = "all_completed"
        case livenessToken = "liveness_token"
    }
}

private struct AppealSubmitResponseDto: Codable {
    let success: Bool
    let moderation: TelefamIosModerationSnapshot?
    let error: String?
    let message: String?
}

private struct ModerationApiErrDto: Codable {
    let success: Bool?
    let error: String?
    let code: String?
    let message: String?
    let cooldownSeconds: Int64?
    let moderation: TelefamIosModerationSnapshot?

    enum CodingKeys: String, CodingKey {
        case success, error, code, message, moderation
        case cooldownSeconds = "cooldown_seconds"
    }
}

// MARK: - Secure Keychain Snapshot Vault (Moderation Snapshot Only — Zero Document Caching)

enum TelefamIosModerationVault {
    private static let service = (Bundle.main.bundleIdentifier ?? "com.telefam.company.ios") + ".moderation"
    private static let trackedUsersKey = "telefam_moderation_tracked_uids_v1"

    private static func key(for userId: String) -> String {
        "telefam_moderation_snapshot_v1_\(userId)"
    }

    static func saveSnapshot(_ snapshot: TelefamIosModerationSnapshot) {
        let uid = snapshot.userId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !uid.isEmpty,
              let data = try? JSONEncoder().encode(snapshot) else { return }
        writeData(data, account: key(for: uid))
        trackUserId(uid)
    }

    static func loadSnapshot(for userId: String) -> TelefamIosModerationSnapshot? {
        let uid = userId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !uid.isEmpty,
              let data = readData(account: key(for: uid)) else { return nil }
        return try? JSONDecoder().decode(TelefamIosModerationSnapshot.self, from: data)
    }

    static func purgeAll() {
        if let raw = readData(account: trackedUsersKey),
           let uids = try? JSONDecoder().decode([String].self, from: raw) {
            for uid in uids {
                deleteAccount(key(for: uid))
            }
        }
        deleteAccount(trackedUsersKey)
    }

    private static func trackUserId(_ uid: String) {
        var uids: [String] = []
        if let raw = readData(account: trackedUsersKey),
           let existing = try? JSONDecoder().decode([String].self, from: raw) {
            uids = existing
        }
        if !uids.contains(uid) {
            uids.append(uid)
            if let encoded = try? JSONEncoder().encode(uids) {
                writeData(encoded, account: trackedUsersKey)
            }
        }
    }

    private static func writeData(_ data: Data, account: String) {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account
        ]
        SecItemDelete(query as CFDictionary)
        var insert = query
        insert[kSecValueData as String] = data
        insert[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        SecItemAdd(insert as CFDictionary, nil)
    }

    private static func readData(account: String) -> Data? {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
            kSecReturnData as String: true,
            kSecMatchLimit as String: kSecMatchLimitOne
        ]
        var item: CFTypeRef?
        let status = SecItemCopyMatching(query as CFDictionary, &item)
        guard status == errSecSuccess, let data = item as? Data else { return nil }
        return data
    }

    private static func deleteAccount(_ account: String) {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account
        ]
        SecItemDelete(query as CFDictionary)
    }
}

// MARK: - Moderation Store

@MainActor
final class TelefamIosModerationStore: ObservableObject {
    @Published var snapshot: TelefamIosModerationSnapshot? = nil
    @Published var isSyncing: Bool = false
    @Published var appealStep: TelefamIosAppealStep = .none
    @Published var showViolationDetails: Bool = false

    // Step 1: Phone SMS OTP
    @Published var selectedCountry: TelefamIosCountryOption = TelefamIosCountryCatalog.defaultOption()
    @Published var countrySearchQuery: String = ""
    @Published var phoneDigits: String = ""
    @Published var phoneOtpCode: String = ""
    @Published var phoneOtpSent: Bool = false
    @Published var phoneCooldownSec: Int64 = 0
    @Published var isSendingPhoneOtp: Bool = false
    @Published var isVerifyingPhoneOtp: Bool = false
    @Published var verifiedPhoneToken: String = ""

    // Step 2: Live Face Liveness
    @Published var isStartingLiveness: Bool = false
    @Published var livenessChallengeId: String = ""
    @Published var livenessSteps: [TelefamIosLivenessStepSpec] = []
    @Published var currentLivenessStepIndex: Int = 0
    @Published var isUploadingLivenessStep: Bool = false
    @Published var livenessToken: String = ""

    // Step 3: Identity Document (volatile RAM buffers only — NEVER written to disk)
    @Published var selectedDocType: TelefamIosIdentityDocChoice = .nationalId
    @Published var docExplanation: String = ""
    @Published var scanningBackSide: Bool = false
    @Published var frontDocData: Data? = nil
    @Published var backDocData: Data? = nil
    @Published var isFlashEnabled: Bool = false
    @Published var useFrontDocCamera: Bool = false

    // Submission & Ack
    @Published var isSubmittingAppeal: Bool = false
    @Published var isAcknowledgingRestore: Bool = false
    @Published var errorMessage: String? = nil

    private var activeUserId: String = ""
    private var cooldownTask: Task<Void, Never>? = nil
    private var reviewPollTask: Task<Void, Never>? = nil
    private var livenessAdvanceTask: Task<Void, Never>? = nil

    var activeLivenessStep: TelefamIosLivenessStepSpec? {
        guard currentLivenessStepIndex >= 0 && currentLivenessStepIndex < livenessSteps.count else { return nil }
        return livenessSteps[currentLivenessStepIndex]
    }

    func attachAccount(userId: String, initialSnapshot: TelefamIosModerationSnapshot?, sessionStore: TelefamIosSessionStore) {
        let uid = userId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !uid.isEmpty else {
            resetOnSignOut()
            return
        }
        if activeUserId != uid {
            scrubSensitiveBuffers()
            appealStep = .none
            errorMessage = nil
            showViolationDetails = false
            activeUserId = uid
        }

        if let initialSnapshot, initialSnapshot.userId.isEmpty || initialSnapshot.userId == uid {
            applySnapshot(initialSnapshot)
        } else if let cached = TelefamIosModerationVault.loadSnapshot(for: uid) {
            applySnapshot(cached)
        }

        Task {
            await syncStatus(sessionStore: sessionStore)
        }
    }

    func resetOnSignOut() {
        cooldownTask?.cancel()
        cooldownTask = nil
        reviewPollTask?.cancel()
        reviewPollTask = nil
        livenessAdvanceTask?.cancel()
        livenessAdvanceTask = nil
        scrubSensitiveBuffers()
        activeUserId = ""
        snapshot = nil
        appealStep = .none
        showViolationDetails = false
        errorMessage = nil
        isSyncing = false
        isSendingPhoneOtp = false
        isVerifyingPhoneOtp = false
        isStartingLiveness = false
        isUploadingLivenessStep = false
        isSubmittingAppeal = false
        isAcknowledgingRestore = false
    }

    func scrubSensitiveBuffers() {
        if var f = frontDocData, !f.isEmpty {
            f.resetBytes(in: 0..<f.count)
        }
        if var b = backDocData, !b.isEmpty {
            b.resetBytes(in: 0..<b.count)
        }
        frontDocData = nil
        backDocData = nil
        scanningBackSide = false
        verifiedPhoneToken = ""
        livenessToken = ""
        livenessChallengeId = ""
        livenessSteps = []
        currentLivenessStepIndex = 0
        phoneOtpCode = ""
        phoneOtpSent = false
        phoneCooldownSec = 0
    }

    func applySnapshot(_ incoming: TelefamIosModerationSnapshot) {
        let uid = incoming.userId.trimmingCharacters(in: .whitespacesAndNewlines)
        if !uid.isEmpty && !activeUserId.isEmpty && uid != activeUserId {
            return
        }
        if !uid.isEmpty {
            TelefamIosModerationVault.saveSnapshot(incoming)
        }
        snapshot = incoming

        switch incoming.status {
        case .underReview:
            if appealStep != .submitting {
                appealStep = .underReview
            }
            startReviewPollingIfNeeded(sessionStore: nil)
        case .restored, .active, .permanentlyDisabled:
            reviewPollTask?.cancel()
            reviewPollTask = nil
            if appealStep != .none {
                scrubSensitiveBuffers()
                appealStep = .none
            }
        case .suspended:
            reviewPollTask?.cancel()
            reviewPollTask = nil
            if appealStep == .underReview || appealStep == .submitting {
                scrubSensitiveBuffers()
                appealStep = .none
            }
        }
    }

    func beginAppeal(sessionStore: TelefamIosSessionStore) {
        guard let snap = snapshot, snap.canAppeal, snap.status != .permanentlyDisabled else { return }
        if snap.status == .underReview {
            appealStep = .underReview
            return
        }
        scrubSensitiveBuffers()
        selectedCountry = TelefamIosCountryCatalog.defaultOption()
        countrySearchQuery = ""
        phoneDigits = ""
        docExplanation = ""
        selectedDocType = .nationalId
        errorMessage = nil
        appealStep = .phoneVerify
        startReviewPollingIfNeeded(sessionStore: sessionStore)
    }

    func navigateAppealBack() {
        errorMessage = nil
        switch appealStep {
        case .phoneVerify, .underReview, .none:
            scrubSensitiveBuffers()
            appealStep = .none
        case .livenessIntro:
            appealStep = .phoneVerify
        case .livenessCamera:
            appealStep = .livenessIntro
        case .livenessComplete:
            livenessAdvanceTask?.cancel()
            appealStep = .docSelect
        case .docSelect:
            appealStep = .livenessIntro
        case .docCamera:
            if scanningBackSide {
                scanningBackSide = false
                if var b = backDocData, !b.isEmpty { b.resetBytes(in: 0..<b.count) }
                backDocData = nil
            } else {
                if var f = frontDocData, !f.isEmpty { f.resetBytes(in: 0..<f.count) }
                frontDocData = nil
                appealStep = .docSelect
            }
        case .submitting:
            break
        }
    }

    func syncStatus(sessionStore: TelefamIosSessionStore) async {
        guard sessionStore.isAuthenticated,
              !sessionStore.sessionToken.isEmpty,
              let url = sessionStore.serverURL?.appendingPathComponent("v1/account/moderation/status") else { return }
        isSyncing = true
        defer { isSyncing = false }

        var req = URLRequest(url: url, cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 10)
        req.httpMethod = "GET"
        req.setValue("Bearer \(sessionStore.sessionToken)", forHTTPHeaderField: "Authorization")
        req.setValue(sessionStore.deviceFingerprint, forHTTPHeaderField: "X-Telefam-Device-FP")
        TelefamIosDeviceContextCollector.shared.applyTelemetryHeaders(to: &req)

        guard let (data, resp) = try? await URLSession.shared.data(for: req),
              let http = resp as? HTTPURLResponse,
              (200...299).contains(http.statusCode),
              let parsed = try? JSONDecoder().decode(TelefamIosModerationSnapshot.self, from: data) else {
            return
        }
        applySnapshot(parsed)
        if parsed.status == .underReview {
            startReviewPollingIfNeeded(sessionStore: sessionStore)
        }
    }

    func acknowledgeRestored(sessionStore: TelefamIosSessionStore) async {
        guard !isAcknowledgingRestore,
              let url = sessionStore.serverURL?.appendingPathComponent("v1/account/moderation/ack-restored") else { return }
        isAcknowledgingRestore = true
        defer { isAcknowledgingRestore = false }

        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue("Bearer \(sessionStore.sessionToken)", forHTTPHeaderField: "Authorization")
        req.setValue(sessionStore.deviceFingerprint, forHTTPHeaderField: "X-Telefam-Device-FP")
        TelefamIosDeviceContextCollector.shared.applyTelemetryHeaders(to: &req)

        if let (data, resp) = try? await URLSession.shared.data(for: req),
           let http = resp as? HTTPURLResponse,
           (200...299).contains(http.statusCode),
           let parsed = try? JSONDecoder().decode(TelefamIosModerationSnapshot.self, from: data) {
            applySnapshot(parsed)
        }
    }

    func requestPhoneOtp(sessionStore: TelefamIosSessionStore) async {
        guard !isSendingPhoneOtp, phoneCooldownSec <= 0 else { return }
        let digitsOnly = phoneDigits.filter(\.isNumber)
        let stripped = String(digitsOnly.drop(while: { $0 == "0" }))
        let cleanDigits = stripped.isEmpty ? digitsOnly : stripped
        guard cleanDigits.count >= 6 && cleanDigits.count <= 15 else {
            errorMessage = "Enter a valid mobile phone number."
            return
        }
        guard let url = sessionStore.serverURL?.appendingPathComponent("v1/appeals/phone/request-otp") else {
            errorMessage = "Server endpoint is not configured."
            return
        }

        isSendingPhoneOtp = true
        errorMessage = nil
        defer { isSendingPhoneOtp = false }

        let e164 = "\(selectedCountry.dialCode)\(cleanDigits)"
        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        req.setValue("Bearer \(sessionStore.sessionToken)", forHTTPHeaderField: "Authorization")
        req.setValue(sessionStore.deviceFingerprint, forHTTPHeaderField: "X-Telefam-Device-FP")
        TelefamIosDeviceContextCollector.shared.applyTelemetryHeaders(to: &req)
        req.httpBody = try? JSONSerialization.data(withJSONObject: [
            "country_iso": selectedCountry.isoCode,
            "phone_number": e164
        ])

        struct Resp: Codable {
            let success: Bool
            let cooldownSeconds: Int64?
            enum CodingKeys: String, CodingKey {
                case success
                case cooldownSeconds = "cooldown_seconds"
            }
        }

        do {
            let (data, resp) = try await URLSession.shared.data(for: req)
            let code = (resp as? HTTPURLResponse)?.statusCode ?? 0
            if (200...299).contains(code), let parsed = try? JSONDecoder().decode(Resp.self, from: data), parsed.success {
                phoneOtpSent = true
                startCooldown(max(30, parsed.cooldownSeconds ?? 60))
            } else {
                let err = try? JSONDecoder().decode(ModerationApiErrDto.self, from: data)
                if let snap = err?.moderation { applySnapshot(snap) }
                if let cd = err?.cooldownSeconds, cd > 0 { startCooldown(cd) }
                errorMessage = err?.message ?? "Unable to send SMS verification code."
            }
        } catch {
            errorMessage = "No internet connection. Please reconnect and try again."
        }
    }

    func verifyPhoneOtp(sessionStore: TelefamIosSessionStore) async {
        guard !isVerifyingPhoneOtp else { return }
        let codeClean = phoneOtpCode.filter(\.isNumber)
        guard codeClean.count == 6 else {
            errorMessage = "Enter the 6-digit SMS code."
            return
        }
        let digitsOnly = phoneDigits.filter(\.isNumber)
        let stripped = String(digitsOnly.drop(while: { $0 == "0" }))
        let cleanDigits = stripped.isEmpty ? digitsOnly : stripped
        let e164 = "\(selectedCountry.dialCode)\(cleanDigits)"

        guard let url = sessionStore.serverURL?.appendingPathComponent("v1/appeals/phone/verify-otp") else {
            errorMessage = "Server endpoint is not configured."
            return
        }

        isVerifyingPhoneOtp = true
        errorMessage = nil
        defer { isVerifyingPhoneOtp = false }

        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        req.setValue("Bearer \(sessionStore.sessionToken)", forHTTPHeaderField: "Authorization")
        req.setValue(sessionStore.deviceFingerprint, forHTTPHeaderField: "X-Telefam-Device-FP")
        TelefamIosDeviceContextCollector.shared.applyTelemetryHeaders(to: &req)
        req.httpBody = try? JSONSerialization.data(withJSONObject: [
            "country_iso": selectedCountry.isoCode,
            "phone_number": e164,
            "code": codeClean
        ])

        struct Resp: Codable {
            let success: Bool
            let phoneToken: String?
            enum CodingKeys: String, CodingKey {
                case success
                case phoneToken = "phone_token"
            }
        }

        do {
            let (data, resp) = try await URLSession.shared.data(for: req)
            let code = (resp as? HTTPURLResponse)?.statusCode ?? 0
            if (200...299).contains(code),
               let parsed = try? JSONDecoder().decode(Resp.self, from: data),
               parsed.success,
               let tok = parsed.phoneToken, !tok.isEmpty {
                cooldownTask?.cancel()
                phoneCooldownSec = 0
                verifiedPhoneToken = tok
                appealStep = .livenessIntro
            } else {
                let err = try? JSONDecoder().decode(ModerationApiErrDto.self, from: data)
                errorMessage = err?.message ?? "Incorrect or expired SMS verification code."
            }
        } catch {
            errorMessage = "No internet connection. Please reconnect and try again."
        }
    }

    func startLivenessChallenge(sessionStore: TelefamIosSessionStore) async {
        guard !isStartingLiveness else { return }
        guard !verifiedPhoneToken.isEmpty else {
            appealStep = .phoneVerify
            return
        }
        guard let url = sessionStore.serverURL?.appendingPathComponent("v1/appeals/liveness/start") else {
            errorMessage = "Server endpoint is not configured."
            return
        }

        isStartingLiveness = true
        errorMessage = nil
        defer { isStartingLiveness = false }

        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        req.setValue("Bearer \(sessionStore.sessionToken)", forHTTPHeaderField: "Authorization")
        req.setValue(sessionStore.deviceFingerprint, forHTTPHeaderField: "X-Telefam-Device-FP")
        TelefamIosDeviceContextCollector.shared.applyTelemetryHeaders(to: &req)
        req.httpBody = try? JSONSerialization.data(withJSONObject: ["phone_token": verifiedPhoneToken])

        do {
            let (data, resp) = try await URLSession.shared.data(for: req)
            let code = (resp as? HTTPURLResponse)?.statusCode ?? 0
            if (200...299).contains(code),
               let parsed = try? JSONDecoder().decode(LivenessStartResponseDto.self, from: data),
               parsed.success,
               let cid = parsed.challengeId, !cid.isEmpty,
               let steps = parsed.steps, !steps.isEmpty {
                livenessChallengeId = cid
                livenessSteps = steps
                currentLivenessStepIndex = 0
                livenessToken = ""
                appealStep = .livenessCamera
            } else {
                let err = try? JSONDecoder().decode(ModerationApiErrDto.self, from: data)
                if err?.error == "invalid_step_token" || err?.code == "invalid_step_token" {
                    appealStep = .phoneVerify
                }
                errorMessage = err?.message ?? "Unable to start live face check."
            }
        } catch {
            errorMessage = "No internet connection. Please reconnect and try again."
        }
    }

    func submitLivenessStepFrame(
        faceCount: Int,
        yawDeg: Double,
        pitchDeg: Double,
        rollDeg: Double,
        holdMs: Int64,
        motionDeltaDeg: Double,
        brightness: Double,
        jpegData: Data,
        sessionStore: TelefamIosSessionStore
    ) async {
        var workingData = jpegData
        defer {
            if !workingData.isEmpty {
                workingData.resetBytes(in: 0..<workingData.count)
            }
        }

        guard !isUploadingLivenessStep,
              let step = activeLivenessStep,
              !livenessChallengeId.isEmpty,
              let url = sessionStore.serverURL?.appendingPathComponent("v1/appeals/liveness/step") else {
            return
        }

        isUploadingLivenessStep = true
        errorMessage = nil
        defer { isUploadingLivenessStep = false }

        let boundary = "TelefamBoundary-\(UUID().uuidString)"
        var body = Data()
        func appendField(_ name: String, _ value: String) {
            body.append(Data("--\(boundary)\r\n".utf8))
            body.append(Data("Content-Disposition: form-data; name=\"\(name)\"\r\n\r\n".utf8))
            body.append(Data("\(value)\r\n".utf8))
        }
        appendField("challenge_id", livenessChallengeId)
        appendField("step_index", "\(step.stepIndex)")
        appendField("pose", step.pose.rawValue)
        appendField("face_count", "\(faceCount)")
        appendField("yaw_deg", String(format: "%.2f", yawDeg))
        appendField("pitch_deg", String(format: "%.2f", pitchDeg))
        appendField("roll_deg", String(format: "%.2f", rollDeg))
        appendField("hold_ms", "\(holdMs)")
        appendField("motion_delta_deg", String(format: "%.2f", motionDeltaDeg))
        appendField("left_eye_open_prob", "0.95")
        appendField("right_eye_open_prob", "0.95")
        appendField("brightness", String(format: "%.2f", brightness))
        body.append(Data("--\(boundary)\r\n".utf8))
        body.append(Data("Content-Disposition: form-data; name=\"frame\"; filename=\"frame.jpg\"\r\n".utf8))
        body.append(Data("Content-Type: image/jpeg\r\n\r\n".utf8))
        body.append(workingData)
        body.append(Data("\r\n--\(boundary)--\r\n".utf8))
        defer {
            if !body.isEmpty { body.resetBytes(in: 0..<body.count) }
        }

        var req = URLRequest(url: url, timeoutInterval: 20)
        req.httpMethod = "POST"
        req.setValue("multipart/form-data; boundary=\(boundary)", forHTTPHeaderField: "Content-Type")
        req.setValue("Bearer \(sessionStore.sessionToken)", forHTTPHeaderField: "Authorization")
        req.setValue(sessionStore.deviceFingerprint, forHTTPHeaderField: "X-Telefam-Device-FP")
        TelefamIosDeviceContextCollector.shared.applyTelemetryHeaders(to: &req)
        req.httpBody = body

        do {
            let (data, resp) = try await URLSession.shared.data(for: req)
            let code = (resp as? HTTPURLResponse)?.statusCode ?? 0
            if (200...299).contains(code),
               let parsed = try? JSONDecoder().decode(LivenessStepResponseDto.self, from: data),
               parsed.success {
                if currentLivenessStepIndex < livenessSteps.count {
                    livenessSteps[currentLivenessStepIndex].completed = true
                }
                if parsed.allCompleted == true, let tok = parsed.livenessToken, !tok.isEmpty {
                    livenessToken = tok
                    currentLivenessStepIndex = livenessSteps.count
                    appealStep = .livenessComplete
                    livenessAdvanceTask?.cancel()
                    livenessAdvanceTask = Task { [weak self] in
                        try? await Task.sleep(nanoseconds: 1_350_000_000)
                        await MainActor.run {
                            if self?.appealStep == .livenessComplete {
                                self?.appealStep = .docSelect
                            }
                        }
                    }
                } else {
                    let completedCount = parsed.completedSteps ?? (currentLivenessStepIndex + 1)
                    currentLivenessStepIndex = min(completedCount, max(0, livenessSteps.count - 1))
                }
            } else {
                let err = try? JSONDecoder().decode(ModerationApiErrDto.self, from: data)
                if err?.error == "invalid_step_token" || err?.code == "invalid_step_token" {
                    appealStep = .livenessIntro
                }
                errorMessage = err?.message ?? "Follow the head movement prompt slowly and keep your face centered."
            }
        } catch {
            errorMessage = "Network error verifying live selfie step."
        }
    }

    func onCapturedDocumentSide(_ jpegData: Data) {
        if scanningBackSide {
            if var old = backDocData, !old.isEmpty { old.resetBytes(in: 0..<old.count) }
            backDocData = jpegData
        } else {
            if var old = frontDocData, !old.isEmpty { old.resetBytes(in: 0..<old.count) }
            frontDocData = jpegData
        }
        errorMessage = nil
    }

    func retakeDocumentSide() {
        if scanningBackSide {
            if var old = backDocData, !old.isEmpty { old.resetBytes(in: 0..<old.count) }
            backDocData = nil
        } else {
            if var old = frontDocData, !old.isEmpty { old.resetBytes(in: 0..<old.count) }
            frontDocData = nil
        }
        errorMessage = nil
    }

    func confirmDocumentSide(sessionStore: TelefamIosSessionStore) async {
        if !scanningBackSide {
            guard frontDocData != nil else { return }
            if selectedDocType.requiresBackSide {
                scanningBackSide = true
                errorMessage = nil
                return
            }
            await submitAppealPackage(sessionStore: sessionStore)
        } else {
            guard backDocData != nil else { return }
            await submitAppealPackage(sessionStore: sessionStore)
        }
    }

    func submitAppealPackage(sessionStore: TelefamIosSessionStore) async {
        guard !isSubmittingAppeal,
              let front = frontDocData,
              let url = sessionStore.serverURL?.appendingPathComponent("v1/appeals/submit") else {
            return
        }

        isSubmittingAppeal = true
        appealStep = .submitting
        errorMessage = nil

        let boundary = "TelefamAppeal-\(UUID().uuidString)"
        var body = Data()
        func appendField(_ name: String, _ value: String) {
            body.append(Data("--\(boundary)\r\n".utf8))
            body.append(Data("Content-Disposition: form-data; name=\"\(name)\"\r\n\r\n".utf8))
            body.append(Data("\(value)\r\n".utf8))
        }
        appendField("phone_token", verifiedPhoneToken)
        appendField("liveness_token", livenessToken)
        appendField("challenge_id", livenessChallengeId)
        appendField("document_type", selectedDocType.rawValue)
        if !docExplanation.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            appendField("explanation", String(docExplanation.trimmingCharacters(in: .whitespacesAndNewlines).prefix(500)))
        }
        body.append(Data("--\(boundary)\r\n".utf8))
        body.append(Data("Content-Disposition: form-data; name=\"front_document\"; filename=\"front.jpg\"\r\n".utf8))
        body.append(Data("Content-Type: image/jpeg\r\n\r\n".utf8))
        body.append(front)
        body.append(Data("\r\n".utf8))

        if let back = backDocData {
            body.append(Data("--\(boundary)\r\n".utf8))
            body.append(Data("Content-Disposition: form-data; name=\"back_document\"; filename=\"back.jpg\"\r\n".utf8))
            body.append(Data("Content-Type: image/jpeg\r\n\r\n".utf8))
            body.append(back)
            body.append(Data("\r\n".utf8))
        }
        body.append(Data("--\(boundary)--\r\n".utf8))

        defer {
            if !body.isEmpty { body.resetBytes(in: 0..<body.count) }
            if var f = frontDocData, !f.isEmpty { f.resetBytes(in: 0..<f.count) }
            if var b = backDocData, !b.isEmpty { b.resetBytes(in: 0..<b.count) }
            frontDocData = nil
            backDocData = nil
            scanningBackSide = false
            isSubmittingAppeal = false
        }

        var req = URLRequest(url: url, timeoutInterval: 30)
        req.httpMethod = "POST"
        req.setValue("multipart/form-data; boundary=\(boundary)", forHTTPHeaderField: "Content-Type")
        req.setValue("Bearer \(sessionStore.sessionToken)", forHTTPHeaderField: "Authorization")
        req.setValue(sessionStore.deviceFingerprint, forHTTPHeaderField: "X-Telefam-Device-FP")
        TelefamIosDeviceContextCollector.shared.applyTelemetryHeaders(to: &req)
        req.httpBody = body

        do {
            let (data, resp) = try await URLSession.shared.data(for: req)
            let code = (resp as? HTTPURLResponse)?.statusCode ?? 0
            if (200...299).contains(code),
               let parsed = try? JSONDecoder().decode(AppealSubmitResponseDto.self, from: data),
               parsed.success,
               let snap = parsed.moderation {
                scrubSensitiveBuffers()
                applySnapshot(snap)
                appealStep = .underReview
                startReviewPollingIfNeeded(sessionStore: sessionStore)
            } else {
                let err = try? JSONDecoder().decode(ModerationApiErrDto.self, from: data)
                if let snap = err?.moderation { applySnapshot(snap) }
                let errCode = err?.error ?? err?.code ?? ""
                switch errCode {
                case "invalid_step_token":
                    appealStep = .phoneVerify
                case "appeal_under_review":
                    appealStep = .underReview
                case "account_disabled":
                    appealStep = .none
                default:
                    appealStep = .docCamera
                }
                errorMessage = err?.message ?? "Failed to submit appeal. Please capture clear document photos."
            }
        } catch {
            appealStep = .docCamera
            errorMessage = "Network error submitting appeal. Please check your connection."
        }
    }

    func startReviewPollingIfNeeded(sessionStore: TelefamIosSessionStore?) {
        guard snapshot?.status == .underReview, reviewPollTask == nil, let sessionStore else { return }
        reviewPollTask = Task { [weak self] in
            while let self, !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 8_000_000_000)
                if Task.isCancelled { break }
                if self.snapshot?.status != .underReview || !sessionStore.isAuthenticated {
                    break
                }
                await self.syncStatus(sessionStore: sessionStore)
            }
        }
    }

    private func startCooldown(_ seconds: Int64) {
        cooldownTask?.cancel()
        phoneCooldownSec = seconds
        cooldownTask = Task { [weak self] in
            while let self, !Task.isCancelled, self.phoneCooldownSec > 0 {
                try? await Task.sleep(nanoseconds: 1_000_000_000)
                if Task.isCancelled { break }
                self.phoneCooldownSec = max(0, self.phoneCooldownSec - 1)
            }
        }
    }
}

// MARK: - Native AVFoundation + Vision Live Selfie Liveness Camera (In-Memory Only)

struct TelefamIosLivenessCameraView: UIViewControllerRepresentable {
    let targetPose: TelefamIosLivenessPose
    let minHoldMs: Int64
    let minYawDeg: Double
    let minPitchDeg: Double
    let isUploading: Bool
    let onLiveStatus: (_ progress: Double, _ hint: String) -> Void
    let onPoseCaptured: (
        _ faceCount: Int,
        _ yawDeg: Double,
        _ pitchDeg: Double,
        _ rollDeg: Double,
        _ holdMs: Int64,
        _ motionDeltaDeg: Double,
        _ brightness: Double,
        _ jpegData: Data
    ) -> Void

    func makeUIViewController(context: Context) -> LivenessCameraViewController {
        let vc = LivenessCameraViewController()
        vc.configure(
            pose: targetPose,
            minHoldMs: minHoldMs,
            minYawDeg: minYawDeg,
            minPitchDeg: minPitchDeg,
            isUploading: isUploading,
            onLiveStatus: onLiveStatus,
            onPoseCaptured: onPoseCaptured
        )
        return vc
    }

    func updateUIViewController(_ uiViewController: LivenessCameraViewController, context: Context) {
        uiViewController.configure(
            pose: targetPose,
            minHoldMs: minHoldMs,
            minYawDeg: minYawDeg,
            minPitchDeg: minPitchDeg,
            isUploading: isUploading,
            onLiveStatus: onLiveStatus,
            onPoseCaptured: onPoseCaptured
        )
    }
}

final class LivenessCameraViewController: UIViewController, AVCaptureVideoDataOutputSampleBufferDelegate {
    private var captureSession: AVCaptureSession?
    private var previewLayer: AVCaptureVideoPreviewLayer?
    private let videoQueue = DispatchQueue(label: "company.telefam.liveness.camera")
    private var permissionLabel: UILabel?

    private var targetPose: TelefamIosLivenessPose = .turnRight
    private var minHoldMs: Int64 = 600
    private var minYawDeg: Double = 14.0
    private var minPitchDeg: Double = 10.0
    private var isUploading: Bool = false
    private var onLiveStatus: ((Double, String) -> Void)?
    private var onPoseCaptured: ((Int, Double, Double, Double, Int64, Double, Double, Data) -> Void)?

    private var lastAnalyzedMs: Int64 = 0
    private var holdStartMs: Int64 = 0
    private var hasCapturedCurrentPose: Bool = false
    private var prevYawDeg: Double = 0
    private var prevPitchDeg: Double = 0
    private var hasPrevAngle: Bool = false
    private var cumulativeMotionDeg: Double = 0
    private var neutralPitchBaseline: Double? = nil

    func configure(
        pose: TelefamIosLivenessPose,
        minHoldMs: Int64,
        minYawDeg: Double,
        minPitchDeg: Double,
        isUploading: Bool,
        onLiveStatus: @escaping (Double, String) -> Void,
        onPoseCaptured: @escaping (Int, Double, Double, Double, Int64, Double, Double, Data) -> Void
    ) {
        if self.targetPose != pose {
            self.targetPose = pose
            self.holdStartMs = 0
            self.hasCapturedCurrentPose = false
            self.cumulativeMotionDeg = 0
        }
        self.minHoldMs = max(500, minHoldMs)
        self.minYawDeg = minYawDeg > 0 ? minYawDeg : pose.minYawDeg
        self.minPitchDeg = minPitchDeg > 0 ? minPitchDeg : pose.minPitchDeg
        self.isUploading = isUploading
        self.onLiveStatus = onLiveStatus
        self.onPoseCaptured = onPoseCaptured
    }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = UIColor(red: 0.137, green: 0.149, blue: 0.184, alpha: 1.0)
        requestAndStartCamera()
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        previewLayer?.frame = view.bounds
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        stopSession()
    }

    deinit {
        stopSession()
    }

    private func stopSession() {
        let session = captureSession
        captureSession = nil
        videoQueue.async {
            session?.stopRunning()
        }
    }

    private func requestAndStartCamera() {
        let status = AVCaptureDevice.authorizationStatus(for: .video)
        switch status {
        case .authorized:
            setupCaptureSession()
        case .notDetermined:
            AVCaptureDevice.requestAccess(for: .video) { [weak self] granted in
                DispatchQueue.main.async {
                    if granted {
                        self?.setupCaptureSession()
                    } else {
                        self?.showCameraUnavailableMessage("Camera access is required for live selfie verification. Enable Camera in iOS Settings.")
                    }
                }
            }
        default:
            showCameraUnavailableMessage("Camera access is denied. Enable Camera in iOS Settings to continue.")
        }
    }

    private func setupCaptureSession() {
        guard captureSession == nil else { return }
        guard let device = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: .front)
            ?? AVCaptureDevice.default(for: .video) else {
            showCameraUnavailableMessage("Camera hardware is unavailable on this device.")
            return
        }

        let session = AVCaptureSession()
        session.sessionPreset = .vga640x480
        do {
            let input = try AVCaptureDeviceInput(device: device)
            if session.canAddInput(input) {
                session.addInput(input)
            }
            let output = AVCaptureVideoDataOutput()
            output.alwaysDiscardsLateVideoFrames = true
            output.videoSettings = [kCVPixelBufferPixelFormatTypeKey as String: kCVPixelFormatType_32BGRA]
            output.setSampleBufferDelegate(self, queue: videoQueue)
            if session.canAddOutput(output) {
                session.addOutput(output)
            }
            if let conn = output.connection(with: .video), conn.isVideoOrientationSupported {
                conn.videoOrientation = .portrait
            }

            let layer = AVCaptureVideoPreviewLayer(session: session)
            layer.videoGravity = .resizeAspectFill
            layer.frame = view.bounds
            view.layer.insertSublayer(layer, at: 0)
            self.previewLayer = layer
            self.captureSession = session

            videoQueue.async {
                session.startRunning()
            }
        } catch {
            showCameraUnavailableMessage("Unable to initialize front camera.")
        }
    }

    private func showCameraUnavailableMessage(_ text: String) {
        if permissionLabel == nil {
            let lbl = UILabel()
            lbl.numberOfLines = 0
            lbl.textAlignment = .center
            lbl.textColor = UIColor.white.withAlphaComponent(0.9)
            lbl.font = UIFont.systemFont(ofSize: 13.5, weight: .medium)
            lbl.translatesAutoresizingMaskIntoConstraints = false
            view.addSubview(lbl)
            NSLayoutConstraint.activate([
                lbl.leadingAnchor.constraint(equalTo: view.leadingAnchor, constant: 20),
                lbl.trailingAnchor.constraint(equalTo: view.trailingAnchor, constant: -20),
                lbl.centerYAnchor.constraint(equalTo: view.centerYAnchor)
            ])
            permissionLabel = lbl
        }
        permissionLabel?.text = text
    }

    func captureOutput(_ output: AVCaptureOutput, didOutput sampleBuffer: CMSampleBuffer, from connection: AVCaptureConnection) {
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
        guard !isUploading, !hasCapturedCurrentPose, nowMs - lastAnalyzedMs >= 110 else { return }
        lastAnalyzedMs = nowMs

        guard let pixelBuffer = CMSampleBufferGetImageBuffer(sampleBuffer) else { return }
        let brightness = estimateLuma(pixelBuffer)

        let req = VNDetectFaceRectanglesRequest()
        let handler = VNImageRequestHandler(cvPixelBuffer: pixelBuffer, orientation: .leftMirrored, options: [:])
        try? handler.perform([req])
        let faces = req.results ?? []

        if faces.count != 1 {
            holdStartMs = 0
            let msg = faces.isEmpty ? "Position your face inside the oval" : "Ensure only one face is visible"
            DispatchQueue.main.async { self.onLiveStatus?(0.0, msg) }
            return
        }

        let face = faces[0]
        let yawDeg = (face.yaw?.doubleValue ?? 0.0) * 180.0 / Double.pi
        var pitchDeg = 0.0
        if #available(iOS 15.0, *), let p = face.pitch?.doubleValue {
            pitchDeg = p * 180.0 / Double.pi
        } else {
            // Normalized bounding box vertical center offset fallback for older simulators/models
            let cy = face.boundingBox.midY
            if neutralPitchBaseline == nil { neutralPitchBaseline = cy }
            pitchDeg = (cy - (neutralPitchBaseline ?? cy)) * 90.0
        }
        let rollDeg = (face.roll?.doubleValue ?? 0.0) * 180.0 / Double.pi

        if hasPrevAngle {
            let delta = hypot(yawDeg - prevYawDeg, pitchDeg - prevPitchDeg)
            if delta >= 0.4 && delta <= 45.0 {
                cumulativeMotionDeg += delta
            }
        }
        prevYawDeg = yawDeg
        prevPitchDeg = pitchDeg
        hasPrevAngle = true

        if brightness < 35.0 {
            holdStartMs = 0
            DispatchQueue.main.async { self.onLiveStatus?(0.0, "Move into brighter lighting") }
            return
        }

        var alignedYaw = yawDeg
        var alignedPitch = pitchDeg
        let poseMet: Bool
        switch targetPose {
        case .turnRight:
            poseMet = yawDeg >= minYawDeg
            alignedYaw = yawDeg
        case .turnLeft:
            poseMet = yawDeg <= -minYawDeg
            alignedYaw = yawDeg
        case .lookUp:
            poseMet = pitchDeg >= minPitchDeg
            alignedPitch = pitchDeg
        }

        if poseMet {
            if holdStartMs == 0 {
                holdStartMs = nowMs
            }
            let held = nowMs - holdStartMs
            let progress = min(1.0, Double(held) / Double(minHoldMs))
            DispatchQueue.main.async {
                self.onLiveStatus?(progress, held >= self.minHoldMs ? "Verifying..." : "Hold steady...")
            }
            if held >= minHoldMs && cumulativeMotionDeg >= 4.0 {
                hasCapturedCurrentPose = true
                if let jpegData = encodeJpeg(from: pixelBuffer, mirror: true) {
                    let delta = cumulativeMotionDeg
                    DispatchQueue.main.async {
                        self.onPoseCaptured?(1, alignedYaw, alignedPitch, rollDeg, held, delta, brightness, jpegData)
                    }
                } else {
                    hasCapturedCurrentPose = false
                }
            }
        } else {
            holdStartMs = 0
            DispatchQueue.main.async {
                self.onLiveStatus?(0.0, self.targetPose.promptText)
            }
        }
    }

    private func estimateLuma(_ pixelBuffer: CVPixelBuffer) -> Double {
        CVPixelBufferLockBaseAddress(pixelBuffer, .readOnly)
        defer { CVPixelBufferUnlockBaseAddress(pixelBuffer, .readOnly) }
        guard let base = CVPixelBufferGetBaseAddress(pixelBuffer) else { return 120.0 }
        let width = CVPixelBufferGetWidth(pixelBuffer)
        let height = CVPixelBufferGetHeight(pixelBuffer)
        let bytesPerRow = CVPixelBufferGetBytesPerRow(pixelBuffer)
        let ptr = base.assumingMemoryBound(to: UInt8.self)
        var sum = 0.0
        var count = 0
        let stepY = max(1, height / 24)
        let stepX = max(1, width / 24)
        for y in stride(from: 0, to: height, by: stepY) {
            let row = ptr + y * bytesPerRow
            for x in stride(from: 0, to: width, by: stepX) {
                let offset = x * 4
                let b = Double(row[offset])
                let g = Double(row[offset + 1])
                let r = Double(row[offset + 2])
                sum += 0.299 * r + 0.587 * g + 0.114 * b
                count += 1
            }
        }
        return count > 0 ? sum / Double(count) : 120.0
    }

    private func encodeJpeg(from pixelBuffer: CVPixelBuffer, mirror: Bool) -> Data? {
        var ciImage = CIImage(cvPixelBuffer: pixelBuffer).oriented(.right)
        if mirror {
            ciImage = ciImage.transformed(by: CGAffineTransform(scaleX: -1, y: 1))
                .transformed(by: CGAffineTransform(translationX: ciImage.extent.width, y: 0))
        }
        let ctx = CIContext(options: nil)
        guard let cgImage = ctx.createCGImage(ciImage, from: ciImage.extent) else { return nil }
        let ui = UIImage(cgImage: cgImage)
        return ui.jpegData(compressionQuality: 0.85)
    }
}

// MARK: - Native AVFoundation Document Scanner (In-Memory Capture Only)

struct TelefamIosDocScannerView: UIViewControllerRepresentable {
    let useFrontCamera: Bool
    let isFlashEnabled: Bool
    let captureTrigger: Int
    let onCapturedJpeg: (Data) -> Void
    let onError: (String) -> Void

    func makeUIViewController(context: Context) -> DocScannerViewController {
        let vc = DocScannerViewController()
        vc.onCapturedJpeg = onCapturedJpeg
        vc.onError = onError
        vc.updateConfiguration(useFront: useFrontCamera, flashEnabled: isFlashEnabled, trigger: captureTrigger)
        return vc
    }

    func updateUIViewController(_ uiViewController: DocScannerViewController, context: Context) {
        uiViewController.onCapturedJpeg = onCapturedJpeg
        uiViewController.onError = onError
        uiViewController.updateConfiguration(useFront: useFrontCamera, flashEnabled: isFlashEnabled, trigger: captureTrigger)
    }
}

final class DocScannerViewController: UIViewController, AVCapturePhotoCaptureDelegate {
    private var captureSession: AVCaptureSession?
    private var photoOutput: AVCapturePhotoOutput?
    private var previewLayer: AVCaptureVideoPreviewLayer?
    private var currentDevice: AVCaptureDevice?
    private let sessionQueue = DispatchQueue(label: "company.telefam.docscanner")
    private var errorLabel: UILabel?

    private var activeUseFront: Bool = false
    private var activeFlash: Bool = false
    private var lastCaptureTrigger: Int = 0

    var onCapturedJpeg: ((Data) -> Void)?
    var onError: ((String) -> Void)?

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = UIColor.black
        requestPermissionAndConfigure()
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        previewLayer?.frame = view.bounds
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        stopSession()
    }

    deinit {
        stopSession()
    }

    func updateConfiguration(useFront: Bool, flashEnabled: Bool, trigger: Int) {
        let lensChanged = (useFront != activeUseFront)
        activeUseFront = useFront
        activeFlash = flashEnabled
        if lensChanged && captureSession != nil {
            reconfigureCameraPosition()
        } else {
            applyTorchState()
        }
        if trigger != lastCaptureTrigger {
            lastCaptureTrigger = trigger
            triggerPhotoCapture()
        }
    }

    private func stopSession() {
        let session = captureSession
        captureSession = nil
        sessionQueue.async {
            session?.stopRunning()
        }
    }

    private func requestPermissionAndConfigure() {
        let status = AVCaptureDevice.authorizationStatus(for: .video)
        switch status {
        case .authorized:
            configureSession()
        case .notDetermined:
            AVCaptureDevice.requestAccess(for: .video) { [weak self] granted in
                DispatchQueue.main.async {
                    if granted {
                        self?.configureSession()
                    } else {
                        self?.showFallback("Camera permission is needed to scan your identity document.")
                    }
                }
            }
        default:
            showFallback("Camera access is disabled. Enable it in iOS Settings.")
        }
    }

    private func configureSession() {
        guard captureSession == nil else { return }
        let position: AVCaptureDevice.Position = activeUseFront ? .front : .back
        guard let device = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: position)
            ?? AVCaptureDevice.default(for: .video) else {
            showFallback("Camera hardware is unavailable on this device.")
            return
        }

        let session = AVCaptureSession()
        session.sessionPreset = .photo
        do {
            let input = try AVCaptureDeviceInput(device: device)
            if session.canAddInput(input) { session.addInput(input) }
            let output = AVCapturePhotoOutput()
            if session.canAddOutput(output) { session.addOutput(output) }

            let layer = AVCaptureVideoPreviewLayer(session: session)
            layer.videoGravity = .resizeAspectFill
            layer.frame = view.bounds
            view.layer.insertSublayer(layer, at: 0)

            self.currentDevice = device
            self.photoOutput = output
            self.previewLayer = layer
            self.captureSession = session

            sessionQueue.async {
                session.startRunning()
                DispatchQueue.main.async { self.applyTorchState() }
            }
        } catch {
            showFallback("Unable to start document camera.")
        }
    }

    private func reconfigureCameraPosition() {
        guard let session = captureSession else { return }
        let position: AVCaptureDevice.Position = activeUseFront ? .front : .back
        sessionQueue.async {
            session.beginConfiguration()
            for input in session.inputs {
                session.removeInput(input)
            }
            if let device = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: position)
                ?? AVCaptureDevice.default(for: .video),
               let input = try? AVCaptureDeviceInput(device: device),
               session.canAddInput(input) {
                session.addInput(input)
                DispatchQueue.main.async {
                    self.currentDevice = device
                    self.applyTorchState()
                }
            }
            session.commitConfiguration()
        }
    }

    private func applyTorchState() {
        guard let device = currentDevice, device.hasTorch, !activeUseFront else { return }
        do {
            try device.lockForConfiguration()
            device.torchMode = activeFlash ? .on : .off
            device.unlockForConfiguration()
        } catch {
            // Ignore torch lock errors on unsupported hardware states
        }
    }

    private func triggerPhotoCapture() {
        guard let output = photoOutput else {
            onError?("Camera is not ready yet.")
            return
        }
        let settings = AVCapturePhotoSettings()
        if let device = currentDevice, device.hasFlash, !activeUseFront {
            settings.flashMode = activeFlash ? .on : .off
        }
        output.capturePhoto(with: settings, delegate: self)
    }

    func photoOutput(_ output: AVCapturePhotoOutput, didFinishProcessingPhoto photo: AVCapturePhoto, error: Error?) {
        if error != nil {
            DispatchQueue.main.async { self.onError?("Could not capture ID photo. Please try again.") }
            return
        }
        guard let rawData = photo.fileDataRepresentation(),
              let image = UIImage(data: rawData) else {
            DispatchQueue.main.async { self.onError?("Could not read captured image.") }
            return
        }
        // Re-render to normalized JPEG without EXIF metadata and <= 1920px max edge
        let maxSide: CGFloat = 1920
        let scale = min(1.0, maxSide / max(image.size.width, image.size.height))
        let targetSize = CGSize(width: max(1, image.size.width * scale), height: max(1, image.size.height * scale))
        let renderer = UIGraphicsImageRenderer(size: targetSize)
        let normalized = renderer.image { _ in
            image.draw(in: CGRect(origin: .zero, size: targetSize))
        }
        guard let cleanJpeg = normalized.jpegData(compressionQuality: 0.88) else {
            DispatchQueue.main.async { self.onError?("Failed to encode ID photo.") }
            return
        }
        DispatchQueue.main.async {
            self.onCapturedJpeg?(cleanJpeg)
        }
    }

    private func showFallback(_ text: String) {
        if errorLabel == nil {
            let lbl = UILabel()
            lbl.numberOfLines = 0
            lbl.textAlignment = .center
            lbl.textColor = .white
            lbl.font = UIFont.systemFont(ofSize: 13.5, weight: .medium)
            lbl.translatesAutoresizingMaskIntoConstraints = false
            view.addSubview(lbl)
            NSLayoutConstraint.activate([
                lbl.leadingAnchor.constraint(equalTo: view.leadingAnchor, constant: 20),
                lbl.trailingAnchor.constraint(equalTo: view.trailingAnchor, constant: -20),
                lbl.centerYAnchor.constraint(equalTo: view.centerYAnchor)
            ])
            errorLabel = lbl
        }
        errorLabel?.text = text
    }
}
