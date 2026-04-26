package com.example.routinetracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import java.time.Instant
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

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
                    onDateSelected = { pickedDate ->
                        val targetDate = RoutineRules.clampToRange(pickedDate)
                        val daysBetween = ChronoUnit.DAYS.between(uiState.selectedDate, targetDate)
                        val steps = if (daysBetween < 0) -daysBetween else daysBetween

                        repeat(steps.toInt()) {
                            if (daysBetween > 0) {
                                viewModel.showNextDay()
                            } else {
                                viewModel.showPreviousDay()
                            }
                        }
                    },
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
    onDateSelected: (LocalDate) -> Unit,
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
                onNextDay = onNextDay,
                onDateSelected = onDateSelected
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
                    isEditable = uiState.isEditable,
                    tasks = uiState.backlogTasks,
                    onTaskChecked = onTaskChecked
                )
            }

            TaskSection(
                title = "Today's Tasks",
                isEditable = uiState.isEditable,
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
    onNextDay: () -> Unit,
    onDateSelected: (LocalDate) -> Unit
) {
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, d MMM yyyy") }
    var showDatePicker by remember { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = uiState.selectedDate.toDatePickerMillis()
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showDatePicker = true },
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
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

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis
                            ?.toLocalDateFromDatePicker()
                            ?.let(onDateSelected)
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun WeeklyDaySelector(
    uiState: RoutineUiState,
    onSaveWeeklyPlan: (Set<Int>) -> Unit
) {
    val defaultSelectedDays = remember {
        setOf(
            DayOfWeek.TUESDAY.value,
            DayOfWeek.THURSDAY.value,
            DayOfWeek.FRIDAY.value
        )
    }
    val storedSelectedDays = uiState.weeklyPlan?.selectedDayValues()?.toSet().orEmpty()
    var selectedDays by remember(uiState.weekStart, uiState.weeklyPlan) {
        mutableStateOf(
            if (storedSelectedDays.size < 3) {
                defaultSelectedDays
            } else {
                storedSelectedDays
            }
        )
    }

    LaunchedEffect(uiState.weekStart, storedSelectedDays) {
        if (uiState.showWeeklySelector && storedSelectedDays.size < 3) {
            onSaveWeeklyPlan(defaultSelectedDays)
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Select 3 Days This Week",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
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
                        label = {
                            Text(
                                text = day.shortLabel(),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Color.Transparent,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outline,
                            selectedBorderColor = MaterialTheme.colorScheme.primary
                        )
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
    isEditable: Boolean,
    tasks: List<TaskEntity>,
    onTaskChecked: (String, Boolean) -> Unit
) {
    val dateFormatter = remember { DateTimeFormatter.ofPattern("d MMM") }
    var isExpanded by remember { mutableStateOf(true) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .clickable { isExpanded = !isExpanded },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Backlog Tasks",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (isExpanded) "v" else ">",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (!isExpanded) return@Column

        tasks.groupBy { it.originalDate }.forEach { (originalDate, groupedTasks) ->
            val labelDate = runCatching {
                LocalDate.parse(originalDate).format(dateFormatter)
            }.getOrDefault(originalDate)

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Backlog from $labelDate",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                groupedTasks.forEach { task ->
                    TaskRow(
                        isEditable = isEditable,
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
    isEditable: Boolean,
    tasks: List<TaskEntity>,
    emptyText: String,
    onTaskChecked: (String, Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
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
                    isEditable = isEditable,
                    task = task,
                    onTaskChecked = onTaskChecked
                )
            }
        }
    }
}

@Composable
private fun TaskRow(
    isEditable: Boolean,
    task: TaskEntity,
    onTaskChecked: (String, Boolean) -> Unit
) {
    val completedColor = Color(0xFF4CAF50)
    val backgroundColor = if (task.isCompleted) {
        completedColor
    } else if (task.isBacklog) {
        Color(0xFF443842)
    } else {
        Color(0xFF3F3D46)
    }
    val textColor = if (task.isCompleted) {
        Color.White
    } else if (task.isBacklog) {
        Color(0xFFE9E1E7)
    } else {
        Color(0xFFE4E1EA)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = isEditable) {
                onTaskChecked(task.id, !task.isCompleted)
            },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        border = if (task.isCompleted) {
            BorderStroke(1.dp, Color(0xFF7AD67D))
        } else {
            null
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = task.isCompleted,
                enabled = isEditable,
                onCheckedChange = { checked -> onTaskChecked(task.id, checked) },
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = task.title,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (task.isCompleted) FontWeight.SemiBold else FontWeight.Normal,
                color = textColor,
                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null
            )
        }
    }
}

private fun LocalDate.toDatePickerMillis(): Long =
    atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()

private fun Long.toLocalDateFromDatePicker(): LocalDate =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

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
                appCurrentDate = date,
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
            onDateSelected = {},
            onTaskChecked = { _, _ -> },
            onSaveWeeklyPlan = {},
            onSimulateNextDay = {},
            onForceRunBacklogWorker = {}
        )
    }
}
