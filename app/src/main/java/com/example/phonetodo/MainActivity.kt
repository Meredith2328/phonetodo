package com.example.phonetodo

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import java.util.Date
import java.util.Locale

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
    var completedFilter by remember { mutableStateOf(CompletedFilter.ALL) }
    var completedSearchQuery by remember { mutableStateOf("") }
    var pendingBackupJson by remember { mutableStateOf<String?>(null) }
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
                onAction = todoViewModel::applyProgressAction,
                onItemClick = { item ->
                    noteDialogState = NoteDialogState(
                        title = item.title,
                        createdAt = item.createdAt,
                        note = item.note,
                        onSave = { updatedNote ->
                            todoViewModel.updateProgressNote(item.id, updatedNote)
                        }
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
                Text("\u53ef\u9009\u62e9\u5bfc\u51fa JSON \u5907\u4efd\uff0c\u6216\u89e6\u53d1\u5f69\u86cb\u3002")
            },
            confirmButton = {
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
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showWriteActionDialog = false
                        showEasterEgg = true
                    }
                ) {
                    Text("\u770b\u770b\u5f69\u86cb")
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

@Composable
private fun TodoSection(
    items: List<TodoItem>,
    listState: LazyListState,
    onComplete: (String) -> Unit,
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

@Composable
private fun CompletedSection(
    items: List<CompletedEntry>,
    listState: LazyListState,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    filter: CompletedFilter,
    onFilterChange: (CompletedFilter) -> Unit,
    onItemClick: (CompletedEntry) -> Unit
) {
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

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("\u641c\u7d22\u5b8c\u6210\u9879") }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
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
