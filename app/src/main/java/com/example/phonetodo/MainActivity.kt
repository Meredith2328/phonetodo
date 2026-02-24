package com.example.phonetodo

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.phonetodo.ui.theme.BodyText
import com.example.phonetodo.ui.theme.BottomButtonDoing
import com.example.phonetodo.ui.theme.BottomButtonTodo
import com.example.phonetodo.ui.theme.BottomButtonWrite
import com.example.phonetodo.ui.theme.DividerSoft
import com.example.phonetodo.ui.theme.HintText
import com.example.phonetodo.ui.theme.PhoneTodoTheme
import com.example.phonetodo.ui.theme.ProgressFill
import com.example.phonetodo.ui.theme.ProgressTrack
import com.example.phonetodo.ui.theme.ScreenBackgroundBottom
import com.example.phonetodo.ui.theme.ScreenBackgroundTop
import com.example.phonetodo.ui.theme.SectionBackground
import com.example.phonetodo.ui.theme.SectionBorder
import com.example.phonetodo.ui.theme.SectionHeader
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PhoneTodoTheme {
                PhoneTodoApp()
            }
        }
    }
}

private data class NoteDialogState(
    val title: String,
    val createdAt: Long,
    val note: String,
    val onSave: (String) -> Unit
)

private data class ProgressEditorState(
    val itemId: String,
    val title: String,
    val createdAt: Long,
    val currentValue: Int,
    val maxValue: Int,
    val note: String
)

private enum class CompletedFilter(val label: String) {
    ALL("\u5168\u90e8"),
    PROGRESS("\u8fdb\u5ea6"),
    TODO("\u5f85\u529e")
}

@Composable
private fun PhoneTodoApp(todoViewModel: TodoViewModel = viewModel()) {
    val context = LocalContext.current
    val fileNameFormatter = remember { SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()) }
    val progressItems = todoViewModel.progressItems
    val todoItems = todoViewModel.todoItems
    val completedItems = todoViewModel.completedEntries

    val progressListState = rememberLazyListState()
    val todoListState = rememberLazyListState()
    val completedListState = rememberLazyListState()

    var showCreateProgressDialog by remember { mutableStateOf(false) }
    var showCreateTodoDialog by remember { mutableStateOf(false) }
    var showWriteActionDialog by remember { mutableStateOf(false) }
    var showEasterEgg by remember { mutableStateOf(false) }
    var showStatsDialog by remember { mutableStateOf(false) }
    var completedFilter by remember { mutableStateOf(CompletedFilter.ALL) }
    var completedSearchQuery by remember { mutableStateOf("") }
    var pendingBackupJson by remember { mutableStateOf<String?>(null) }
    var progressEditorState by remember { mutableStateOf<ProgressEditorState?>(null) }
    var noteDialogState by remember { mutableStateOf<NoteDialogState?>(null) }
    var previousProgressCount by remember { mutableStateOf(progressItems.size) }
    var previousTodoCount by remember { mutableStateOf(todoItems.size) }
    var previousCompletedCount by remember { mutableStateOf(completedItems.size) }

    val backupExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val content = pendingBackupJson
        pendingBackupJson = null
        if (uri == null || content == null) return@rememberLauncherForActivityResult

        val isSuccess = writeTextToUri(context, uri, content)
        Toast.makeText(
            context,
            if (isSuccess) "\u5df2\u5bfc\u51fa JSON \u5907\u4efd" else "\u5bfc\u51fa\u5931\u8d25",
            Toast.LENGTH_SHORT
        ).show()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        ScreenBackgroundTop,
                        ScreenBackgroundBottom
                    )
                )
            )
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionContainer(
            title = "\u8fdb\u5ea6\u8ffd\u8e2a",
            badge = "DOING",
            modifier = Modifier.weight(1.2f)
        ) {
            ProgressSection(
                items = progressItems,
                listState = progressListState,
                onAction = { itemId, action ->
                    todoViewModel.applyProgressAction(itemId, action)
                },
                onDelete = todoViewModel::deleteProgressItem,
                onItemClick = { item ->
                    progressEditorState = ProgressEditorState(
                        itemId = item.id,
                        title = item.title,
                        createdAt = item.createdAt,
                        currentValue = item.currentValue,
                        maxValue = item.maxValue,
                        note = item.note,
                    )
                }
            )
        }

        SectionContainer(
            title = "\u5f85\u529e\u4e8b\u9879",
            badge = "TODO",
            modifier = Modifier.weight(1f)
        ) {
            TodoSection(
                items = todoItems,
                listState = todoListState,
                onComplete = todoViewModel::completeTodoItem,
                onDelete = todoViewModel::deleteTodoItem,
                onItemClick = { item ->
                    noteDialogState = NoteDialogState(
                        title = item.title,
                        createdAt = item.createdAt,
                        note = item.note,
                        onSave = { updatedNote ->
                            todoViewModel.updateTodoNote(item.id, updatedNote)
                        }
                    )
                }
            )
        }

        SectionContainer(
            title = "\u5df2\u5b8c\u6210",
            badge = "DONE",
            modifier = Modifier.weight(1.15f)
        ) {
            CompletedSection(
                items = completedItems,
                listState = completedListState,
                searchQuery = completedSearchQuery,
                onSearchQueryChange = { completedSearchQuery = it },
                filter = completedFilter,
                onFilterChange = { completedFilter = it },
                onDelete = todoViewModel::deleteCompletedItem,
                onItemClick = { item ->
                    noteDialogState = NoteDialogState(
                        title = item.title,
                        createdAt = item.createdAt,
                        note = item.note,
                        onSave = { updatedNote ->
                            todoViewModel.updateCompletedNote(item.id, updatedNote)
                        }
                    )
                }
            )
        }

        BottomBar(
            onDoingClick = { showCreateProgressDialog = true },
            onTodoClick = { showCreateTodoDialog = true },
            onWriteClick = { showWriteActionDialog = true }
        )
    }

    LaunchedEffect(progressItems.size) {
        val newSize = progressItems.size
        if (newSize > previousProgressCount && newSize > 0) {
            runCatching { progressListState.animateScrollToItem(0) }
        }
        previousProgressCount = newSize
    }

    LaunchedEffect(todoItems.size) {
        val newSize = todoItems.size
        if (newSize > previousTodoCount && newSize > 0) {
            runCatching { todoListState.animateScrollToItem(0) }
        }
        previousTodoCount = newSize
    }

    LaunchedEffect(completedItems.size) {
        val newSize = completedItems.size
        if (newSize > previousCompletedCount && newSize > 0) {
            runCatching { completedListState.animateScrollToItem(0) }
        }
        previousCompletedCount = newSize
    }

    if (showCreateProgressDialog) {
        CreateProgressDialog(
            onDismiss = { showCreateProgressDialog = false },
            onConfirm = { title, maxValue, currentValue, note ->
                todoViewModel.addProgressItem(title, maxValue, currentValue, note)
            }
        )
    }

    if (showCreateTodoDialog) {
        CreateTodoDialog(
            onDismiss = { showCreateTodoDialog = false },
            onConfirm = { title, note ->
                todoViewModel.addTodoItem(title, note)
            }
        )
    }

    if (showWriteActionDialog) {
        AlertDialog(
            onDismissRequest = { showWriteActionDialog = false },
            title = { Text("\u4e66\u5199\u6309\u94ae") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            showWriteActionDialog = false
                            pendingBackupJson = todoViewModel.buildBackupJson()
                            val timestamp = fileNameFormatter.format(Date())
                            backupExporter.launch("phone_todo_backup_$timestamp.json")
                        }
                    ) {
                        Text("\u5bfc\u51fa\u5907\u4efd")
                    }
                    TextButton(
                        onClick = {
                            showWriteActionDialog = false
                            showStatsDialog = true
                        }
                    ) {
                        Text("\u7edf\u8ba1\u4fe1\u606f")
                    }
                    TextButton(
                        onClick = {
                            showWriteActionDialog = false
                            showEasterEgg = true
                        }
                    ) {
                        Text("\u770b\u770b\u5f69\u86cb")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = { showWriteActionDialog = false }
                ) {
                    Text("\u5173\u95ed")
                }
            }
        )
    }

    if (showStatsDialog) {
        AlertDialog(
            onDismissRequest = { showStatsDialog = false },
            title = { Text("\u9879\u76ee\u7edf\u8ba1") },
            text = {
                StatsDialogContent(
                    progressItems = progressItems,
                    todoItems = todoItems,
                    completedItems = completedItems
                )
            },
            confirmButton = {
                TextButton(onClick = { showStatsDialog = false }) {
                    Text("\u5173\u95ed")
                }
            }
        )
    }

    if (showEasterEgg) {
        AlertDialog(
            onDismissRequest = { showEasterEgg = false },
            title = { Text("\u5f69\u86cb") },
            text = {
                Text(
                    text = "\u4f60\u70b9\u51fb\u4e86\u4e66\u5199\u6309\u94ae\u3002\n\u7ee7\u7eed\u4fdd\u6301\u8282\u594f\uff1a\u6bcf\u5929 +1 \u4e5f\u662f\u80dc\u5229\u3002",
                    lineHeight = 22.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { showEasterEgg = false }) {
                    Text("\u77e5\u9053\u4e86")
                }
            }
        )
    }

    progressEditorState?.let { state ->
        ProgressEditorDialog(
            title = state.title,
            createdAt = state.createdAt,
            initialCurrent = state.currentValue,
            initialMax = state.maxValue,
            initialNote = state.note,
            onDismiss = { progressEditorState = null },
            onSave = { currentValue, maxValue, note ->
                todoViewModel.updateProgressDetails(
                    itemId = state.itemId,
                    maxValue = maxValue,
                    currentValue = currentValue,
                    note = note
                )
                progressEditorState = null
            }
        )
    }

    noteDialogState?.let { state ->
        NoteEditorDialog(
            title = state.title,
            createdAt = state.createdAt,
            initialNote = state.note,
            onDismiss = { noteDialogState = null },
            onSave = { newNote ->
                state.onSave(newNote)
                noteDialogState = null
            }
        )
    }
}

@Composable
private fun SectionContainer(
    title: String,
    badge: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 6.dp, shape = shape, clip = false)
            .clip(shape)
            .background(SectionBackground)
            .border(1.dp, SectionBorder.copy(alpha = 0.28f), shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SectionHeader)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                color = BodyText
            )
            Text(
                text = badge,
                style = MaterialTheme.typography.labelLarge,
                color = SectionBorder,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White)
                    .border(1.dp, SectionBorder.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        HorizontalDivider(thickness = 1.dp, color = DividerSoft)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun ProgressSection(
    items: List<ProgressItem>,
    listState: LazyListState,
    onAction: (String, ProgressAction) -> Unit,
    onDelete: (String) -> Unit,
    onItemClick: (ProgressItem) -> Unit
) {
    var expandedForItemId by remember { mutableStateOf<String?>(null) }

    if (items.isEmpty()) {
        EmptySectionText("\u6682\u65e0\u8fdb\u5ea6\u9879")
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(items = items, key = { it.id }) { item ->
            SwipeDeleteItem(onDelete = { onDelete(item.id) }) {
                val cardShape = RoundedCornerShape(16.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(2.dp, cardShape, clip = false)
                        .clip(cardShape)
                        .background(Color.White)
                        .border(1.dp, DividerSoft, cardShape)
                        .clickable { onItemClick(item) }
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.title,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                            color = BodyText
                        )

                        Box {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BottomButtonDoing)
                                    .clickable {
                                        expandedForItemId =
                                            if (expandedForItemId == item.id) null else item.id
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+",
                                    fontSize = 22.sp,
                                    lineHeight = 22.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            DropdownMenu(
                                expanded = expandedForItemId == item.id,
                                onDismissRequest = { expandedForItemId = null }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("+1") },
                                    onClick = {
                                        onAction(item.id, ProgressAction.PLUS_ONE)
                                        expandedForItemId = null
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("+5") },
                                    onClick = {
                                        onAction(item.id, ProgressAction.PLUS_FIVE)
                                        expandedForItemId = null
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("-1") },
                                    onClick = {
                                        onAction(item.id, ProgressAction.MINUS_ONE)
                                        expandedForItemId = null
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("\u5b8c\u6210") },
                                    onClick = {
                                        onAction(item.id, ProgressAction.COMPLETE)
                                        expandedForItemId = null
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val progressValue = item.currentValue.toFloat() / item.maxValue.toFloat()
                        LinearProgressIndicator(
                            progress = { progressValue },
                            modifier = Modifier
                                .weight(1f)
                                .height(12.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = ProgressFill,
                            trackColor = ProgressTrack
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${item.currentValue}/${item.maxValue}",
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(SectionHeader)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = BodyText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TodoSection(
    items: List<TodoItem>,
    listState: LazyListState,
    onComplete: (String) -> Unit,
    onDelete: (String) -> Unit,
    onItemClick: (TodoItem) -> Unit
) {
    if (items.isEmpty()) {
        EmptySectionText("\u6682\u65e0\u5f85\u529e")
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(items = items, key = { it.id }) { item ->
            SwipeDeleteItem(onDelete = { onDelete(item.id) }) {
                val cardShape = RoundedCornerShape(14.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(Color.White)
                        .border(1.dp, DividerSoft, cardShape)
                        .clickable { onItemClick(item) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        color = BodyText
                    )
                    Checkbox(
                        checked = false,
                        onCheckedChange = { isChecked ->
                            if (isChecked) {
                                onComplete(item.id)
                            }
                        },
                        colors = CheckboxDefaults.colors(
                            checkedColor = BottomButtonTodo,
                            uncheckedColor = HintText,
                            checkmarkColor = Color.White
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun CompletedSection(
    items: List<CompletedEntry>,
    listState: LazyListState,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    filter: CompletedFilter,
    onFilterChange: (CompletedFilter) -> Unit,
    onDelete: (String) -> Unit,
    onItemClick: (CompletedEntry) -> Unit
) {
    var searchExpanded by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val normalizedQuery = searchQuery.trim()
    val filteredItems = items.filter { item ->
        val sourceMatched = when (filter) {
            CompletedFilter.ALL -> true
            CompletedFilter.PROGRESS -> item.source == CompletedSource.PROGRESS
            CompletedFilter.TODO -> item.source == CompletedSource.TODO
        }
        val queryMatched =
            normalizedQuery.isBlank() ||
                item.title.contains(normalizedQuery, ignoreCase = true) ||
                item.progressText.contains(normalizedQuery, ignoreCase = true) ||
                item.note.contains(normalizedQuery, ignoreCase = true)
        sourceMatched && queryMatched
    }

    LaunchedEffect(searchExpanded) {
        if (searchExpanded) {
            searchFocusRequester.requestFocus()
            keyboardController?.show()
        } else {
            keyboardController?.hide()
            focusManager.clearFocus(force = true)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (searchExpanded) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .focusRequester(searchFocusRequester),
                singleLine = true,
                label = { Text("\u641c\u7d22\u5b8c\u6210\u9879") },
                leadingIcon = { Text("\uD83D\uDD0D") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White
                ),
                trailingIcon = {
                    Text(
                        text = "\u2715",
                        modifier = Modifier
                            .clickable {
                                onSearchQueryChange("")
                                searchExpanded = false
                            }
                            .padding(horizontal = 8.dp),
                        color = HintText
                    )
                }
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompletedFilter.entries.forEach { item ->
                        FilterChip(
                            selected = item == filter,
                            onClick = { onFilterChange(item) },
                            label = { Text(item.label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(SectionHeader)
                        .border(1.dp, SectionBorder.copy(alpha = 0.3f), CircleShape)
                        .clickable {
                            searchExpanded = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "\uD83D\uDD0D", fontSize = 18.sp)
                }
            }
        }

        if (filteredItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                EmptySectionText("\u6682\u65e0\u5339\u914d\u8bb0\u5f55")
            }
            return@Column
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(items = filteredItems, key = { it.id }) { item ->
                SwipeDeleteItem(onDelete = { onDelete(item.id) }) {
                    val cardShape = RoundedCornerShape(14.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(Color.White)
                            .border(1.dp, DividerSoft, cardShape)
                            .clickable { onItemClick(item) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = BodyText
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = sourceLabel(item.source),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(SectionHeader)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelLarge,
                                color = SectionBorder
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = item.progressText,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(SectionHeader)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = SectionBorder,
                            textAlign = TextAlign.End
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptySectionText(text: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = HintText,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun BottomBar(
    onDoingClick: () -> Unit,
    onTodoClick: () -> Unit,
    onWriteClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BottomBarButton(
            label = "DOING",
            modifier = Modifier.weight(1f),
            containerColor = BottomButtonDoing,
            onClick = onDoingClick
        )
        BottomBarButton(
            label = "TODO",
            modifier = Modifier.weight(1f),
            containerColor = BottomButtonTodo,
            onClick = onTodoClick
        )
        BottomBarButton(
            label = "\u270D",
            modifier = Modifier.weight(1f),
            containerColor = BottomButtonWrite,
            onClick = onWriteClick
        )
    }
}

@Composable
private fun BottomBarButton(
    label: String,
    modifier: Modifier = Modifier,
    containerColor: Color,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = Color.White
        ),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f))
    ) {
        Text(text = label, fontWeight = FontWeight.Bold, fontSize = 17.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeDeleteItem(
    onDelete: () -> Unit,
    content: @Composable () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else {
                false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFFFE8E8))
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text(
                    text = "\u5de6\u6ed1\u5220\u9664",
                    color = Color(0xFFB42318),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    ) {
        content()
    }
}

@Composable
private fun ProgressEditorDialog(
    title: String,
    createdAt: Long,
    initialCurrent: Int,
    initialMax: Int,
    initialNote: String,
    onDismiss: () -> Unit,
    onSave: (currentValue: Int, maxValue: Int, note: String) -> Unit
) {
    var currentText by remember(initialCurrent) { mutableStateOf(initialCurrent.toString()) }
    var maxText by remember(initialMax) { mutableStateOf(initialMax.toString()) }
    var noteText by remember(initialNote) { mutableStateOf(initialNote) }
    val formatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()) }
    val formattedTime = remember(createdAt) { formatter.format(Date(createdAt)) }

    val maxValue = maxText.toIntOrNull()
    val currentValue = currentText.toIntOrNull()
    val isValid = maxValue != null && maxValue > 0 && currentValue != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "\u521b\u5efa\u65f6\u95f4\uff1a$formattedTime")
                OutlinedTextField(
                    value = currentText,
                    onValueChange = { currentText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("\u5f53\u524d\u503c") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = maxText,
                    onValueChange = { maxText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("\u6700\u5927\u503c") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("\u5907\u6ce8") }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val safeMax = maxValue ?: return@TextButton
                    val safeCurrent = (currentValue ?: 0).coerceIn(0, safeMax)
                    onSave(safeCurrent, safeMax, noteText)
                },
                enabled = isValid
            ) {
                Text("\u4fdd\u5b58")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("\u53d6\u6d88")
            }
        }
    )
}

private data class PieSlice(val title: String, val value: Float, val color: Color)

private data class ScatterPoint(
    val title: String,
    val timestamp: Long,
    val source: CompletedSource,
    val color: Color
)

private data class ScatterChartData(
    val points: List<ScatterPoint>,
    val categories: List<String>,
    val categoryCounts: Map<String, Int>,
    val minTimestamp: Long,
    val maxTimestamp: Long
)

private data class ProgressLinePoint(val timestamp: Long, val current: Int, val max: Int)

private data class ProgressLineSeries(
    val title: String,
    val color: Color,
    val points: List<ProgressLinePoint>
)

private data class TimeBucket(val label: String, val count: Int)

private data class ParsedProgressText(val current: Int, val max: Int, val action: String)

private val chartPalette = listOf(
    Color(0xFF2F6BFF),
    Color(0xFF25A56A),
    Color(0xFFE88E2A),
    Color(0xFFCC4A8B),
    Color(0xFF5B4AE8),
    Color(0xFF00A3A3),
    Color(0xFFB9770E),
    Color(0xFFE74C3C)
)

private val progressTextRegex = Regex("^(\\d+)/(\\d+)\\s*\\(([^)]+)\\)$")

@Composable
private fun StatsDialogContent(
    progressItems: List<ProgressItem>,
    todoItems: List<TodoItem>,
    completedItems: List<CompletedEntry>
) {
    val pieSlices = remember(progressItems, todoItems, completedItems) {
        buildRecentPieSlices(progressItems, todoItems, completedItems)
    }
    val scatterData = remember(progressItems, todoItems, completedItems) {
        buildScatterChartData(progressItems, todoItems, completedItems)
    }
    val lineSeries = remember(completedItems) {
        buildRecentCompletedProgressSeries(completedItems)
    }
    val timeBuckets = remember(progressItems, todoItems, completedItems) {
        buildTimeBuckets(progressItems, todoItems, completedItems)
    }
    val formatter = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 470.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "\u603b\u89c8\uff1a\u8fdb\u5ea6 ${progressItems.size} \u6761 | \u5f85\u529e ${todoItems.size} \u6761 | \u5df2\u5b8c\u6210\u8bb0\u5f55 ${completedItems.size} \u6761",
            style = MaterialTheme.typography.bodyMedium
        )

        StatsSectionCard("\u0031\u002e \u6700\u8fd1\u5728\u505a\u4ec0\u4e48\uff08\u6700\u8fd1\u0037\u5929\uff09") {
            if (pieSlices.isEmpty()) {
                Text("\u6682\u65e0\u6570\u636e")
            } else {
                RecentWorkPieChart(pieSlices)
            }
        }

        StatsSectionCard("\u0032\u002e \u67d0\u4e00\u6bb5\u65f6\u95f4\u5728\u505a\u4ec0\u4e48\uff08\u6700\u8fd1\u0031\u0034\u5929\uff09") {
            if (scatterData == null) {
                Text("\u6682\u65e0\u6570\u636e")
            } else {
                WorkScatterChart(scatterData, formatter)
            }
        }

        StatsSectionCard("\u0033\u002e \u505a\u5b8c\u4e86\u7684\u9879\u76ee\uff08\u6700\u8fd1\u5b8c\u6210\u7684\u0035\u4e2a\u8fdb\u5ea6\u8ffd\u8e2a\uff09") {
            if (lineSeries.isEmpty()) {
                Text("\u6682\u65e0\u5df2\u5b8c\u6210\u8fdb\u5ea6\u8ffd\u8e2a\u8bb0\u5f55")
            } else {
                CompletedProgressLineChart(lineSeries, formatter)
            }
        }

        StatsSectionCard("\u0034\u002e \u505a\u4e8b\u65f6\u95f4\u5206\u5e03") {
            TimeDistributionBarChart(timeBuckets)
        }
    }
}

@Composable
private fun StatsSectionCard(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .border(1.dp, DividerSoft, RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = BodyText
        )
        content()
    }
}

@Composable
private fun RecentWorkPieChart(slices: List<PieSlice>) {
    val total = slices.sumOf { it.value.toDouble() }.toFloat().coerceAtLeast(1f)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
    ) {
        val diameter = minOf(size.width, size.height)
        val left = (size.width - diameter) / 2f
        val top = (size.height - diameter) / 2f
        var startAngle = -90f
        slices.forEach { slice ->
            val sweep = 360f * (slice.value / total)
            drawArc(
                color = slice.color,
                startAngle = startAngle,
                sweepAngle = sweep,
                useCenter = true,
                topLeft = Offset(left, top),
                size = Size(diameter, diameter)
            )
            startAngle += sweep
        }
        drawCircle(
            color = Color.White,
            radius = diameter * 0.28f,
            center = Offset(size.width / 2f, size.height / 2f)
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        slices.forEach { slice ->
            val percent = (slice.value / total) * 100f
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(slice.color)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${slice.title}  ${"%.1f".format(percent)}%",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun WorkScatterChart(data: ScatterChartData, formatter: SimpleDateFormat) {
    val categoryIndex = remember(data.categories) {
        data.categories.withIndex().associate { it.value to it.index }
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(SectionHeader)
    ) {
        val left = 28f
        val right = size.width - 10f
        val top = 12f
        val bottom = size.height - 22f
        val plotWidth = (right - left).coerceAtLeast(1f)
        val plotHeight = (bottom - top).coerceAtLeast(1f)

        drawLine(Color(0xFF8EA0B3), Offset(left, top), Offset(left, bottom), strokeWidth = 2f)
        drawLine(Color(0xFF8EA0B3), Offset(left, bottom), Offset(right, bottom), strokeWidth = 2f)

        val timeRange = (data.maxTimestamp - data.minTimestamp).coerceAtLeast(1L).toFloat()
        val levelCount = data.categories.size.coerceAtLeast(1)
        repeat(levelCount) { idx ->
            val ratio = if (levelCount == 1) 0.5f else idx.toFloat() / (levelCount - 1).toFloat()
            val y = top + ratio * plotHeight
            drawLine(
                color = Color(0x334A5D70),
                start = Offset(left, y),
                end = Offset(right, y),
                strokeWidth = 1f
            )
        }

        data.points.forEach { point ->
            val xRatio = (point.timestamp - data.minTimestamp).toFloat() / timeRange
            val x = left + xRatio * plotWidth
            val idx = categoryIndex[point.title] ?: 0
            val yRatio =
                if (levelCount == 1) 0.5f else idx.toFloat() / (levelCount - 1).toFloat()
            val y = top + yRatio * plotHeight
            drawCircle(color = point.color, radius = 4.5f, center = Offset(x, y))
        }
    }

    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = formatter.format(Date(data.minTimestamp)),
            style = MaterialTheme.typography.bodyMedium,
            color = HintText,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = formatter.format(Date(data.maxTimestamp)),
            style = MaterialTheme.typography.bodyMedium,
            color = HintText,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        data.categories.forEach { title ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(colorForTitle(title))
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "$title (${data.categoryCounts[title] ?: 0})",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CompletedProgressLineChart(
    seriesList: List<ProgressLineSeries>,
    formatter: SimpleDateFormat
) {
    val allPoints = seriesList.flatMap { it.points }
    val minTimestamp = allPoints.minOfOrNull { it.timestamp } ?: return
    val maxTimestamp = allPoints.maxOfOrNull { it.timestamp } ?: return
    val maxValue = allPoints.maxOfOrNull { it.max }?.coerceAtLeast(1) ?: 1

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(230.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(SectionHeader)
    ) {
        val left = 30f
        val right = size.width - 10f
        val top = 12f
        val bottom = size.height - 24f
        val plotWidth = (right - left).coerceAtLeast(1f)
        val plotHeight = (bottom - top).coerceAtLeast(1f)

        drawLine(Color(0xFF8EA0B3), Offset(left, top), Offset(left, bottom), strokeWidth = 2f)
        drawLine(Color(0xFF8EA0B3), Offset(left, bottom), Offset(right, bottom), strokeWidth = 2f)

        val timeRange = (maxTimestamp - minTimestamp).coerceAtLeast(1L).toFloat()
        seriesList.forEach { series ->
            val ordered = series.points.sortedBy { it.timestamp }
            ordered.zipWithNext().forEach { (p1, p2) ->
                val x1 = left + (p1.timestamp - minTimestamp).toFloat() / timeRange * plotWidth
                val x2 = left + (p2.timestamp - minTimestamp).toFloat() / timeRange * plotWidth
                val y1 = top + (1f - p1.current.toFloat() / maxValue.toFloat()) * plotHeight
                val y2 = top + (1f - p2.current.toFloat() / maxValue.toFloat()) * plotHeight
                drawLine(
                    color = series.color,
                    start = Offset(x1, y1),
                    end = Offset(x2, y2),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
            }
            ordered.forEach { point ->
                val x = left + (point.timestamp - minTimestamp).toFloat() / timeRange * plotWidth
                val y = top + (1f - point.current.toFloat() / maxValue.toFloat()) * plotHeight
                drawCircle(color = series.color, radius = 4f, center = Offset(x, y))
            }
        }
    }

    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = formatter.format(Date(minTimestamp)),
            style = MaterialTheme.typography.bodyMedium,
            color = HintText,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = formatter.format(Date(maxTimestamp)),
            style = MaterialTheme.typography.bodyMedium,
            color = HintText,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        seriesList.forEach { series ->
            val last = series.points.maxByOrNull { it.timestamp }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(series.color)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (last == null) series.title else "${series.title} (${last.current}/${last.max})",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TimeDistributionBarChart(buckets: List<TimeBucket>) {
    val maxCount = buckets.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(170.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(SectionHeader)
    ) {
        val left = 10f
        val right = size.width - 10f
        val top = 10f
        val bottom = size.height - 26f
        val plotWidth = (right - left).coerceAtLeast(1f)
        val plotHeight = (bottom - top).coerceAtLeast(1f)
        val gap = 8f
        val barWidth = ((plotWidth - gap * (buckets.size - 1)) / buckets.size).coerceAtLeast(4f)

        drawLine(Color(0xFF8EA0B3), Offset(left, bottom), Offset(right, bottom), strokeWidth = 2f)

        buckets.forEachIndexed { index, bucket ->
            val ratio = bucket.count.toFloat() / maxCount.toFloat()
            val barHeight = ratio * plotHeight
            val x = left + index * (barWidth + gap)
            val y = bottom - barHeight
            drawRoundRect(
                color = BottomButtonDoing.copy(alpha = 0.75f),
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f)
            )
        }
    }

    Row(modifier = Modifier.fillMaxWidth()) {
        buckets.forEach { bucket ->
            Text(
                text = bucket.label,
                style = MaterialTheme.typography.labelLarge,
                color = HintText,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
        }
    }
    Row(modifier = Modifier.fillMaxWidth()) {
        buckets.forEach { bucket ->
            Text(
                text = bucket.count.toString(),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun buildRecentPieSlices(
    progressItems: List<ProgressItem>,
    todoItems: List<TodoItem>,
    completedItems: List<CompletedEntry>
): List<PieSlice> {
    val now = System.currentTimeMillis()
    val recentStart = now - 7L * 24L * 60L * 60L * 1000L
    val aggregate = linkedMapOf<String, Float>()

    completedItems
        .asSequence()
        .filter { it.createdAt >= recentStart }
        .forEach { entry ->
            val parsed = parseProgressText(entry.progressText)
            val value = when {
                parsed != null -> impactFromAction(parsed)
                entry.source == CompletedSource.TODO -> 1f
                else -> 1f
            }
            aggregate[entry.title] = (aggregate[entry.title] ?: 0f) + value
        }

    if (aggregate.isEmpty()) {
        progressItems.forEach { item ->
            val value = item.currentValue.coerceAtLeast(1).toFloat()
            aggregate[item.title] = (aggregate[item.title] ?: 0f) + value
        }
        todoItems.forEach { item ->
            aggregate[item.title] = (aggregate[item.title] ?: 0f) + 1f
        }
    }

    val sorted = aggregate.entries.sortedByDescending { it.value }
    if (sorted.isEmpty()) return emptyList()

    val topEntries = sorted.take(6).map { it.key to it.value }.toMutableList()
    if (sorted.size > 6) {
        val other = sorted.drop(6).sumOf { it.value.toDouble() }.toFloat()
        if (other > 0f) topEntries.add("\u5176\u4ed6" to other)
    }

    return topEntries.mapIndexed { index, (title, value) ->
        PieSlice(
            title = title,
            value = value,
            color = chartPalette[index % chartPalette.size]
        )
    }
}

private fun buildScatterChartData(
    progressItems: List<ProgressItem>,
    todoItems: List<TodoItem>,
    completedItems: List<CompletedEntry>
): ScatterChartData? {
    val now = System.currentTimeMillis()
    val recentStart = now - 14L * 24L * 60L * 60L * 1000L
    val points = mutableListOf<ScatterPoint>()

    progressItems.forEach { item ->
        if (item.createdAt >= recentStart) {
            points.add(
                ScatterPoint(
                    title = item.title,
                    timestamp = item.createdAt,
                    source = CompletedSource.PROGRESS,
                    color = colorForTitle(item.title)
                )
            )
        }
    }
    todoItems.forEach { item ->
        if (item.createdAt >= recentStart) {
            points.add(
                ScatterPoint(
                    title = item.title,
                    timestamp = item.createdAt,
                    source = CompletedSource.TODO,
                    color = colorForTitle(item.title)
                )
            )
        }
    }
    completedItems.forEach { item ->
        if (item.createdAt >= recentStart && item.source != CompletedSource.UNKNOWN) {
            points.add(
                ScatterPoint(
                    title = item.title,
                    timestamp = item.createdAt,
                    source = item.source,
                    color = colorForTitle(item.title)
                )
            )
        }
    }

    if (points.isEmpty()) return null

    val categoryCounts = points.groupingBy { it.title }.eachCount()
    val categories = categoryCounts.entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .take(8)
        .map { it.key }
    val filteredPoints = points.filter { it.title in categories }
    if (filteredPoints.isEmpty()) return null

    return ScatterChartData(
        points = filteredPoints.sortedBy { it.timestamp },
        categories = categories,
        categoryCounts = categoryCounts,
        minTimestamp = filteredPoints.minOf { it.timestamp },
        maxTimestamp = filteredPoints.maxOf { it.timestamp }
    )
}

private fun buildRecentCompletedProgressSeries(
    completedItems: List<CompletedEntry>
): List<ProgressLineSeries> {
    val grouped = completedItems
        .asSequence()
        .filter { it.source == CompletedSource.PROGRESS }
        .mapNotNull { entry ->
            val parsed = parseProgressText(entry.progressText) ?: return@mapNotNull null
            Triple(entry, parsed, entry.title)
        }
        .groupBy { it.third }

    if (grouped.isEmpty()) return emptyList()

    val completedTitleWithTime = grouped.mapNotNull { (title, records) ->
        val latestCompletion = records
            .filter { (_, parsed, _) -> parsed.current >= parsed.max }
            .maxOfOrNull { (entry, _, _) -> entry.createdAt }
            ?: return@mapNotNull null
        title to latestCompletion
    }.sortedByDescending { it.second }
        .take(5)

    return completedTitleWithTime.map { (title, _) ->
        val points = grouped[title]
            .orEmpty()
            .sortedBy { (entry, _, _) -> entry.createdAt }
            .map { (entry, parsed, _) ->
                ProgressLinePoint(
                    timestamp = entry.createdAt,
                    current = parsed.current,
                    max = parsed.max
                )
            }
        ProgressLineSeries(title = title, color = colorForTitle(title), points = points)
    }
}

private fun buildTimeBuckets(
    progressItems: List<ProgressItem>,
    todoItems: List<TodoItem>,
    completedItems: List<CompletedEntry>
): List<TimeBucket> {
    val labels = listOf("0-10", "10-12", "12-14", "14-16", "16-18", "18-20", "20-22", "22-24")
    val counts = IntArray(labels.size)

    val timestamps = buildList {
        addAll(progressItems.map { it.createdAt })
        addAll(todoItems.map { it.createdAt })
        addAll(completedItems.map { it.createdAt })
    }
    timestamps.forEach { timestamp ->
        val hour = Calendar.getInstance().apply { timeInMillis = timestamp }.get(Calendar.HOUR_OF_DAY)
        val index = if (hour < 10) 0 else 1 + ((hour - 10) / 2).coerceIn(0, 6)
        counts[index]++
    }

    return labels.mapIndexed { idx, label -> TimeBucket(label, counts[idx]) }
}

private fun parseProgressText(progressText: String): ParsedProgressText? {
    val match = progressTextRegex.matchEntire(progressText.trim()) ?: return null
    val current = match.groupValues[1].toIntOrNull() ?: return null
    val max = match.groupValues[2].toIntOrNull() ?: return null
    val action = match.groupValues[3]
    if (max <= 0) return null
    return ParsedProgressText(current = current, max = max, action = action)
}

private fun impactFromAction(parsed: ParsedProgressText): Float {
    val action = parsed.action.trim()
    val delta = action.toIntOrNull()
    return when {
        delta != null -> abs(delta).coerceAtLeast(1).toFloat()
        action == "\u5b8c\u6210" -> parsed.current.coerceAtLeast(1).toFloat()
        else -> parsed.current.coerceAtLeast(1).toFloat()
    }
}

private fun colorForTitle(title: String): Color {
    val safeHash = if (title.hashCode() == Int.MIN_VALUE) 0 else abs(title.hashCode())
    return chartPalette[safeHash % chartPalette.size]
}

private fun sourceLabel(source: CompletedSource): String {
    return when (source) {
        CompletedSource.PROGRESS -> "\u8fdb\u5ea6\u8ffd\u8e2a"
        CompletedSource.TODO -> "\u5f85\u529e\u5b8c\u6210"
        CompletedSource.UNKNOWN -> "\u672a\u77e5\u6765\u6e90"
    }
}

private fun writeTextToUri(context: Context, uri: Uri, content: String): Boolean {
    val outputStream = context.contentResolver.openOutputStream(uri) ?: return false
    return runCatching {
        outputStream.bufferedWriter().use { writer ->
            writer.write(content)
        }
        true
    }.getOrDefault(false)
}

@Composable
private fun CreateProgressDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, maxValue: Int, currentValue: Int, note: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var maxValueText by remember { mutableStateOf("100") }
    var currentValueText by remember { mutableStateOf("0") }
    var note by remember { mutableStateOf("") }

    val maxValue = maxValueText.toIntOrNull()
    val currentValue = currentValueText.toIntOrNull()
    val isValid = title.isNotBlank() && maxValue != null && maxValue > 0 && currentValue != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("\u65b0\u5efa\u8fdb\u5ea6\u8ffd\u8e2a") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("\u6807\u9898") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = maxValueText,
                    onValueChange = { maxValueText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("\u6700\u5927\u503c") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = currentValueText,
                    onValueChange = { currentValueText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("\u5f53\u524d\u503c") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("\u5907\u6ce8") }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val safeMax = maxValue ?: return@TextButton
                    val safeCurrent = (currentValue ?: 0).coerceIn(0, safeMax)
                    onConfirm(title, safeMax, safeCurrent, note)
                    onDismiss()
                },
                enabled = isValid
            ) {
                Text("\u521b\u5efa")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("\u53d6\u6d88")
            }
        }
    )
}

@Composable
private fun CreateTodoDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, note: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("\u65b0\u5efa\u5f85\u529e") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("\u6807\u9898") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("\u5907\u6ce8") }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(title, note)
                    onDismiss()
                },
                enabled = title.isNotBlank()
            ) {
                Text("\u521b\u5efa")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("\u53d6\u6d88")
            }
        }
    )
}

@Composable
private fun NoteEditorDialog(
    title: String,
    createdAt: Long,
    initialNote: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var noteText by remember(initialNote) { mutableStateOf(initialNote) }
    val formatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()) }
    val formattedTime = remember(createdAt) { formatter.format(Date(createdAt)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text = "\u521b\u5efa\u65f6\u95f4\uff1a$formattedTime")
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("\u5907\u6ce8") }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(noteText) }) {
                Text("\u4fdd\u5b58")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("\u5173\u95ed")
            }
        }
    )
}
