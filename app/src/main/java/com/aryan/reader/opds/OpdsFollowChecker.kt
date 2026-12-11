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
import com.aryan.reader.shared.opds.OpdsEntry
import com.aryan.reader.shared.opds.OpdsFollow
import com.aryan.reader.shared.opds.OpdsFollowUpdate
import com.aryan.reader.shared.opds.OpdsFollows
import com.aryan.reader.shared.opds.OpdsAcquisition
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File

/**
 * Looks at followed feeds, records new chapters and (per series) saves them as files.
 *
 * Used by the background worker and by "check now" in the catalog screen.
 */
class OpdsFollowChecker(
    context: Context,
    private val store: OpdsFollowStore = OpdsFollowStore.get(context),
) {
    private val appContext = context.applicationContext
    private val repository = OpdsRepository(appContext)

    /** Checks every followed series. Returns how many new chapters were found in total. */
    suspend fun checkAll(): Int {
        var found = 0
        for (follow in store.follows.value) {
            found += check(follow.id)
        }
        return found
    }

    /** Checks one series (and downloads its new chapters if it is set to). Returns the new chapter count. */
    suspend fun check(followId: String): Int = withContext(Dispatchers.IO) {
        val follow = store.get(followId) ?: return@withContext 0
        val catalog = repository.loadCatalogs().firstOrNull { it.id == follow.catalogId }
        if (catalog == null) {
            // The catalog was deleted: nothing to log in to, so the follow cannot work any more.
            store.remove(follow.id)
            return@withContext 0
        }
        val before = follow.newCount
        val entries = try {
            fetchAllEntries(follow, catalog.username, catalog.password)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Checking followed series failed: %s", follow.title)
            val now = System.currentTimeMillis()
            store.change(follow.id) { OpdsFollows.withError(it, e.message ?: e.javaClass.simpleName, now) }
            return@withContext 0
        }
        val now = System.currentTimeMillis()
        store.change(follow.id) { OpdsFollows.applyCheck(it, entries, now) }
        val updated = store.get(follow.id) ?: return@withContext 0
        if (updated.autoDownload) downloadPending(updated, catalog.username, catalog.password)
        (store.get(follow.id)?.newCount ?: 0) - before
    }

    /** Saves one chapter by hand (the download button in the followed list). */
    suspend fun downloadOne(followId: String, entryId: String): Boolean = withContext(Dispatchers.IO) {
        val follow = store.get(followId) ?: return@withContext false
        val update = follow.updates.firstOrNull { it.entryId == entryId } ?: return@withContext false
        val catalog = repository.loadCatalogs().firstOrNull { it.id == follow.catalogId } ?: return@withContext false
        downloadPending(follow.copy(updates = listOf(update)), catalog.username, catalog.password)
        store.get(followId)?.updates?.firstOrNull { it.entryId == entryId }?.downloaded == true
    }

    /** Saves every chapter of [follow] that is not downloaded yet. A failed one stays pending for the next check. */
    suspend fun downloadPending(follow: OpdsFollow, username: String?, password: String?) {
        val location = repository.loadOpdsDownloadLocation()
        for (update in follow.pendingDownloads) {
            try {
                if (saveUpdate(follow, update, location, username, password)) {
                    store.change(follow.id) { OpdsFollows.markDownloaded(it, update.entryId) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Downloading new chapter failed: %s", update.title)
            }
        }
    }

    private fun saveUpdate(
        follow: OpdsFollow,
        update: OpdsFollowUpdate,
        location: com.aryan.reader.shared.opds.SharedOpdsDownloadLocation?,
        username: String?,
        password: String?,
    ): Boolean {
        val acquisition = OpdsAcquisition(
            url = update.acquisitionUrl ?: return false,
            mimeType = update.acquisitionMimeType.orEmpty(),
        )
        val file = OpdsDownloadFiles.downloadToCache(
            context = appContext,
            repository = repository,
            username = username,
            password = password,
            entryId = update.entryId,
            title = update.title,
            acquisition = acquisition,
        )
        val folder = location?.takeIf { !it.isAppStorage }
        if (folder != null) {
            val savedTo = OpdsDownloadFiles.saveToSyncedFolder(appContext, folder, file, acquisition)
            if (savedTo != null) {
                OpdsDownloadFiles.triggerFolderScan(appContext, folder.folderUriString)
                return true
            }
            // Folder not writable any more: keep the file in the inbox instead of losing the chapter.
        }
        OpdsFollowInbox.put(appContext, follow.id, file)
        return true
    }

    /** All entries of the feed, following "next" links (capped so a broken server cannot loop forever). */
    private suspend fun fetchAllEntries(follow: OpdsFollow, username: String?, password: String?): List<OpdsEntry> {
        val entries = mutableListOf<OpdsEntry>()
        var url: String? = follow.feedUrl
        var pages = 0
        val seenUrls = mutableSetOf<String>()
        while (url != null && pages < MAX_PAGES && seenUrls.add(url)) {
            val result = repository.fetchFeed(url, username, password)
            val feed = result.getOrElse { error ->
                // The first page failing is a failed check; a later page failing still leaves
                // everything seen so far usable (it can only ever report fewer new chapters).
                if (pages == 0) throw error
                Timber.w(error, "Followed series: page %d failed, using what was read", pages + 1)
                return entries
            }
            entries += feed.entries
            url = feed.nextUrl
            pages++
        }
        return entries
    }

    private companion object {
        const val MAX_PAGES = 20
    }
}

/**
 * Chapters that were downloaded in the background but could not go straight into a synced folder.
 * The library picks them up the next time it is open ([takePending]) and imports them like any
 * other downloaded book.
 */
object OpdsFollowInbox {
    private const val DIR = "opds_follow_inbox"
    private const val PREFS = "reader_opds_follow_inbox"
    private const val KEY_HANDED_OVER = "handed_over_paths"

    private fun dir(context: Context) = File(context.filesDir, DIR).apply { mkdirs() }

    fun put(context: Context, followId: String, file: File) {
        val target = File(dir(context), "${followId.hashCode().toUInt().toString(16)}_${file.name}")
        if (!file.renameTo(target)) {
            file.copyTo(target, overwrite = true)
            file.delete()
        }
    }

    /**
     * Files waiting for import. Files handed over by an earlier call are deleted first: the import
     * copies a book into app storage, so by the next time the library opens they are not needed.
     */
    @Synchronized
    fun takePending(context: Context): List<File> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val previous = prefs.getStringSet(KEY_HANDED_OVER, emptySet()).orEmpty()
        previous.forEach { path -> runCatching { File(path).delete() } }
        val pending = dir(context).listFiles()?.filter { it.isFile && it.length() > 0L }.orEmpty()
        prefs.edit().putStringSet(KEY_HANDED_OVER, pending.mapTo(mutableSetOf()) { it.absolutePath }).apply()
        return pending
    }
}
