package com.persianocr.manager.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class HistoryEntry(
    val id: Long,
    val time: Long,
    val engine: String,
    val text: String
)

/** تاریخچهٔ نتایج ذخیره‌شده در حافظهٔ خصوصی اپ (حداکثر ۱۰۰ مورد) */
class HistoryStore(private val context: Context) {

    private val file: File
        get() = File(context.filesDir, "history.json")

    fun load(): List<HistoryEntry> {
        val f = file
        if (!f.exists()) return emptyList()
        return try {
            val array = JSONArray(f.readText(Charsets.UTF_8))
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                HistoryEntry(
                    id = o.getLong("id"),
                    time = o.getLong("time"),
                    engine = o.getString("engine"),
                    text = o.getString("text")
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun add(engine: String, text: String): List<HistoryEntry> {
        val now = System.currentTimeMillis()
        val updated = (listOf(HistoryEntry(now, now, engine, text)) + load()).take(MAX_ITEMS)
        save(updated)
        return updated
    }

    fun remove(id: Long): List<HistoryEntry> {
        val updated = load().filter { it.id != id }
        save(updated)
        return updated
    }

    fun clear(): List<HistoryEntry> {
        file.delete()
        return emptyList()
    }

    private fun save(entries: List<HistoryEntry>) {
        val array = JSONArray()
        entries.forEach { e ->
            array.put(
                JSONObject()
                    .put("id", e.id)
                    .put("time", e.time)
                    .put("engine", e.engine)
                    .put("text", e.text)
            )
        }
        file.writeText(array.toString(), Charsets.UTF_8)
    }

    companion object {
        private const val MAX_ITEMS = 100
    }
}
