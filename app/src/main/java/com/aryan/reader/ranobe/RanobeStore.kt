package com.aryan.reader.ranobe

/**
 * The local record store: one JSON file with one record per stable id ("s2:<series id>", "b<book id>").
 * Every record carries a hash of its normalised content ("h") and the time it was last checked ("at").
 * Writes are atomic (temp file + rename), so an interrupted sync can never leave a broken file behind.
 */
internal object RanobeStore {
    enum class Change { NEW, CHANGED, UNCHANGED }

    private var data: JSONObject? = null
    private var dirty = false

    private fun file(context: Context) = File(context.applicationContext.filesDir, "ranobedb_cache.json")

    @Synchronized
    private fun load(context: Context): JSONObject = data ?: (runCatching { JSONObject(file(context).readText()) }.getOrDefault(JSONObject())).also { data = it }

    @Synchronized
    fun get(context: Context, key: String): JSONObject? = load(context).optJSONObject(key)

    @Synchronized
    fun keys(context: Context): List<String> = load(context).keys().asSequence().toList()

    /** Canonical form: object keys sorted, so the order of fields in the answer never matters. */
    private fun canonical(value: Any?): String = when (value) {
        is JSONObject -> value.keys().asSequence().sorted().joinToString(",", "{", "}") { "\"$it\":" + canonical(value.opt(it)) }
        is JSONArray -> (0 until value.length()).joinToString(",", "[", "]") { canonical(value.opt(it)) }
        is String -> JSONObject.quote(value)
        else -> value.toString()
    }

    private fun hash(record: JSONObject): String {
        val copy = JSONObject(record.toString()).apply { remove("h"); remove("at") }
        return MessageDigest.getInstance("SHA-256").digest(canonical(copy).toByteArray()).joinToString("") { "%02x".format(it) }
    }

    /** Writes the record only if its content really differs from the saved one; otherwise just notes the check time. */
    @Synchronized
    fun put(context: Context, key: String, record: JSONObject): Change {
        val all = load(context)
        val old = all.optJSONObject(key)
        val newHash = hash(record)
        if (old != null && old.optString("h").ifEmpty { hash(old) } == newHash) {
            old.put("h", newHash).put("at", System.currentTimeMillis())
            dirty = true // only the check time changes
            return Change.UNCHANGED
        }
        all.put(key, record.put("h", newHash).put("at", System.currentTimeMillis()))
        dirty = true
        return if (old == null) Change.NEW else Change.CHANGED
    }

    @Synchronized
    fun remove(context: Context, key: String): Boolean {
        val all = load(context)
        if (!all.has(key)) return false
        all.remove(key)
        dirty = true
        return true
    }

    @Synchronized
    fun flush(context: Context) {
        val all = data ?: return
        if (!dirty) return
        val target = file(context)
        val temp = File(target.parentFile, target.name + ".tmp")
        runCatching {
            temp.writeText(all.toString())
            if (!temp.renameTo(target)) { target.delete(); temp.renameTo(target) }
            dirty = false
        }
    }
}
