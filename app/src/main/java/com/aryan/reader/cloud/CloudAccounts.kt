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

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.aryan.reader.BuildConfig
import com.aryan.reader.R
import java.io.File
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** The signed-in cloud accounts. Secrets are encrypted with a key that never leaves this device. */
object CloudAccounts {
    /** Kept out of backup files, see BackupManager. */
    const val PREFS = "cloud_accounts"
    const val BACKUP_NAME = "vellum-auto-backup.zip"

    private const val MEGA_EMAIL = "mega_email"
    private const val MEGA_SESSION = "mega_session"
    private const val MEGA_FILE = "mega_file"
    private const val DRIVE_TOKEN = "drive_token"
    private const val DRIVE_FILE = "drive_file"
    private const val DRIVE_VERIFIER = "drive_verifier"
    private const val DRIVE_STATE = "drive_state"

    fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun megaEmail(context: Context): String? = prefs(context).getString(MEGA_EMAIL, null)
    fun driveConnected(context: Context) = prefs(context).contains(DRIVE_TOKEN)
    fun anyConnected(context: Context) = megaEmail(context) != null || driveConnected(context)

    /** False when the APK was built without a Google client ID. */
    val driveAvailable: Boolean get() = BuildConfig.GOOGLE_DRIVE_CLIENT_ID.isNotEmpty()

    private fun driveClient() = GoogleDriveClient(BuildConfig.GOOGLE_DRIVE_CLIENT_ID)

    /** Blocking; call on a background thread. */
    fun connectMega(context: Context, email: String, password: String, twoFactorCode: String) {
        val session = MegaClient().login(email, password, twoFactorCode)
        val secret = listOf(session.sessionId, MegaCrypto.encode(session.masterKey), session.rootHandle)
            .joinToString("\n")
        prefs(context).edit()
            .putString(MEGA_EMAIL, email.trim())
            .putString(MEGA_SESSION, seal(secret))
            .remove(MEGA_FILE)
            .apply()
    }

    private fun megaSession(context: Context): MegaSession? {
        val sealed = prefs(context).getString(MEGA_SESSION, null) ?: return null
        val (sessionId, key, root) = open(sealed).split("\n")
        return MegaSession(sessionId, MegaCrypto.decode(key), root)
    }

    fun disconnectMega(context: Context) {
        val session = runCatching { megaSession(context) }.getOrNull()
        prefs(context).edit().remove(MEGA_EMAIL).remove(MEGA_SESSION).remove(MEGA_FILE).apply()
        // Ending the session on the server is a courtesy; being offline must not block signing out.
        if (session != null) Thread { runCatching { MegaClient().logout(session) } }.start()
    }

    fun startDriveSignIn(context: Context) {
        val verifier = GoogleDriveClient.randomToken()
        val state = GoogleDriveClient.randomToken()
        prefs(context).edit().putString(DRIVE_VERIFIER, verifier).putString(DRIVE_STATE, state).apply()
        val url = driveClient().authorizationUrl(verifier, state)
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Blocking. Returns false for a redirect that does not belong to a sign-in started here. */
    fun finishDriveSignIn(context: Context, redirect: Uri): Boolean {
        val prefs = prefs(context)
        val verifier = prefs.getString(DRIVE_VERIFIER, null) ?: return false
        if (redirect.getQueryParameter("state") != prefs.getString(DRIVE_STATE, null)) return false
        val code = redirect.getQueryParameter("code") ?: return false
        val tokens = driveClient().exchangeCode(code, verifier)
        prefs.edit()
            .putString(DRIVE_TOKEN, seal(tokens.refreshToken))
            .remove(DRIVE_VERIFIER)
            .remove(DRIVE_STATE)
            .apply()
        return true
    }

    fun disconnectDrive(context: Context) {
        val token = runCatching { prefs(context).getString(DRIVE_TOKEN, null)?.let(::open) }.getOrNull()
        // The file id stays: signing in again keeps updating the same file.
        prefs(context).edit().remove(DRIVE_TOKEN).apply()
        if (token != null) Thread { runCatching { driveClient().revoke(token) } }.start()
    }

    /** Blocking. Uploads to every connected account and returns one message per failure. */
    fun uploadAll(context: Context, backup: File): List<String> {
        val failures = mutableListOf<String>()
        fun attempt(service: String, upload: () -> Unit) {
            // Kurze Netz- und DNS-Aussetzer überbrücken, bevor der Lauf als fehlgeschlagen gilt.
            for (tryNumber in 1..3) {
                try {
                    upload()
                    return
                } catch (e: Exception) {
                    val offline = e is UnknownHostException || e is ConnectException || e is SocketTimeoutException
                    if (offline && tryNumber < 3) {
                        Thread.sleep(3_000L * tryNumber)
                        continue
                    }
                    failures += if (offline) context.getString(R.string.backup_error_unreachable, service)
                    else e.message ?: e.javaClass.simpleName
                    return
                }
            }
        }
        if (megaEmail(context) != null) attempt("MEGA") {
            val session = megaSession(context) ?: return@attempt
            val handle = MegaClient().upload(session, backup, BACKUP_NAME, prefs(context).getString(MEGA_FILE, null))
            prefs(context).edit().putString(MEGA_FILE, handle).apply()
        }
        if (driveConnected(context)) attempt("Google Drive") {
            val refresh = open(prefs(context).getString(DRIVE_TOKEN, null) ?: return@attempt)
            val client = driveClient()
            val id = client.upload(client.accessToken(refresh), backup, BACKUP_NAME, prefs(context).getString(DRIVE_FILE, null))
            prefs(context).edit().putString(DRIVE_FILE, id).apply()
        }
        return failures
    }

    private const val KEY_ALIAS = "vellum_cloud_accounts"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }

    private fun seal(text: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        return Base64.encodeToString(cipher.iv + cipher.doFinal(text.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }

    private fun open(sealed: String): String {
        val bytes = Base64.decode(sealed, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, 12))
        return cipher.doFinal(bytes, 12, bytes.size - 12).toString(Charsets.UTF_8)
    }
}
