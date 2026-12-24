package com.privaxi.browser.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class Bookmark(
    val id: String,
    val title: String,
    val url: String,
    val createdAt: Long
)

class BookmarkRepository(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getAll(): List<Bookmark> {
        val raw = prefs.getString(KEY_BOOKMARKS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        Bookmark(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            title = obj.optString("title", ""),
                            url = obj.optString("url", ""),
                            createdAt = obj.optLong("createdAt", 0L)
                        )
                    )
                }
            }.sortedByDescending { it.createdAt }
        }.getOrDefault(emptyList())
    }

    fun add(title: String, url: String): List<Bookmark> {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty() || cleanUrl == "about:blank") return getAll()

        val current = getAll().toMutableList()
        val existingIndex = current.indexOfFirst { it.url.equals(cleanUrl, ignoreCase = true) }
        val displayTitle = title.trim().ifEmpty { cleanUrl }

        if (existingIndex >= 0) {
            val existing = current[existingIndex]
            current[existingIndex] = existing.copy(
                title = displayTitle,
                createdAt = System.currentTimeMillis()
            )
        } else {
            current.add(
                0,
                Bookmark(
                    id = UUID.randomUUID().toString(),
                    title = displayTitle,
                    url = cleanUrl,
                    createdAt = System.currentTimeMillis()
                )
            )
        }
        save(current)
        return current.sortedByDescending { it.createdAt }
    }

    fun removeById(id: String): List<Bookmark> {
        val updated = getAll().filterNot { it.id == id }
        save(updated)
        return updated
    }

    fun removeByUrl(url: String): List<Bookmark> {
        val updated = getAll().filterNot { it.url.equals(url.trim(), ignoreCase = true) }
        save(updated)
        return updated
    }

    fun isBookmarked(url: String): Boolean {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return false
        return getAll().any { it.url.equals(cleanUrl, ignoreCase = true) }
    }

    private fun save(bookmarks: List<Bookmark>) {
        val array = JSONArray()
        bookmarks.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("url", item.url)
                    put("createdAt", item.createdAt)
                }
            )
        }
        prefs.edit().putString(KEY_BOOKMARKS, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "privaxi_bookmarks_prefs"
        private const val KEY_BOOKMARKS = "bookmarks_json"
    }
}
