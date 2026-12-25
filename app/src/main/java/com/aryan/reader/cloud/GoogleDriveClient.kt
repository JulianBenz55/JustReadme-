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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** The stored sign-in is no longer valid and the user has to connect again. */
class DriveSignInExpiredException : IOException("Google Drive: please sign in again")

/**
 * OAuth with PKCE in the browser plus the few Drive calls needed to keep one file up to date.
 * The `drive.file` scope only reaches files this app created itself.
 */
class GoogleDriveClient(private val clientId: String) {
    class Tokens(val accessToken: String, val refreshToken: String)

    /** Google's redirect form for Android clients with the custom URI scheme enabled. */
    val redirectUri: String = "${redirectScheme(clientId)}:/oauth2redirect"

    fun authorizationUrl(verifier: String, state: String): String {
        val challenge = base64(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))
        return "https://accounts.google.com/o/oauth2/v2/auth?" + form(
            "client_id" to clientId,
            "redirect_uri" to redirectUri,
            "response_type" to "code",
            "scope" to "https://www.googleapis.com/auth/drive.file",
            "code_challenge" to challenge,
            "code_challenge_method" to "S256",
            "state" to state,
        )
    }

    fun exchangeCode(code: String, verifier: String): Tokens {
        val reply = token(
            "client_id" to clientId,
            "code" to code,
            "code_verifier" to verifier,
            "grant_type" to "authorization_code",
            "redirect_uri" to redirectUri,
        )
        val refresh = reply["refresh_token"]?.jsonPrimitive?.content
            ?: throw IOException("Google Drive: no lasting sign-in received")
        return Tokens(reply.getValue("access_token").jsonPrimitive.content, refresh)
    }

    fun accessToken(refreshToken: String): String = token(
        "client_id" to clientId,
        "refresh_token" to refreshToken,
        "grant_type" to "refresh_token",
    ).getValue("access_token").jsonPrimitive.content

    /** Overwrites the file [fileId], or creates it when there is none (any more). Returns its id. */
    fun upload(accessToken: String, file: File, name: String, fileId: String?): String {
        val start = open(
            "https://www.googleapis.com/upload/drive/v3/files" +
                (fileId?.let { "/$it" } ?: "") + "?uploadType=resumable&fields=id,trashed",
            accessToken,
            "POST",
        )
        val location: String
        try {
            // HttpURLConnection has no PATCH; Google accepts the override header instead.
            if (fileId != null) start.setRequestProperty("X-HTTP-Method-Override", "PATCH")
            start.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            start.setRequestProperty("X-Upload-Content-Type", "application/zip")
            val metadata = buildJsonObject { if (fileId == null) put("name", name) }.toString().toByteArray(Charsets.UTF_8)
            start.doOutput = true
            start.outputStream.use { it.write(metadata) }
            if (start.responseCode == 404 && fileId != null) return upload(accessToken, file, name, null)
            if (start.responseCode != 200) throw failure(start)
            location = start.getHeaderField("Location") ?: throw IOException("Google Drive: no upload address")
        } finally {
            start.disconnect()
        }

        val send = open(location, accessToken, "PUT")
        try {
            send.doOutput = true
            send.setFixedLengthStreamingMode(file.length())
            send.setRequestProperty("Content-Type", "application/zip")
            send.outputStream.use { out -> file.inputStream().use { it.copyTo(out) } }
            if (send.responseCode !in 200..201) throw failure(send)
            val reply = Json.parseToJsonElement(send.inputStream.bufferedReader().use { it.readText() }).jsonObject
            // A backup the user moved to the bin would be updated there and silently expire.
            if (fileId != null && reply["trashed"]?.jsonPrimitive?.content == "true") {
                return upload(accessToken, file, name, null)
            }
            return reply.getValue("id").jsonPrimitive.content
        } finally {
            send.disconnect()
        }
    }

    fun revoke(refreshToken: String) {
        val connection = URL("https://oauth2.googleapis.com/revoke").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            connection.outputStream.use { it.write(form("token" to refreshToken).toByteArray()) }
            connection.responseCode
        } finally {
            connection.disconnect()
        }
    }

    private fun open(url: String, accessToken: String, method: String): HttpURLConnection {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = 30_000
        connection.readTimeout = 120_000
        connection.setRequestProperty("Authorization", "Bearer $accessToken")
        return connection
    }

    private fun failure(connection: HttpURLConnection): IOException {
        val status = connection.responseCode
        if (status == 401) return DriveSignInExpiredException()
        val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty().take(300)
        return IOException("Google Drive: server answered $status $detail")
    }

    private fun token(vararg fields: Pair<String, String>): JsonObject {
        val connection = URL("https://oauth2.googleapis.com/token").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.connectTimeout = 30_000
            connection.readTimeout = 60_000
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            connection.outputStream.use { it.write(form(*fields).toByteArray()) }
            if (connection.responseCode != 200) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if ("invalid_grant" in detail) throw DriveSignInExpiredException()
                throw IOException("Google Drive: sign-in failed (${connection.responseCode}) ${detail.take(300)}")
            }
            return Json.parseToJsonElement(connection.inputStream.bufferedReader().use { it.readText() }).jsonObject
        } finally {
            connection.disconnect()
        }
    }

    private fun form(vararg fields: Pair<String, String>) =
        fields.joinToString("&") { (key, value) -> "$key=" + URLEncoder.encode(value, "UTF-8") }

    companion object {
        fun redirectScheme(clientId: String) =
            "com.googleusercontent.apps." + clientId.removeSuffix(".apps.googleusercontent.com")

        fun randomToken(): String = base64(ByteArray(48).also { SecureRandom().nextBytes(it) })

        private fun base64(bytes: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }
}
