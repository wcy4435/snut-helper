package com.snut.assistant.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class TodoItem(
    val id: String,
    val title: String,
    val note: String = "",
    val isDone: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
    val remindAtMillis: Long? = null,
    val sortOrder: Int = 0
)

/**
 * Lightweight SharedPreferences-backed store for personal Todo items.
 * Supports custom ordering (sortOrder) and optional per-todo reminder timestamps (remindAtMillis).
 */
object TodoStore {
    private const val PREF_NAME = "snut_todo_store"
    private const val KEY_ITEMS = "todo_items_json"

    private val _version = MutableStateFlow(0L)
    val version: StateFlow<Long> = _version.asStateFlow()

    @Volatile
    private var cachedList: List<TodoItem>? = null

    fun getAll(context: Context): List<TodoItem> {
        cachedList?.let { return it }
        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_ITEMS, "") ?: ""
        if (raw.isBlank()) {
            cachedList = emptyList()
            return emptyList()
        }
        val parsed = runCatching {
            val arr = JSONArray(raw)
            val list = ArrayList<TodoItem>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", "").ifBlank { UUID.randomUUID().toString() }
                val title = o.optString("title", "").trim()
                if (title.isBlank()) continue
                val completedRaw = o.optLong("completedAt", 0L)
                val remindRaw = o.optLong("remindAtMillis", 0L)
                list.add(
                    TodoItem(
                        id = id,
                        title = title,
                        note = o.optString("note", ""),
                        isDone = o.optBoolean("isDone", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        completedAt = if (completedRaw > 0L) completedRaw else null,
                        remindAtMillis = if (remindRaw > 0L) remindRaw else null,
                        sortOrder = o.optInt("sortOrder", i)
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
        cachedList = parsed
        return parsed
    }

    fun getPending(context: Context): List<TodoItem> =
        getAll(context)
            .filter { !it.isDone }
            .sortedWith(compareBy<TodoItem> { it.sortOrder }.thenByDescending { it.createdAt })

    fun getById(context: Context, id: String): TodoItem? =
        getAll(context).firstOrNull { it.id == id }

    fun add(
        context: Context,
        title: String,
        note: String = "",
        remindAtMillis: Long? = null
    ): TodoItem? {
        val clean = title.trim()
        if (clean.isBlank()) return null
        val current = getAll(context).toMutableList()
        // Place new pending item at the top (sortOrder = 0) and shift existing pending items down
        val shifted = current.map { item ->
            if (!item.isDone) item.copy(sortOrder = item.sortOrder + 1) else item
        }.toMutableList()
        val item = TodoItem(
            id = UUID.randomUUID().toString(),
            title = clean,
            note = note.trim(),
            isDone = false,
            createdAt = System.currentTimeMillis(),
            remindAtMillis = remindAtMillis?.takeIf { it > 0L },
            sortOrder = 0
        )
        shifted.add(0, item)
        save(context, shifted)
        return item
    }

    fun update(
        context: Context,
        id: String,
        title: String,
        note: String,
        remindAtMillis: Long?
    ): Boolean {
        val clean = title.trim()
        if (clean.isBlank()) return false
        val current = getAll(context).toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return false
        current[idx] = current[idx].copy(
            title = clean,
            note = note.trim(),
            remindAtMillis = remindAtMillis?.takeIf { it > 0L }
        )
        save(context, current)
        return true
    }

    fun updateReminder(context: Context, id: String, remindAtMillis: Long?): Boolean {
        val current = getAll(context).toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return false
        current[idx] = current[idx].copy(remindAtMillis = remindAtMillis?.takeIf { it > 0L })
        save(context, current)
        return true
    }

    fun movePending(context: Context, id: String, delta: Int): Boolean {
        if (delta == 0) return false
        val all = getAll(context)
        val pending = all
            .filter { !it.isDone }
            .sortedWith(compareBy<TodoItem> { it.sortOrder }.thenByDescending { it.createdAt })
            .toMutableList()
        val idx = pending.indexOfFirst { it.id == id }
        val targetIdx = idx + delta
        if (idx < 0 || targetIdx !in pending.indices) return false
        val moved = pending.removeAt(idx)
        pending.add(targetIdx, moved)
        val normalizedPending = pending.mapIndexed { order, item -> item.copy(sortOrder = order) }
        val completed = all.filter { it.isDone }
        save(context, normalizedPending + completed)
        return true
    }

    fun markDone(context: Context, id: String): Boolean {
        val current = getAll(context).toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return false
        val old = current[idx]
        if (old.isDone) return true
        current[idx] = old.copy(isDone = true, completedAt = System.currentTimeMillis())
        save(context, current)
        return true
    }

    fun toggleDone(context: Context, id: String): Boolean {
        val current = getAll(context).toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return false
        val old = current[idx]
        val nextDone = !old.isDone
        current[idx] = old.copy(
            isDone = nextDone,
            completedAt = if (nextDone) System.currentTimeMillis() else null
        )
        save(context, current)
        return true
    }

    fun delete(context: Context, id: String) {
        val next = getAll(context).filterNot { it.id == id }
        save(context, next)
    }

    fun deleteBatch(context: Context, ids: Set<String>) {
        if (ids.isEmpty()) return
        val next = getAll(context).filterNot { it.id in ids }
        save(context, next)
    }

    fun clearCompleted(context: Context) {
        val next = getAll(context).filterNot { it.isDone }
        save(context, next)
    }

    private fun save(context: Context, list: List<TodoItem>) {
        cachedList = list
        val arr = JSONArray()
        for (item in list) {
            val o = JSONObject().apply {
                put("id", item.id)
                put("title", item.title)
                put("note", item.note)
                put("isDone", item.isDone)
                put("createdAt", item.createdAt)
                put("completedAt", item.completedAt ?: 0L)
                put("remindAtMillis", item.remindAtMillis ?: 0L)
                put("sortOrder", item.sortOrder)
            }
            arr.put(o)
        }
        context.applicationContext
            .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS, arr.toString())
            .apply()
        _version.value = System.currentTimeMillis()
    }
}
