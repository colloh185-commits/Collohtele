package telefam.company.chat

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import org.signal.libsignal.protocol.IdentityKey
import org.signal.libsignal.protocol.IdentityKeyPair
import org.signal.libsignal.protocol.SessionBuilder
import org.signal.libsignal.protocol.SessionCipher
import org.signal.libsignal.protocol.SignalProtocolAddress
import org.signal.libsignal.protocol.ecc.ECKeyPair
import org.signal.libsignal.protocol.ecc.ECPrivateKey
import org.signal.libsignal.protocol.ecc.ECPublicKey
import org.signal.libsignal.protocol.kem.KEMKeyPair
import org.signal.libsignal.protocol.kem.KEMKeyType
import org.signal.libsignal.protocol.kem.KEMPublicKey
import org.signal.libsignal.protocol.message.CiphertextMessage
import org.signal.libsignal.protocol.message.PreKeySignalMessage
import org.signal.libsignal.protocol.message.SignalMessage
import org.signal.libsignal.protocol.state.KyberPreKeyRecord
import org.signal.libsignal.protocol.state.PreKeyBundle
import org.signal.libsignal.protocol.state.PreKeyRecord
import org.signal.libsignal.protocol.state.SessionRecord
import org.signal.libsignal.protocol.state.SignedPreKeyRecord
import org.signal.libsignal.protocol.state.impl.InMemorySignalProtocolStore
import org.signal.libsignal.protocol.util.KeyHelper
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import java.util.zip.Deflater
import java.util.zip.Inflater
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class SignalEncryptedEnvelope(
  val ciphertextB64: String,
  val senderCiphertextB64: String,
  val signalMsgType: Int,
  val compressionCodec: String = "zlib",
  val encryptionScheme: String = "libsignal_v1",
)

data class SignalPublicBundleSnapshot(
  val registrationId: Int,
  val identityPubB64: String,
  val signedPreKeyId: Int,
  val signedPreKeyPubB64: String,
  val signedPreKeySigB64: String,
  val kyberPreKeyId: Int,
  val kyberPreKeyPubB64: String,
  val kyberPreKeySigB64: String,
  val oneTimePreKeys: List<Pair<Int, String>>,
)

data class PeerBundleInput(
  val peerUserId: String,
  val deviceId: Int = 1,
  val registrationId: Int,
  val identityPubB64: String,
  val signedPreKeyId: Int,
  val signedPreKeyPubB64: String,
  val signedPreKeySigB64: String,
  val kyberPreKeyId: Int,
  val kyberPreKeyPubB64: String,
  val kyberPreKeySigB64: String,
  val preKeyId: Int = 0,
  val preKeyPubB64: String = "",
)

data class E2eeVerificationFingerprint(
  val localUserId: String,
  val peerUserId: String,
  val groups: List<String>,
  val fullDigits: String,
  val qrPayload: String,
  val digestHex: String,
  val protocolLabel: String,
) {
  fun matchesScannedQr(raw: String): Boolean {
    val clean = raw.trim()
    if (clean.isEmpty()) return false
    val expectedBytes = qrPayload.toByteArray(Charsets.UTF_8)
    val actualBytes = clean.toByteArray(Charsets.UTF_8)
    return java.security.MessageDigest.isEqual(expectedBytes, actualBytes)
  }
}

sealed interface E2eeVerificationResult {
  data object NotStarted : E2eeVerificationResult
  data class Ready(val fingerprint: E2eeVerificationFingerprint) : E2eeVerificationResult
  data class Error(val message: String) : E2eeVerificationResult
}

/**
 * Full libsignal-android E2EE Engine (X3DH / PQXDH + Double Ratchet + zlib compression + EC seal self-history).
 * State serializes cleanly to JSON for durable local Room persistence and never uploads private keys.
 */
class SignalE2eeManager(
  initialOwnerUserId: String = "",
  serializedStoreJson: String = "",
) {
  private val lock = Any()
  var ownerUserId: String = initialOwnerUserId
    private set

  private var store: InMemorySignalProtocolStore
  private var activeSignedPreKeyId: Int = 1
  private var activeKyberPreKeyId: Int = 1
  private val preKeyIds = mutableListOf<Int>()
  private val sessionAddresses = linkedSetOf<SignalProtocolAddress>()
  private val trustedIdentities = linkedMapOf<String, String>()
  private val peerFallbackPubKeysB64 = linkedMapOf<String, String>()

  init {
    val restored = restoreFromJson(serializedStoreJson)
    if (restored != null) {
      store = restored
    } else {
      val idPair = IdentityKeyPair.generate()
      val regId = KeyHelper.generateRegistrationId(false)
      store = InMemorySignalProtocolStore(idPair, regId)
      generateInitialKeysLocked()
    }
  }

  private fun generateInitialKeysLocked() {
    val idPair = store.identityKeyPair
    val nowMs = System.currentTimeMillis()
    val spkPair = ECKeyPair.generate()
    val spkSig = idPair.privateKey.calculateSignature(spkPair.publicKey.serialize())
    activeSignedPreKeyId = 1
    store.storeSignedPreKey(activeSignedPreKeyId, SignedPreKeyRecord(activeSignedPreKeyId, nowMs, spkPair, spkSig))

    val kyberPair = KEMKeyPair.generate(KEMKeyType.KYBER_1024)
    val kyberSig = idPair.privateKey.calculateSignature(kyberPair.publicKey.serialize())
    activeKyberPreKeyId = 1
    store.storeKyberPreKey(activeKyberPreKeyId, KyberPreKeyRecord(activeKyberPreKeyId, nowMs, kyberPair, kyberSig))

    preKeyIds.clear()
    for (id in 1..20) {
      store.storePreKey(id, PreKeyRecord(id, ECKeyPair.generate()))
      preKeyIds.add(id)
    }
  }

  private fun b64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

  private fun unb64(encoded: String): ByteArray = Base64.decode(encoded, Base64.NO_WRAP)

  fun exportPublicBundle(): SignalPublicBundleSnapshot = synchronized(lock) {
    val spk = store.loadSignedPreKey(activeSignedPreKeyId)
    val kpk = store.loadKyberPreKey(activeKyberPreKeyId)
    val otks = preKeyIds.mapNotNull { id ->
      if (store.containsPreKey(id)) {
        val pk = store.loadPreKey(id)
        id to b64(pk.keyPair.publicKey.serialize())
      } else {
        null
      }
    }
    return SignalPublicBundleSnapshot(
      registrationId = store.localRegistrationId,
      identityPubB64 = b64(store.identityKeyPair.publicKey.serialize()),
      signedPreKeyId = spk.id,
      signedPreKeyPubB64 = b64(spk.keyPair.publicKey.serialize()),
      signedPreKeySigB64 = b64(spk.signature),
      kyberPreKeyId = kpk.id,
      kyberPreKeyPubB64 = b64(kpk.keyPair.publicKey.serialize()),
      kyberPreKeySigB64 = b64(kpk.signature),
      oneTimePreKeys = otks,
    )
  }

  fun hasSession(peerUserId: String, deviceId: Int = 1): Boolean = synchronized(lock) {
    store.containsSession(SignalProtocolAddress(peerUserId, deviceId)) ||
      peerFallbackPubKeysB64.containsKey(peerUserId)
  }

  fun computeSafetyVerification(
    localUserId: String,
    peerUserId: String,
    deviceId: Int = 1,
  ): E2eeVerificationFingerprint? = synchronized(lock) {
    val cleanLocal = localUserId.trim()
    val cleanPeer = peerUserId.trim()
    if (cleanLocal.isEmpty() || cleanPeer.isEmpty()) return@synchronized null

    val addrKey = addressKey(SignalProtocolAddress(cleanPeer, deviceId))
    val isSignalPqxdh = trustedIdentities.containsKey(addrKey)
    val peerPubB64 = trustedIdentities[addrKey] ?: peerFallbackPubKeysB64[cleanPeer] ?: return@synchronized null
    val peerPubBytes = runCatching { unb64(peerPubB64) }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return@synchronized null
    val localPubBytes = store.identityKeyPair.publicKey.serialize()

    fun partyDigits(userId: String, keyBytes: ByteArray): Pair<List<String>, ByteArray> {
      val md = java.security.MessageDigest.getInstance("SHA-256")
      var hash = md.digest(
        ByteArray(2 + userId.toByteArray(Charsets.UTF_8).size + keyBytes.size).apply {
          this[0] = 0x00
          this[1] = 0x01
          val u = userId.toByteArray(Charsets.UTF_8)
          System.arraycopy(u, 0, this, 2, u.size)
          System.arraycopy(keyBytes, 0, this, 2 + u.size, keyBytes.size)
        },
      )
      repeat(511) {
        md.reset()
        md.update(hash)
        md.update(keyBytes)
        hash = md.digest()
      }
      val sixGroups = (0 until 6).map { g ->
        val i = g * 5
        val v = ((hash[i % hash.size].toLong() and 0xFFL) shl 32) or
          ((hash[(i + 1) % hash.size].toLong() and 0xFFL) shl 24) or
          ((hash[(i + 2) % hash.size].toLong() and 0xFFL) shl 16) or
          ((hash[(i + 3) % hash.size].toLong() and 0xFFL) shl 8) or
          (hash[(i + 4) % hash.size].toLong() and 0xFFL)
        String.format(java.util.Locale.US, "%05d", (v % 100_000L))
      }
      return sixGroups to hash
    }

    val (localGroups, localHash) = partyDigits(cleanLocal, localPubBytes)
    val (peerGroups, peerHash) = partyDigits(cleanPeer, peerPubBytes)
    val localFirst = cleanLocal <= cleanPeer
    val firstUser = if (localFirst) cleanLocal else cleanPeer
    val secondUser = if (localFirst) cleanPeer else cleanLocal
    val orderedGroups = if (localFirst) localGroups + peerGroups else peerGroups + localGroups
    val combinedDigest = java.security.MessageDigest.getInstance("SHA-256").apply {
      if (localFirst) {
        update(localHash)
        update(peerHash)
      } else {
        update(peerHash)
        update(localHash)
      }
    }.digest()
    val digestHex = combinedDigest.joinToString("") { "%02x".format(it) }
    val qrPayload = "telefam-e2ee-v1:$firstUser:$secondUser:${digestHex.take(48)}"

    return@synchronized E2eeVerificationFingerprint(
      localUserId = cleanLocal,
      peerUserId = cleanPeer,
      groups = orderedGroups,
      fullDigits = orderedGroups.joinToString(" "),
      qrPayload = qrPayload,
      digestHex = digestHex,
      protocolLabel = if (isSignalPqxdh) "Signal PQXDH" else "ECDH X25519",
    )
  }

  fun initSessionWithPeer(input: PeerBundleInput) = synchronized(lock) {
    val addr = SignalProtocolAddress(input.peerUserId, input.deviceId)
    val idBytes = runCatching { ensureWire33(unb64(input.identityPubB64)) }.getOrNull() ?: return@synchronized
    val spkBytes = runCatching {
      val raw = unb64(input.signedPreKeyPubB64)
      if (raw.isNotEmpty()) ensureWire33(raw) else idBytes
    }.getOrDefault(idBytes)
    val remoteIdentity = IdentityKey(ECPublicKey(idBytes))
    val spkPub = ECPublicKey(spkBytes)
    val spkSig = runCatching { unb64(input.signedPreKeySigB64) }.getOrDefault(ByteArray(0))
    val preKeyPub = if (input.preKeyPubB64.isNotBlank()) {
      runCatching { ECPublicKey(ensureWire33(unb64(input.preKeyPubB64))) }.getOrNull()
    } else {
      null
    }
    val preKeyId = if (preKeyPub != null && input.preKeyId > 0) input.preKeyId else PreKeyBundle.NULL_PRE_KEY_ID

    val kyberRaw = if (input.kyberPreKeyPubB64.isNotBlank()) runCatching { unb64(input.kyberPreKeyPubB64) }.getOrNull() else null
    val kyberPub = if (kyberRaw != null && kyberRaw.size > 100) {
      runCatching { KEMPublicKey(kyberRaw) }.getOrNull()
    } else {
      null
    }

    if (kyberPub == null) {
      // Cross-platform Desktop/iOS peer using telefam_ecdh_v1 X25519 bundle
      runCatching { store.deleteSession(addr) }
      sessionAddresses.remove(addr)
      peerFallbackPubKeysB64[input.peerUserId] = input.signedPreKeyPubB64.ifBlank { input.identityPubB64 }
      return@synchronized
    }

    val kyberSig = if (input.kyberPreKeySigB64.isNotBlank()) runCatching { unb64(input.kyberPreKeySigB64) }.getOrDefault(ByteArray(0)) else ByteArray(0)

    val bundle = PreKeyBundle(
      input.registrationId,
      input.deviceId,
      preKeyId,
      preKeyPub,
      input.signedPreKeyId,
      spkPub,
      spkSig,
      remoteIdentity,
      input.kyberPreKeyId,
      kyberPub,
      kyberSig,
    )
    try {
      try {
        SessionBuilder(store, addr).process(bundle)
      } catch (_: org.signal.libsignal.protocol.UntrustedIdentityException) {
        store.saveIdentity(addr, remoteIdentity)
        store.deleteSession(addr)
        SessionBuilder(store, addr).process(bundle)
      }
      sessionAddresses.add(addr)
      trustedIdentities[addressKey(addr)] = b64(remoteIdentity.serialize())
      peerFallbackPubKeysB64.remove(input.peerUserId)
    } catch (_: Throwable) {
      runCatching { store.deleteSession(addr) }
      sessionAddresses.remove(addr)
      peerFallbackPubKeysB64[input.peerUserId] = input.signedPreKeyPubB64.ifBlank { input.identityPubB64 }
    }
  }

  fun invalidatePeerSession(peerUserId: String, deviceId: Int = 1) = synchronized(lock) {
    val addr = SignalProtocolAddress(peerUserId, deviceId)
    runCatching { store.deleteSession(addr) }
    sessionAddresses.remove(addr)
    peerFallbackPubKeysB64.remove(peerUserId)
  }

  fun compressAndEncrypt(
    peerUserId: String,
    plaintextUtf8: String,
    deviceId: Int = 1,
  ): SignalEncryptedEnvelope = synchronized(lock) {
    val compressed = zlibCompress(plaintextUtf8.toByteArray(Charsets.UTF_8))
    val addr = SignalProtocolAddress(peerUserId, deviceId)
    if (!store.containsSession(addr)) {
      val peerKeyB64 = peerFallbackPubKeysB64[peerUserId]
      if (!peerKeyB64.isNullOrBlank()) {
        val peerEcPub = ECPublicKey(ensureWire33(unb64(peerKeyB64)))
        val selfEcPub = store.identityKeyPair.publicKey.publicKey
        val peerPacket = ecdhSeal(compressed, peerEcPub, ECDH_MSG_INFO)
        val selfPacket = ecdhSeal(compressed, selfEcPub, ECDH_SELF_INFO)
        return@synchronized SignalEncryptedEnvelope(
          ciphertextB64 = b64(peerPacket),
          senderCiphertextB64 = b64(selfPacket),
          signalMsgType = CiphertextMessage.WHISPER_TYPE,
          compressionCodec = "zlib",
          encryptionScheme = "telefam_ecdh_v1",
        )
      }
    }

    val cipher = SessionCipher(store, addr)
    val ciphertext: CiphertextMessage = cipher.encrypt(compressed)
    sessionAddresses.add(addr)

    // Self-sealed copy using sender's own libsignal ECC Identity key so sender can read history across restarts/devices
    val selfSealed = store.identityKeyPair.publicKey.publicKey.seal(
      compressed,
      SELF_SEAL_INFO,
    )
    SignalEncryptedEnvelope(
      ciphertextB64 = b64(ciphertext.serialize()),
      senderCiphertextB64 = b64(selfSealed),
      signalMsgType = ciphertext.type,
    )
  }

  fun decryptAndDecompress(
    peerUserId: String,
    isOutgoingFromSelf: Boolean,
    ciphertextB64: String,
    senderCiphertextB64: String,
    signalMsgType: Int,
    compressionCodec: String = "zlib",
    deviceId: Int = 1,
    encryptionScheme: String = "libsignal_v1",
  ): String? = synchronized(lock) {
    val tryEcdhFirst = encryptionScheme.equals("telefam_ecdh_v1", ignoreCase = true)
    val compressedBytes: ByteArray? = if (tryEcdhFirst) {
      decryptEcdhPacket(isOutgoingFromSelf, ciphertextB64, senderCiphertextB64)
    } else if (isOutgoingFromSelf && senderCiphertextB64.isNotBlank()) {
      runCatching {
        store.identityKeyPair.privateKey.open(
          unb64(senderCiphertextB64),
          SELF_SEAL_INFO,
        )
      }.getOrNull() ?: decryptEcdhPacket(true, ciphertextB64, senderCiphertextB64)
    } else {
      val raw = runCatching { unb64(ciphertextB64) }.getOrNull() ?: return@synchronized null
      val addr = SignalProtocolAddress(peerUserId, deviceId)
      sessionAddresses.add(addr)
      val cipher = SessionCipher(store, addr)
      runCatching {
        if (signalMsgType == CiphertextMessage.PREKEY_TYPE) {
          cipher.decrypt(PreKeySignalMessage(raw))
        } else {
          cipher.decrypt(SignalMessage(raw))
        }
      }.getOrElse {
        runCatching {
          if (signalMsgType == CiphertextMessage.PREKEY_TYPE) {
            cipher.decrypt(SignalMessage(raw))
          } else {
            cipher.decrypt(PreKeySignalMessage(raw))
          }
        }.getOrNull()
      } ?: decryptEcdhPacket(false, ciphertextB64, senderCiphertextB64)
    }
    if (compressedBytes == null) return@synchronized null

    val plainBytes = if (compressionCodec.equals("zlib", ignoreCase = true)) {
      runCatching { zlibDecompress(compressedBytes) }.getOrDefault(compressedBytes)
    } else {
      compressedBytes
    }
    String(plainBytes, Charsets.UTF_8)
  }

  private fun decryptEcdhPacket(
    isOutgoingFromSelf: Boolean,
    ciphertextB64: String,
    senderCiphertextB64: String,
  ): ByteArray? {
    val b64Str = if (isOutgoingFromSelf && senderCiphertextB64.isNotBlank()) senderCiphertextB64 else ciphertextB64
    val packet = runCatching { unb64(b64Str) }.getOrNull() ?: return null
    if (isOutgoingFromSelf) {
      return ecdhOpen(packet, store.identityKeyPair.privateKey, ECDH_SELF_INFO)
    }
    val spkPriv = runCatching { store.loadSignedPreKey(activeSignedPreKeyId).keyPair.privateKey }.getOrNull()
    if (spkPriv != null) {
      ecdhOpen(packet, spkPriv, ECDH_MSG_INFO)?.let { return it }
    }
    ecdhOpen(packet, store.identityKeyPair.privateKey, ECDH_MSG_INFO)?.let { return it }
    for (id in preKeyIds) {
      if (store.containsPreKey(id)) {
        val pk = store.loadPreKey(id).keyPair.privateKey
        ecdhOpen(packet, pk, ECDH_MSG_INFO)?.let { return it }
      }
    }
    return null
  }

  private fun ecdhSeal(data: ByteArray, recipientPub: ECPublicKey, info: String): ByteArray {
    val ephPair = ECKeyPair.generate()
    val shared = ephPair.privateKey.calculateAgreement(recipientPub)
    val ephWire = ephPair.publicKey.serialize()
    val ephRaw = if (ephWire.size == 33 && ephWire[0] == 0x05.toByte()) ephWire.copyOfRange(1, 33) else ephWire.takeLast(32).toByteArray()
    val aesKey = hkdfSha256(shared, ephRaw, info.toByteArray(Charsets.UTF_8), 32)
    val nonce = ByteArray(12).also { SecureRandom().nextBytes(it) }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(aesKey, "AES"), GCMParameterSpec(128, nonce))
    val enc = cipher.doFinal(data)
    return ByteArray(1 + 12 + 32 + enc.size).apply {
      this[0] = 0x01
      System.arraycopy(nonce, 0, this, 1, 12)
      System.arraycopy(ephRaw, 0, this, 13, 32)
      System.arraycopy(enc, 0, this, 45, enc.size)
    }
  }

  private fun ecdhOpen(packet: ByteArray, privKey: ECPrivateKey, info: String): ByteArray? {
    if (packet.size <= 61 || packet[0] != 0x01.toByte()) return null
    val nonce = packet.copyOfRange(1, 13)
    val ephRaw = packet.copyOfRange(13, 45)
    val enc = packet.copyOfRange(45, packet.size)
    return runCatching {
      val ephPub = ECPublicKey(ensureWire33(ephRaw))
      val shared = privKey.calculateAgreement(ephPub)
      val aesKey = hkdfSha256(shared, ephRaw, info.toByteArray(Charsets.UTF_8), 32)
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(aesKey, "AES"), GCMParameterSpec(128, nonce))
      cipher.doFinal(enc)
    }.getOrNull()
  }

  private fun ensureWire33(raw: ByteArray): ByteArray {
    if (raw.size == 33 && raw[0] == 0x05.toByte()) return raw
    val clean32 = if (raw.size >= 32) raw.copyOfRange(raw.size - 32, raw.size) else raw
    return ByteArray(33).apply {
      this[0] = 0x05
      System.arraycopy(clean32, 0, this, 1, clean32.size)
    }
  }

  private fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
    val prkMac = Mac.getInstance("HmacSHA256").apply {
      init(SecretKeySpec(salt, "HmacSHA256"))
    }
    val prk = prkMac.doFinal(ikm)
    val okm = ByteArrayOutputStream(length)
    var prev = ByteArray(0)
    var counter = 1
    while (okm.size() < length) {
      val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(prk, "HmacSHA256")) }
      mac.update(prev)
      mac.update(info)
      mac.update(counter.toByte())
      prev = mac.doFinal()
      okm.write(prev)
      counter++
    }
    return okm.toByteArray().copyOf(length)
  }

  fun exportStateJson(ownerUid: String = ownerUserId): String = synchronized(lock) {
    ownerUserId = ownerUid
    val root = JSONObject()
    root.put("owner_user_id", ownerUid)
    root.put("reg_id", store.localRegistrationId)
    root.put("identity_key_pair", b64(store.identityKeyPair.serialize()))
    root.put("active_spk_id", activeSignedPreKeyId)
    root.put("active_kyber_id", activeKyberPreKeyId)

    val spkArr = JSONArray()
    store.loadSignedPreKeys().forEach { rec ->
      spkArr.put(JSONObject().put("id", rec.id).put("data", b64(rec.serialize())))
    }
    root.put("spks", spkArr)

    val kpkArr = JSONArray()
    store.loadKyberPreKeys().forEach { rec ->
      kpkArr.put(JSONObject().put("id", rec.id).put("data", b64(rec.serialize())))
    }
    root.put("kpks", kpkArr)

    val pkArr = JSONArray()
    preKeyIds.forEach { id ->
      if (store.containsPreKey(id)) {
        val rec = store.loadPreKey(id)
        pkArr.put(JSONObject().put("id", rec.id).put("data", b64(rec.serialize())))
      }
    }
    root.put("pks", pkArr)

    val sessArr = JSONArray()
    sessionAddresses.forEach { addr ->
      if (store.containsSession(addr)) {
        val rec = store.loadSession(addr)
        sessArr.put(
          JSONObject()
            .put("name", addr.name)
            .put("device_id", addr.deviceId)
            .put("data", b64(rec.serialize())),
        )
      }
    }
    root.put("sessions", sessArr)

    val idArr = JSONArray()
    trustedIdentities.forEach { (key, valB64) ->
      idArr.put(JSONObject().put("key", key).put("data", valB64))
    }
    root.put("identities", idArr)

    val fallbackObj = JSONObject()
    peerFallbackPubKeysB64.forEach { (peerUid, keyB64) ->
      fallbackObj.put(peerUid, keyB64)
    }
    root.put("fallback_keys", fallbackObj)
    root.toString()
  }

  private fun restoreFromJson(raw: String): InMemorySignalProtocolStore? {
    if (raw.isBlank()) return null
    return runCatching {
      val root = JSONObject(raw)
      ownerUserId = root.optString("owner_user_id", ownerUserId)
      val regId = root.getInt("reg_id")
      val idPair = IdentityKeyPair(unb64(root.getString("identity_key_pair")))
      val restored = InMemorySignalProtocolStore(idPair, regId)
      activeSignedPreKeyId = root.optInt("active_spk_id", 1)
      activeKyberPreKeyId = root.optInt("active_kyber_id", 1)

      val spks = root.optJSONArray("spks")
      if (spks != null) {
        for (i in 0 until spks.length()) {
          val obj = spks.getJSONObject(i)
          restored.storeSignedPreKey(obj.getInt("id"), SignedPreKeyRecord(unb64(obj.getString("data"))))
        }
      }
      val kpks = root.optJSONArray("kpks")
      if (kpks != null) {
        for (i in 0 until kpks.length()) {
          val obj = kpks.getJSONObject(i)
          restored.storeKyberPreKey(obj.getInt("id"), KyberPreKeyRecord(unb64(obj.getString("data"))))
        }
      }
      preKeyIds.clear()
      val pks = root.optJSONArray("pks")
      if (pks != null) {
        for (i in 0 until pks.length()) {
          val obj = pks.getJSONObject(i)
          val id = obj.getInt("id")
          restored.storePreKey(id, PreKeyRecord(unb64(obj.getString("data"))))
          preKeyIds.add(id)
        }
      }
      val ids = root.optJSONArray("identities")
      if (ids != null) {
        for (i in 0 until ids.length()) {
          val obj = ids.getJSONObject(i)
          val key = obj.getString("key")
          val dataB64 = obj.getString("data")
          val parts = key.split("::")
          if (parts.size == 2) {
            val addr = SignalProtocolAddress(parts[0], parts[1].toIntOrNull() ?: 1)
            restored.saveIdentity(addr, IdentityKey(ECPublicKey(unb64(dataB64))))
            trustedIdentities[key] = dataB64
          }
        }
      }
      val sess = root.optJSONArray("sessions")
      if (sess != null) {
        for (i in 0 until sess.length()) {
          val obj = sess.getJSONObject(i)
          val addr = SignalProtocolAddress(obj.getString("name"), obj.optInt("device_id", 1))
          restored.storeSession(addr, SessionRecord(unb64(obj.getString("data"))))
          sessionAddresses.add(addr)
        }
      }
      val fbObj = root.optJSONObject("fallback_keys")
      if (fbObj != null) {
        fbObj.keys().forEach { peerUid ->
          val keyB64 = fbObj.optString(peerUid)
          if (peerUid.isNotBlank() && keyB64.isNotBlank()) {
            peerFallbackPubKeysB64[peerUid] = keyB64
          }
        }
      }
      restored
    }.getOrNull()
  }

  private fun addressKey(addr: SignalProtocolAddress): String = "${addr.name}::${addr.deviceId}"

  companion object {
    private const val SELF_SEAL_INFO = "telefam-self-copy-v1"
    private const val ECDH_MSG_INFO = "telefam-ecdh-msg-v1"
    private const val ECDH_SELF_INFO = "telefam-ecdh-self-v1"

    fun zlibCompress(input: ByteArray): ByteArray {
      val deflater = Deflater(Deflater.BEST_COMPRESSION)
      deflater.setInput(input)
      deflater.finish()
      val out = ByteArrayOutputStream(input.size)
      val buf = ByteArray(1024)
      while (!deflater.finished()) {
        val count = deflater.deflate(buf)
        out.write(buf, 0, count)
      }
      deflater.end()
      return out.toByteArray()
    }

    fun zlibDecompress(input: ByteArray): ByteArray {
      val inflater = Inflater()
      inflater.setInput(input)
      val out = ByteArrayOutputStream(input.size * 2)
      val buf = ByteArray(1024)
      while (!inflater.finished()) {
        val count = inflater.inflate(buf)
        if (count == 0) break
        out.write(buf, 0, count)
      }
      inflater.end()
      return out.toByteArray()
    }
  }
}
