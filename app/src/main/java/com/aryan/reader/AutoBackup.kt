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
package com.aryan.reader

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.aryan.reader.cloud.CloudAccounts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException

/**
 * Keeps a backup up to date: in one file chosen through the system file picker and/or in the
 * signed-in cloud accounts. It is rewritten shortly after the app is left. Book files are left
 * out, otherwise every exit would upload the whole library again.
 */
object AutoBackup {
    private const val PREFS = "auto_backup"
    private const val KEY_URI = "uri"
    private const val KEY_LAST_SUCCESS = "last_success"
    private const val KEY_LAST_ERROR = "last_error"
    private const val WORK_NAME = "auto_backup"
    private const val CLOUD_WORK_NAME = "auto_backup_cloud"
    private val writeLock = Mutex()

    internal fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun target(context: Context): Uri? = prefs(context).getString(KEY_URI, null)?.let(Uri::parse)
    fun lastSuccess(context: Context): Long = prefs(context).getLong(KEY_LAST_SUCCESS, 0L)
    fun lastError(context: Context): String? = prefs(context).getString(KEY_LAST_ERROR, null)

    /** Throws [SecurityException] when the provider does not grant lasting access. */
    fun enable(context: Context, uri: Uri) {
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        prefs(context).edit().clear().putString(KEY_URI, uri.toString()).apply()
    }

    fun disable(context: Context) {
        target(context)?.let { uri ->
            runCatching {
                context.contentResolver.releasePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
        }
        prefs(context).edit().clear().apply()
        if (!CloudAccounts.anyConnected(context)) SafeWorkManager.getOrNull(context)?.cancelUniqueWork(WORK_NAME)
    }

    /** Builds the zip privately first, so a failed export never truncates the existing backup. */
    suspend fun runNow(context: Context, local: Boolean = true, cloud: Boolean = true): Boolean = withContext(Dispatchers.IO) {
        writeLock.withLock {
            val uri = target(context)?.takeIf { local }
            if (uri == null && !CloudAccounts.anyConnected(context)) return@withLock true
            val temp = File(context.cacheDir, "auto_backup.zip")
            try {
                BackupManager.export(context, Uri.fromFile(temp), includeBooks = false)
                val failures = mutableListOf<String>()
                if (uri != null) {
                    // One unreachable destination must not keep the others from being updated.
                    try {
                        val output = context.contentResolver.openOutputStream(uri, "wt")
                            ?: throw IOException("Cannot write to the chosen file")
                        output.use { out -> temp.inputStream().use { it.copyTo(out) } }
                    } catch (e: Exception) {
                        failures += e.message ?: e.javaClass.simpleName
                    }
                }
                if (cloud) failures += CloudAccounts.uploadAll(context, temp)
                if (failures.isNotEmpty()) throw IOException(failures.joinToString("\n"))
                // Ein rein lokaler Lauf darf einen offenen Cloud-Fehler nicht wegwischen.
                if (cloud || !CloudAccounts.anyConnected(context)) {
                    prefs(context).edit().putLong(KEY_LAST_SUCCESS, System.currentTimeMillis()).remove(KEY_LAST_ERROR).apply()
                }
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Automatic backup failed")
                prefs(context).edit().putString(KEY_LAST_ERROR, e.message ?: e.javaClass.simpleName).apply()
                false
            } finally {
                temp.delete()
            }
        }
    }

    /** Cloud-Upload so bald wie möglich, aber erst wenn das Netz wirklich da ist. */
    fun uploadSoon(context: Context) = enqueueCloud(context, delaySeconds = 0)

    private fun enqueueCloud(context: Context, delaySeconds: Long) {
        val request = OneTimeWorkRequestBuilder<AutoBackupWorker>()
            .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
            .setInputData(workDataOf("local" to false))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        SafeWorkManager.enqueueUniqueWork(context, CLOUD_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    private fun schedule(context: Context) {
        // Short delay: rotating the screen or a quick app switch replaces the pending run.
        if (target(context) != null) {
            val request = OneTimeWorkRequestBuilder<AutoBackupWorker>()
                .setInitialDelay(30, TimeUnit.SECONDS)
                .setInputData(workDataOf("cloud" to false))
                .build()
            SafeWorkManager.enqueueUniqueWork(context, WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        }
        if (CloudAccounts.anyConnected(context)) enqueueCloud(context, delaySeconds = 30)
    }

    fun install(app: Application) {
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            private var started = 0
            override fun onActivityStarted(activity: Activity) {
                // Im Vordergrund sperrt Android das Netz nicht: fehlgeschlagene Uploads jetzt nachholen.
                if (started++ == 0 && lastError(app) != null && CloudAccounts.anyConnected(app)) uploadSoon(app)
            }
            override fun onActivityStopped(activity: Activity) {
                started = (started - 1).coerceAtLeast(0)
                if (started == 0) schedule(app)
            }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }
}

class AutoBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = when {
        AutoBackup.runNow(
            applicationContext,
            local = inputData.getBoolean("local", true),
            cloud = inputData.getBoolean("cloud", true),
        ) -> Result.success()
        runAttemptCount < 8 -> Result.retry()
        else -> Result.failure()
    }
}
