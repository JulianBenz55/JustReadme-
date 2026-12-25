/*
 * JustReadMe - modifications to Episteme Reader.
 * Copyright (C) 2026 Mulka
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.aryan.reader.cloud

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.math.BigInteger
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/** [code] is MEGA's negative API error number. */
class MegaException(val code: Int) : IOException(
    when (code) {
        ERROR_NOT_FOUND -> "MEGA: wrong email or password, or file not found (-9)"
        ERROR_SESSION -> "MEGA: session expired, please sign in again (-15)"
        ERROR_BLOCKED -> "MEGA: account blocked (-16)"
        ERROR_QUOTA -> "MEGA: storage is full (-17)"
        ERROR_TWO_FACTOR -> "MEGA: two-factor code required (-26)"
        else -> "MEGA error $code"
    },
) {
    companion object {
        const val ERROR_AGAIN = -3
        const val ERROR_NOT_FOUND = -9
        const val ERROR_SESSION = -15
        const val ERROR_BLOCKED = -16
        const val ERROR_QUOTA = -17
        const val ERROR_TWO_FACTOR = -26
    }
}

/** What has to be kept to stay signed in. The password is never part of it. */
class MegaSession(val sessionId: String, val masterKey: ByteArray, val rootHandle: String)

/**
 * The small part of MEGA's client-server protocol that is needed to sign in and to keep one file
 * up to date. All encryption happens here, on the device, as MEGA requires.
 */
class MegaClient(private val apiUrl: String = "https://g.api.mega.co.nz/cs") {
    private var sequence = SecureRandom().nextInt(Int.MAX_VALUE / 2)

    fun login(email: String, password: String, twoFactorCode: String?): MegaSession {
        val user = email.trim().lowercase()
        val prelogin = command(buildJsonObject { put("a", "us0"); put("user", user) }, null).jsonObject
        val passwordKey: ByteArray
        val userHash: String
        if (prelogin.getValue("v").jsonPrimitive.int == 1) {
            passwordKey = MegaCrypto.passwordKeyV1(password)
            userHash = MegaCrypto.userHashV1(user, passwordKey)
        } else {
            val salt = MegaCrypto.decode(prelogin.text("s"))
            val derived = MegaCrypto.pbkdf2Sha512(password.toByteArray(Charsets.UTF_8), salt, 100_000, 32)
            passwordKey = derived.copyOfRange(0, 16)
            userHash = MegaCrypto.encode(derived.copyOfRange(16, 32))
        }
        val reply = command(
            buildJsonObject {
                put("a", "us")
                put("user", user)
                put("uh", userHash)
                if (!twoFactorCode.isNullOrBlank()) put("mfa", twoFactorCode.trim())
            },
            null,
        ).jsonObject
        val masterKey = MegaCrypto.ecb(passwordKey, MegaCrypto.decode(reply.text("k")), encrypt = false)
        val privateKey = MegaCrypto.ecb(masterKey, MegaCrypto.decode(reply.text("privk")), encrypt = false)
        val sessionId = MegaCrypto.sessionId(privateKey, MegaCrypto.decode(reply.text("csid")))

        val tree = command(buildJsonObject { put("a", "f"); put("c", 1) }, sessionId).jsonObject
        val root = tree.getValue("f").jsonArray.map { it.jsonObject }
            .firstOrNull { it.getValue("t").jsonPrimitive.int == 2 }
            ?: throw IOException("MEGA: cloud drive not found")
        return MegaSession(sessionId, masterKey, root.text("h"))
    }

    /**
     * Uploads [file] as [name] into the cloud drive and returns the new file's handle. The file
     * it replaces is removed only after the new one is complete.
     */
    fun upload(session: MegaSession, file: File, name: String, replaces: String?): String {
        val size = file.length()
        require(size > 0) { "Nothing to upload" }
        val target = command(
            buildJsonObject { put("a", "u"); put("s", size); put("ssl", 2) },
            session.sessionId,
        ).jsonObject.text("p")

        val random = ByteArray(24).also { SecureRandom().nextBytes(it) }
        val fileKey = random.copyOfRange(0, 16)
        val nonce = random.copyOfRange(16, 24)
        val encryptor = MegaCrypto.FileEncryptor(fileKey, nonce)
        var completion = ""
        RandomAccessFile(file, "r").use { input ->
            var offset = 0L
            var index = 0
            while (offset < size) {
                val length = minOf(MegaCrypto.chunkSize(index), size - offset).toInt()
                val chunk = ByteArray(length)
                input.readFully(chunk)
                val reply = post("$target/$offset", encryptor.encrypt(chunk), "application/octet-stream")
                    .toString(Charsets.UTF_8)
                reply.toIntOrNull()?.let { if (it < 0) throw MegaException(it) }
                completion = reply
                offset += length
                index++
            }
        }
        if (completion.isEmpty()) throw IOException("MEGA: upload was not confirmed")

        val metaMac = encryptor.metaMac()
        val nodeKey = ByteArray(32)
        for (i in 0 until 8) nodeKey[i] = (fileKey[i].toInt() xor nonce[i].toInt()).toByte()
        for (i in 0 until 8) nodeKey[8 + i] = (fileKey[8 + i].toInt() xor metaMac[i].toInt()).toByte()
        nonce.copyInto(nodeKey, 16)
        metaMac.copyInto(nodeKey, 24)

        val created = command(
            buildJsonObject {
                put("a", "p")
                put("t", session.rootHandle)
                put(
                    "n",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("h", completion)
                                put("t", 0)
                                put("a", MegaCrypto.encode(MegaCrypto.attributes(fileKey, name)))
                                put("k", MegaCrypto.encode(MegaCrypto.ecb(session.masterKey, nodeKey, encrypt = true)))
                            },
                        )
                    },
                )
            },
            session.sessionId,
        ).jsonObject
        val handle = created.getValue("f").jsonArray.first().jsonObject.text("h")

        if (replaces != null) {
            try {
                command(buildJsonObject { put("a", "d"); put("n", replaces) }, session.sessionId)
            } catch (e: MegaException) {
                // Already deleted by the user in MEGA: nothing left to replace.
                if (e.code != MegaException.ERROR_NOT_FOUND) throw e
            }
        }
        return handle
    }

    fun logout(session: MegaSession) {
        command(buildJsonObject { put("a", "sml") }, session.sessionId)
    }

    private fun JsonObject.text(key: String): String =
        this[key]?.jsonPrimitive?.content ?: throw IOException("MEGA: unexpected reply (missing $key)")

    private fun command(payload: JsonObject, sessionId: String?): JsonElement {
        val id = sequence++
        val url = apiUrl + "?id=$id" + (sessionId?.let { "&sid=$it" } ?: "")
        val body = JsonArray(listOf(payload)).toString().toByteArray(Charsets.UTF_8)
        var attempt = 0
        while (true) {
            val reply = Json.parseToJsonElement(post(url, body, "application/json").toString(Charsets.UTF_8))
            val result = if (reply is JsonArray) reply.first() else reply
            val error = (result as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull?.takeIf { it < 0 }
                ?: return result
            if (error != MegaException.ERROR_AGAIN || ++attempt > 5) throw MegaException(error)
            Thread.sleep(500L shl attempt)
        }
    }

    /** MEGA may answer with 402 and a proof-of-work puzzle that has to be solved before it accepts a request. */
    private fun post(url: String, body: ByteArray, contentType: String): ByteArray {
        var proof: String? = null
        repeat(4) {
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.connectTimeout = 30_000
                connection.readTimeout = 120_000
                connection.setRequestProperty("Content-Type", contentType)
                proof?.let { connection.setRequestProperty("X-Hashcash", it) }
                connection.setFixedLengthStreamingMode(body.size)
                connection.outputStream.use { it.write(body) }
                val status = connection.responseCode
                if (status == 200) return connection.inputStream.use { it.readBytes() }
                val challenge = connection.getHeaderField("X-Hashcash")
                if (status != 402 || challenge == null) throw IOException("MEGA: server answered $status")
                proof = MegaCrypto.solveHashcash(challenge)
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("MEGA: proof of work was not accepted")
    }
}

internal object MegaCrypto {
    fun encode(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    fun decode(text: String): ByteArray = Base64.getUrlDecoder().decode(text.trimEnd('='))

    private fun aes(mode: String, key: ByteArray, opMode: Int, iv: ByteArray? = null): Cipher {
        val cipher = Cipher.getInstance(mode)
        val spec = SecretKeySpec(key, "AES")
        if (iv == null) cipher.init(opMode, spec) else cipher.init(opMode, spec, IvParameterSpec(iv))
        return cipher
    }

    fun ecb(key: ByteArray, data: ByteArray, encrypt: Boolean): ByteArray =
        aes("AES/ECB/NoPadding", key, if (encrypt) Cipher.ENCRYPT_MODE else Cipher.DECRYPT_MODE).doFinal(data)

    /** Written out because Android's built-in PBKDF2-SHA512 factory is not available on every version. */
    fun pbkdf2Sha512(password: ByteArray, salt: ByteArray, iterations: Int, length: Int): ByteArray {
        require(length <= 64)
        val mac = Mac.getInstance("HmacSHA512")
        mac.init(SecretKeySpec(password, "HmacSHA512"))
        var block = mac.doFinal(salt + byteArrayOf(0, 0, 0, 1))
        val result = block.copyOf()
        repeat(iterations - 1) {
            block = mac.doFinal(block)
            for (i in result.indices) result[i] = (result[i].toInt() xor block[i].toInt()).toByte()
        }
        return result.copyOf(length)
    }

    /** Key derivation of accounts that were never upgraded to the salted scheme. */
    fun passwordKeyV1(password: String): ByteArray {
        val bytes = password.toByteArray(Charsets.UTF_8)
        val padded = bytes.copyOf((bytes.size + 3) / 4 * 4)
        val ciphers = (padded.indices step 16).map { start ->
            val key = ByteArray(16)
            padded.copyInto(key, 0, start, minOf(start + 16, padded.size))
            aes("AES/ECB/NoPadding", key, Cipher.ENCRYPT_MODE)
        }
        var result = byteArrayOf(
            0x93.toByte(), 0xC4.toByte(), 0x67, 0xE3.toByte(), 0x7D, 0xB0.toByte(), 0xC7.toByte(), 0xA4.toByte(),
            0xD1.toByte(), 0xBE.toByte(), 0x3F, 0x81.toByte(), 0x01, 0x52, 0xCB.toByte(), 0x56,
        )
        repeat(65_536) { for (cipher in ciphers) result = cipher.doFinal(result) }
        return result
    }

    fun userHashV1(email: String, passwordKey: ByteArray): String {
        val bytes = email.toByteArray(Charsets.UTF_8)
        val hash = ByteArray(16)
        for (i in bytes.indices) hash[i % 16] = (hash[i % 16].toInt() xor bytes[i].toInt()).toByte()
        val cipher = aes("AES/ECB/NoPadding", passwordKey, Cipher.ENCRYPT_MODE)
        var value = hash
        repeat(16_384) { value = cipher.doFinal(value) }
        return encode(value.copyOfRange(0, 4) + value.copyOfRange(8, 12))
    }

    /** RSA with the account's private key, given as the numbers p, q, d, u one after the other. */
    fun sessionId(privateKey: ByteArray, encrypted: ByteArray): String {
        var position = 0
        fun number(source: ByteArray): BigInteger {
            val bits = ((source[position].toInt() and 0xFF) shl 8) or (source[position + 1].toInt() and 0xFF)
            val end = position + 2 + (bits + 7) / 8
            val value = BigInteger(1, source.copyOfRange(position + 2, end))
            position = end
            return value
        }
        val p = number(privateKey)
        val q = number(privateKey)
        val d = number(privateKey)
        position = 0
        val message = number(encrypted).modPow(d, p * q).toByteArray()
        val start = if (message.size > 1 && message[0].toInt() == 0) 1 else 0
        return encode(message.copyOfRange(start, start + 43))
    }

    /** MEGA's chunk layout: 128 KiB, 256 KiB, ... up to 1 MiB, then 1 MiB each. */
    fun chunkSize(index: Int): Long = minOf(index + 1, 8) * 131_072L

    /** AES-CTR over the file plus MEGA's integrity code. Feed the chunks in order. */
    class FileEncryptor(private val key: ByteArray, private val nonce: ByteArray) {
        private val ctr = aes("AES/CTR/NoPadding", key, Cipher.ENCRYPT_MODE, nonce + ByteArray(8))
        private val fileMacCipher = aes("AES/ECB/NoPadding", key, Cipher.ENCRYPT_MODE)
        private var fileMac = ByteArray(16)

        fun encrypt(chunk: ByteArray): ByteArray {
            val padded = chunk.copyOf((chunk.size + 15) / 16 * 16)
            val cbc = aes("AES/CBC/NoPadding", key, Cipher.ENCRYPT_MODE, nonce + nonce).doFinal(padded)
            val chunkMac = cbc.copyOfRange(cbc.size - 16, cbc.size)
            for (i in 0 until 16) fileMac[i] = (fileMac[i].toInt() xor chunkMac[i].toInt()).toByte()
            fileMac = fileMacCipher.doFinal(fileMac)
            return ctr.update(chunk) ?: ByteArray(0)
        }

        fun metaMac(): ByteArray = ByteArray(8) { i ->
            val word = if (i < 4) 0 else 8
            (fileMac[word + i % 4].toInt() xor fileMac[word + 4 + i % 4].toInt()).toByte()
        }
    }

    fun attributes(fileKey: ByteArray, name: String): ByteArray {
        val plain = ("MEGA" + buildJsonObject { put("n", name) }.toString()).toByteArray(Charsets.UTF_8)
        return aes("AES/CBC/NoPadding", fileKey, Cipher.ENCRYPT_MODE, ByteArray(16))
            .doFinal(plain.copyOf((plain.size + 15) / 16 * 16))
    }

    /** Challenge "1:easiness:time:token", answer "1:token:prefix". */
    fun solveHashcash(challenge: String, timeoutMillis: Long = 100_000): String {
        val parts = challenge.split(':')
        if (parts.size != 4 || parts[0] != "1") throw IOException("MEGA: unknown proof of work")
        val easiness = parts[1].trim().toInt()
        val tokenText = parts[3].trim()
        val token = decode(tokenText)
        if (token.size != 48 || easiness !in 0..255) throw IOException("MEGA: unknown proof of work")
        val threshold = (((easiness and 63) shl 1) + 1).toLong() shl ((easiness shr 6) * 7 + 3)

        val buffer = ByteArray(4 + 262_144 * 48)
        for (i in 0 until 262_144) token.copyInto(buffer, 4 + i * 48)
        val digest = MessageDigest.getInstance("SHA-256")
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < deadline) {
            digest.update(buffer)
            val hash = digest.digest()
            var head = 0L
            for (i in 0 until 4) head = (head shl 8) or (hash[i].toLong() and 0xFF)
            if (head <= threshold) return "1:$tokenText:${encode(buffer.copyOfRange(0, 4))}"
            var i = 0
            while (i < 4 && ++buffer[i] == 0.toByte()) i++
        }
        throw IOException("MEGA: proof of work took too long")
    }
}
