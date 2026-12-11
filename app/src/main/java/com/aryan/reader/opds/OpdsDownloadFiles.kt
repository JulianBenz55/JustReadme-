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
package com.aryan.reader.opds

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.work.BackoffPolicy
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import com.aryan.reader.FolderSyncWorker
import com.aryan.reader.SafeWorkManager
import com.aryan.reader.shared.opds.OpdsAcquisition
import com.aryan.reader.shared.opds.SharedOpdsDownloadLocation
import com.aryan.reader.shared.opds.SharedOpdsDownloadNamer
import okhttp3.Request
import java.io.File

/**
 * Where a downloaded OPDS book ends up. Shared by the catalog screen (a tap on "download") and the
 * background check of followed series, so both put files in the same place.
 */
internal object OpdsDownloadFiles {
    /** Copies [source] into the synced folder. Returns the folder's display name, or null on failure. */
    fun saveToSyncedFolder(
        context: Context,
        location: SharedOpdsDownloadLocation,
        source: File,
        acquisition: OpdsAcquisition,
    ): String? {
        val folderUriString = location.folderUriString ?: return null
        return runCatching {
            val folderUri = Uri.parse(folderUriString)
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    folderUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }.getOrThrow()
            val tree = DocumentFile.fromTreeUri(context, folderUri) ?: return null
            if (!tree.isDirectory) return null
            val uniqueName = uniqueFolderFileName(tree, source.name)
            val mimeType = acquisition.mimeType.takeIf { it.isNotBlank() } ?: "application/octet-stream"
            val created = tree.createFile(mimeType, uniqueName) ?: return null
            context.contentResolver.openOutputStream(created.uri)?.use { output ->
                source.inputStream().use { input -> input.copyTo(output) }
            } ?: return null
            source.delete()
            location.folderName?.takeIf { it.isNotBlank() } ?: tree.name.orEmpty()
        }.getOrNull()
    }

    fun uniqueFolderFileName(tree: DocumentFile, preferredName: String): String {
        var candidate = preferredName
        var suffix = 1
        val stem = preferredName.substringBeforeLast('.', preferredName)
        val extension = preferredName.substringAfterLast('.', missingDelimiterValue = "").takeIf { it.isNotBlank() }
        while (tree.findFile(candidate) != null) {
            candidate = if (extension == null) "${stem}_$suffix" else "${stem}_$suffix.$extension"
            suffix++
        }
        return candidate
    }

    /** Asks the folder sync to index [folderUriString] so a file saved there shows up in the library. */
    fun triggerFolderScan(context: Context, folderUriString: String?) {
        if (folderUriString.isNullOrBlank()) return
        val data = Data.Builder()
            .putBoolean(FolderSyncWorker.KEY_METADATA_ONLY, false)
            .putString(FolderSyncWorker.KEY_TARGET_FOLDER_URI, folderUriString)
            .build()
        val request = OneTimeWorkRequestBuilder<FolderSyncWorker>()
            .setInputData(data)
            // Retry timing only; local indexing is offline-capable so no constraints.
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                30L,
                java.util.concurrent.TimeUnit.SECONDS
            )
            .build()
        SafeWorkManager.enqueueUniqueWork(
            context,
            FolderSyncWorker.WORK_NAME_ONETIME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    /** Streams one acquisition to a temp file in the cache and returns it. Throws on HTTP errors. */
    fun downloadToCache(
        context: Context,
        repository: OpdsRepository,
        username: String?,
        password: String?,
        entryId: String,
        title: String,
        acquisition: OpdsAcquisition,
    ): File {
        val client = repository.getAuthenticatedClient(username, password)
        val request = Request.Builder().url(acquisition.url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw java.io.IOException("HTTP ${response.code}: ${response.message}")
            val body = response.body ?: throw java.io.IOException("Empty response")
            val extension = SharedOpdsDownloadNamer.resolveExtension(
                acquisition = acquisition,
                contentDisposition = response.header("Content-Disposition"),
                urlPathSegment = Uri.parse(acquisition.url).lastPathSegment,
            )
            val directory = File(
                context.cacheDir,
                "opds_downloads/${entryId.hashCode().toUInt().toString(16)}",
            ).apply { mkdirs() }
            val target = File(directory, SharedOpdsDownloadNamer.cleanFileName(title, extension))
            body.byteStream().use { input -> target.outputStream().use { output -> input.copyTo(output) } }
            return target
        }
    }
}
