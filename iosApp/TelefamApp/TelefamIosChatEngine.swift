import AVFoundation
import Compression
import CoreImage
import CryptoKit
import Foundation
import SwiftUI
import UIKit

// MARK: - RFC 1950 Zlib & RFC 1952 Gzip compression using Apple Compression framework

enum TelefamIosCompression {
    static func zlibCompress(_ data: Data) -> Data {
        if data.isEmpty { return data }
        let rawDeflate = compressRawDeflate(data)
        var out = Data([0x78, 0x9C])
        out.append(rawDeflate)
        var adler = adler32(data).bigEndian
        withUnsafeBytes(of: &adler) { out.append(contentsOf: $0) }
        return out
    }

    static func zlibDecompress(_ data: Data) -> Data? {
        guard data.count > 6 else { return nil }
        let payload = data.subdata(in: 2..<(data.count - 4))
        return decompressRawDeflate(payload, expectedCapacity: max(data.count * 6, 4096))
    }

    static func gzipCompress(_ data: Data) -> Data {
        let rawDeflate = compressRawDeflate(data)
        var out = Data([0x1F, 0x8B, 0x08, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x03])
        out.append(rawDeflate)
        var crc = crc32(data).littleEndian
        var isize = UInt32(truncatingIfNeeded: data.count).littleEndian
        withUnsafeBytes(of: &crc) { out.append(contentsOf: $0) }
        withUnsafeBytes(of: &isize) { out.append(contentsOf: $0) }
        return out
    }

    private static func compressRawDeflate(_ data: Data) -> Data {
        let dstCapacity = max(data.count + 256, 1024)
        let dstBuffer = UnsafeMutablePointer<UInt8>.allocate(capacity: dstCapacity)
        defer { dstBuffer.deallocate() }
        let written: Int = data.withUnsafeBytes { srcPtr in
            guard let base = srcPtr.baseAddress?.assumingMemoryBound(to: UInt8.self) else { return 0 }
            return compression_encode_buffer(dstBuffer, dstCapacity, base, data.count, nil, COMPRESSION_ZLIB)
        }
        return written > 0 ? Data(bytes: dstBuffer, count: written) : data
    }

    private static func decompressRawDeflate(_ data: Data, expectedCapacity: Int) -> Data? {
        var cap = expectedCapacity
        for _ in 0..<4 {
            let dstBuffer = UnsafeMutablePointer<UInt8>.allocate(capacity: cap)
            let decoded: Int = data.withUnsafeBytes { srcPtr in
                guard let base = srcPtr.baseAddress?.assumingMemoryBound(to: UInt8.self) else { return 0 }
                return compression_decode_buffer(dstBuffer, cap, base, data.count, nil, COMPRESSION_ZLIB)
            }
            if decoded > 0 && decoded < cap {
                let res = Data(bytes: dstBuffer, count: decoded)
                dstBuffer.deallocate()
                return res
            }
            dstBuffer.deallocate()
            cap *= 3
        }
        return nil
    }

    private static func adler32(_ data: Data) -> UInt32 {
        var a: UInt32 = 1
        var b: UInt32 = 0
        for byte in data {
            a = (a + UInt32(byte)) % 65521
            b = (b + a) % 65521
        }
        return (b << 16) | a
    }

    private static func crc32(_ data: Data) -> UInt32 {
        var crc: UInt32 = 0xFFFF_FFFF
        for byte in data {
            crc ^= UInt32(byte)
            for _ in 0..<8 {
                let mask = (crc & 1) != 0 ? UInt32(0xEDB8_8320) : 0
                crc = (crc >> 1) ^ mask
            }
        }
        return ~crc
    }
}

// MARK: - Curve25519 + HKDF-SHA256 + AES-256-GCM E2EE Manager

final class TelefamIosE2eeManager {
    private let ownerUserId: String
    private var registrationId: Int = 0
    private var identityPriv: Curve25519.KeyAgreement.PrivateKey
    private var signedPreKeyPriv: Curve25519.KeyAgreement.PrivateKey
    private var preKeys: [Int: Curve25519.KeyAgreement.PrivateKey] = [:]
    private(set) var keysUploaded: Bool = false

    private struct StoredKeys: Codable {
        var registrationId: Int
        var keysUploaded: Bool
        var identityPrivB64: String
        var spkPrivB64: String
        var preKeysB64: [Int: String]
    }

    init(ownerUserId: String) {
        self.ownerUserId = ownerUserId
        if let restored = Self.loadFromVault(ownerUserId: ownerUserId),
           let idData = Data(base64Encoded: restored.identityPrivB64),
           let spkData = Data(base64Encoded: restored.spkPrivB64),
           let idKey = try? Curve25519.KeyAgreement.PrivateKey(rawRepresentation: idData),
           let spkKey = try? Curve25519.KeyAgreement.PrivateKey(rawRepresentation: spkData) {
            self.registrationId = restored.registrationId
            self.keysUploaded = restored.keysUploaded
            self.identityPriv = idKey
            self.signedPreKeyPriv = spkKey
            for (k, b64) in restored.preKeysB64 {
                if let d = Data(base64Encoded: b64),
                   let p = try? Curve25519.KeyAgreement.PrivateKey(rawRepresentation: d) {
                    self.preKeys[k] = p
                }
            }
        } else {
            self.registrationId = Int.random(in: 10000...99999)
            self.identityPriv = Curve25519.KeyAgreement.PrivateKey()
            self.signedPreKeyPriv = Curve25519.KeyAgreement.PrivateKey()
            for id in 1...20 {
                self.preKeys[id] = Curve25519.KeyAgreement.PrivateKey()
            }
            persist()
        }
    }

    func markUploaded() {
        keysUploaded = true
        persist()
    }

    func exportUploadBody() -> [String: Any] {
        let idPubWire = Data([0x05]) + identityPriv.publicKey.rawRepresentation
        let spkPubWire = Data([0x05]) + signedPreKeyPriv.publicKey.rawRepresentation
        let sigMac = HMAC<SHA256>.authenticationCode(
            for: spkPubWire,
            using: SymmetricKey(data: identityPriv.publicKey.rawRepresentation)
        )
        let otks: [[String: Any]] = preKeys.keys.sorted().compactMap { id in
            guard let kp = preKeys[id] else { return nil }
            let wire = Data([0x05]) + kp.publicKey.rawRepresentation
            return ["key_id": id, "public_key_b64": wire.base64EncodedString()]
        }
        return [
            "registration_id": registrationId,
            "identity_pub_b64": idPubWire.base64EncodedString(),
            "signed_prekey_id": 1,
            "signed_prekey_pub_b64": spkPubWire.base64EncodedString(),
            "signed_prekey_sig_b64": Data(sigMac).base64EncodedString(),
            "one_time_prekeys": otks
        ]
    }

    func compressAndEncrypt(peerPubB64: String, plaintext: String) -> (cipherB64: String, selfCipherB64: String)? {
        guard let plainData = plaintext.data(using: .utf8),
              let peerRaw = extractRaw32(fromB64: peerPubB64),
              let peerPub = try? Curve25519.KeyAgreement.PublicKey(rawRepresentation: peerRaw) else {
            return nil
        }
        let compressed = TelefamIosCompression.zlibCompress(plainData)
        guard let peerEnv = seal(data: compressed, recipientPub: peerPub, info: "telefam-ecdh-msg-v1"),
              let selfEnv = seal(data: compressed, recipientPub: identityPriv.publicKey, info: "telefam-ecdh-self-v1") else {
            return nil
        }
        return (peerEnv.base64EncodedString(), selfEnv.base64EncodedString())
    }

    func decryptAndDecompress(isOwn: Bool, ciphertextB64: String, senderCiphertextB64: String, codec: String) -> String? {
        let b64 = (isOwn && !senderCiphertextB64.isEmpty) ? senderCiphertextB64 : ciphertextB64
        guard let packet = Data(base64Encoded: b64) else { return nil }

        let compressed: Data?
        if isOwn {
            compressed = open(packet: packet, priv: identityPriv, info: "telefam-ecdh-self-v1")
        } else {
            compressed = open(packet: packet, priv: signedPreKeyPriv, info: "telefam-ecdh-msg-v1")
                ?? open(packet: packet, priv: identityPriv, info: "telefam-ecdh-msg-v1")
                ?? preKeys.values.lazy.compactMap { open(packet: packet, priv: $0, info: "telefam-ecdh-msg-v1") }.first
        }
        guard let rawCompressed = compressed else { return nil }
        let decoded = codec.lowercased() == "zlib"
            ? (TelefamIosCompression.zlibDecompress(rawCompressed) ?? rawCompressed)
            : rawCompressed
        return String(data: decoded, encoding: .utf8)
    }

    private func seal(data: Data, recipientPub: Curve25519.KeyAgreement.PublicKey, info: String) -> Data? {
        let ephPriv = Curve25519.KeyAgreement.PrivateKey()
        guard let shared = try? ephPriv.sharedSecretFromKeyAgreement(with: recipientPub) else { return nil }
        let ephPubRaw = ephPriv.publicKey.rawRepresentation
        let aesKey = shared.hkdfDerivedSymmetricKey(
            using: SHA256.self,
            salt: ephPubRaw,
            sharedInfo: Data(info.utf8),
            outputByteCount: 32
        )
        let nonce = AES.GCM.Nonce()
        guard let sealed = try? AES.GCM.seal(data, using: aesKey, nonce: nonce) else { return nil }
        var packet = Data([0x01])
        packet.append(contentsOf: nonce)
        packet.append(ephPubRaw)
        packet.append(sealed.ciphertext)
        packet.append(sealed.tag)
        return packet
    }

    private func open(packet: Data, priv: Curve25519.KeyAgreement.PrivateKey, info: String) -> Data? {
        guard packet.count > 61, packet[0] == 0x01 else { return nil }
        let nonceBytes = packet.subdata(in: 1..<13)
        let ephRaw = packet.subdata(in: 13..<45)
        let encAndTag = packet.subdata(in: 45..<packet.count)
        guard encAndTag.count >= 16,
              let ephPub = try? Curve25519.KeyAgreement.PublicKey(rawRepresentation: ephRaw),
              let shared = try? priv.sharedSecretFromKeyAgreement(with: ephPub),
              let nonce = try? AES.GCM.Nonce(data: nonceBytes) else {
            return nil
        }
        let aesKey = shared.hkdfDerivedSymmetricKey(
            using: SHA256.self,
            salt: ephRaw,
            sharedInfo: Data(info.utf8),
            outputByteCount: 32
        )
        let ct = encAndTag.prefix(encAndTag.count - 16)
        let tag = encAndTag.suffix(16)
        guard let box = try? AES.GCM.SealedBox(nonce: nonce, ciphertext: ct, tag: tag) else { return nil }
        return try? AES.GCM.open(box, using: aesKey)
    }

    private func extractRaw32(fromB64 b64: String) -> Data? {
        guard let raw = Data(base64Encoded: b64) else { return nil }
        if raw.count == 33 && raw[0] == 0x05 { return raw.subdata(in: 1..<33) }
        if raw.count >= 32 { return raw.suffix(32) }
        return nil
    }

    private func persist() {
        var preDict: [Int: String] = [:]
        for (k, v) in preKeys { preDict[k] = v.rawRepresentation.base64EncodedString() }
        let st = StoredKeys(
            registrationId: registrationId,
            keysUploaded: keysUploaded,
            identityPrivB64: identityPriv.rawRepresentation.base64EncodedString(),
            spkPrivB64: signedPreKeyPriv.rawRepresentation.base64EncodedString(),
            preKeysB64: preDict
        )
        TelefamIosChatVault.writeEncrypted(st, file: "e2ee_\(ownerUserId).bin", uid: ownerUserId)
    }

    private static func loadFromVault(ownerUserId: String) -> StoredKeys? {
        TelefamIosChatVault.readEncrypted(StoredKeys.self, file: "e2ee_\(ownerUserId).bin", uid: ownerUserId)
    }
}

enum TelefamIosChatVault {
    private static func dir() -> URL {
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        let folder = base.appendingPathComponent("TelefamChatVault", isDirectory: true)
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        return folder
    }

    static func purgeAll() {
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        let folder = base.appendingPathComponent("TelefamChatVault", isDirectory: true)
        try? FileManager.default.removeItem(at: folder)
    }

    private static func key(uid: String) -> SymmetricKey {
        let seed = "telefam-ios-chat-vault-v1|\(uid)|\(UIDevice.current.identifierForVendor?.uuidString ?? "ios")"
        let digest = SHA256.hash(data: Data(seed.utf8))
        return SymmetricKey(data: digest)
    }

    static func writeEncrypted<T: Encodable>(_ obj: T, file: String, uid: String) {
        guard let plain = try? JSONEncoder().encode(obj),
              let sealed = try? AES.GCM.seal(plain, using: key(uid: uid)),
              let combined = sealed.combined else { return }
        let target = dir().appendingPathComponent(file)
        try? combined.write(to: target, options: [.atomic, .completeFileProtection])
    }

    static func readEncrypted<T: Decodable>(_ type: T.Type, file: String, uid: String) -> T? {
        let target = dir().appendingPathComponent(file)
        guard let data = try? Data(contentsOf: target),
              let box = try? AES.GCM.SealedBox(combined: data),
              let plain = try? AES.GCM.open(box, using: key(uid: uid)) else { return nil }
        return try? JSONDecoder().decode(type, from: plain)
    }
}

// MARK: - Models

struct TelefamIosChatCapabilities: Codable, Equatable {
    var canCall: Bool = true
    var canScreenshot: Bool = true
    var canShareChats: Bool = true
    var canCopyMessages: Bool = true
    var canDownloadMedia: Bool = true
    var showReadReceipts: Bool = true
    var showTypingIndicator: Bool = true
    var showOnlineIndicator: Bool = true
    var showLastSeen: Bool = true
    var isBlocked: Bool = false
    var isMuted: Bool = false

    enum CodingKeys: String, CodingKey {
        case canCall = "can_call"
        case canScreenshot = "can_screenshot"
        case canShareChats = "can_share_chats"
        case canCopyMessages = "can_copy_messages"
        case canDownloadMedia = "can_download_media"
        case showReadReceipts = "show_read_receipts"
        case showTypingIndicator = "show_typing_indicator"
        case showOnlineIndicator = "show_online_indicator"
        case showLastSeen = "show_last_seen"
        case isBlocked = "is_blocked"
        case isMuted = "is_muted"
    }

    init() {}

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        canCall = (try? c.decodeIfPresent(Bool.self, forKey: .canCall)) ?? true
        canScreenshot = (try? c.decodeIfPresent(Bool.self, forKey: .canScreenshot)) ?? true
        canShareChats = (try? c.decodeIfPresent(Bool.self, forKey: .canShareChats)) ?? true
        canCopyMessages = (try? c.decodeIfPresent(Bool.self, forKey: .canCopyMessages)) ?? true
        canDownloadMedia = (try? c.decodeIfPresent(Bool.self, forKey: .canDownloadMedia)) ?? true
        showReadReceipts = (try? c.decodeIfPresent(Bool.self, forKey: .showReadReceipts)) ?? true
        showTypingIndicator = (try? c.decodeIfPresent(Bool.self, forKey: .showTypingIndicator)) ?? true
        showOnlineIndicator = (try? c.decodeIfPresent(Bool.self, forKey: .showOnlineIndicator)) ?? true
        showLastSeen = (try? c.decodeIfPresent(Bool.self, forKey: .showLastSeen)) ?? true
        isBlocked = (try? c.decodeIfPresent(Bool.self, forKey: .isBlocked)) ?? false
        isMuted = (try? c.decodeIfPresent(Bool.self, forKey: .isMuted)) ?? false
    }
}

struct TelefamIosChatConversation: Codable, Identifiable, Equatable {
    var id: String { conversationId }
    var conversationId: String
    var peerUserId: String
    var peerFullName: String
    var peerUsername: String
    var peerAvatarUrl: String = ""
    var lastMessageId: String = ""
    var lastMessageType: String = ""
    var lastSenderId: String = ""
    var lastMessagePreviewPlain: String = ""
    var lastDeliveryStatus: String = "sent"
    var lastMessageAtMs: Int64 = 0
    var unreadCount: Int = 0
    var isArchived: Bool = false
    var isMuted: Bool = false
    var isDeletedLocally: Bool = false
    var isOnline: Bool = false
    var lastSeenLabel: String = "last seen recently"
    var peerDeleted: Bool = false
    var peerVerificationTier: String = ""
    var requestStatus: String = "accepted"
    var isGroup: Bool = false
    var isChannel: Bool = false
    var permissions: TelefamIosChatCapabilities = TelefamIosChatCapabilities()
    var updatedAtMs: Int64 = 0
}

struct TelefamIosChatMessage: Codable, Identifiable, Equatable {
    var id: String { messageId }
    var messageId: String
    var conversationId: String
    var senderUserId: String
    var recipientUserId: String
    var clientOpId: String = ""
    var messageType: String = "text"
    var compressionCodec: String = "zlib"
    var encryptionScheme: String = "telefam_ecdh_v1"
    var ciphertextB64: String = ""
    var senderCiphertextB64: String = ""
    var signalMsgType: Int = 3
    var plainText: String = ""
    var mediaUrl: String = ""
    var mediaLocalPath: String = ""
    var mediaId: String = ""
    var voiceDurationMs: Int64 = 0
    var viewOnceTtlSec: Int = 0
    var viewOnceOpenedAtMs: Int64 = 0
    var viewOnceExpiresAtMs: Int64 = 0
    var forwardedFromUserId: String = ""
    var deliveryStatus: String = "sent"
    var syncState: String = "synced"
    var starGiftAmount: Int64 = 0
    var starGiftTxId: String = ""
    var starGiftVerified: Bool = false
    var receiptUpdatedAtMs: Int64 = 0
    var editedAtMs: Int64 = 0
    var createdAtMs: Int64 = 0

    init(
        messageId: String,
        conversationId: String,
        senderUserId: String,
        recipientUserId: String,
        clientOpId: String = "",
        messageType: String = "text",
        compressionCodec: String = "zlib",
        encryptionScheme: String = "telefam_ecdh_v1",
        ciphertextB64: String = "",
        senderCiphertextB64: String = "",
        signalMsgType: Int = 3,
        plainText: String = "",
        mediaUrl: String = "",
        mediaLocalPath: String = "",
        mediaId: String = "",
        voiceDurationMs: Int64 = 0,
        viewOnceTtlSec: Int = 0,
        viewOnceOpenedAtMs: Int64 = 0,
        viewOnceExpiresAtMs: Int64 = 0,
        forwardedFromUserId: String = "",
        deliveryStatus: String = "sent",
        syncState: String = "synced",
        starGiftAmount: Int64 = 0,
        starGiftTxId: String = "",
        starGiftVerified: Bool = false,
        receiptUpdatedAtMs: Int64 = 0,
        editedAtMs: Int64 = 0,
        createdAtMs: Int64 = 0
    ) {
        self.messageId = messageId
        self.conversationId = conversationId
        self.senderUserId = senderUserId
        self.recipientUserId = recipientUserId
        self.clientOpId = clientOpId
        self.messageType = messageType
        self.compressionCodec = compressionCodec
        self.encryptionScheme = encryptionScheme
        self.ciphertextB64 = ciphertextB64
        self.senderCiphertextB64 = senderCiphertextB64
        self.signalMsgType = signalMsgType
        self.plainText = plainText
        self.mediaUrl = mediaUrl
        self.mediaLocalPath = mediaLocalPath
        self.mediaId = mediaId
        self.voiceDurationMs = voiceDurationMs
        self.viewOnceTtlSec = viewOnceTtlSec
        self.viewOnceOpenedAtMs = viewOnceOpenedAtMs
        self.viewOnceExpiresAtMs = viewOnceExpiresAtMs
        self.forwardedFromUserId = forwardedFromUserId
        self.deliveryStatus = deliveryStatus
        self.syncState = syncState
        self.starGiftAmount = starGiftAmount
        self.starGiftTxId = starGiftTxId
        self.starGiftVerified = starGiftVerified
        self.receiptUpdatedAtMs = receiptUpdatedAtMs
        self.editedAtMs = editedAtMs
        self.createdAtMs = createdAtMs
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        messageId = (try? c.decode(String.self, forKey: .messageId)) ?? ""
        conversationId = (try? c.decode(String.self, forKey: .conversationId)) ?? ""
        senderUserId = (try? c.decode(String.self, forKey: .senderUserId)) ?? ""
        recipientUserId = (try? c.decode(String.self, forKey: .recipientUserId)) ?? ""
        clientOpId = (try? c.decodeIfPresent(String.self, forKey: .clientOpId)) ?? ""
        messageType = (try? c.decodeIfPresent(String.self, forKey: .messageType)) ?? "text"
        compressionCodec = (try? c.decodeIfPresent(String.self, forKey: .compressionCodec)) ?? "zlib"
        encryptionScheme = (try? c.decodeIfPresent(String.self, forKey: .encryptionScheme)) ?? "telefam_ecdh_v1"
        ciphertextB64 = (try? c.decodeIfPresent(String.self, forKey: .ciphertextB64)) ?? ""
        senderCiphertextB64 = (try? c.decodeIfPresent(String.self, forKey: .senderCiphertextB64)) ?? ""
        signalMsgType = (try? c.decodeIfPresent(Int.self, forKey: .signalMsgType)) ?? 3
        plainText = (try? c.decodeIfPresent(String.self, forKey: .plainText)) ?? ""
        mediaUrl = (try? c.decodeIfPresent(String.self, forKey: .mediaUrl)) ?? ""
        mediaLocalPath = (try? c.decodeIfPresent(String.self, forKey: .mediaLocalPath)) ?? ""
        mediaId = (try? c.decodeIfPresent(String.self, forKey: .mediaId)) ?? ""
        voiceDurationMs = (try? c.decodeIfPresent(Int64.self, forKey: .voiceDurationMs)) ?? 0
        viewOnceTtlSec = (try? c.decodeIfPresent(Int.self, forKey: .viewOnceTtlSec)) ?? 0
        viewOnceOpenedAtMs = (try? c.decodeIfPresent(Int64.self, forKey: .viewOnceOpenedAtMs)) ?? 0
        viewOnceExpiresAtMs = (try? c.decodeIfPresent(Int64.self, forKey: .viewOnceExpiresAtMs)) ?? 0
        forwardedFromUserId = (try? c.decodeIfPresent(String.self, forKey: .forwardedFromUserId)) ?? ""
        deliveryStatus = (try? c.decodeIfPresent(String.self, forKey: .deliveryStatus)) ?? "sent"
        syncState = (try? c.decodeIfPresent(String.self, forKey: .syncState)) ?? "synced"
        starGiftAmount = (try? c.decodeIfPresent(Int64.self, forKey: .starGiftAmount)) ?? 0
        starGiftTxId = (try? c.decodeIfPresent(String.self, forKey: .starGiftTxId)) ?? ""
        starGiftVerified = (try? c.decodeIfPresent(Bool.self, forKey: .starGiftVerified)) ?? false
        receiptUpdatedAtMs = (try? c.decodeIfPresent(Int64.self, forKey: .receiptUpdatedAtMs)) ?? 0
        editedAtMs = (try? c.decodeIfPresent(Int64.self, forKey: .editedAtMs)) ?? 0
        createdAtMs = (try? c.decodeIfPresent(Int64.self, forKey: .createdAtMs)) ?? 0
    }
}

struct TelefamIosChatSecurityFlag: Codable, Identifiable, Equatable {
    var id: String { flagId }
    var flagId: String
    var conversationId: String
    var messageId: String = ""
    var actorUserId: String = ""
    var targetUserId: String = ""
    var flagType: String
    var details: String = ""
    var isSynced: Bool = true
    var createdAtMs: Int64 = 0
}

struct TelefamIosGiflyItem: Codable, Identifiable, Equatable {
    var id: Int64
    var slug: String
    var title: String
    var type: String
    var preview: String
    var previewWebp: String
    var url: String
    var urlHd: String

    var bestUrl: String {
        if !url.isEmpty { return url }
        if !previewWebp.isEmpty { return previewWebp }
        if !preview.isEmpty { return preview }
        return urlHd
    }
}

struct TelefamIosChatSearchPerson: Codable, Identifiable, Equatable {
    var id: String { userId }
    var userId: String
    var fullName: String
    var username: String
    var avatarUrl: String = ""
    var location: String = ""
    var conversationId: String = ""
}

struct TelefamIosPendingChatOp: Codable {
    var opId: String
    var opKind: String
    var conversationId: String
    var targetMessageId: String = ""
    var payloadJson: String = "{}"
    var nextRetryAtMs: Int64 = 0
    var retryCount: Int = 0
}

struct TelefamIosChatUndoBanner: Equatable {
    var message: String
    var previousAction: String
    var snapshot: [TelefamIosChatConversation]
}

struct TelefamIosCallSession: Equatable {
    var callId: String
    var conversationId: String
    var peerUserId: String
    var peerName: String
    var peerAvatarUrl: String = ""
    var callType: String = "audio"
    var state: String = "ringing"
    var isOutgoing: Bool = true
    var isMuted: Bool = false
    var isSpeakerOn: Bool = false
    var isVideoEnabled: Bool = false
    var durationSec: Int64 = 0
    var remoteVideoData: Data? = nil
    var statusLabel: String = "Ringing..."
}

// MARK: - Audio Recorder, Playback & Sound Engine

final class TelefamIosChatAudioEngine: NSObject, AVAudioPlayerDelegate {
    private var recorder: AVAudioRecorder?
    private var recordingUrl: URL?
    private var recordStart: Date?
    private var player: AVAudioPlayer?
    private var tonePlayer: AVAudioPlayer?
    private var onPlaybackCompleted: (() -> Void)?

    private func voicesDir() -> URL {
        let base = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        let dir = base.appendingPathComponent("TelefamVoices", isDirectory: true)
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        return dir
    }

    func startRecording() -> URL? {
        stopRecording(discard: true)
        let session = AVAudioSession.sharedInstance()
        if session.recordPermission == .undetermined {
            session.requestRecordPermission { _ in }
            return nil
        }
        if session.recordPermission == .denied { return nil }
        try? session.setCategory(.playAndRecord, mode: .default, options: [.defaultToSpeaker])
        try? session.setActive(true)
        let target = voicesDir().appendingPathComponent("voice_\(Int(Date().timeIntervalSince1970 * 1000)).m4a")
        let settings: [String: Any] = [
            AVFormatIDKey: Int(kAudioFormatMPEG4AAC),
            AVSampleRateKey: 16000,
            AVNumberOfChannelsKey: 1,
            AVEncoderAudioQualityKey: AVAudioQuality.medium.rawValue
        ]
        guard let rec = try? AVAudioRecorder(url: target, settings: settings) else { return nil }
        guard rec.record() else { return nil }
        recorder = rec
        recordingUrl = target
        recordStart = Date()
        return target
    }

    func stopRecording(discard: Bool) -> (URL?, Int64) {
        recorder?.stop()
        recorder = nil
        let url = recordingUrl
        recordingUrl = nil
        let dur = Int64(max(300.0, (Date().timeIntervalSince(recordStart ?? Date())) * 1000.0))
        recordStart = nil
        if discard, let u = url {
            try? FileManager.default.removeItem(at: u)
            return (nil, 0)
        }
        guard let u = url, FileManager.default.fileExists(atPath: u.path) else { return (nil, 0) }
        return (u, dur)
    }

    func playFile(_ url: URL, onComplete: @escaping () -> Void) -> Bool {
        stopPlayback()
        try? AVAudioSession.sharedInstance().setCategory(.playback, mode: .default)
        try? AVAudioSession.sharedInstance().setActive(true)
        guard let pl = try? AVAudioPlayer(contentsOf: url) else { return false }
        pl.delegate = self
        player = pl
        onPlaybackCompleted = onComplete
        return pl.play()
    }

    func stopPlayback() {
        player?.stop()
        player = nil
        onPlaybackCompleted = nil
    }

    func audioPlayerDidFinishPlaying(_ player: AVAudioPlayer, successfully flag: Bool) {
        let cb = onPlaybackCompleted
        onPlaybackCompleted = nil
        self.player = nil
        cb?()
    }

    func playTone(freqStart: Double, freqEnd: Double, durationMs: Int, gain: Double, enabled: Bool) {
        guard enabled else { return }
        DispatchQueue.global(qos: .utility).async { [weak self] in
            let wav = Self.buildWavTone(freqStart: freqStart, freqEnd: freqEnd, durationMs: durationMs, gain: gain)
            DispatchQueue.main.async {
                guard let p = try? AVAudioPlayer(data: wav) else { return }
                self?.tonePlayer = p
                p.play()
            }
        }
    }

    func playStarGiftChime(enabled: Bool) {
        playTone(freqStart: 784, freqEnd: 1318.5, durationMs: 150, gain: 0.24, enabled: enabled)
    }

    private static func buildWavTone(freqStart: Double, freqEnd: Double, durationMs: Int, gain: Double) -> Data {
        let sampleRate = 22050
        let count = max(1, (sampleRate * durationMs) / 1000)
        var pcm = Data(capacity: count * 2)
        var phase = 0.0
        for i in 0..<count {
            let t = Double(i) / Double(count)
            let f = freqStart + (freqEnd - freqStart) * t
            phase += 2.0 * .pi * f / Double(sampleRate)
            let env = sin(.pi * t) * exp(-2.2 * t)
            var sample = Int16((sin(phase) * env * gain * 32767.0).rounded()).littleEndian
            withUnsafeBytes(of: &sample) { pcm.append(contentsOf: $0) }
        }
        var hdr = Data()
        hdr.append("RIFF".data(using: .ascii)!)
        var chunkSize = UInt32(36 + pcm.count).littleEndian
        withUnsafeBytes(of: &chunkSize) { hdr.append(contentsOf: $0) }
        hdr.append("WAVEfmt ".data(using: .ascii)!)
        var sub1 = UInt32(16).littleEndian
        var fmt = UInt16(1).littleEndian
        var ch = UInt16(1).littleEndian
        var sr = UInt32(sampleRate).littleEndian
        var br = UInt32(sampleRate * 2).littleEndian
        var ba = UInt16(2).littleEndian
        var bps = UInt16(16).littleEndian
        withUnsafeBytes(of: &sub1) { hdr.append(contentsOf: $0) }
        withUnsafeBytes(of: &fmt) { hdr.append(contentsOf: $0) }
        withUnsafeBytes(of: &ch) { hdr.append(contentsOf: $0) }
        withUnsafeBytes(of: &sr) { hdr.append(contentsOf: $0) }
        withUnsafeBytes(of: &br) { hdr.append(contentsOf: $0) }
        withUnsafeBytes(of: &ba) { hdr.append(contentsOf: $0) }
        withUnsafeBytes(of: &bps) { hdr.append(contentsOf: $0) }
        hdr.append("data".data(using: .ascii)!)
        var dSize = UInt32(pcm.count).littleEndian
        withUnsafeBytes(of: &dSize) { hdr.append(contentsOf: $0) }
        hdr.append(pcm)
        return hdr
    }
}

final class TelefamIosCallMediaEngine: NSObject, AVCaptureVideoDataOutputSampleBufferDelegate {
    private var ringPlayer: AVAudioPlayer?
    private var audioEngine: AVAudioEngine?
    private var playerNode: AVAudioPlayerNode?
    private var playbackFormat: AVAudioFormat?
    private var captureSession: AVCaptureSession?
    private let videoQueue = DispatchQueue(label: "telefam.ios.call.video", qos: .userInitiated)
    private let ciContext = CIContext()
    private var lastVideoEmitMs: Int64 = 0

    private var isMutedFlag: Bool = false
    private var isSpeakerFlag: Bool = false
    private var isVideoFlag: Bool = false
    private var onMicFrame: ((String) -> Void)?
    private var onVideoFrame: ((String, Int, Int) -> Void)?

    func startRingingTone(outgoing: Bool) {
        stopRingingTone()
        DispatchQueue.global(qos: .utility).async { [weak self] in
            let wav = Self.buildCallRingWav(outgoing: outgoing)
            DispatchQueue.main.async {
                guard let self else { return }
                let session = AVAudioSession.sharedInstance()
                try? session.setCategory(.playAndRecord, mode: .voiceChat, options: [.defaultToSpeaker, .allowBluetooth])
                try? session.setActive(true)
                guard let p = try? AVAudioPlayer(data: wav) else { return }
                p.numberOfLoops = -1
                p.volume = 0.65
                self.ringPlayer = p
                p.play()
            }
        }
    }

    func stopRingingTone() {
        ringPlayer?.stop()
        ringPlayer = nil
    }

    func startCallSession(
        isVideo: Bool,
        isSpeaker: Bool,
        onMicFrame: @escaping (String) -> Void,
        onVideoFrame: @escaping (String, Int, Int) -> Void
    ) {
        stopRingingTone()
        stopMediaPipelines()
        self.onMicFrame = onMicFrame
        self.onVideoFrame = onVideoFrame
        self.isSpeakerFlag = isSpeaker
        self.isVideoFlag = isVideo

        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.playAndRecord, mode: .voiceChat, options: [.defaultToSpeaker, .allowBluetooth])
        try? session.overrideOutputAudioPort(isSpeaker ? .speaker : .none)
        try? session.setActive(true)

        if session.recordPermission == .undetermined {
            session.requestRecordPermission { [weak self] granted in
                if granted {
                    DispatchQueue.main.async {
                        self?.startDuplexAudioEngine()
                    }
                }
            }
        } else if session.recordPermission == .granted {
            startDuplexAudioEngine()
        }

        if isVideo {
            startVideoCaptureIfAuthorized()
        }
    }

    private func startDuplexAudioEngine() {
        guard audioEngine == nil else { return }
        let engine = AVAudioEngine()
        let node = AVAudioPlayerNode()
        let targetFmt = AVAudioFormat(commonFormat: .pcmFormatInt16, sampleRate: 16000, channels: 1, interleaved: true)!
        playbackFormat = targetFmt

        engine.attach(node)
        engine.connect(node, to: engine.mainMixerNode, format: targetFmt)

        let input = engine.inputNode
        let hwFmt = input.outputFormat(forBus: 0)
        if hwFmt.sampleRate > 0 && hwFmt.channelCount > 0,
           let converter = AVAudioConverter(from: hwFmt, to: targetFmt) {
            input.installTap(onBus: 0, bufferSize: 1600, format: hwFmt) { [weak self] buffer, _ in
                guard let self, !self.isMutedFlag else { return }
                let ratio = targetFmt.sampleRate / hwFmt.sampleRate
                let outFrames = max(160, AVAudioFrameCount(Double(buffer.frameLength) * ratio) + 16)
                guard let outBuf = AVAudioPCMBuffer(pcmFormat: targetFmt, frameCapacity: outFrames) else { return }
                var err: NSError?
                var didSupply = false
                converter.convert(to: outBuf, error: &err) { _, status in
                    if didSupply {
                        status.pointee = .noDataNow
                        return nil
                    }
                    didSupply = true
                    status.pointee = .haveData
                    return buffer
                }
                if err == nil, outBuf.frameLength > 0, let int16Ptr = outBuf.int16ChannelData?[0] {
                    let byteCount = Int(outBuf.frameLength) * 2
                    let data = Data(bytes: int16Ptr, count: byteCount)
                    self.onMicFrame?(data.base64EncodedString())
                }
            }
        }

        engine.prepare()
        if (try? engine.start()) != nil {
            node.play()
            audioEngine = engine
            playerNode = node
        }
    }

    func playRemoteAudioFrame(_ b64: String) {
        guard let raw = Data(base64Encoded: b64), !raw.isEmpty,
              let engine = audioEngine, engine.isRunning,
              let node = playerNode,
              let fmt = playbackFormat else { return }
        let sampleCount = raw.count / 2
        guard sampleCount > 0,
              let buf = AVAudioPCMBuffer(pcmFormat: fmt, frameCapacity: AVAudioFrameCount(sampleCount)) else { return }
        buf.frameLength = AVAudioFrameCount(sampleCount)
        raw.withUnsafeBytes { ptr in
            if let src = ptr.baseAddress, let dst = buf.int16ChannelData?[0] {
                memcpy(dst, src, sampleCount * 2)
            }
        }
        node.scheduleBuffer(buf, completionHandler: nil)
    }

    func setMuted(_ muted: Bool) {
        isMutedFlag = muted
    }

    func setSpeakerEnabled(_ enabled: Bool) {
        isSpeakerFlag = enabled
        let session = AVAudioSession.sharedInstance()
        try? session.overrideOutputAudioPort(enabled ? .speaker : .none)
    }

    func setVideoEnabled(_ enabled: Bool) {
        isVideoFlag = enabled
        if enabled {
            startVideoCaptureIfAuthorized()
        } else {
            captureSession?.stopRunning()
            captureSession = nil
        }
    }

    private func startVideoCaptureIfAuthorized() {
        let auth = AVCaptureDevice.authorizationStatus(for: .video)
        if auth == .notDetermined {
            AVCaptureDevice.requestAccess(for: .video) { [weak self] granted in
                if granted {
                    DispatchQueue.main.async { self?.launchCameraCapture() }
                }
            }
        } else if auth == .authorized {
            launchCameraCapture()
        }
    }

    private func launchCameraCapture() {
        guard captureSession == nil, isVideoFlag else { return }
        videoQueue.async { [weak self] in
            guard let self else { return }
            let session = AVCaptureSession()
            session.sessionPreset = .low
            let dev = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: .front)
                ?? AVCaptureDevice.default(for: .video)
            guard let cam = dev, let input = try? AVCaptureDeviceInput(device: cam), session.canAddInput(input) else {
                return
            }
            session.addInput(input)
            let output = AVCaptureVideoDataOutput()
            output.videoSettings = [kCVPixelBufferPixelFormatTypeKey as String: kCVPixelFormatType_32BGRA]
            output.alwaysDiscardsLateVideoFrames = true
            output.setSampleBufferDelegate(self, queue: self.videoQueue)
            guard session.canAddOutput(output) else { return }
            session.addOutput(output)
            session.startRunning()
            DispatchQueue.main.async { self.captureSession = session }
        }
    }

    func captureOutput(_ output: AVCaptureOutput, didOutput sampleBuffer: CMSampleBuffer, from connection: AVCaptureConnection) {
        guard isVideoFlag else { return }
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
        if nowMs - lastVideoEmitMs < 130 { return }
        lastVideoEmitMs = nowMs
        guard let pb = CMSampleBufferGetImageBuffer(sampleBuffer) else { return }
        let ci = CIImage(cvPixelBuffer: pb)
        guard let cg = ciContext.createCGImage(ci, from: ci.extent) else { return }
        let img = UIImage(cgImage: cg)
        guard let jpeg = img.jpegData(compressionQuality: 0.42), !jpeg.isEmpty else { return }
        onVideoFrame?(jpeg.base64EncodedString(), Int(ci.extent.width), Int(ci.extent.height))
    }

    private func stopMediaPipelines() {
        audioEngine?.inputNode.removeTap(onBus: 0)
        playerNode?.stop()
        audioEngine?.stop()
        playerNode = nil
        audioEngine = nil
        captureSession?.stopRunning()
        captureSession = nil
        onMicFrame = nil
        onVideoFrame = nil
    }

    func stopAll() {
        stopRingingTone()
        stopMediaPipelines()
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
    }

    private static func buildCallRingWav(outgoing: Bool) -> Data {
        let sampleRate = 16000
        let totalSamples = sampleRate * 2 // 2s cadence
        var pcm = Data(capacity: totalSamples * 2)
        for i in 0..<totalSamples {
            let t = Double(i) / Double(sampleRate)
            let active = outgoing ? (t < 0.75) : (t < 0.55 || (t > 0.75 && t < 1.30))
            let amp = active ? 0.18 : 0.0
            let f1 = outgoing ? 440.0 : 523.25
            let f2 = outgoing ? 480.0 : 659.25
            let s = (sin(2.0 * .pi * f1 * t) + sin(2.0 * .pi * f2 * t)) * 0.5 * amp
            var sample = Int16((s * 32767.0).rounded()).littleEndian
            withUnsafeBytes(of: &sample) { pcm.append(contentsOf: $0) }
        }
        var hdr = Data()
        hdr.append("RIFF".data(using: .ascii)!)
        var chunkSize = UInt32(36 + pcm.count).littleEndian
        withUnsafeBytes(of: &chunkSize) { hdr.append(contentsOf: $0) }
        hdr.append("WAVEfmt ".data(using: .ascii)!)
        var sub1 = UInt32(16).littleEndian
        var fmt = UInt16(1).littleEndian
        var ch = UInt16(1).littleEndian
        var sr = UInt32(sampleRate).littleEndian
        var br = UInt32(sampleRate * 2).littleEndian
        var ba = UInt16(2).littleEndian
        var bps = UInt16(16).littleEndian
        withUnsafeBytes(of: &sub1) { hdr.append(contentsOf: $0) }
        withUnsafeBytes(of: &fmt) { hdr.append(contentsOf: $0) }
        withUnsafeBytes(of: &ch) { hdr.append(contentsOf: $0) }
        withUnsafeBytes(of: &sr) { hdr.append(contentsOf: $0) }
        withUnsafeBytes(of: &br) { hdr.append(contentsOf: $0) }
        withUnsafeBytes(of: &ba) { hdr.append(contentsOf: $0) }
        withUnsafeBytes(of: &bps) { hdr.append(contentsOf: $0) }
        hdr.append("data".data(using: .ascii)!)
        var dSize = UInt32(pcm.count).littleEndian
        withUnsafeBytes(of: &dSize) { hdr.append(contentsOf: $0) }
        hdr.append(pcm)
        return hdr
    }
}

// MARK: - Chat Store (E2EE + Offline Vault + WebSocket + Screenshot Flagging + View-Once Auto-Burn + Live Calls)

@MainActor
final class TelefamIosChatStore: ObservableObject {
    @Published var conversations: [TelefamIosChatConversation] = []
    @Published var archivedConversations: [TelefamIosChatConversation] = []
    @Published var activeConversationId: String? = nil
    @Published var activeMessages: [TelefamIosChatMessage] = []
    @Published var activeSecurityFlags: [TelefamIosChatSecurityFlag] = []
    @Published var typingModeByConv: [String: String] = [:]
    @Published var greetingSticker: TelefamIosGiflyItem? = nil
    @Published var searchConvs: [TelefamIosChatConversation] = []
    @Published var searchMessages: [TelefamIosChatMessage] = []
    @Published var searchPeople: [TelefamIosChatSearchPerson] = []
    @Published var undoBanner: TelefamIosChatUndoBanner? = nil
    @Published var dissolvingIds: Set<String> = []
    @Published var playingMessageId: String? = nil
    @Published var activeViewOnceMsg: TelefamIosChatMessage? = nil
    @Published var viewOnceRemainingSec: Int = 0
    @Published var toastMessage: String? = nil
    @Published var activeCall: TelefamIosCallSession? = nil

    private let baseURL: URL
    private let userIdProvider: () -> String
    private let tokenProvider: () -> String
    private let deviceFingerprint: String
    private let soundsEnabledProvider: () -> Bool
    private let typingEnabledProvider: () -> Bool

    var currentUserId: String { attachedUserId }
    var authBearerToken: String { tokenProvider() }
    var authDeviceFingerprint: String { deviceFingerprint }

    func resolvedMediaURL(_ raw: String) -> String {
        let clean = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return "" }
        if clean.hasPrefix("http://") || clean.hasPrefix("https://") { return clean }
        return URL(string: clean, relativeTo: baseURL)?.absoluteString ?? clean
    }

    let audio = TelefamIosChatAudioEngine()
    private let callMedia = TelefamIosCallMediaEngine()
    var onStarWsEvent: (([String: Any]) -> Void)? = nil
    private var e2ee: TelefamIosE2eeManager?
    private var attachedUserId: String = ""

    private var allConvs: [String: TelefamIosChatConversation] = [:]
    private var allMsgs: [String: TelefamIosChatMessage] = [:]
    private var allFlags: [String: TelefamIosChatSecurityFlag] = [:]
    private var pendingOps: [String: TelefamIosPendingChatOp] = [:]
    private var peerKeys: [String: String] = [:]
    private var keysUploadedThisSession: Bool = false
    private var isWsConnected: Bool = false
    private var wsEpoch: Int = 0
    private var typingExpiryTasks: [String: Task<Void, Never>] = [:]

    private var wsTask: URLSessionWebSocketTask?
    private var maintenanceTask: Task<Void, Never>?
    private var burnTask: Task<Void, Never>?
    private var callPollTask: Task<Void, Never>?
    private var callTimerTask: Task<Void, Never>?
    private var screenshotObserver: NSObjectProtocol?

    private struct CacheSnapshot: Codable {
        var convs: [TelefamIosChatConversation]
        var msgs: [TelefamIosChatMessage]
        var flags: [TelefamIosChatSecurityFlag]
        var ops: [TelefamIosPendingChatOp]
    }

    init(
        baseURL: URL,
        userIdProvider: @escaping () -> String,
        tokenProvider: @escaping () -> String,
        deviceFingerprint: String,
        soundsEnabledProvider: @escaping () -> Bool,
        typingEnabledProvider: @escaping () -> Bool = { true }
    ) {
        self.baseURL = baseURL
        self.userIdProvider = userIdProvider
        self.tokenProvider = tokenProvider
        self.deviceFingerprint = deviceFingerprint
        self.soundsEnabledProvider = soundsEnabledProvider
        self.typingEnabledProvider = typingEnabledProvider

        screenshotObserver = NotificationCenter.default.addObserver(
            forName: UIApplication.userDidTakeScreenshotNotification,
            object: nil,
            queue: .main
        ) { [weak self] _ in
            Task { @MainActor [weak self] in
                await self?.handleSystemScreenshotDetected()
            }
        }
    }

    deinit {
        if let obs = screenshotObserver { NotificationCenter.default.removeObserver(obs) }
        wsTask?.cancel(with: .goingAway, reason: nil)
        maintenanceTask?.cancel()
        burnTask?.cancel()
        callPollTask?.cancel()
        callTimerTask?.cancel()
        typingExpiryTasks.values.forEach { $0.cancel() }
        callMedia.stopAll()
    }

    func detachForSignOut() {
        wsEpoch += 1
        isWsConnected = false
        wsTask?.cancel(with: .goingAway, reason: nil)
        wsTask = nil
        maintenanceTask?.cancel()
        maintenanceTask = nil
        burnTask?.cancel()
        burnTask = nil
        callPollTask?.cancel()
        callPollTask = nil
        callTimerTask?.cancel()
        callTimerTask = nil
        typingExpiryTasks.values.forEach { $0.cancel() }
        typingExpiryTasks.removeAll()
        audio.stopPlayback()
        _ = audio.stopRecording(discard: true)
        callMedia.stopAll()
        attachedUserId = ""
        e2ee = nil
        keysUploadedThisSession = false
        allConvs = [:]
        allMsgs = [:]
        allFlags = [:]
        pendingOps = [:]
        peerKeys = [:]
        typingModeByConv = [:]
        conversations = []
        archivedConversations = []
        activeConversationId = nil
        activeMessages = []
        activeSecurityFlags = []
        greetingSticker = nil
        searchConvs = []
        searchMessages = []
        searchPeople = []
        undoBanner = nil
        dissolvingIds = []
        playingMessageId = nil
        activeViewOnceMsg = nil
        viewOnceRemainingSec = 0
        activeCall = nil
    }

    func attachIfNeeded() {
        let uid = userIdProvider().trimmingCharacters(in: .whitespacesAndNewlines)
        guard !uid.isEmpty, !tokenProvider().isEmpty else { return }
        guard uid != attachedUserId || e2ee == nil else { return }
        detachForSignOut()
        attachedUserId = uid
        keysUploadedThisSession = false
        e2ee = TelefamIosE2eeManager(ownerUserId: uid)
        if let snap = TelefamIosChatVault.readEncrypted(CacheSnapshot.self, file: "chat_cache_\(uid).bin", uid: uid) {
            allConvs = Dictionary(uniqueKeysWithValues: snap.convs.map { ($0.conversationId, $0) })
            allMsgs = Dictionary(uniqueKeysWithValues: snap.msgs.map { ($0.messageId, $0) })
            allFlags = Dictionary(uniqueKeysWithValues: snap.flags.map { ($0.flagId, $0) })
            pendingOps = Dictionary(uniqueKeysWithValues: snap.ops.map { ($0.opId, $0) })
        }
        publishLists()
        connectWebSocket()
        startMaintenanceLoop()
        Task {
            await ensureKeysUploaded(force: true)
            await refreshConversations(archived: false)
            await refreshConversations(archived: true)
            await flushOutbox()
            await syncActiveCallFromServer()
        }
    }

    func forceRefreshAfterPrivacyChange() {
        Task {
            await refreshConversations(archived: false)
            await refreshConversations(archived: true)
            if let cid = activeConversationId {
                await syncMessages(convId: cid)
            }
        }
    }

    func openConversation(_ convId: String) {
        activeConversationId = convId
        if var c = allConvs[convId], c.unreadCount > 0 {
            c.unreadCount = 0
            allConvs[convId] = c
            saveCache()
            publishLists()
        }
        publishActiveMessages(convId)
        Task {
            if let peer = allConvs[convId]?.peerUserId {
                await fetchGreetingSticker(peerUserId: peer)
            }
            await syncMessages(convId: convId)
        }
    }

    func closeConversation() {
        if let cid = activeConversationId { sendTypingWs(convId: cid, mode: "idle") }
        audio.stopPlayback()
        playingMessageId = nil
        activeConversationId = nil
        activeMessages = []
        activeSecurityFlags = []
    }

    func openDirectConversation(peerUserId: String, fullName: String, username: String, avatarUrl: String) async {
        attachIfNeeded()
        let encoded = peerUserId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? peerUserId
        let req = authorizedRequest(path: "v1/chat/conversations/direct/\(encoded)", method: "POST")
        if let (data, http) = await perform(req), (200...299).contains(http.statusCode),
           let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
           let convDict = root["conversation"] as? [String: Any] {
            let conv = parseConversation(convDict)
            if !conv.conversationId.isEmpty {
                allConvs[conv.conversationId] = conv
                saveCache()
                publishLists()
                openConversation(conv.conversationId)
                return
            }
        }
        if let existing = allConvs.values.first(where: { $0.peerUserId == peerUserId && !$0.isDeletedLocally }) {
            openConversation(existing.conversationId)
            return
        }
        let localId = "local_direct_\(peerUserId)"
        allConvs[localId] = TelefamIosChatConversation(
            conversationId: localId,
            peerUserId: peerUserId,
            peerFullName: fullName.isEmpty ? username : fullName,
            peerUsername: username,
            peerAvatarUrl: avatarUrl,
            updatedAtMs: Int64(Date().timeIntervalSince1970 * 1000)
        )
        saveCache()
        publishLists()
        openConversation(localId)
    }

    func sendText(convId: String, peerUserId: String, text: String, forwardedFrom: String = "") {
        let clean = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        sendEnvelope(convId: convId, peerUserId: peerUserId, type: "text", plainText: clean, forwardedFrom: forwardedFrom)
    }

    func sendGiflyMedia(convId: String, peerUserId: String, item: TelefamIosGiflyItem, type: String) {
        sendEnvelope(
            convId: convId,
            peerUserId: peerUserId,
            type: type,
            plainText: item.title.isEmpty ? type.capitalized : item.title,
            mediaUrl: item.bestUrl,
            mediaId: item.slug.isEmpty ? String(item.id) : item.slug
        )
    }

    func sendVoice(convId: String, peerUserId: String, fileUrl: URL, durationMs: Int64, viewOnce: Bool, ttlSec: Int) {
        sendEnvelope(
            convId: convId,
            peerUserId: peerUserId,
            type: viewOnce ? "voice_once" : "voice",
            plainText: viewOnce ? "View-once voice note" : "Voice note",
            mediaLocalPath: fileUrl.path,
            voiceDurationMs: durationMs,
            viewOnceTtlSec: viewOnce ? ttlSec : 0
        )
    }

    private func sendEnvelope(
        convId: String,
        peerUserId: String,
        type: String,
        plainText: String,
        mediaUrl: String = "",
        mediaLocalPath: String = "",
        mediaId: String = "",
        voiceDurationMs: Int64 = 0,
        viewOnceTtlSec: Int = 0,
        forwardedFrom: String = ""
    ) {
        if allConvs[convId]?.permissions.isBlocked == true { return }
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
        let opId = "op_\(UUID().uuidString)"
        let localMsg = TelefamIosChatMessage(
            messageId: opId,
            conversationId: convId,
            senderUserId: attachedUserId,
            recipientUserId: peerUserId,
            clientOpId: opId,
            messageType: type,
            plainText: plainText,
            mediaUrl: mediaUrl,
            mediaLocalPath: mediaLocalPath,
            mediaId: mediaId,
            voiceDurationMs: voiceDurationMs,
            viewOnceTtlSec: viewOnceTtlSec,
            forwardedFromUserId: forwardedFrom,
            deliveryStatus: "sending",
            syncState: "pending",
            createdAtMs: nowMs
        )
        allMsgs[localMsg.messageId] = localMsg
        if var c = allConvs[convId] {
            c.lastMessageId = localMsg.messageId
            c.lastMessageType = type
            c.lastSenderId = attachedUserId
            c.lastMessagePreviewPlain = previewText(for: localMsg)
            c.lastDeliveryStatus = "sending"
            c.lastMessageAtMs = nowMs
            c.updatedAtMs = nowMs
            allConvs[convId] = c
        }
        saveCache()
        publishLists()
        if activeConversationId == convId { publishActiveMessages(convId) }
        let muted = allConvs[convId]?.isMuted == true
        audio.playTone(freqStart: 760, freqEnd: 1040, durationMs: 75, gain: 0.22, enabled: soundsEnabledProvider() && !muted)

        Task {
            let ok = await tryDeliver(localMsg)
            if !ok {
                pendingOps[opId] = TelefamIosPendingChatOp(
                    opId: opId,
                    opKind: "send",
                    conversationId: convId,
                    targetMessageId: localMsg.messageId,
                    nextRetryAtMs: nowMs + 2000
                )
                saveCache()
            }
        }
    }

    private func tryDeliver(_ msg: TelefamIosChatMessage) async -> Bool {
        guard let engine = e2ee else { return false }
        await ensureKeysUploaded()
        var resolvedMediaUrl = msg.mediaUrl
        var resolvedMediaId = msg.mediaId
        if (msg.messageType == "voice" || msg.messageType == "voice_once") && resolvedMediaUrl.isEmpty && !msg.mediaLocalPath.isEmpty {
            guard let bytes = try? Data(contentsOf: URL(fileURLWithPath: msg.mediaLocalPath)),
                  let uploaded = await uploadVoiceMultipart(convId: msg.conversationId, durationMs: msg.voiceDurationMs, viewOnce: msg.messageType == "voice_once", bytes: bytes, filename: URL(fileURLWithPath: msg.mediaLocalPath).lastPathComponent) else {
                return false
            }
            resolvedMediaId = uploaded.mediaId
            resolvedMediaUrl = uploaded.mediaUrl
        }

        var targetConvId = msg.conversationId
        if targetConvId.hasPrefix("local_direct_") {
            targetConvId = await migrateLocalConversationId(oldConvId: targetConvId, peerUserId: msg.recipientUserId)
        }

        guard let peerKey = await fetchPeerKey(peerUserId: msg.recipientUserId, forceRefresh: false),
              let env = engine.compressAndEncrypt(peerPubB64: peerKey, plaintext: msg.plainText) else {
            return false
        }

        func sendPost(convId: String, cipherB64: String, selfCipherB64: String) async -> (Data, HTTPURLResponse)? {
            let body: [String: Any] = [
                "client_op_id": msg.clientOpId,
                "message_type": msg.messageType,
                "compression_codec": "zlib",
                "encryption_scheme": "telefam_ecdh_v1",
                "ciphertext_b64": cipherB64,
                "sender_ciphertext_b64": selfCipherB64,
                "signal_msg_type": 3,
                "media_url": resolvedMediaUrl,
                "media_id": resolvedMediaId,
                "voice_duration_ms": msg.voiceDurationMs,
                "view_once_ttl_sec": msg.viewOnceTtlSec,
                "forwarded_from_user_id": msg.forwardedFromUserId
            ]
            guard let bodyData = try? JSONSerialization.data(withJSONObject: body) else { return nil }
            let cidEnc = convId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? convId
            let req = authorizedRequest(path: "v1/chat/conversations/\(cidEnc)/messages", method: "POST", body: bodyData)
            return await perform(req)
        }

        var res = await sendPost(convId: targetConvId, cipherB64: env.cipherB64, selfCipherB64: env.selfCipherB64)
        if let (_, http) = res, (http.statusCode == 400 || http.statusCode == 404) {
            await ensureKeysUploaded(force: true)
            if http.statusCode == 404 {
                targetConvId = await migrateLocalConversationId(oldConvId: targetConvId, peerUserId: msg.recipientUserId)
            }
            if let freshKey = await fetchPeerKey(peerUserId: msg.recipientUserId, forceRefresh: true),
               let freshEnv = engine.compressAndEncrypt(peerPubB64: freshKey, plaintext: msg.plainText) {
                res = await sendPost(convId: targetConvId, cipherB64: freshEnv.cipherB64, selfCipherB64: freshEnv.selfCipherB64)
            }
        }
        if let (_, http) = res, http.statusCode == 403 {
            if var c = allConvs[targetConvId] {
                c.permissions.isBlocked = true
                allConvs[targetConvId] = c
                saveCache()
                publishLists()
            }
            return true
        }
        guard let (data, http) = res, (200...299).contains(http.statusCode),
              let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let mObj = root["message"] as? [String: Any] else {
            return false
        }
        let persisted = parseMessage(mObj, fallbackPlain: msg.plainText, localPath: msg.mediaLocalPath)
        guard !persisted.messageId.isEmpty else { return false }
        allMsgs.removeValue(forKey: msg.messageId)
        if !msg.clientOpId.isEmpty {
            pendingOps.removeValue(forKey: msg.clientOpId)
            for (k, existing) in allMsgs where existing.clientOpId == msg.clientOpId && k != persisted.messageId {
                allMsgs.removeValue(forKey: k)
            }
        }
        allMsgs[persisted.messageId] = persisted
        if var c = allConvs[targetConvId] {
            c.lastMessageId = persisted.messageId
            c.lastSenderId = persisted.senderUserId
            c.lastMessageType = persisted.messageType
            c.lastDeliveryStatus = persisted.deliveryStatus
            c.lastMessagePreviewPlain = previewText(for: persisted)
            c.lastMessageAtMs = persisted.createdAtMs
            c.updatedAtMs = persisted.createdAtMs
            allConvs[targetConvId] = c
        }
        saveCache()
        publishLists()
        if activeConversationId == targetConvId || activeConversationId == msg.conversationId {
            activeConversationId = targetConvId
            publishActiveMessages(targetConvId)
        }
        return true
    }

    private func migrateLocalConversationId(oldConvId: String, peerUserId: String) async -> String {
        let encoded = peerUserId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? peerUserId
        let openReq = authorizedRequest(path: "v1/chat/conversations/direct/\(encoded)", method: "POST")
        guard let (d, h) = await perform(openReq), (200...299).contains(h.statusCode),
              let obj = (try? JSONSerialization.jsonObject(with: d) as? [String: Any])?["conversation"] as? [String: Any] else {
            return oldConvId
        }
        let parsed = parseConversation(obj)
        let newConvId = parsed.conversationId
        guard !newConvId.isEmpty, newConvId != oldConvId else { return oldConvId }
        allConvs.removeValue(forKey: oldConvId)
        allConvs[newConvId] = parsed
        for (mid, var m) in allMsgs where m.conversationId == oldConvId {
            m.conversationId = newConvId
            allMsgs[mid] = m
        }
        for (oid, var op) in pendingOps where op.conversationId == oldConvId {
            op.conversationId = newConvId
            pendingOps[oid] = op
        }
        if activeConversationId == oldConvId { activeConversationId = newConvId }
        saveCache()
        publishLists()
        return newConvId
    }

    func editMessage(_ msg: TelefamIosChatMessage, newText: String) {
        let clean = newText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
        var updated = msg
        updated.plainText = clean
        updated.editedAtMs = nowMs
        allMsgs[msg.messageId] = updated
        refreshPreview(msg.conversationId)
        saveCache()
        publishLists()
        if activeConversationId == msg.conversationId { publishActiveMessages(msg.conversationId) }

        Task {
            guard let engine = e2ee,
                  let peerKey = await fetchPeerKey(peerUserId: msg.recipientUserId),
                  let env = engine.compressAndEncrypt(peerPubB64: peerKey, plaintext: clean),
                  let body = try? JSONSerialization.data(withJSONObject: [
                    "ciphertext_b64": env.cipherB64,
                    "sender_ciphertext_b64": env.selfCipherB64,
                    "signal_msg_type": 3
                  ]) else { return }
            let enc = msg.messageId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? msg.messageId
            let req = authorizedRequest(path: "v1/chat/messages/\(enc)", method: "PATCH", body: body)
            if let (_, h) = await perform(req), (200...299).contains(h.statusCode) { return }
            pendingOps["edit_\(msg.messageId)"] = TelefamIosPendingChatOp(
                opId: "edit_\(msg.messageId)",
                opKind: "edit",
                conversationId: msg.conversationId,
                targetMessageId: msg.messageId,
                payloadJson: String(data: body, encoding: .utf8) ?? "{}",
                nextRetryAtMs: nowMs + 2500
            )
            saveCache()
        }
    }

    func unsendMessage(_ msg: TelefamIosChatMessage) {
        dissolvingIds.insert(msg.messageId)
        Task {
            try? await Task.sleep(nanoseconds: 420_000_000)
            if !msg.mediaLocalPath.isEmpty { try? FileManager.default.removeItem(atPath: msg.mediaLocalPath) }
            allMsgs.removeValue(forKey: msg.messageId)
            dissolvingIds.remove(msg.messageId)
            refreshPreview(msg.conversationId)
            saveCache()
            publishLists()
            if activeConversationId == msg.conversationId { publishActiveMessages(msg.conversationId) }
            let enc = msg.messageId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? msg.messageId
            let req = authorizedRequest(path: "v1/chat/messages/\(enc)", method: "DELETE", query: "mode=unsend")
            _ = await perform(req)
        }
    }

    func deleteForSelf(_ msg: TelefamIosChatMessage) {
        if !msg.mediaLocalPath.isEmpty { try? FileManager.default.removeItem(atPath: msg.mediaLocalPath) }
        allMsgs.removeValue(forKey: msg.messageId)
        refreshPreview(msg.conversationId)
        saveCache()
        publishLists()
        if activeConversationId == msg.conversationId { publishActiveMessages(msg.conversationId) }
        Task {
            let enc = msg.messageId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? msg.messageId
            let req = authorizedRequest(path: "v1/chat/messages/\(enc)", method: "DELETE", query: "mode=self")
            _ = await perform(req)
        }
    }

    func forwardMessage(_ msg: TelefamIosChatMessage, toConv: TelefamIosChatConversation) {
        if toConv.permissions.isBlocked {
            showToast("Cannot message blocked user")
            return
        }
        sendEnvelope(
            convId: toConv.conversationId,
            peerUserId: toConv.peerUserId,
            type: msg.messageType == "voice_once" ? "voice" : msg.messageType,
            plainText: msg.plainText,
            mediaUrl: msg.mediaUrl,
            mediaLocalPath: msg.mediaLocalPath,
            mediaId: msg.mediaId,
            voiceDurationMs: msg.voiceDurationMs,
            viewOnceTtlSec: 0,
            forwardedFrom: msg.senderUserId
        )
        showToast("Forwarded to \(toConv.peerFullName.isEmpty ? toConv.peerUsername : toConv.peerFullName)")
    }

    func unblockPeer(convId: String, peerUserId: String) {
        if var c = allConvs[convId] {
            c.permissions.isBlocked = false
            allConvs[convId] = c
            saveCache()
            publishLists()
        }
        Task {
            let enc = peerUserId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? peerUserId
            let req = authorizedRequest(path: "v1/users/\(enc)/block", method: "DELETE")
            _ = await perform(req)
            await syncMessages(convId: convId)
        }
    }

    func reportPeer(convId: String, peerUserId: String, reason: String) {
        Task {
            guard let body = try? JSONSerialization.data(withJSONObject: ["reason": reason, "details": "Reported from 1-on-1 chat \(convId)"]) else { return }
            let enc = peerUserId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? peerUserId
            let req = authorizedRequest(path: "v1/users/\(enc)/report", method: "POST", body: body)
            if let (_, h) = await perform(req), (200...299).contains(h.statusCode) {
                showToast("Report submitted")
            }
        }
    }

    func batchAction(_ ids: [String], action: String) {
        guard !ids.isEmpty else { return }
        let snap = ids.compactMap { allConvs[$0] }
        for cid in ids {
            guard var c = allConvs[cid] else { continue }
            switch action {
            case "delete": c.isDeletedLocally = true
            case "archive": c.isArchived = true
            case "unarchive": c.isArchived = false
            case "mute": c.isMuted = true
            case "unmute": c.isMuted = false
            case "mark_read": c.unreadCount = 0
            case "mark_unread":
                if c.unreadCount == 0 { c.unreadCount = 1 }
                if c.lastSenderId != attachedUserId && c.lastDeliveryStatus == "seen" {
                    c.lastDeliveryStatus = "delivered"
                }
                let sortedPeer = allMsgs.values
                    .filter { $0.conversationId == cid && $0.senderUserId != attachedUserId }
                    .sorted { $0.createdAtMs > $1.createdAtMs }
                for var pm in sortedPeer {
                    if pm.deliveryStatus != "seen" { break }
                    pm.deliveryStatus = "delivered"
                    allMsgs[pm.messageId] = pm
                }
                if activeConversationId == cid { publishActiveMessages(cid) }
            case "block": c.permissions.isBlocked = true
            default: break
            }
            allConvs[cid] = c
        }
        saveCache()
        publishLists()
        if action != "block" {
            undoBanner = TelefamIosChatUndoBanner(message: "Updated \(ids.count) chat(s)", previousAction: action, snapshot: snap)
        }
        Task {
            guard let body = try? JSONSerialization.data(withJSONObject: ["conversation_ids": ids, "action": action]) else { return }
            let req = authorizedRequest(path: "v1/chat/conversations/batch-action", method: "POST", body: body)
            _ = await perform(req)
        }
    }

    func undoLastBatch() {
        guard let b = undoBanner else { return }
        undoBanner = nil
        for c in b.snapshot { allConvs[c.conversationId] = c }
        saveCache()
        publishLists()
        let inverse: String? = switch b.previousAction {
        case "archive": "unarchive"
        case "mute": "unmute"
        case "mark_read": "mark_unread"
        case "mark_unread": "mark_read"
        case "delete": "unarchive"
        default: nil
        }
        guard let inv = inverse else { return }
        let ids = b.snapshot.map(\.conversationId)
        Task {
            guard let body = try? JSONSerialization.data(withJSONObject: ["conversation_ids": ids, "action": inv]) else { return }
            let req = authorizedRequest(path: "v1/chat/conversations/batch-action", method: "POST", body: body)
            _ = await perform(req)
        }
    }

    func toggleVoicePlayback(_ msg: TelefamIosChatMessage) {
        if msg.messageType == "voice_once" {
            openViewOnce(msg)
            return
        }
        if playingMessageId == msg.messageId {
            audio.stopPlayback()
            playingMessageId = nil
            return
        }
        Task {
            guard let url = await ensureLocalVoiceUrl(msg) else { return }
            playingMessageId = msg.messageId
            let ok = audio.playFile(url) { [weak self] in
                Task { @MainActor in self?.playingMessageId = nil }
            }
            if !ok { playingMessageId = nil }
        }
    }

    func openViewOnce(_ msg: TelefamIosChatMessage) {
        if msg.senderUserId == attachedUserId { return }
        Task {
            guard let url = await ensureLocalVoiceUrl(msg) else { return }
            await recordFlag(
                convId: msg.conversationId,
                msgId: msg.messageId,
                type: "view_once_opened",
                details: "View-once voice note opened (\(msg.viewOnceTtlSec > 0 ? "\(msg.viewOnceTtlSec)s timer" : "play once"))"
            )
            let enc = msg.messageId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? msg.messageId
            let req = authorizedRequest(path: "v1/chat/messages/\(enc)/view-once/open", method: "POST", body: Data("{}".utf8))
            _ = await perform(req)
            activeViewOnceMsg = msg
            playingMessageId = msg.messageId
            _ = audio.playFile(url) { [weak self] in
                Task { @MainActor in self?.consumeViewOnce(msg) }
            }
            burnTask?.cancel()
            if msg.viewOnceTtlSec > 0 {
                burnTask = Task {
                    for s in stride(from: msg.viewOnceTtlSec, through: 1, by: -1) {
                        viewOnceRemainingSec = s
                        try? await Task.sleep(nanoseconds: 1_000_000_000)
                    }
                    viewOnceRemainingSec = 0
                    consumeViewOnce(msg)
                }
            }
        }
    }

    func consumeViewOnce(_ msg: TelefamIosChatMessage) {
        burnTask?.cancel()
        burnTask = nil
        audio.stopPlayback()
        playingMessageId = nil
        activeViewOnceMsg = nil
        if !msg.mediaLocalPath.isEmpty { try? FileManager.default.removeItem(atPath: msg.mediaLocalPath) }
        allMsgs.removeValue(forKey: msg.messageId)
        refreshPreview(msg.conversationId)
        saveCache()
        publishLists()
        if activeConversationId == msg.conversationId { publishActiveMessages(msg.conversationId) }
        Task {
            let enc = msg.messageId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? msg.messageId
            let req = authorizedRequest(path: "v1/chat/messages/\(enc)/view-once/consume", method: "POST", body: Data("{}".utf8))
            _ = await perform(req)
        }
    }

    private func handleSystemScreenshotDetected() async {
        guard let cid = activeConversationId, let conv = allConvs[cid] else { return }
        if activeViewOnceMsg != nil {
            await recordFlag(convId: cid, msgId: activeViewOnceMsg?.messageId ?? "", type: "view_once_capture_attempt", details: "Screen capture detected during view-once voice playback")
        } else if !conv.permissions.canScreenshot {
            await recordFlag(convId: cid, msgId: "", type: "screenshot_disallowed", details: "Screenshot taken while screenshots are restricted")
        }
    }

    func recordFlag(convId: String, msgId: String, type: String, details: String) async {
        let fid = UUID().uuidString
        let flag = TelefamIosChatSecurityFlag(
            flagId: fid,
            conversationId: convId,
            messageId: msgId,
            actorUserId: attachedUserId,
            targetUserId: allConvs[convId]?.peerUserId ?? "",
            flagType: type,
            details: details,
            isSynced: false,
            createdAtMs: Int64(Date().timeIntervalSince1970 * 1000)
        )
        allFlags[fid] = flag
        saveCache()
        if activeConversationId == convId { publishActiveMessages(convId) }
        let enc = convId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? convId
        if let body = try? JSONSerialization.data(withJSONObject: ["message_id": msgId, "flag_type": type, "details": details]) {
            let req = authorizedRequest(path: "v1/chat/conversations/\(enc)/flags", method: "POST", body: body)
            if let (_, h) = await perform(req), (200...299).contains(h.statusCode) {
                allFlags[fid]?.isSynced = true
                saveCache()
            }
        }
    }

    func runGlobalSearch(_ query: String) {
        let clean = query.trimmingCharacters(in: .whitespacesAndNewlines)
        searchConvs = allConvs.values.filter { !$0.isDeletedLocally }.filter {
            clean.isEmpty || $0.peerFullName.localizedCaseInsensitiveContains(clean) ||
                $0.peerUsername.localizedCaseInsensitiveContains(clean) ||
                $0.lastMessagePreviewPlain.localizedCaseInsensitiveContains(clean)
        }.sorted { $0.lastMessageAtMs > $1.lastMessageAtMs }
        searchMessages = clean.isEmpty ? [] : allMsgs.values.filter {
            $0.plainText.localizedCaseInsensitiveContains(clean)
        }.sorted { $0.createdAtMs > $1.createdAtMs }.prefix(25).map { $0 }

        guard !clean.isEmpty else { searchPeople = []; return }
        let qEnc = clean.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? clean
        Task {
            let req = authorizedRequest(path: "v1/chat/search", method: "GET", query: "q=\(qEnc)")
            guard let (data, h) = await perform(req), (200...299).contains(h.statusCode),
                  let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
                  let people = root["people"] as? [[String: Any]] else { return }
            searchPeople = people.map { p in
                TelefamIosChatSearchPerson(
                    userId: p["user_id"] as? String ?? "",
                    fullName: p["full_name"] as? String ?? "",
                    username: p["username"] as? String ?? "",
                    avatarUrl: p["avatar_url"] as? String ?? "",
                    location: p["location"] as? String ?? "",
                    conversationId: p["conversation_id"] as? String ?? ""
                )
            }
        }
    }

    func searchGifly(type: String, query: String, page: Int) async -> ([TelefamIosGiflyItem], Bool) {
        let qEnc = query.trimmingCharacters(in: .whitespacesAndNewlines)
            .addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? ""
        let req = authorizedRequest(path: "v1/chat/stickers/search", method: "GET", query: "type=\(type)&q=\(qEnc)&page=\(page)&per_page=24")
        guard let (data, h) = await perform(req), (200...299).contains(h.statusCode),
              let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            return ([], false)
        }
        let arr = (root["items"] as? [[String: Any]] ?? []).map(parseGifly)
        let hasNext = root["has_next"] as? Bool ?? false
        return (arr, hasNext)
    }

    func fetchGreetingSticker(peerUserId: String) async {
        let qEnc = peerUserId.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? ""
        let req = authorizedRequest(path: "v1/chat/stickers/greeting", method: "GET", query: "peer_id=\(qEnc)")
        guard let (data, h) = await perform(req), (200...299).contains(h.statusCode),
              let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let item = root["item"] as? [String: Any] else { return }
        greetingSticker = parseGifly(item)
    }

    func sendTypingWs(convId: String, mode: String) {
        guard !convId.hasPrefix("local_direct_"), !attachedUserId.isEmpty, !tokenProvider().isEmpty else { return }
        let normalizedMode = mode.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        let isStopping = normalizedMode.isEmpty || normalizedMode == "idle"
        if !isStopping && !typingEnabledProvider() { return }
        if let conv = allConvs[convId], conv.permissions.isBlocked { return }
        if isWsConnected,
           let json = try? JSONSerialization.data(withJSONObject: ["event": "typing", "conversation_id": convId, "typing_mode": normalizedMode]),
           let str = String(data: json, encoding: .utf8) {
            wsTask?.send(.string(str)) { [weak self] err in
                if err != nil {
                    Task { @MainActor in self?.isWsConnected = false }
                }
            }
            return
        }
        Task {
            guard let body = try? JSONSerialization.data(withJSONObject: ["typing_mode": normalizedMode]) else { return }
            let cidEnc = convId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? convId
            let req = authorizedRequest(path: "v1/chat/conversations/\(cidEnc)/typing", method: "POST", body: body)
            _ = await perform(req)
        }
    }

    func showToast(_ msg: String) {
        toastMessage = msg
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.2) { [weak self] in
            if self?.toastMessage == msg { self?.toastMessage = nil }
        }
    }

    private func connectWebSocket() {
        isWsConnected = false
        wsTask?.cancel(with: .goingAway, reason: nil)
        wsTask = nil
        let tok = tokenProvider()
        guard !attachedUserId.isEmpty, !tok.isEmpty else { return }
        guard var comps = URLComponents(url: baseURL, resolvingAgainstBaseURL: false) else { return }
        comps.scheme = (baseURL.scheme == "https") ? "wss" : "ws"
        comps.path = "/v1/chat/ws"
        guard let wsUrl = comps.url else { return }
        wsEpoch += 1
        let epoch = wsEpoch
        var req = URLRequest(url: wsUrl)
        req.setValue("Bearer \(tok)", forHTTPHeaderField: "Authorization")
        req.setValue(deviceFingerprint, forHTTPHeaderField: "X-Telefam-Device-FP")
        let task = URLSession.shared.webSocketTask(with: req)
        wsTask = task
        task.resume()
        task.sendPing { [weak self] err in
            Task { @MainActor in
                guard let self, self.wsEpoch == epoch, !self.attachedUserId.isEmpty else { return }
                self.isWsConnected = (err == nil)
            }
        }
        receiveNextWsFrame(task, epoch: epoch)
    }

    private func receiveNextWsFrame(_ task: URLSessionWebSocketTask, epoch: Int) {
        task.receive { [weak self] res in
            guard let self else { return }
            switch res {
            case .success(let msg):
                Task { @MainActor in
                    guard self.wsEpoch == epoch, !self.attachedUserId.isEmpty else { return }
                    self.isWsConnected = true
                    if case .string(let text) = msg, let data = text.data(using: .utf8),
                       let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any] {
                        await self.handleWsDict(obj)
                    }
                    self.receiveNextWsFrame(task, epoch: epoch)
                }
            case .failure:
                Task { @MainActor in
                    guard self.wsEpoch == epoch, !self.attachedUserId.isEmpty, !self.tokenProvider().isEmpty else { return }
                    self.isWsConnected = false
                    try? await Task.sleep(nanoseconds: 4_000_000_000)
                    guard self.wsEpoch == epoch, !self.attachedUserId.isEmpty, !self.tokenProvider().isEmpty else { return }
                    self.connectWebSocket()
                }
            }
        }
    }

    private func wsSendCallDict(_ dict: [String: Any]) {
        guard isWsConnected,
              let json = try? JSONSerialization.data(withJSONObject: dict),
              let str = String(data: json, encoding: .utf8) else { return }
        wsTask?.send(.string(str)) { [weak self] err in
            if err != nil {
                Task { @MainActor in self?.isWsConnected = false }
            }
        }
    }

    private func handleWsDict(_ obj: [String: Any]) async {
        guard !attachedUserId.isEmpty, !tokenProvider().isEmpty else { return }
        let ev = obj["event"] as? String ?? ""
        let cid = obj["conversation_id"] as? String ?? ""
        let uid = obj["user_id"] as? String ?? ""
        let mid = obj["message_id"] as? String ?? ""
        switch ev {
        case "typing":
            if !cid.isEmpty && uid != attachedUserId {
                let rawMode = (obj["typing_mode"] as? String ?? "").trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
                typingExpiryTasks[cid]?.cancel()
                typingExpiryTasks.removeValue(forKey: cid)
                if rawMode.isEmpty || rawMode == "idle" {
                    typingModeByConv.removeValue(forKey: cid)
                } else {
                    typingModeByConv[cid] = rawMode
                    if rawMode == "typing" {
                        let muted = allConvs[cid]?.isMuted == true
                        audio.playTone(freqStart: 420, freqEnd: 480, durationMs: 32, gain: 0.08, enabled: soundsEnabledProvider() && !muted)
                    }
                    typingExpiryTasks[cid] = Task { [weak self] in
                        try? await Task.sleep(nanoseconds: 4_500_000_000)
                        guard !Task.isCancelled else { return }
                        await MainActor.run {
                            self?.typingModeByConv.removeValue(forKey: cid)
                            self?.typingExpiryTasks.removeValue(forKey: cid)
                        }
                    }
                }
            }
        case "presence":
            for (k, var c) in allConvs where c.peerUserId == uid {
                c.isOnline = obj["is_online"] as? Bool ?? false
                c.lastSeenLabel = obj["last_seen_label"] as? String ?? c.lastSeenLabel
                allConvs[k] = c
            }
            publishLists()
        case "new_message", "message_new", "message_edited":
            let starAmt = (obj["star_gift_amount"] as? NSNumber)?.int64Value ?? 0
            if starAmt > 0 { onStarWsEvent?(obj) }
            if ev == "new_message" || ev == "message_new" {
                let cOpId = obj["client_op_id"] as? String ?? ""
                if !cOpId.isEmpty {
                    pendingOps.removeValue(forKey: cOpId)
                    for (k, existing) in allMsgs where existing.clientOpId == cOpId {
                        allMsgs.removeValue(forKey: k)
                    }
                }
                if !mid.isEmpty && !uid.isEmpty && uid != attachedUserId && activeConversationId != cid {
                    if let body = try? JSONSerialization.data(withJSONObject: ["status": "delivered"]) {
                        let mEnc = mid.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? mid
                        _ = await perform(authorizedRequest(path: "v1/chat/messages/\(mEnc)/receipt", method: "POST", body: body))
                    }
                }
            }
            if !cid.isEmpty { await syncMessages(convId: cid) }
            await refreshConversations(archived: false)
        case "conversation_updated":
            await refreshConversations(archived: false)
            if !cid.isEmpty && activeConversationId == cid {
                await syncMessages(convId: cid)
            }
        case "star_balance_updated":
            onStarWsEvent?(obj)
        case "star_gift_received":
            onStarWsEvent?(obj)
            if !cid.isEmpty { await syncMessages(convId: cid) }
            await refreshConversations(archived: false)
        case "message_unsent", "view_once_burned", "view_once_consumed":
            if let old = allMsgs.removeValue(forKey: mid), !old.mediaLocalPath.isEmpty {
                try? FileManager.default.removeItem(atPath: old.mediaLocalPath)
            }
            if !cid.isEmpty { refreshPreview(cid) }
            saveCache()
            publishLists()
            if activeConversationId == cid { publishActiveMessages(cid) }
        case "message_receipt":
            if var m = allMsgs[mid], let st = obj["status"] as? String {
                let updatedAt = (obj["receipt_updated_at_ms"] as? NSNumber)?.int64Value ?? Int64(Date().timeIntervalSince1970 * 1000)
                m.deliveryStatus = st
                m.receiptUpdatedAtMs = max(m.receiptUpdatedAtMs, updatedAt)
                allMsgs[mid] = m
                if st == "seen" && m.senderUserId == attachedUserId {
                    for (k, var earlier) in allMsgs where earlier.conversationId == m.conversationId && earlier.senderUserId == attachedUserId && earlier.createdAtMs <= m.createdAtMs && earlier.deliveryStatus != "seen" {
                        earlier.deliveryStatus = "seen"
                        earlier.receiptUpdatedAtMs = max(earlier.receiptUpdatedAtMs, updatedAt)
                        allMsgs[k] = earlier
                    }
                }
                if var c = allConvs[m.conversationId], c.lastMessageId == mid {
                    c.lastDeliveryStatus = st
                    allConvs[m.conversationId] = c
                }
                saveCache()
                publishLists()
                if activeConversationId == m.conversationId { publishActiveMessages(m.conversationId) }
            }
        case "call_incoming", "call_invite":
            let callDict = obj["call"] as? [String: Any]
            let callId = (obj["call_id"] as? String) ?? (callDict?["call_id"] as? String) ?? ""
            guard !callId.isEmpty else { return }
            let callerId = (callDict?["caller_user_id"] as? String) ?? uid
            let calleeId = (callDict?["callee_user_id"] as? String) ?? ""
            let outgoing = callerId == attachedUserId
            let peerId = outgoing ? calleeId : callerId
            let conv = allConvs[cid] ?? allConvs.values.first(where: { $0.peerUserId == peerId })
            let fallbackName = (outgoing ? callDict?["callee_name"] as? String : callDict?["caller_name"] as? String) ?? "Telefam user"
            let peerName = (conv?.peerFullName.isEmpty == false ? conv?.peerFullName : conv?.peerUsername) ?? fallbackName
            let cType = (obj["call_type"] as? String) ?? (callDict?["call_type"] as? String) ?? "audio"
            if activeCall == nil || activeCall?.callId == callId {
                activeCall = TelefamIosCallSession(
                    callId: callId,
                    conversationId: cid,
                    peerUserId: peerId,
                    peerName: peerName,
                    peerAvatarUrl: conv?.peerAvatarUrl ?? "",
                    callType: cType,
                    state: "ringing",
                    isOutgoing: outgoing,
                    isSpeakerOn: cType == "video",
                    isVideoEnabled: cType == "video",
                    statusLabel: outgoing ? "Ringing..." : "Incoming \(cType == "video" ? "video" : "audio") call"
                )
                if !outgoing { callMedia.startRingingTone(outgoing: false) }
                startCallPollLoop(callId: callId)
            }
        case "call_accepted", "call_connected":
            let callId = (obj["call_id"] as? String) ?? ""
            applyServerCallState(callId: callId, serverState: "connected")
        case "call_rejected", "call_ended":
            let callId = (obj["call_id"] as? String) ?? ""
            let st = (obj["call_state"] as? String) ?? (obj["status"] as? String) ?? "ended"
            applyServerCallState(callId: callId, serverState: st)
        case "call_state":
            let callId = (obj["call_id"] as? String) ?? ""
            let st = (obj["call_state"] as? String) ?? (obj["status"] as? String) ?? ""
            applyServerCallState(callId: callId, serverState: st)
        case "call_media", "call_signal":
            let callId = (obj["call_id"] as? String) ?? ""
            guard let cur = activeCall, cur.callId == callId, uid != attachedUserId else { return }
            if cur.state != "connected" {
                applyServerCallState(callId: callId, serverState: "connected")
            }
            let kind = (obj["signal_kind"] as? String) ?? ""
            let mediaB64 = (obj["media_b64"] as? String) ?? ""
            if kind == "audio_frame" && !mediaB64.isEmpty {
                callMedia.playRemoteAudioFrame(mediaB64)
            } else if kind == "video_frame" && !mediaB64.isEmpty, let decoded = Data(base64Encoded: mediaB64) {
                activeCall?.remoteVideoData = decoded
            }
        default: break
        }
    }

    // MARK: - Live 1-on-1 Audio & Video Calls

    func startCall(conv: TelefamIosChatConversation, isVideo: Bool) {
        if conv.permissions.isBlocked {
            showToast("Cannot call a blocked user")
            return
        }
        if !conv.permissions.canCall {
            showToast("Calls restricted by user privacy settings")
            return
        }
        let callType = isVideo ? "video" : "audio"
        Task {
            var targetConvId = conv.conversationId
            if targetConvId.hasPrefix("local_direct_") {
                targetConvId = await migrateLocalConversationId(oldConvId: targetConvId, peerUserId: conv.peerUserId)
            }
            let payload: [String: Any] = [
                "conversation_id": targetConvId,
                "peer_user_id": conv.peerUserId,
                "call_type": callType
            ]
            guard let body = try? JSONSerialization.data(withJSONObject: payload) else { return }
            let req = authorizedRequest(path: "v1/chat/calls/start", method: "POST", body: body)
            guard let (data, http) = await perform(req), (200...299).contains(http.statusCode),
                  let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
                  let cObj = root["call"] as? [String: Any],
                  let callId = cObj["call_id"] as? String, !callId.isEmpty else {
                showToast("Unable to start call")
                return
            }
            let name = conv.peerFullName.isEmpty ? (conv.peerUsername.isEmpty ? "Telefam user" : conv.peerUsername) : conv.peerFullName
            activeCall = TelefamIosCallSession(
                callId: callId,
                conversationId: targetConvId,
                peerUserId: conv.peerUserId,
                peerName: name,
                peerAvatarUrl: conv.peerAvatarUrl,
                callType: callType,
                state: (cObj["state"] as? String) ?? "ringing",
                isOutgoing: true,
                isSpeakerOn: isVideo,
                isVideoEnabled: isVideo,
                statusLabel: "Ringing..."
            )
            callMedia.startRingingTone(outgoing: true)
            startCallPollLoop(callId: callId)
        }
    }

    func acceptIncomingCall() {
        guard let cur = activeCall else { return }
        applyServerCallState(callId: cur.callId, serverState: "connected")
        wsSendCallDict(["event": "call_accept", "call_id": cur.callId])
        Task {
            let enc = cur.callId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? cur.callId
            let req = authorizedRequest(path: "v1/chat/calls/\(enc)/accept", method: "POST", body: Data("{}".utf8))
            if let (data, http) = await perform(req), (200...299).contains(http.statusCode),
               let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
               let cObj = root["call"] as? [String: Any],
               let st = cObj["state"] as? String, !st.isEmpty {
                applyServerCallState(callId: cur.callId, serverState: st)
            }
        }
    }

    func rejectIncomingCall() {
        guard let cur = activeCall else { return }
        wsSendCallDict(["event": "call_reject", "call_id": cur.callId, "status": "declined"])
        Task {
            let enc = cur.callId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? cur.callId
            let body = try? JSONSerialization.data(withJSONObject: ["reason": "declined"])
            _ = await perform(authorizedRequest(path: "v1/chat/calls/\(enc)/reject", method: "POST", body: body))
        }
        tearDownCall(reason: "Declined")
    }

    func endActiveCall() {
        guard let cur = activeCall else { return }
        wsSendCallDict(["event": "call_end", "call_id": cur.callId, "status": "hangup"])
        Task {
            let enc = cur.callId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? cur.callId
            let body = try? JSONSerialization.data(withJSONObject: ["reason": "hangup"])
            _ = await perform(authorizedRequest(path: "v1/chat/calls/\(enc)/end", method: "POST", body: body))
        }
        tearDownCall(reason: "Call ended")
    }

    func toggleCallMute() {
        guard var cur = activeCall else { return }
        cur.isMuted.toggle()
        callMedia.setMuted(cur.isMuted)
        activeCall = cur
    }

    func toggleCallSpeaker() {
        guard var cur = activeCall else { return }
        cur.isSpeakerOn.toggle()
        callMedia.setSpeakerEnabled(cur.isSpeakerOn)
        activeCall = cur
    }

    func toggleCallVideo() {
        guard var cur = activeCall else { return }
        cur.isVideoEnabled.toggle()
        callMedia.setVideoEnabled(cur.isVideoEnabled)
        activeCall = cur
    }

    private func applyServerCallState(callId: String, serverState: String) {
        guard var cur = activeCall, cur.callId == callId else { return }
        let lower = serverState.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        switch lower {
        case "connected", "active":
            if cur.state == "connected" { return }
            cur.state = "connected"
            cur.statusLabel = "Connected"
            activeCall = cur
            callMedia.startCallSession(
                isVideo: cur.callType == "video" && cur.isVideoEnabled,
                isSpeaker: cur.isSpeakerOn,
                onMicFrame: { [weak self] frameB64 in
                    Task { @MainActor [weak self] in
                        self?.wsSendCallDict([
                            "event": "call_media",
                            "call_id": callId,
                            "signal_kind": "audio_frame",
                            "media_b64": frameB64
                        ])
                    }
                },
                onVideoFrame: { [weak self] frameB64, w, h in
                    Task { @MainActor [weak self] in
                        self?.wsSendCallDict([
                            "event": "call_media",
                            "call_id": callId,
                            "signal_kind": "video_frame",
                            "media_b64": frameB64,
                            "video_width": w,
                            "video_height": h
                        ])
                    }
                }
            )
            startCallDurationTimer(callId: callId)
        case "ended", "declined", "rejected", "missed", "busy":
            tearDownCall(reason: lower.capitalized)
        default:
            break
        }
    }

    private func tearDownCall(reason: String) {
        callPollTask?.cancel()
        callPollTask = nil
        callTimerTask?.cancel()
        callTimerTask = nil
        callMedia.stopAll()
        guard var cur = activeCall else { return }
        let endedId = cur.callId
        cur.state = "ended"
        cur.statusLabel = reason
        activeCall = cur
        Task {
            try? await Task.sleep(nanoseconds: 900_000_000)
            if activeCall?.callId == endedId && activeCall?.state == "ended" {
                activeCall = nil
            }
        }
    }

    private func startCallDurationTimer(callId: String) {
        callTimerTask?.cancel()
        callTimerTask = Task {
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 1_000_000_000)
                guard var cur = activeCall, cur.callId == callId, cur.state == "connected" else { break }
                cur.durationSec += 1
                cur.statusLabel = String(format: "%02d:%02d", cur.durationSec / 60, cur.durationSec % 60)
                activeCall = cur
            }
        }
    }

    private func startCallPollLoop(callId: String) {
        callPollTask?.cancel()
        callPollTask = Task {
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 1_100_000_000)
                guard let cur = activeCall, cur.callId == callId, cur.state != "ended" else { break }
                let req = authorizedRequest(path: "v1/chat/calls/active", method: "GET")
                guard let (data, http) = await perform(req), (200...299).contains(http.statusCode),
                      let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { continue }
                guard let cObj = root["call"] as? [String: Any] else {
                    tearDownCall(reason: "Call ended")
                    break
                }
                let srvId = (cObj["call_id"] as? String) ?? ""
                let srvState = (cObj["state"] as? String) ?? ""
                if srvId == callId && !srvState.isEmpty {
                    applyServerCallState(callId: callId, serverState: srvState)
                }
            }
        }
    }

    private func syncActiveCallFromServer() async {
        let req = authorizedRequest(path: "v1/chat/calls/active", method: "GET")
        guard let (data, http) = await perform(req), (200...299).contains(http.statusCode),
              let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return }
        guard let cObj = root["call"] as? [String: Any] else {
            if let cur = activeCall, cur.state == "ringing" { tearDownCall(reason: "Ended") }
            return
        }
        let callId = (cObj["call_id"] as? String) ?? ""
        let st = (cObj["state"] as? String) ?? ""
        guard !callId.isEmpty, st != "ended", st != "declined", st != "missed" else { return }
        if let cur = activeCall, cur.callId == callId {
            applyServerCallState(callId: callId, serverState: st)
        } else if activeCall == nil {
            let callerId = (cObj["caller_user_id"] as? String) ?? ""
            let calleeId = (cObj["callee_user_id"] as? String) ?? ""
            let outgoing = callerId == attachedUserId
            let peerId = outgoing ? calleeId : callerId
            let convId = (cObj["conversation_id"] as? String) ?? ""
            let conv = allConvs[convId] ?? allConvs.values.first(where: { $0.peerUserId == peerId })
            let fallbackName = (outgoing ? cObj["callee_name"] as? String : cObj["caller_name"] as? String) ?? "Telefam user"
            let peerName = (conv?.peerFullName.isEmpty == false ? conv?.peerFullName : conv?.peerUsername) ?? fallbackName
            let cType = (cObj["call_type"] as? String) ?? "audio"
            activeCall = TelefamIosCallSession(
                callId: callId,
                conversationId: convId,
                peerUserId: peerId,
                peerName: peerName,
                peerAvatarUrl: conv?.peerAvatarUrl ?? "",
                callType: cType,
                state: st,
                isOutgoing: outgoing,
                isSpeakerOn: cType == "video",
                isVideoEnabled: cType == "video",
                statusLabel: st == "connected" ? "Connected" : (outgoing ? "Ringing..." : "Incoming call")
            )
            if st == "ringing" && !outgoing {
                callMedia.startRingingTone(outgoing: false)
            } else if st == "connected" {
                applyServerCallState(callId: callId, serverState: "connected")
            }
            startCallPollLoop(callId: callId)
        }
    }

    private func startMaintenanceLoop() {
        maintenanceTask?.cancel()
        maintenanceTask = Task {
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 5_000_000_000)
                await flushOutbox()
                await syncActiveCallFromServer()
                if let cid = activeConversationId { await syncMessages(convId: cid) }
            }
        }
    }

    private func flushOutbox() async {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        for op in pendingOps.values where op.nextRetryAtMs <= now {
            let ok: Bool
            switch op.opKind {
            case "send":
                if let m = allMsgs[op.targetMessageId] { ok = await tryDeliver(m) } else { ok = true }
            case "edit":
                if let body = op.payloadJson.data(using: .utf8) {
                    let enc = op.targetMessageId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? op.targetMessageId
                    let req = authorizedRequest(path: "v1/chat/messages/\(enc)", method: "PATCH", body: body)
                    if let (_, h) = await perform(req), (200...299).contains(h.statusCode) { ok = true } else { ok = false }
                } else { ok = true }
            default:
                ok = true
            }
            if ok {
                pendingOps.removeValue(forKey: op.opId)
            } else {
                var next = op
                next.retryCount += 1
                next.nextRetryAtMs = now + min(30_000, Int64(2000 * next.retryCount))
                pendingOps[op.opId] = next
            }
        }
        saveCache()
    }

    private func ensureKeysUploaded(force: Bool = false) async {
        guard let engine = e2ee, (!keysUploadedThisSession || force),
              let body = try? JSONSerialization.data(withJSONObject: engine.exportUploadBody()) else { return }
        let req = authorizedRequest(path: "v1/chat/e2ee/keys", method: "PUT", body: body)
        if let (_, h) = await perform(req), (200...299).contains(h.statusCode) {
            engine.markUploaded()
            keysUploadedThisSession = true
        }
    }

    private func fetchPeerKey(peerUserId: String, forceRefresh: Bool = false) async -> String? {
        if !forceRefresh, let k = peerKeys[peerUserId], !k.isEmpty { return k }
        if forceRefresh { peerKeys.removeValue(forKey: peerUserId) }
        let enc = peerUserId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? peerUserId
        let req = authorizedRequest(path: "v1/chat/e2ee/keys/\(enc)", method: "GET")
        guard let (data, h) = await perform(req), (200...299).contains(h.statusCode),
              let m = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return nil }
        let spk = m["signed_prekey_pub_b64"] as? String ?? ""
        let idp = m["identity_pub_b64"] as? String ?? ""
        let chosen = spk.isEmpty ? idp : spk
        if !chosen.isEmpty { peerKeys[peerUserId] = chosen }
        return chosen.isEmpty ? nil : chosen
    }

    func refreshConversations(archived: Bool) async {
        let req = authorizedRequest(path: "v1/chat/conversations", method: "GET", query: "archived=\(archived)")
        guard let (data, h) = await perform(req), (200...299).contains(h.statusCode),
              let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let list = root["conversations"] as? [[String: Any]] else { return }
        for item in list {
            var c = parseConversation(item)
            if let prev = allConvs[c.conversationId] {
                if c.lastMessagePreviewPlain.isEmpty { c.lastMessagePreviewPlain = prev.lastMessagePreviewPlain }
                c.isDeletedLocally = prev.isDeletedLocally && c.lastMessageAtMs <= prev.lastMessageAtMs
            }
            if !c.conversationId.isEmpty { allConvs[c.conversationId] = c }
        }
        saveCache()
        publishLists()
    }

    func syncMessages(convId: String) async {
        guard !attachedUserId.isEmpty, !tokenProvider().isEmpty else { return }
        let sinceMs = allMsgs.values.filter { $0.conversationId == convId && $0.syncState == "synced" }
            .map { max($0.createdAtMs, max($0.editedAtMs, $0.receiptUpdatedAtMs)) }.max() ?? 0
        let enc = convId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? convId
        let req = authorizedRequest(path: "v1/chat/conversations/\(enc)/messages", method: "GET", query: sinceMs > 0 ? "since_ms=\(sinceMs)" : nil)
        guard let (data, h) = await perform(req), (200...299).contains(h.statusCode),
              let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return }
        if let cObj = root["conversation"] as? [String: Any] {
            var parsed = parseConversation(cObj)
            if !parsed.conversationId.isEmpty {
                if activeConversationId != convId, let prev = allConvs[parsed.conversationId], prev.unreadCount > 0 {
                    parsed.unreadCount = max(parsed.unreadCount, prev.unreadCount)
                }
                allConvs[parsed.conversationId] = parsed
            }
        }
        let allowSeen = allConvs[convId]?.permissions.showReadReceipts ?? true
        var newIncoming = false
        for item in (root["messages"] as? [[String: Any]] ?? []) {
            let midStr = item["message_id"] as? String ?? ""
            let existing = allMsgs[midStr]
            var msg = parseMessage(item, fallbackPlain: existing?.plainText ?? "", localPath: existing?.mediaLocalPath ?? "")
            if !msg.messageId.isEmpty {
                if !msg.clientOpId.isEmpty {
                    pendingOps.removeValue(forKey: msg.clientOpId)
                    for (k, stale) in allMsgs where stale.clientOpId == msg.clientOpId && k != msg.messageId {
                        if msg.plainText == "[Encrypted message]" && !stale.plainText.isEmpty {
                            msg.plainText = stale.plainText
                        }
                        allMsgs.removeValue(forKey: k)
                    }
                }
                if existing == nil && msg.senderUserId != attachedUserId { newIncoming = true }
                if msg.senderUserId != attachedUserId {
                    let targetStatus: String? = if activeConversationId == convId && allowSeen {
                        (msg.deliveryStatus != "seen") ? "seen" : nil
                    } else {
                        (msg.deliveryStatus == "sent") ? "delivered" : nil
                    }
                    if let st = targetStatus {
                        msg.deliveryStatus = st
                        if let body = try? JSONSerialization.data(withJSONObject: ["status": st]) {
                            let mEnc = msg.messageId.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? msg.messageId
                            _ = await perform(authorizedRequest(path: "v1/chat/messages/\(mEnc)/receipt", method: "POST", body: body))
                        }
                    }
                }
                allMsgs[msg.messageId] = msg
            }
        }
        for fItem in (root["security_flags"] as? [[String: Any]] ?? []) {
            let flag = TelefamIosChatSecurityFlag(
                flagId: fItem["flag_id"] as? String ?? "",
                conversationId: fItem["conversation_id"] as? String ?? convId,
                messageId: fItem["message_id"] as? String ?? "",
                actorUserId: fItem["actor_user_id"] as? String ?? "",
                targetUserId: fItem["target_user_id"] as? String ?? "",
                flagType: fItem["flag_type"] as? String ?? "",
                details: fItem["details"] as? String ?? "",
                isSynced: true,
                createdAtMs: (fItem["created_at_ms"] as? NSNumber)?.int64Value ?? 0
            )
            if !flag.flagId.isEmpty { allFlags[flag.flagId] = flag }
        }
        refreshPreview(convId)
        saveCache()
        publishLists()
        if activeConversationId == convId { publishActiveMessages(convId) }
        if newIncoming {
            let muted = allConvs[convId]?.isMuted == true
            audio.playTone(freqStart: 580, freqEnd: 820, durationMs: 95, gain: 0.24, enabled: soundsEnabledProvider() && !muted)
        }
    }

    private func uploadVoiceMultipart(convId: String, durationMs: Int64, viewOnce: Bool, bytes: Data, filename: String) async -> (mediaId: String, mediaUrl: String)? {
        let boundary = "TelefamIosVoice\(UUID().uuidString.replacingOccurrences(of: "-", with: ""))"
        var body = Data()
        func addField(_ name: String, _ val: String) {
            body.append("--\(boundary)\r\nContent-Disposition: form-data; name=\"\(name)\"\r\n\r\n\(val)\r\n".data(using: .utf8)!)
        }
        addField("conversation_id", convId)
        addField("duration_ms", String(durationMs))
        addField("view_once", viewOnce ? "true" : "false")
        body.append("--\(boundary)\r\nContent-Disposition: form-data; name=\"file\"; filename=\"\(filename)\"\r\nContent-Type: audio/mp4\r\n\r\n".data(using: .utf8)!)
        body.append(bytes)
        body.append("\r\n--\(boundary)--\r\n".data(using: .utf8)!)

        let req = authorizedRequest(path: "v1/chat/media/voice", method: "POST", contentType: "multipart/form-data; boundary=\(boundary)", body: body, compressJson: false)
        guard let (data, h) = await perform(req), (200...299).contains(h.statusCode),
              let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let mUrl = obj["media_url"] as? String, !mUrl.isEmpty else { return nil }
        return (obj["media_id"] as? String ?? "", mUrl)
    }

    private func ensureLocalVoiceUrl(_ msg: TelefamIosChatMessage) async -> URL? {
        if !msg.mediaLocalPath.isEmpty && FileManager.default.fileExists(atPath: msg.mediaLocalPath) {
            return URL(fileURLWithPath: msg.mediaLocalPath)
        }
        guard !msg.mediaUrl.isEmpty,
              let resolved = URL(string: msg.mediaUrl, relativeTo: baseURL) else { return nil }
        var req = URLRequest(url: resolved)
        let tok = tokenProvider()
        if !tok.isEmpty { req.setValue("Bearer \(tok)", forHTTPHeaderField: "Authorization") }
        req.setValue(deviceFingerprint, forHTTPHeaderField: "X-Telefam-Device-FP")
        guard let (data, h) = try? await URLSession.shared.data(for: req),
              let http = h as? HTTPURLResponse, (200...299).contains(http.statusCode) else { return nil }
        let base = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask).first ?? FileManager.default.temporaryDirectory
        let dir = base.appendingPathComponent("TelefamVoices", isDirectory: true)
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        let dest = dir.appendingPathComponent("dl_\(msg.messageId).m4a")
        try? data.write(to: dest)
        allMsgs[msg.messageId]?.mediaLocalPath = dest.path
        saveCache()
        return dest
    }

    private func authorizedRequest(path: String, method: String, query: String? = nil, contentType: String = "application/json", body: Data? = nil, compressJson: Bool = true) -> URLRequest {
        var url = baseURL.appendingPathComponent(path)
        if let query, !query.isEmpty, var comps = URLComponents(url: url, resolvingAgainstBaseURL: false) {
            comps.percentEncodedQuery = query
            if let u = comps.url { url = u }
        }
        var req = URLRequest(url: url, cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 20)
        req.httpMethod = method
        req.setValue("gzip", forHTTPHeaderField: "Accept-Encoding")
        let tok = tokenProvider()
        if !tok.isEmpty { req.setValue("Bearer \(tok)", forHTTPHeaderField: "Authorization") }
        req.setValue(deviceFingerprint, forHTTPHeaderField: "X-Telefam-Device-FP")
        if let body {
            req.setValue(contentType, forHTTPHeaderField: "Content-Type")
            if compressJson && contentType.contains("json") && body.count >= 256 {
                let gz = TelefamIosCompression.gzipCompress(body)
                if gz.count < body.count {
                    req.setValue("gzip", forHTTPHeaderField: "Content-Encoding")
                    req.httpBody = gz
                    return req
                }
            }
            req.httpBody = body
        }
        return req
    }

    private func perform(_ req: URLRequest) async -> (Data, HTTPURLResponse)? {
        guard let (data, resp) = try? await URLSession.shared.data(for: req),
              let http = resp as? HTTPURLResponse else { return nil }
        return (data, http)
    }

    private func parseConversation(_ m: [String: Any]) -> TelefamIosChatConversation {
        let sender = m["last_sender_id"] as? String ?? ""
        let cB64 = m["last_ciphertext_b64"] as? String ?? ""
        let sB64 = m["last_sender_ciphertext_b64"] as? String ?? ""
        let lastType = m["last_message_type"] as? String ?? ""
        let lastMsgId = m["last_message_id"] as? String ?? ""
        let lastCodec = (m["last_compression_codec"] as? String).flatMap { $0.isEmpty ? nil : $0 } ?? "zlib"
        let lastStarAmt = (m["last_star_gift_amount"] as? NSNumber)?.int64Value ?? 0
        let plain: String = {
            if lastType == "star_gift" {
                return lastStarAmt > 0 ? "\(IosStarsCatalog.formatComma(lastStarAmt)) Stars" : "Sent Stars"
            }
            if !lastMsgId.isEmpty, let cached = allMsgs[lastMsgId] {
                let p = previewText(for: cached)
                if !p.isEmpty && p != "[Encrypted message]" { return p }
            }
            if let dec = e2ee?.decryptAndDecompress(isOwn: sender == attachedUserId, ciphertextB64: cB64, senderCiphertextB64: sB64, codec: lastCodec),
               !dec.isEmpty {
                return dec
            }
            return defaultTypeLabel(lastType)
        }()
        var perms = TelefamIosChatCapabilities()
        if let pDict = m["permissions"] as? [String: Any],
           let pData = try? JSONSerialization.data(withJSONObject: pDict),
           let decoded = try? JSONDecoder().decode(TelefamIosChatCapabilities.self, from: pData) {
            perms = decoded
        }
        return TelefamIosChatConversation(
            conversationId: m["conversation_id"] as? String ?? "",
            peerUserId: m["peer_user_id"] as? String ?? "",
            peerFullName: m["peer_full_name"] as? String ?? "",
            peerUsername: m["peer_username"] as? String ?? "",
            peerAvatarUrl: m["peer_avatar_url"] as? String ?? "",
            lastMessageId: lastMsgId,
            lastMessageType: lastType,
            lastSenderId: sender,
            lastMessagePreviewPlain: plain,
            lastDeliveryStatus: m["last_delivery_status"] as? String ?? "sent",
            lastMessageAtMs: (m["last_message_at_ms"] as? NSNumber)?.int64Value ?? 0,
            unreadCount: (m["unread_count"] as? NSNumber)?.intValue ?? 0,
            isArchived: m["is_archived"] as? Bool ?? false,
            isMuted: m["is_muted"] as? Bool ?? false,
            isOnline: m["is_online"] as? Bool ?? false,
            lastSeenLabel: m["last_seen_label"] as? String ?? "last seen recently",
            permissions: perms,
            updatedAtMs: (m["updated_at_ms"] as? NSNumber)?.int64Value ?? 0
        )
    }

    private func parseMessage(_ m: [String: Any], fallbackPlain: String, localPath: String) -> TelefamIosChatMessage {
        let sender = m["sender_user_id"] as? String ?? ""
        let cB64 = m["ciphertext_b64"] as? String ?? ""
        let sB64 = m["sender_ciphertext_b64"] as? String ?? ""
        let codec = m["compression_codec"] as? String ?? "zlib"
        let msgType = m["message_type"] as? String ?? "text"
        let starAmt = (m["star_gift_amount"] as? NSNumber)?.int64Value ?? 0
        let plain: String = {
            if msgType == "star_gift" {
                return starAmt > 0 ? "\(IosStarsCatalog.formatComma(starAmt)) Stars" : "Stars Gift"
            }
            return e2ee?.decryptAndDecompress(isOwn: sender == attachedUserId, ciphertextB64: cB64, senderCiphertextB64: sB64, codec: codec)
                ?? (fallbackPlain.isEmpty ? "[Encrypted message]" : fallbackPlain)
        }()
        return TelefamIosChatMessage(
            messageId: m["message_id"] as? String ?? "",
            conversationId: m["conversation_id"] as? String ?? "",
            senderUserId: sender,
            recipientUserId: m["recipient_user_id"] as? String ?? "",
            clientOpId: m["client_op_id"] as? String ?? "",
            messageType: msgType,
            compressionCodec: codec,
            encryptionScheme: m["encryption_scheme"] as? String ?? "telefam_ecdh_v1",
            ciphertextB64: cB64,
            senderCiphertextB64: sB64,
            signalMsgType: (m["signal_msg_type"] as? NSNumber)?.intValue ?? 3,
            plainText: plain,
            mediaUrl: m["media_url"] as? String ?? "",
            mediaLocalPath: localPath,
            mediaId: m["media_id"] as? String ?? "",
            voiceDurationMs: (m["voice_duration_ms"] as? NSNumber)?.int64Value ?? 0,
            viewOnceTtlSec: (m["view_once_ttl_sec"] as? NSNumber)?.intValue ?? 0,
            viewOnceOpenedAtMs: (m["view_once_opened_at_ms"] as? NSNumber)?.int64Value ?? 0,
            viewOnceExpiresAtMs: (m["view_once_expires_at_ms"] as? NSNumber)?.int64Value ?? 0,
            forwardedFromUserId: m["forwarded_from_user_id"] as? String ?? "",
            deliveryStatus: m["delivery_status"] as? String ?? "sent",
            syncState: "synced",
            starGiftAmount: starAmt,
            starGiftTxId: m["star_gift_tx_id"] as? String ?? "",
            starGiftVerified: m["star_gift_verified"] as? Bool ?? false,
            receiptUpdatedAtMs: (m["receipt_updated_at_ms"] as? NSNumber)?.int64Value ?? 0,
            editedAtMs: (m["edited_at_ms"] as? NSNumber)?.int64Value ?? 0,
            createdAtMs: (m["created_at_ms"] as? NSNumber)?.int64Value ?? 0
        )
    }

    private func parseGifly(_ m: [String: Any]) -> TelefamIosGiflyItem {
        TelefamIosGiflyItem(
            id: (m["id"] as? NSNumber)?.int64Value ?? 0,
            slug: m["slug"] as? String ?? "",
            title: m["title"] as? String ?? "",
            type: m["type"] as? String ?? "sticker",
            preview: m["preview"] as? String ?? "",
            previewWebp: m["preview_webp"] as? String ?? "",
            url: m["url"] as? String ?? "",
            urlHd: m["url_hd"] as? String ?? ""
        )
    }

    private func previewText(for msg: TelefamIosChatMessage) -> String {
        switch msg.messageType {
        case "star_gift": return msg.starGiftAmount > 0 ? "\(IosStarsCatalog.formatComma(msg.starGiftAmount)) Stars" : "Sent Stars"
        case "sticker": return "Sticker"
        case "gif": return "GIF"
        case "clip": return "Clip"
        case "voice": return "Voice message"
        case "voice_once": return "View-once voice"
        default: return msg.plainText
        }
    }

    private func defaultTypeLabel(_ type: String) -> String {
        switch type {
        case "star_gift": return "Sent Stars"
        case "voice", "voice_once": return "Voice message"
        case "sticker": return "Sticker"
        case "gif": return "GIF"
        case "clip": return "Clip"
        default: return ""
        }
    }

    private func refreshPreview(_ convId: String) {
        guard var c = allConvs[convId] else { return }
        if let latest = allMsgs.values.filter({ $0.conversationId == convId }).max(by: { $0.createdAtMs < $1.createdAtMs }) {
            c.lastMessageId = latest.messageId
            c.lastMessageType = latest.messageType
            c.lastSenderId = latest.senderUserId
            c.lastMessagePreviewPlain = previewText(for: latest)
            c.lastDeliveryStatus = latest.deliveryStatus
            c.lastMessageAtMs = latest.createdAtMs
        } else {
            c.lastMessageId = ""
            c.lastMessagePreviewPlain = ""
        }
        allConvs[convId] = c
    }

    private func publishLists() {
        let sorted = allConvs.values.filter { !$0.isDeletedLocally }.sorted { max($0.lastMessageAtMs, $0.updatedAtMs) > max($1.lastMessageAtMs, $1.updatedAtMs) }
        conversations = sorted.filter { !$0.isArchived }
        archivedConversations = sorted.filter { $0.isArchived }
    }

    private func publishActiveMessages(_ convId: String) {
        activeMessages = allMsgs.values.filter { $0.conversationId == convId }.sorted { $0.createdAtMs < $1.createdAtMs }
        activeSecurityFlags = allFlags.values.filter { $0.conversationId == convId }.sorted { $0.createdAtMs > $1.createdAtMs }
    }

    private func saveCache() {
        guard !attachedUserId.isEmpty else { return }
        let snap = CacheSnapshot(
            convs: Array(allConvs.values),
            msgs: Array(allMsgs.values),
            flags: Array(allFlags.values),
            ops: Array(pendingOps.values)
        )
        TelefamIosChatVault.writeEncrypted(snap, file: "chat_cache_\(attachedUserId).bin", uid: attachedUserId)
    }
}
