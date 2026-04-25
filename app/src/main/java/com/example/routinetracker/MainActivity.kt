package com.example.routinetracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.routinetracker.data.TaskEntity
import com.example.routinetracker.domain.RoutineRules
import com.example.routinetracker.ui.RoutineUiState
import com.example.routinetracker.ui.RoutineViewModel
import com.example.routinetracker.ui.theme.RoutineTrackerTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RoutineTrackerTheme {
                val viewModel: RoutineViewModel = viewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                RoutineTrackerScreen(
                    uiState = uiState,
                    onPreviousDay = viewModel::showPreviousDay,
                    onNextDay = viewModel::showNextDay,
                    onTaskChecked = viewModel::toggleTask,
                    onSaveWeeklyPlan = viewModel::saveWeeklyPlan,
                    onSimulateNextDay = viewModel::simulateNextDayForDebug,
                    onForceRunBacklogWorker = viewModel::forceRunBacklogWorkerForDebug
                )
            }
        }
    }
}

@Composable
fun RoutineTrackerScreen(
    uiState: RoutineUiState,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onTaskChecked: (String, Boolean) -> Unit,
    onSaveWeeklyPlan: (Set<Int>) -> Unit,
    onSimulateNextDay: () -> Unit,
    onForceRunBacklogWorker: () -> Unit
) {
    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            DateHeader(
                uiState = uiState,
                onPreviousDay = onPreviousDay,
                onNextDay = onNextDay
            )

            if (uiState.showWeeklySelector) {
                WeeklyDaySelector(
                    uiState = uiState,
                    onSaveWeeklyPlan = onSaveWeeklyPlan
                )
            }

            if (BuildConfig.DEBUG) {
                DebugToolsSection(
                    onSimulateNextDay = onSimulateNextDay,
                    onForceRunBacklogWorker = onForceRunBacklogWorker
                )
            }

            if (uiState.backlogTasks.isNotEmpty()) {
                BacklogSection(
                    tasks = uiState.backlogTasks,
                    onTaskChecked = onTaskChecked
                )
            }

            TaskSection(
                title = "Today's Tasks",
                tasks = uiState.todayTasks,
                emptyText = "No routine tasks for this date.",
                onTaskChecked = onTaskChecked
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun DebugToolsSection(
    onSimulateNextDay: () -> Unit,
    onForceRunBacklogWorker: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Debug Tools",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onSimulateNextDay,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Simulate\nNext Day")
                }
                OutlinedButton(
                    onClick = onForceRunBacklogWorker,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Force Run\nBacklog Worker")
                }
            }
        }
    }
}

@Composable
private fun DateHeader(
    uiState: RoutineUiState,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit
) {
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, d MMM yyyy") }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Current Date",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = uiState.selectedDate.format(dateFormatter),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onPreviousDay,
                    enabled = uiState.canGoPrevious,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Previous")
                }
                OutlinedButton(
                    onClick = onNextDay,
                    enabled = uiState.canGoNext,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Next")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = {},
                    label = { Text("${uiState.completedCount} completed") }
                )
                AssistChip(
                    onClick = {},
                    label = { Text("${uiState.pendingCount} pending") }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun WeeklyDaySelector(
    uiState: RoutineUiState,
    onSaveWeeklyPlan: (Set<Int>) -> Unit
) {
    var selectedDays by remember(uiState.weekStart, uiState.weeklyPlan) {
        mutableStateOf(uiState.weeklyPlan?.selectedDayValues()?.toSet().orEmpty())
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Select 3 Days This Week",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Text(
                text = "These days will show LinkedIn, recruiter, profile visibility, and ML analysis tasks.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RoutineRules.selectableWeekDays().forEach { day ->
                    val selected = day.value in selectedDays
                    FilterChip(
                        selected = selected,
                        onClick = {
                            selectedDays = when {
                                selected -> selectedDays - day.value
                                selectedDays.size < 3 -> selectedDays + day.value
                                else -> selectedDays
                            }
                        },
                        label = { Text(day.shortLabel()) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${selectedDays.size}/3 selected",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Button(
                    onClick = { onSaveWeeklyPlan(selectedDays) },
                    enabled = selectedDays.size == 3,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Text("Save")
                }
            }
        }
    }
}

@Composable
private fun BacklogSection(
    tasks: List<TaskEntity>,
    onTaskChecked: (String, Boolean) -> Unit
) {
    val dateFormatter = remember { DateTimeFormatter.ofPattern("d MMM") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Backlog Tasks",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        tasks.groupBy { it.originalDate }.forEach { (originalDate, groupedTasks) ->
            val labelDate = runCatching {
                LocalDate.parse(originalDate).format(dateFormatter)
            }.getOrDefault(originalDate)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Backlog from $labelDate",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                groupedTasks.forEach { task ->
                    TaskRow(
                        task = task,
                        onTaskChecked = onTaskChecked
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskSection(
    title: String,
    tasks: List<TaskEntity>,
    emptyText: String,
    onTaskChecked: (String, Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        if (tasks.isEmpty()) {
            Text(
                text = emptyText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            tasks.forEach { task ->
                TaskRow(
                    task = task,
                    onTaskChecked = onTaskChecked
                )
            }
        }
    }
}

@Composable
private fun TaskRow(
    task: TaskEntity,
    onTaskChecked: (String, Boolean) -> Unit
) {
    val backgroundColor = if (task.isBacklog) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val textColor = if (task.isBacklog) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .clickable { onTaskChecked(task.id, !task.isCompleted) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = task.isCompleted,
            onCheckedChange = { checked -> onTaskChecked(task.id, checked) },
            modifier = Modifier.size(44.dp)
        )
        Text(
            text = task.title,
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = textColor,
            textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null
        )
    }
}

private fun DayOfWeek.shortLabel(): String = when (this) {
    DayOfWeek.MONDAY -> "Mon"
    DayOfWeek.TUESDAY -> "Tue"
    DayOfWeek.WEDNESDAY -> "Wed"
    DayOfWeek.THURSDAY -> "Thu"
    DayOfWeek.FRIDAY -> "Fri"
    DayOfWeek.SATURDAY -> "Sat"
    DayOfWeek.SUNDAY -> "Sun"
}

@Preview(showBackground = true)
@Composable
private fun RoutineTrackerPreview() {
    val date = LocalDate.of(2026, 4, 26)
    RoutineTrackerTheme {
        RoutineTrackerScreen(
            uiState = RoutineUiState.from(
                selectedDate = date,
                tasks = listOf(
                    TaskEntity(
                        id = "preview-study",
                        title = "Study (5 hours fixed)",
                        date = date.toString(),
                        isCompleted = true,
                        isBacklog = false,
                        originalDate = date.toString(),
                        sortOrder = 10
                    ),
                    TaskEntity(
                        id = "preview-dsa",
                        title = "DSA (2 problems)",
                        date = date.toString(),
                        isCompleted = false,
                        isBacklog = false,
                        originalDate = date.toString(),
                        sortOrder = 20
                    ),
                    TaskEntity(
                        id = "preview-backlog",
                        title = "Reading (30 min)",
                        date = date.toString(),
                        isCompleted = false,
                        isBacklog = true,
                        originalDate = date.minusDays(1).toString(),
                        sortOrder = 50
                    )
                ),
                weeklyPlan = null
            ),
            onPreviousDay = {},
            onNextDay = {},
            onTaskChecked = { _, _ -> },
            onSaveWeeklyPlan = {},
            onSimulateNextDay = {},
            onForceRunBacklogWorker = {}
        )
    }
}
