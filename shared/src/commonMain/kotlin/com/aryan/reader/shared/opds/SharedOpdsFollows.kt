package com.aryan.reader.shared.opds

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * A new book / chapter that showed up in a followed feed. It stays in the list until the user
 * dismisses it, so the start page keeps showing it across app launches.
 */
data class OpdsFollowUpdate(
    val entryId: String,
    val title: String,
    val coverUrl: String? = null,
    val acquisitionUrl: String? = null,
    val acquisitionMimeType: String? = null,
    val foundAt: Long = 0L,
    /** True once the file was saved (automatic download or by hand). */
    val downloaded: Boolean = false,
) {
    val isDownloadable: Boolean get() = !acquisitionUrl.isNullOrBlank()
}

/**
 * A followed OPDS feed, e.g. one series on a Komga or Kavita server. The feed is checked in the
 * background; every acquisition entry that was not in [knownEntryIds] becomes an [OpdsFollowUpdate].
 */
data class OpdsFollow(
    val id: String,
    val catalogId: String,
    val title: String,
    val feedUrl: String,
    val coverUrl: String? = null,
    /** Show new chapters of this series in the "New chapters" row on the start page. */
    val showOnHome: Boolean = true,
    /** Save new chapters as files without asking. */
    val autoDownload: Boolean = false,
    val knownEntryIds: Set<String> = emptySet(),
    val updates: List<OpdsFollowUpdate> = emptyList(),
    val lastCheckedAt: Long = 0L,
    val lastError: String? = null,
) {
    /** True until the first successful check has recorded what the series already contains. */
    val needsBaseline: Boolean get() = lastCheckedAt == 0L
    val newCount: Int get() = updates.size
    val pendingDownloads: List<OpdsFollowUpdate> get() = updates.filter { !it.downloaded && it.isDownloadable }
}

object OpdsFollows {
    /** A feed is followed per catalog: the same URL on two servers is two different series. */
    fun idFor(catalogId: String, feedUrl: String): String = "$catalogId|${feedUrl.trim()}"

    /** Updates kept per series; older ones fall off so the stored list stays small. */
    const val MAX_UPDATES_PER_FOLLOW = 50

    /** Only feeds that list books can have new chapters (navigation-only feeds cannot). */
    fun canFollow(feed: OpdsFeed?): Boolean = feed?.entries?.any { it.isAcquisition } == true

    /**
     * A follow that has not looked at the feed yet. The feed on screen may only be its first page,
     * so what "already exists" is decided by the first full check ([applyCheck]), not here.
     */
    fun pending(catalogId: String, title: String, feedUrl: String, coverUrl: String?): OpdsFollow =
        OpdsFollow(
            id = idFor(catalogId, feedUrl),
            catalogId = catalogId,
            title = title,
            feedUrl = feedUrl.trim(),
            coverUrl = coverUrl,
        )

    /**
     * Starts following with the complete [entries] of the feed. Everything in it counts as already
     * known: the user only wants to hear about chapters that appear from here on.
     */
    fun start(
        catalogId: String,
        title: String,
        feedUrl: String,
        coverUrl: String?,
        entries: List<OpdsEntry>,
        now: Long,
    ): OpdsFollow = applyCheck(pending(catalogId, title, feedUrl, coverUrl), entries, now)

    /**
     * Compares the feed with what is known and records anything new. An empty [entries] list never
     * erases knowledge: a server that answers with an empty page must not turn the whole series into
     * "new" on the next successful check.
     */
    fun applyCheck(follow: OpdsFollow, entries: List<OpdsEntry>, now: Long): OpdsFollow {
        val acquisitions = entries.filter { it.isAcquisition }
        if (follow.needsBaseline) {
            // First look: all of it is "already there". Without any book the baseline would make the
            // whole series look new at the next check, so it waits for a feed that has some.
            if (acquisitions.isEmpty()) return follow
            return follow.copy(
                coverUrl = follow.coverUrl ?: acquisitions.firstNotNullOfOrNull { it.coverUrl },
                knownEntryIds = acquisitions.mapTo(linkedSetOf<String>()) { it.id },
                lastCheckedAt = now,
                lastError = null,
            )
        }
        val fresh = acquisitions
            .filter { it.id !in follow.knownEntryIds }
            .distinctBy { it.id }
            .map { entry ->
                val acquisition = entry.bestAcquisition
                OpdsFollowUpdate(
                    entryId = entry.id,
                    title = entry.title,
                    coverUrl = entry.coverUrl ?: follow.coverUrl,
                    acquisitionUrl = acquisition?.url,
                    acquisitionMimeType = acquisition?.mimeType,
                    foundAt = now,
                )
            }
        return follow.copy(
            knownEntryIds = follow.knownEntryIds + acquisitions.map { it.id },
            updates = (fresh.asReversed() + follow.updates).take(MAX_UPDATES_PER_FOLLOW),
            coverUrl = follow.coverUrl ?: acquisitions.firstNotNullOfOrNull { it.coverUrl },
            lastCheckedAt = now,
            lastError = null,
        )
    }

    fun withError(follow: OpdsFollow, message: String, now: Long): OpdsFollow =
        follow.copy(lastCheckedAt = if (follow.needsBaseline) 0L else now, lastError = message)

    fun dismiss(follow: OpdsFollow, entryId: String): OpdsFollow =
        follow.copy(updates = follow.updates.filterNot { it.entryId == entryId })

    fun dismissAll(follow: OpdsFollow): OpdsFollow = follow.copy(updates = emptyList())

    fun markDownloaded(follow: OpdsFollow, entryId: String): OpdsFollow =
        follow.copy(updates = follow.updates.map { if (it.entryId == entryId) it.copy(downloaded = true) else it })

    /** Updates the start page shows, newest first. */
    fun homeUpdates(follows: List<OpdsFollow>): List<Pair<OpdsFollow, OpdsFollowUpdate>> =
        follows
            .filter { it.showOnHome }
            .flatMap { follow -> follow.updates.map { follow to it } }
            .sortedByDescending { (_, update) -> update.foundAt }
}

object OpdsFollowCodec {
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(follows: List<OpdsFollow>): String =
        json.encodeToString(JsonElement.serializer(), JsonArray(follows.map { encodeFollow(it) }))

    fun decode(raw: String?): List<OpdsFollow> {
        if (raw.isNullOrBlank()) return emptyList()
        val array = runCatching { json.parseToJsonElement(raw).jsonArray }.getOrNull() ?: return emptyList()
        return array.mapNotNull { element -> runCatching { decodeFollow(element.jsonObject) }.getOrNull() }
    }

    private fun str(value: String?): JsonElement = if (value == null) JsonNull else JsonPrimitive(value)

    private fun encodeFollow(follow: OpdsFollow): JsonObject = JsonObject(
        mapOf(
            "id" to JsonPrimitive(follow.id),
            "catalogId" to JsonPrimitive(follow.catalogId),
            "title" to JsonPrimitive(follow.title),
            "feedUrl" to JsonPrimitive(follow.feedUrl),
            "coverUrl" to str(follow.coverUrl),
            "showOnHome" to JsonPrimitive(follow.showOnHome),
            "autoDownload" to JsonPrimitive(follow.autoDownload),
            "known" to JsonArray(follow.knownEntryIds.map { JsonPrimitive(it) }),
            "updates" to JsonArray(follow.updates.map { encodeUpdate(it) }),
            "lastCheckedAt" to JsonPrimitive(follow.lastCheckedAt),
            "lastError" to str(follow.lastError),
        ),
    )

    private fun encodeUpdate(update: OpdsFollowUpdate): JsonObject = JsonObject(
        mapOf(
            "entryId" to JsonPrimitive(update.entryId),
            "title" to JsonPrimitive(update.title),
            "coverUrl" to str(update.coverUrl),
            "url" to str(update.acquisitionUrl),
            "mime" to str(update.acquisitionMimeType),
            "foundAt" to JsonPrimitive(update.foundAt),
            "downloaded" to JsonPrimitive(update.downloaded),
        ),
    )

    private fun decodeFollow(obj: JsonObject): OpdsFollow? {
        val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return null
        val catalogId = obj["catalogId"]?.jsonPrimitive?.contentOrNull ?: return null
        val feedUrl = obj["feedUrl"]?.jsonPrimitive?.contentOrNull ?: return null
        return OpdsFollow(
            id = id,
            catalogId = catalogId,
            title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            feedUrl = feedUrl,
            coverUrl = obj["coverUrl"]?.jsonPrimitive?.contentOrNull,
            showOnHome = obj["showOnHome"]?.jsonPrimitive?.booleanOrNull ?: true,
            autoDownload = obj["autoDownload"]?.jsonPrimitive?.booleanOrNull ?: false,
            knownEntryIds = obj["known"]?.jsonArray?.mapNotNullTo(linkedSetOf<String>()) { it.jsonPrimitive.contentOrNull }.orEmpty(),
            updates = obj["updates"]?.jsonArray?.mapNotNull { runCatching { decodeUpdate(it.jsonObject) }.getOrNull() }.orEmpty(),
            lastCheckedAt = obj["lastCheckedAt"]?.jsonPrimitive?.longOrNull ?: 0L,
            lastError = obj["lastError"]?.jsonPrimitive?.contentOrNull,
        )
    }

    private fun decodeUpdate(obj: JsonObject): OpdsFollowUpdate? {
        val entryId = obj["entryId"]?.jsonPrimitive?.contentOrNull ?: return null
        return OpdsFollowUpdate(
            entryId = entryId,
            title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            coverUrl = obj["coverUrl"]?.jsonPrimitive?.contentOrNull,
            acquisitionUrl = obj["url"]?.jsonPrimitive?.contentOrNull,
            acquisitionMimeType = obj["mime"]?.jsonPrimitive?.contentOrNull,
            foundAt = obj["foundAt"]?.jsonPrimitive?.longOrNull ?: 0L,
            downloaded = obj["downloaded"]?.jsonPrimitive?.booleanOrNull ?: false,
        )
    }
}
