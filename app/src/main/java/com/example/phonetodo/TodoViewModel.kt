package com.example.phonetodo

import android.app.Application
import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class ProgressAction(val delta: Int, val label: String) {
    PLUS_ONE(1, "+1"),
    PLUS_FIVE(5, "+5"),
    MINUS_ONE(-1, "-1"),
    COMPLETE(0, "\u5b8c\u6210")
}

enum class CompletedSource {
    PROGRESS,
    TODO,
    UNKNOWN
}

data class ProgressItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val maxValue: Int,
    val currentValue: Int,
    val note: String,
    val createdAt: Long
)

data class TodoItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val note: String,
    val createdAt: Long
)

data class CompletedEntry(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val progressText: String,
    val source: CompletedSource = CompletedSource.UNKNOWN,
    val note: String,
    val createdAt: Long
)

class TodoViewModel(application: Application) : AndroidViewModel(application) {

    private val localStore = TodoLocalStore(application.applicationContext.todoDataStore())
    private var isHydrated = false
    private var userMutatedBeforeHydrate = false

    private val _progressItems = mutableStateListOf<ProgressItem>()
    val progressItems: List<ProgressItem> get() = _progressItems

    private val _todoItems = mutableStateListOf<TodoItem>()
    val todoItems: List<TodoItem> get() = _todoItems

    private val _completedEntries = mutableStateListOf<CompletedEntry>()
    val completedEntries: List<CompletedEntry> get() = _completedEntries

    init {
        viewModelScope.launch {
            val snapshot = runCatching { localStore.load() }.getOrElse {
                TodoSnapshot(
                    progressItems = emptyList(),
                    todoItems = emptyList(),
                    completedEntries = emptyList()
                )
            }
            if (!userMutatedBeforeHydrate) {
                _progressItems.clear()
                _progressItems.addAll(snapshot.progressItems)

                _todoItems.clear()
                _todoItems.addAll(snapshot.todoItems)

                _completedEntries.clear()
                _completedEntries.addAll(snapshot.completedEntries)
            }

            isHydrated = true
            if (userMutatedBeforeHydrate) {
                persistState()
            }
        }
    }

    fun addProgressItem(title: String, maxValue: Int, currentValue: Int, note: String) {
        val normalizedTitle = title.trim()
        if (normalizedTitle.isEmpty()) return

        mutateState {
            val safeMax = maxValue.coerceAtLeast(1)
            val safeCurrent = currentValue.coerceIn(0, safeMax)
            val timestamp = System.currentTimeMillis()
            val normalizedNote = note.trim()

            if (safeCurrent >= safeMax) {
                prependCompleted(
                    title = normalizedTitle,
                    progressText = "$safeMax/$safeMax (\u5b8c\u6210)",
                    source = CompletedSource.PROGRESS,
                    note = normalizedNote
                )
                return@mutateState
            }

            _progressItems.add(
                index = 0,
                element = ProgressItem(
                    title = normalizedTitle,
                    maxValue = safeMax,
                    currentValue = safeCurrent,
                    note = normalizedNote,
                    createdAt = timestamp
                )
            )
        }
    }

    fun addTodoItem(title: String, note: String) {
        val normalizedTitle = title.trim()
        if (normalizedTitle.isEmpty()) return

        mutateState {
            _todoItems.add(
                index = 0,
                element = TodoItem(
                    title = normalizedTitle,
                    note = note.trim(),
                    createdAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun applyProgressAction(itemId: String, action: ProgressAction) {
        mutateState {
            val index = _progressItems.indexOfFirst { it.id == itemId }
            if (index == -1) return@mutateState

            val item = _progressItems[index]
            val nextValue = when (action) {
                ProgressAction.COMPLETE -> item.maxValue
                else -> (item.currentValue + action.delta).coerceIn(0, item.maxValue)
            }

            prependCompleted(
                title = item.title,
                progressText = "$nextValue/${item.maxValue} (${action.label})",
                source = CompletedSource.PROGRESS,
                note = ""
            )

            if (nextValue >= item.maxValue) {
                _progressItems.removeAt(index)
            } else {
                _progressItems[index] = item.copy(currentValue = nextValue)
            }
        }
    }

    fun completeTodoItem(itemId: String) {
        mutateState {
            val index = _todoItems.indexOfFirst { it.id == itemId }
            if (index == -1) return@mutateState

            val item = _todoItems.removeAt(index)
            prependCompleted(
                title = item.title,
                progressText = "1/1 (+1)",
                source = CompletedSource.TODO,
                note = item.note
            )
        }
    }

    fun updateProgressNote(itemId: String, note: String) {
        mutateState {
            val index = _progressItems.indexOfFirst { it.id == itemId }
            if (index == -1) return@mutateState
            _progressItems[index] = _progressItems[index].copy(note = note.trim())
        }
    }

    fun updateTodoNote(itemId: String, note: String) {
        mutateState {
            val index = _todoItems.indexOfFirst { it.id == itemId }
            if (index == -1) return@mutateState
            _todoItems[index] = _todoItems[index].copy(note = note.trim())
        }
    }

    fun updateCompletedNote(itemId: String, note: String) {
        mutateState {
            val index = _completedEntries.indexOfFirst { it.id == itemId }
            if (index == -1) return@mutateState
            _completedEntries[index] = _completedEntries[index].copy(note = note.trim())
        }
    }

    fun updateProgressDetails(itemId: String, maxValue: Int, currentValue: Int, note: String) {
        mutateState {
            val index = _progressItems.indexOfFirst { it.id == itemId }
            if (index == -1) return@mutateState

            val safeMax = maxValue.coerceAtLeast(1)
            val safeCurrent = currentValue.coerceIn(0, safeMax)
            val normalizedNote = note.trim()
            val original = _progressItems[index]

            if (safeCurrent >= safeMax) {
                _progressItems.removeAt(index)
                prependCompleted(
                    title = original.title,
                    progressText = "$safeMax/$safeMax (\u5b8c\u6210)",
                    source = CompletedSource.PROGRESS,
                    note = normalizedNote
                )
            } else {
                _progressItems[index] = original.copy(
                    maxValue = safeMax,
                    currentValue = safeCurrent,
                    note = normalizedNote
                )
            }
        }
    }

    fun deleteProgressItem(itemId: String) {
        mutateState {
            val index = _progressItems.indexOfFirst { it.id == itemId }
            if (index != -1) {
                _progressItems.removeAt(index)
            }
        }
    }

    fun deleteTodoItem(itemId: String) {
        mutateState {
            val index = _todoItems.indexOfFirst { it.id == itemId }
            if (index != -1) {
                _todoItems.removeAt(index)
            }
        }
    }

    fun deleteCompletedItem(itemId: String) {
        mutateState {
            val index = _completedEntries.indexOfFirst { it.id == itemId }
            if (index != -1) {
                _completedEntries.removeAt(index)
            }
        }
    }

    fun buildBackupJson(): String {
        val root = JSONObject()
        root.put("schemaVersion", 1)
        root.put("generatedAt", System.currentTimeMillis())
        root.put("progressItems", toProgressJsonArray(_progressItems))
        root.put("todoItems", toTodoJsonArray(_todoItems))
        root.put("completedEntries", toCompletedJsonArray(_completedEntries))
        return root.toString(2)
    }

    private fun prependCompleted(
        title: String,
        progressText: String,
        source: CompletedSource,
        note: String
    ) {
        _completedEntries.add(
            index = 0,
            element = CompletedEntry(
                title = title,
                progressText = progressText,
                source = source,
                note = note,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    private fun toProgressJsonArray(items: List<ProgressItem>): JSONArray {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("maxValue", item.maxValue)
                    .put("currentValue", item.currentValue)
                    .put("note", item.note)
                    .put("createdAt", item.createdAt)
            )
        }
        return array
    }

    private fun toTodoJsonArray(items: List<TodoItem>): JSONArray {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("note", item.note)
                    .put("createdAt", item.createdAt)
            )
        }
        return array
    }

    private fun toCompletedJsonArray(items: List<CompletedEntry>): JSONArray {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("progressText", item.progressText)
                    .put("source", item.source.name)
                    .put("note", item.note)
                    .put("createdAt", item.createdAt)
            )
        }
        return array
    }

    private fun mutateState(block: () -> Unit) {
        if (!isHydrated) {
            userMutatedBeforeHydrate = true
        }
        block()
        persistState()
    }

    private fun persistState() {
        if (!isHydrated) return

        val progressSnapshot = _progressItems.toList()
        val todoSnapshot = _todoItems.toList()
        val completedSnapshot = _completedEntries.toList()

        viewModelScope.launch {
            runCatching {
                localStore.save(
                    progressItems = progressSnapshot,
                    todoItems = todoSnapshot,
                    completedEntries = completedSnapshot
                )
            }
        }
    }
}
