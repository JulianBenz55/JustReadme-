package com.aryan.reader.ranobe

internal class SyncReport(
    var new: Int = 0,
    var changed: Int = 0,
    var unchanged: Int = 0,
    var deleted: Int = 0,
    var failed: Int = 0,
    var offline: Boolean = false,
) {
    val changes get() = new + changed + deleted
    fun copy() = SyncReport(new, changed, unchanged, deleted, failed, offline)
}

/**
 * Incremental sync. The API has no delta or ETag support, so the records are fetched and compared with the saved ones:
 * only new or really changed records are written, unchanged ones only get a new check time. A record is deleted only
 * when the site answers 404 for it, or when a successful series answer no longer lists a volume - never after a failure.
 * Only one run at a time; a second caller gets null.
 */
internal object RanobeSyncEngine {
    private val lock = Mutex()
    val running = MutableStateFlow(false)

    private fun sorted(list: List<String>) = JSONArray(list.distinct().sorted())

    suspend fun sync(context: Context, maxAge: Long, onProgress: (SyncReport) -> Unit): SyncReport? {
        if (!lock.tryLock()) return null
        running.value = true
        val report = SyncReport()
        val prefs = context.getSharedPreferences("ranobedb", Context.MODE_PRIVATE)
        val token = prefs.getString("token", "").orEmpty()
        var touched = 0
        fun count(change: RanobeStore.Change) {
            when (change) {
                RanobeStore.Change.NEW -> report.new++
                RanobeStore.Change.CHANGED -> report.changed++
                RanobeStore.Change.UNCHANGED -> report.unchanged++
            }
            if (++touched % 5 == 0 || change != RanobeStore.Change.UNCHANGED) onProgress(report.copy())
        }
        fun fresh(key: String): Boolean = RanobeStore.get(context, key)?.let { System.currentTimeMillis() - it.optLong("at") < maxAge } == true
        try {
            for ((name, seriesId) in linkedSeries(prefs)) {
                if (report.offline) break
                val lang = prefs.getString("lang:$name", "en") ?: "en"
                val offset = prefs.getInt("offset:$name", 0)
                val ownedJson = runCatching { JSONArray(prefs.getString("owned:$name", "[]")) }.getOrDefault(JSONArray())
                val owned = (0 until ownedJson.length()).map { ownedJson.getJSONObject(it).getInt("n") }.toSet()
                val seriesKey = "s2:$seriesId"
                val previousIds = RanobeStore.get(context, seriesKey)?.optJSONArray("books")?.let { a -> (0 until a.length()).map { a.getJSONObject(it).getInt("id") } }.orEmpty()
                if (!fresh(seriesKey)) {
                    try {
                        val remote = call(token, "/series/$seriesId").getJSONObject("series")
                        val books = JSONArray()
                        val raw = remote.getJSONArray("books")
                        (0 until raw.length()).forEach { books.put(JSONObject().put("id", raw.getJSONObject(it).getInt("id")).put("title", raw.getJSONObject(it).optString("title"))) }
                        val tags = remote.optJSONArray("tags")
                        val record = JSONObject().put("title", remote.optString("title")).put("books", books)
                            .put("authors", sorted(names(remote.optJSONArray("staff"), "author")))
                            .put("artists", sorted(names(remote.optJSONArray("staff"), "artist")))
                            .put("genres", sorted((0 until (tags?.length() ?: 0)).map { tags!!.getJSONObject(it) }.filter { it.optString("ttype") == "genre" }.map { it.optString("name") }))
                        count(RanobeStore.put(context, seriesKey, record))
                        // The complete series answer is the confirmation that a volume is gone.
                        val now = (0 until books.length()).map { books.getJSONObject(it).getInt("id") }.toSet()
                        previousIds.filter { it !in now }.forEach { if (RanobeStore.remove(context, "b$it")) report.deleted++ }
                    } catch (e: RanobeHttpException) {
                        if (e.code == 404 && RanobeStore.remove(context, seriesKey)) report.deleted++ else report.failed++
                        continue
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: IOException) {
                        report.offline = true
                        break
                    } catch (e: Exception) {
                        report.failed++
                        continue
                    }
                }
                val series = RanobeStore.get(context, seriesKey) ?: continue
                val all = parseVolumes(series.getJSONArray("books"))
                val group = all.filter { it.special == isSpecialName(name) }.ifEmpty { all }
                for (v in group) {
                    if (v.number - offset in owned) continue
                    val key = "b${v.id}"
                    val released = RanobeStore.get(context, key)?.optJSONObject("dates")?.optInt(lang, 0)?.let { it in 1..today() } == true
                    if (released || fresh(key)) continue
                    try {
                        val remote = call(token, "/book/${v.id}").getJSONObject("book")
                        val releases = remote.getJSONArray("releases")
                        val dates = JSONObject()
                        (0 until releases.length()).map { releases.getJSONObject(it) }.filter { it.optString("format") == "digital" }.forEach {
                            val code = it.optString("lang")
                            val d = it.optInt("release_date")
                            if (d > 0 && (!dates.has(code) || d < dates.getInt(code))) dates.put(code, d)
                        }
                        count(RanobeStore.put(context, key, JSONObject().put("title", remote.optString("title")).put("dates", dates)
                            .put("cover", remote.optJSONObject("image")?.optString("filename").orEmpty())))
                    } catch (e: RanobeHttpException) {
                        if (e.code == 404 && RanobeStore.remove(context, key)) report.deleted++ else report.failed++
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: IOException) {
                        report.offline = true
                        break
                    } catch (e: Exception) {
                        report.failed++
                    }
                }
            }
            if (!report.offline && report.failed == 0) prefs.edit().putLong("hub_updated", System.currentTimeMillis()).apply()
            return report
        } finally {
            RanobeStore.flush(context)
            onProgress(report.copy())
            running.value = false
            lock.unlock()
        }
    }
}
