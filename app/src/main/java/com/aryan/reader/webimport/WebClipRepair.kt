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
package com.aryan.reader.webimport

import android.content.Context
import android.net.Uri
import com.aryan.reader.BookImporter
import com.aryan.reader.data.AndroidBackupRestoreCoordinator
import com.aryan.reader.data.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File

/**
 * Heals library rows whose app-private book file cannot be found any more ("open failed: ENOENT").
 *
 * A row stores the absolute path of its file. That path stops matching when the file was lost, when a
 * backup without book files was restored, or when the same file sits in the book folder under the same
 * name but the stored prefix differs. Repair works in two steps and never touches files outside the
 * app's own `books` folder:
 *  1. the same file name in the current `books` folder -> just point the row there;
 *  2. a durable web clip ([WebClipStore]) with the book's id -> copy it back into `books`.
 */
internal object WebClipRepair {
    private const val TAG = "WebClipRepair"

    /** Returns the repaired URI, or null when the file is fine or cannot be recovered. */
    suspend fun repairIfMissing(context: Context, bookId: String, uri: Uri): Uri? = withContext(Dispatchers.IO) {
        if (uri.scheme?.lowercase() != "file") return@withContext null
        if (!AndroidBackupRestoreCoordinator.isMissingExcludedPrivateFile(context.filesDir, uri.toString())) {
            return@withContext null
        }
        repair(context, bookId, uri.toString())
    }

    /** Repairs every row of the library that points at a missing private file. Returns how many were fixed. */
    suspend fun repairAll(context: Context): Int = withContext(Dispatchers.IO) {
        val dao = AppDatabase.getDatabase(context).recentFileDao()
        var repaired = 0
        dao.getAllFiles().filterNot { it.isDeleted }.forEach { entity ->
            if (!AndroidBackupRestoreCoordinator.isMissingExcludedPrivateFile(context.filesDir, entity.uriString)) return@forEach
            if (repair(context, entity.bookId, entity.uriString.orEmpty()) != null) repaired++
        }
        if (repaired > 0) Timber.tag(TAG).i("Repaired $repaired library file(s)")
        repaired
    }

    private suspend fun repair(context: Context, bookId: String, uriString: String): Uri? {
        val dao = AppDatabase.getDatabase(context).recentFileDao()
        val now = System.currentTimeMillis()

        // 1. Same file name in this install's book folder (stored path points at a different prefix).
        val name = runCatching { File(Uri.parse(uriString).path.orEmpty()).name }.getOrNull().orEmpty()
        if (name.isNotBlank()) {
            val local = File(File(context.filesDir, "books"), name)
            if (local.isFile && local.length() > 0L) {
                val fixed = Uri.fromFile(local)
                dao.updateBookUri(bookId, fixed.toString(), now)
                return fixed
            }
        }

        // 2. A durable clip of this book.
        val restored = WebClipStore.restoreIntoBooks(context, bookId, BookImporter(context)::createBookFile) ?: return null
        val fixed = Uri.fromFile(restored)
        dao.updateBookUri(bookId, fixed.toString(), now)
        return fixed
    }
}
