package com.example.simpleto_dolist

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.simpleto_dolist.data.AppDatabase
import com.example.simpleto_dolist.data.TaskDao
import com.example.simpleto_dolist.data.TaskEntity
import com.example.simpleto_dolist.ui.theme.SimpleToDoListTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val taskDao = AppDatabase.getDatabase(applicationContext).taskDao()

        setContent {
            SimpleToDoListTheme {
                TodoApp(taskDao = taskDao)
            }
        }
    }
}

sealed class Screen {
    data object TaskList : Screen()
    data object AddTask : Screen()
    data class EditTask(val task: TaskEntity) : Screen()
    data object About : Screen()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoApp(taskDao: TaskDao) {
    val tasks by taskDao.getAllTasks().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var currentScreen by remember { mutableStateOf<Screen>(Screen.TaskList) }
    var taskPendingDelete by remember { mutableStateOf<TaskEntity?>(null) }

    val screenTitle = when (currentScreen) {
        Screen.TaskList -> "Simple To-Do List"
        Screen.AddTask -> "Add a Task"
        is Screen.EditTask -> "Edit Task"
        Screen.About -> "About This App"
    }

    val showBottomBar = currentScreen is Screen.TaskList || currentScreen is Screen.About

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = screenTitle, fontWeight = FontWeight.SemiBold) }
            )
        },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentScreen is Screen.TaskList,
                        onClick = { currentScreen = Screen.TaskList },
                        icon = { Text("✓") },
                        label = { Text("Tasks") }
                    )
                    NavigationBarItem(
                        selected = currentScreen is Screen.About,
                        onClick = { currentScreen = Screen.About },
                        icon = { Text("i") },
                        label = { Text("About") }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            when (val screen = currentScreen) {
                Screen.TaskList -> TaskListScreen(
                    tasks = tasks,
                    onAddClick = { currentScreen = Screen.AddTask },
                    onToggleComplete = { task, isCompleted ->
                        scope.launch {
                            taskDao.updateCompletion(task.id, isCompleted)
                        }
                    },
                    onEditClick = { task -> currentScreen = Screen.EditTask(task) },
                    onDeleteClick = { task -> taskPendingDelete = task }
                )

                Screen.AddTask -> AddEditTaskScreen(
                    initialTask = null,
                    onSave = { title, note, _ ->
                        scope.launch {
                            taskDao.insertTask(
                                TaskEntity(
                                    title = title,
                                    note = note,
                                    isCompleted = false
                                )
                            )
                            currentScreen = Screen.TaskList
                        }
                    },
                    onCancel = { currentScreen = Screen.TaskList }
                )

                is Screen.EditTask -> AddEditTaskScreen(
                    initialTask = screen.task,
                    onSave = { title, note, isCompleted ->
                        scope.launch {
                            taskDao.updateTask(
                                screen.task.copy(
                                    title = title,
                                    note = note,
                                    isCompleted = isCompleted
                                )
                            )
                            currentScreen = Screen.TaskList
                        }
                    },
                    onCancel = { currentScreen = Screen.TaskList }
                )

                Screen.About -> AboutScreen(
                    onBackToTasks = { currentScreen = Screen.TaskList }
                )
            }
        }
    }

    taskPendingDelete?.let { task ->
        AlertDialog(
            onDismissRequest = { taskPendingDelete = null },
            title = { Text("Delete Task") },
            text = { Text("Are you sure you want to delete \"${task.title}\"?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            taskDao.deleteTask(task)
                            taskPendingDelete = null
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { taskPendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun TaskListScreen(
    tasks: List<TaskEntity>,
    onAddClick: () -> Unit,
    onToggleComplete: (TaskEntity, Boolean) -> Unit,
    onEditClick: (TaskEntity) -> Unit,
    onDeleteClick: (TaskEntity) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Button(
            onClick = onAddClick,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("+ Add New Task")
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (tasks.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No tasks yet. Tap \"+ Add New Task\" to get started.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(items = tasks, key = { it.id }) { task ->
                    TaskItemCard(
                        task = task,
                        onToggleComplete = { checked -> onToggleComplete(task, checked) },
                        onEditClick = { onEditClick(task) },
                        onDeleteClick = { onDeleteClick(task) }
                    )
                }
            }
        }
    }
}

@Composable
fun TaskItemCard(
    task: TaskEntity,
    onToggleComplete: (Boolean) -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Checkbox(
                    checked = task.isCompleted,
                    onCheckedChange = onToggleComplete
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp)
                ) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleMedium,
                        textDecoration = if (task.isCompleted) {
                            TextDecoration.LineThrough
                        } else {
                            TextDecoration.None
                        }
                    )
                    if (!task.note.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = task.note,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(onClick = onEditClick) {
                    Text("Edit")
                }
                TextButton(
                    onClick = onDeleteClick,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Delete")
                }
            }
        }
    }
}

@Composable
fun AddEditTaskScreen(
    initialTask: TaskEntity?,
    onSave: (title: String, note: String?, isCompleted: Boolean) -> Unit,
    onCancel: () -> Unit
) {
    val isEditing = initialTask != null
    var title by remember(initialTask) { mutableStateOf(initialTask?.title.orEmpty()) }
    var note by remember(initialTask) { mutableStateOf(initialTask?.note.orEmpty()) }
    var isCompleted by remember(initialTask) { mutableStateOf(initialTask?.isCompleted ?: false) }
    var showTitleError by remember(initialTask) { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = {
                title = it
                if (showTitleError && it.isNotBlank()) {
                    showTitleError = false
                }
            },
            label = { Text("Task title") },
            singleLine = true,
            isError = showTitleError,
            supportingText = if (showTitleError) {
                { Text("Task title cannot be empty.") }
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Note (optional)") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        if (isEditing) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = isCompleted,
                    onCheckedChange = { isCompleted = it }
                )
                Text(text = "Status: Completed")
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = {
                    val trimmedTitle = title.trim()
                    if (trimmedTitle.isEmpty()) {
                        showTitleError = true
                    } else {
                        val trimmedNote = note.trim().ifEmpty { null }
                        onSave(trimmedTitle, trimmedNote, isCompleted)
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(if (isEditing) "Update" else "Save Task")
            }

            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.weight(1f)
            ) {
                Text("Cancel")
            }
        }
    }
}

@Composable
fun AboutScreen(onBackToTasks: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Simple To-Do List",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Version: 1.0",
            style = MaterialTheme.typography.bodyLarge
        )
        Text(
            text = "Purpose: organize daily tasks",
            style = MaterialTheme.typography.bodyLarge
        )
        Text(
            text = "Data is stored on this device.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(8.dp))

        Button(onClick = onBackToTasks) {
            Text("Back to Tasks")
        }
    }
}