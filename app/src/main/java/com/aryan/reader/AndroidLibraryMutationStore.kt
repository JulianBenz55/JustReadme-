
package com.aryan.reader

import android.content.Context
import androidx.room.withTransaction
import androidx.core.content.edit
import com.aryan.reader.data.AppDatabase
import com.aryan.reader.data.BookShelfCrossRef
import com.aryan.reader.data.BookTagCrossRef
import com.aryan.reader.data.ShelfEntity
import com.aryan.reader.data.TAG_TYPE_CUSTOM
import com.aryan.reader.data.TagEntity
import com.aryan.reader.data.TagRepository
import com.aryan.reader.shared.LibraryMutationStore
import com.aryan.reader.shared.ShelfRecord
import com.aryan.reader.shared.Tag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/** Room-backed execution adapter; mutation policy and sequencing live in shared. */
internal class AndroidLibraryMutationStore(
    private val context: Context,
) : LibraryMutationStore {
    private val database = AppDatabase.getDatabase(context)
    private val shelfDao = database.shelfDao()
    private val tagDao = database.tagDao()

    val activeShelvesFlow = shelfDao.getAllActiveShelves()
    val shelfCrossRefsFlow = shelfDao.getAllBookShelfCrossRefs()
    val tagsFlow = tagDao.getAllTags()
    // Direct plus inherited (series) tags, so every projection and counter sees inherited tags.
    val tagCrossRefsFlow = database.seriesDao().observeEffectiveBookTags()

    override suspend fun createShelf(record: ShelfRecord, createdAt: Long) {
        withContext(Dispatchers.IO) { shelfDao.insertShelf(record.toShelfEntity(createdAt)) }
    }

    override suspend fun addBooksToShelf(shelfId: String, bookIds: Set<String>) {
        withContext(Dispatchers.IO) {
            val timestamp = System.currentTimeMillis()
            // One millisecond apart: the shelf keeps the order the books were selected in.
            shelfDao.insertBookShelfCrossRefs(
                bookIds.mapIndexed { index, bookId -> BookShelfCrossRef(bookId, shelfId, timestamp + index) },
            )
            shelfDao.touchShelf(shelfId, timestamp)
        }
    }

    override suspend fun renameShelf(shelfId: String, name: String) {
        withContext(Dispatchers.IO) { shelfDao.updateShelfName(shelfId, name, System.currentTimeMillis()) }
    }

    override suspend fun deleteShelf(shelfId: String) {
        withContext(Dispatchers.IO) { shelfDao.markShelfAsDeleted(shelfId, System.currentTimeMillis()) }
    }

    override suspend fun reorderShelfBooks(shelfId: String, orderedBookIds: List<String>) {
        withContext(Dispatchers.IO) {
            database.withTransaction {
                val base = System.currentTimeMillis()
                orderedBookIds.chunked(400).forEach { chunk -> shelfDao.removeBooksFromShelf(shelfId, chunk) }
                shelfDao.insertBookShelfCrossRefs(
                    orderedBookIds.mapIndexed { index, bookId -> BookShelfCrossRef(bookId, shelfId, base + index) },
                )
                shelfDao.touchShelf(shelfId, base)
            }
        }
    }

    override suspend fun removeBooksFromShelf(shelfId: String, bookIds: Set<String>) {
        withContext(Dispatchers.IO) {
            shelfDao.removeBooksFromShelf(shelfId, bookIds.toList())
            shelfDao.touchShelf(shelfId, System.currentTimeMillis())
        }
    }

    override suspend fun createTag(tag: Tag, createdAt: Long) {
        // Insert-or-update by name/color: REPLACE would delete the row and cascade away all assignments.
        withContext(Dispatchers.IO) {
            TagRepository(database).createOrUpdateNameAndColor(tag.toTagEntity(createdAt))
        }
    }

    override suspend fun assignTagToBooks(tagId: String, bookIds: Set<String>) {
        withContext(Dispatchers.IO) { TagRepository(database).assignToBooks(tagId, bookIds) }
    }

    override suspend fun removeTagFromBooks(tagId: String, bookIds: Set<String>) {
        // Also removes a tag a volume only has through its series (and remembers that on purpose).
        withContext(Dispatchers.IO) { TagRepository(database).removeFromBooks(tagId, bookIds) }
    }

    override suspend fun deleteTag(tagId: String) {
        withContext(Dispatchers.IO) { tagDao.deleteTag(tagId) }
    }

    suspend fun setTagTrackingEnabled(tagId: String, enabled: Boolean) {
        withContext(Dispatchers.IO) { tagDao.setTrackingEnabled(tagId, enabled) }
    }

    suspend fun setTagEnabled(tagId: String, enabled: Boolean) {
        withContext(Dispatchers.IO) { tagDao.setEnabled(tagId, enabled) }
    }

    suspend fun setTagDisplayOptions(tagId: String, showIcon: Boolean, showDescription: Boolean, showCount: Boolean) {
        withContext(Dispatchers.IO) { tagDao.setDisplayOptions(tagId, showIcon, showDescription, showCount) }
    }

    suspend fun setTagVisibleInNavigation(tagId: String, visible: Boolean) {
        withContext(Dispatchers.IO) { tagDao.setVisibleInNavigation(tagId, visible) }
    }

    /** Creates an own tag with all its fields and its book assignments in one transaction. */
    suspend fun createCustomTag(
        tagId: String,
        name: String,
        description: String?,
        icon: String?,
        color: Int?,
        bookIds: Set<String>,
        visibleInNavigation: Boolean = false,
    ) {
        withContext(Dispatchers.IO) {
            database.withTransaction {
                val nextOrder = (tagDao.getMaxCustomSortOrder() ?: 0) + 1
                tagDao.insertTag(
                    TagEntity(
                        id = tagId,
                        name = name,
                        color = color,
                        createdAt = System.currentTimeMillis(),
                        description = description,
                        icon = icon,
                        type = TAG_TYPE_CUSTOM,
                        trackingEnabled = false,
                        visibleInNavigation = visibleInNavigation,
                        sortOrder = nextOrder,
                    ),
                )
                bookIds.forEach { tagDao.insertBookTagCrossRef(BookTagCrossRef(it, tagId)) }
            }
        }
    }

    /**
     * Updates an own tag in place (UPDATE, never REPLACE) and applies the book changes in the same
     * transaction. Does nothing for system tags.
     */
    suspend fun updateCustomTag(
        tagId: String,
        name: String,
        description: String?,
        icon: String?,
        color: Int?,
        addBookIds: Set<String>,
        removeBookIds: Set<String>,
    ) {
        withContext(Dispatchers.IO) {
            database.withTransaction {
                val changed = tagDao.updateCustomTagDetails(tagId, name, description, icon, color)
                if (changed > 0) {
                    val tags = TagRepository(database)
                    tags.assignToBooks(tagId, addBookIds)
                    tags.removeFromBooks(tagId, removeBookIds)
                }
            }
        }
    }

    /** Stores the manual position of own tags: index in [orderedTagIds] becomes the sortOrder. */
    suspend fun setCustomTagOrder(orderedTagIds: List<String>) {
        withContext(Dispatchers.IO) {
            database.withTransaction {
                orderedTagIds.forEachIndexed { index, id -> tagDao.updateCustomTagSortOrder(id, index + 1) }
            }
        }
    }

    suspend fun seedTagsIfEmpty(tags: List<TagEntity>) = withContext(Dispatchers.IO) {
        if (tags.isNotEmpty() && tagDao.getTagCount() == 0) tagDao.insertTags(tags)
    }

    suspend fun applyRemoteShelf(
        shelfId: String,
        name: String,
        bookIds: List<String>,
        timestamp: Long,
        isDeleted: Boolean,
    ): Boolean = withContext(Dispatchers.IO) {
        database.withTransaction {
            val existing = shelfDao.getShelfById(shelfId)
            if (existing?.isSmart == true) return@withTransaction false
            shelfDao.insertShelf(
                ShelfEntity(
                    id = shelfId,
                    name = name,
                    createdAt = existing?.createdAt ?: timestamp,
                    updatedAt = timestamp,
                    isDeleted = isDeleted,
                ),
            )
            shelfDao.clearBooksFromShelf(shelfId)
            if (!isDeleted && bookIds.isNotEmpty()) {
                shelfDao.insertBookShelfCrossRefs(bookIds.map { BookShelfCrossRef(it, shelfId, timestamp) })
            }
            true
        }
    }

    suspend fun migrateLegacyShelves() = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences("reader_user_prefs", Context.MODE_PRIVATE)
        if (prefs.getBoolean("is_shelves_migrated_to_room", false)) return@withContext

        val shelfNames = prefs.getStringSet("shelf_names", emptySet()).orEmpty()
        if (shelfNames.isEmpty()) {
            prefs.edit { putBoolean("is_shelves_migrated_to_room", true) }
            return@withContext
        }

        val validBookIds = database.recentFileDao().getAllFiles().mapTo(hashSetOf()) { it.bookId }
        shelfNames.forEach { name ->
            val shelfId = UUID.nameUUIDFromBytes(name.toByteArray()).toString()
            val timestamp = prefs.getLong("shelf_timestamp_$name", System.currentTimeMillis())
            shelfDao.insertShelf(
                ShelfEntity(
                    id = shelfId,
                    name = name,
                    isSmart = false,
                    smartRulesJson = null,
                    createdAt = timestamp,
                    updatedAt = timestamp,
                    isDeleted = prefs.getBoolean("shelf_deleted_$name", false),
                ),
            )
            val crossRefs = prefs.getStringSet("shelf_content_$name", emptySet()).orEmpty()
                .filter { it in validBookIds }
                .map { BookShelfCrossRef(bookId = it, shelfId = shelfId, addedAt = timestamp) }
            if (crossRefs.isNotEmpty()) shelfDao.insertBookShelfCrossRefs(crossRefs)
        }
        prefs.edit { putBoolean("is_shelves_migrated_to_room", true) }
    }
}
