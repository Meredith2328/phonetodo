package com.example.phonetodo

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.internalTodoDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "phone_todo_store"
)

fun Context.todoDataStore(): DataStore<Preferences> = internalTodoDataStore

data class TodoSnapshot(
    val progressItems: List<ProgressItem>,
    val todoItems: List<TodoItem>,
    val completedEntries: List<CompletedEntry>
)

class TodoLocalStore(
    private val dataStore: DataStore<Preferences>
) {
    private companion object {
        val PROGRESS_KEY = stringPreferencesKey("progress_items")
        val TODO_KEY = stringPreferencesKey("todo_items")
        val COMPLETED_KEY = stringPreferencesKey("completed_entries")
    }

    suspend fun load(): TodoSnapshot {
        val preferences = dataStore.data.first()
        return TodoSnapshot(
            progressItems = decodeProgressItems(preferences[PROGRESS_KEY].orEmpty()),
            todoItems = decodeTodoItems(preferences[TODO_KEY].orEmpty()),
            completedEntries = decodeCompletedEntries(preferences[COMPLETED_KEY].orEmpty())
        )
    }

    suspend fun save(
        progressItems: List<ProgressItem>,
        todoItems: List<TodoItem>,
        completedEntries: List<CompletedEntry>
    ) {
        dataStore.edit { preferences ->
            preferences[PROGRESS_KEY] = encodeProgressItems(progressItems)
            preferences[TODO_KEY] = encodeTodoItems(todoItems)
            preferences[COMPLETED_KEY] = encodeCompletedEntries(completedEntries)
        }
    }

    private fun encodeProgressItems(items: List<ProgressItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            val json = JSONObject()
                .put("id", item.id)
                .put("title", item.title)
                .put("maxValue", item.maxValue)
                .put("currentValue", item.currentValue)
                .put("note", item.note)
                .put("createdAt", item.createdAt)
            array.put(json)
        }
        return array.toString()
    }

    private fun encodeTodoItems(items: List<TodoItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            val json = JSONObject()
                .put("id", item.id)
                .put("title", item.title)
                .put("note", item.note)
                .put("createdAt", item.createdAt)
            array.put(json)
        }
        return array.toString()
    }

    private fun encodeCompletedEntries(items: List<CompletedEntry>): String {
        val array = JSONArray()
        items.forEach { item ->
            val json = JSONObject()
                .put("id", item.id)
                .put("title", item.title)
                .put("progressText", item.progressText)
                .put("source", item.source.name)
                .put("note", item.note)
                .put("createdAt", item.createdAt)
            array.put(json)
        }
        return array.toString()
    }

    private fun decodeProgressItems(raw: String): List<ProgressItem> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val jsonArray = JSONArray(raw)
            buildList {
                for (index in 0 until jsonArray.length()) {
                    val jsonObject = jsonArray.optJSONObject(index) ?: continue
                    val title = jsonObject.optString("title", "").trim()
                    if (title.isEmpty()) continue

                    val maxValue = jsonObject.optInt("maxValue", 1).coerceAtLeast(1)
                    val currentValue = jsonObject.optInt("currentValue", 0).coerceIn(0, maxValue)
                    add(
                        ProgressItem(
                            id = jsonObject.optString("id", UUID.randomUUID().toString())
                                .ifBlank { UUID.randomUUID().toString() },
                            title = title,
                            maxValue = maxValue,
                            currentValue = currentValue,
                            note = jsonObject.optString("note", ""),
                            createdAt = jsonObject.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun decodeTodoItems(raw: String): List<TodoItem> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val jsonArray = JSONArray(raw)
            buildList {
                for (index in 0 until jsonArray.length()) {
                    val jsonObject = jsonArray.optJSONObject(index) ?: continue
                    val title = jsonObject.optString("title", "").trim()
                    if (title.isEmpty()) continue

                    add(
                        TodoItem(
                            id = jsonObject.optString("id", UUID.randomUUID().toString())
                                .ifBlank { UUID.randomUUID().toString() },
                            title = title,
                            note = jsonObject.optString("note", ""),
                            createdAt = jsonObject.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun decodeCompletedEntries(raw: String): List<CompletedEntry> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val jsonArray = JSONArray(raw)
            buildList {
                for (index in 0 until jsonArray.length()) {
                    val jsonObject = jsonArray.optJSONObject(index) ?: continue
                    val title = jsonObject.optString("title", "").trim()
                    val progressText = jsonObject.optString("progressText", "").trim()
                    if (title.isEmpty() || progressText.isEmpty()) continue

                    add(
                        CompletedEntry(
                            id = jsonObject.optString("id", UUID.randomUUID().toString())
                                .ifBlank { UUID.randomUUID().toString() },
                            title = title,
                            progressText = progressText,
                            source = parseCompletedSource(
                                raw = jsonObject.optString("source", ""),
                                progressText = progressText
                            ),
                            note = jsonObject.optString("note", ""),
                            createdAt = jsonObject.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun parseCompletedSource(raw: String, progressText: String): CompletedSource {
        return when (raw) {
            CompletedSource.PROGRESS.name -> CompletedSource.PROGRESS
            CompletedSource.TODO.name -> CompletedSource.TODO
            CompletedSource.UNKNOWN.name -> CompletedSource.UNKNOWN
            else -> {
                if (progressText == "1/1 (+1)") {
                    CompletedSource.TODO
                } else {
                    CompletedSource.PROGRESS
                }
            }
        }
    }
}
