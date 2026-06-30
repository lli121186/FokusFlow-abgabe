package com.fokusflow.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import com.fokusflow.app.ui.viewmodels.TodayOverviewViewModel
import com.fokusflow.app.domain.models.*
import org.koin.androidx.compose.koinViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun MainScreen(viewModel: TodayOverviewViewModel = koinViewModel()) {
    TodayOverviewScreen(viewModel)
}

@Composable
fun TodayOverviewScreen(viewModel: TodayOverviewViewModel) {
    val userName by viewModel.userName.collectAsState()
    val dayGoals by viewModel.dayGoals.collectAsState()
    val currentFocusBlock by viewModel.currentFocusBlock.collectAsState()
    val todayReflections by viewModel.todayReflections.collectAsState()
    val dayReview by viewModel.dayReview.collectAsState()
    val dayTimeline by viewModel.dayTimeline.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val showAddGoalModal by viewModel.showAddGoalModal.collectAsState()
    val newGoalTitle by viewModel.newGoalTitle.collectAsState()
    val showReflectionForm by viewModel.showReflectionForm.collectAsState()
    val reflectionScore by viewModel.reflectionScore.collectAsState()
    val reflectionNote by viewModel.reflectionNote.collectAsState()
    
    Box(modifier = Modifier.fillMaxSize()) {
        if (isLoading && dayGoals.isEmpty()) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                // Header
                item {
                    TodayHeader(userName ?: "Guest")
                }
                
                // Goals Section
                item {
                    GoalsSection(
                        dayGoals = dayGoals,
                        onToggleGoal = { viewModel.toggleGoal(it) },
                        onAddGoalClick = { viewModel.openAddGoalModal() }
                    )
                }
                
                // Current Focus Block
                item {
                    if (currentFocusBlock != null) {
                        CurrentFocusBlockSection(
                            focusBlock = currentFocusBlock!!,
                            onStartClick = { viewModel.startFocusBlock() },
                            onFinishClick = { viewModel.finishFocusBlock() }
                        )
                    } else {
                        EmptyFocusBlockSection()
                    }
                 }

                // Timeline Section (Tagesübersicht)
                item {
                    TimelineSection(entries = dayTimeline)
                }

                // Reflections Section
                item {
                    ReflectionsSection(
                        reflections = todayReflections,
                        dayReview = dayReview,
                        showForm = showReflectionForm,
                        reflectionScore = reflectionScore,
                        reflectionNote = reflectionNote,
                        onAddReflection = { viewModel.openReflectionForm() },
                        onCancelForm = { viewModel.closeReflectionForm() },
                        onScoreChange = { viewModel.updateReflectionScore(it) },
                        onNoteChange = { viewModel.updateReflectionNote(it) },
                        onSubmit = { viewModel.submitReflection() }
                    )
                }
                
                item {
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
        
        // Error Toast
        if (error != null) {
            ErrorSnackbar(
                message = error!!,
                onDismiss = { viewModel.clearError() }
            )
        }
        
        if (showAddGoalModal) {
            AlertDialog(
                onDismissRequest = { viewModel.closeAddGoalModal() },
                confirmButton = {
                    TextButton(onClick = { viewModel.addGoal() }) {
                        Text("Hinzufügen")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.closeAddGoalModal() }) {
                        Text("Abbrechen")
                    }
                },
                title = { Text("Neues Tagesziel") },
                text = {
                    OutlinedTextField(
                        value = newGoalTitle,
                        onValueChange = { viewModel.updateNewGoalTitle(it) },
                        label = { Text("Beschreibung") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            )
        }
    }
}

@Composable
fun TodayHeader(userName: String) {
    val today = LocalDate.now()
    val formatter = DateTimeFormatter.ofPattern("EEEE, dd. MMMM yyyy")
    val dateLabel = today.format(formatter)
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp)
            )
            .padding(20.dp)
    ) {
        Text(
            text = "Guten Tag, $userName 👋",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = dateLabel,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun GoalsSection(
    dayGoals: List<DayGoal>,
    onToggleGoal: (DayGoal) -> Unit,
    onAddGoalClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "🎯 Tagesziele",
                    style = MaterialTheme.typography.headlineSmall
                )

                TextButton(onClick = onAddGoalClick) {
                    Icon(Icons.Default.Add, contentDescription = "+ Ziel")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Neues Tagesziel")
                }
            }

            if (dayGoals.isEmpty()) {
                Text(
                    text = "Keine Ziele für heute. Fügen Sie eines hinzu!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(8.dp)
                )
            } else {
                Column {
                    dayGoals.forEach { goal ->
                        GoalItem(goal, onToggleGoal)
                        if (goal != dayGoals.last()) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GoalItem(goal: DayGoal, onToggle: (DayGoal) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = goal.completed,
            onCheckedChange = { onToggle(goal) }
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = goal.title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            textDecoration = if (goal.completed) TextDecoration.LineThrough else TextDecoration.None,
            color = if (goal.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
        )
        if (goal.score != null) {
            Text(
                text = "⭐ ${goal.score}/10",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun CurrentFocusBlockSection(
    focusBlock: FocusBlock,
    onStartClick: () -> Unit,
    onFinishClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "⏱️ Aktueller Fokusblock",
                    style = MaterialTheme.typography.headlineSmall
                )
                
                Text(
                    text = focusBlock.status ?: "CREATED",
                    style = MaterialTheme.typography.bodySmall,
                    color = when(focusBlock.status) {
                        "STARTED" -> MaterialTheme.colorScheme.primary
                        "FINISHED" -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = focusBlock.title,
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Dauer: ${focusBlock.duration} Minuten",
                style = MaterialTheme.typography.bodyMedium
            )
            focusBlock.description?.let { desc ->
                if (desc.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when(focusBlock.status) {
                    "CREATED" -> {
                        Button(
                            onClick = onStartClick,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Starten"
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Starten")
                        }
                    }
                    "STARTED" -> {
                        Button(
                            onClick = onFinishClick,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.tertiary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Abschließen"
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Abschließen")
                        }
                    }
                    "FINISHED" -> {
                        Text(
                            text = "✅ Abgeschlossen",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyFocusBlockSection() {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "⏱️ Aktueller Fokusblock",
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Kein aktiver Fokusblock",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Starte einen Fokusblock, um die Zeit hier anzuzeigen.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ReflectionsSection(
    reflections: List<Reflection>,
    dayReview: DayReview,
    showForm: Boolean,
    reflectionScore: Int,
    reflectionNote: String,
    onAddReflection: () -> Unit,
    onCancelForm: () -> Unit,
    onScoreChange: (Int) -> Unit,
    onNoteChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "📝 Reflektionen",
                    style = MaterialTheme.typography.headlineSmall
                )
                TextButton(onClick = onAddReflection) {
                    Icon(Icons.Default.Add, contentDescription = "Neue Reflexion")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Neue Reflexion")
                }
            }

            // Tages-Review: Ø x • n Reflektion(en)
            val reviewText = if (dayReview.average != null && reflections.isNotEmpty())
                "Tages-Review: Ø ${String.format("%.1f", dayReview.average)} • ${reflections.size} Reflektion(en)"
            else if (reflections.isNotEmpty())
                "${reflections.size} Reflektion(en)"
            else "Noch keine Reflexionen"
            Text(
                text = reviewText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))

            // Inline Reflection Form
            if (showForm) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp)
                ) {
                    Text(text = "Score (0-10)", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = reflectionScore.toFloat(),
                        onValueChange = { onScoreChange(it.toInt()) },
                        valueRange = 0f..10f,
                    )
                    Text(text = "Wert: ${reflectionScore}", style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = reflectionNote,
                        onValueChange = onNoteChange,
                        label = { Text("Notiz") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onSubmit) { Text("Speichern") }
                        OutlinedButton(onClick = onCancelForm) { Text("Abbrechen") }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
            
            if (reflections.isEmpty()) {
                Text(
                    text = "Noch keine Reflexionen. Fügen Sie eine hinzu!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column {
                    reflections.forEach { reflection ->
                        ReflectionItem(reflection)
                        if (reflection != reflections.last()) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TimelineSection(entries: List<com.fokusflow.app.domain.models.TimelineEntry>) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "🗓 Tagesübersicht",
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (entries.isEmpty()) {
                Text(
                    text = "Keine Einträge für heute",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column {
                    entries.forEach { e ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = e.time,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(56.dp)
                            )
                            Text(text = "–", modifier = Modifier.width(12.dp))
                            Text(
                                text = e.label ?: "",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (e != entries.last()) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReflectionItem(reflection: Reflection) {
    val timeLabel = reflection.createdAtLocal?.format(DateTimeFormatter.ofPattern("HH:mm"))
        ?: reflection.createdAt
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "⭐ ${reflection.score}/10",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = timeLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (reflection.note.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = reflection.note,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
fun ErrorSnackbar(message: String, onDismiss: () -> Unit) {
    Snackbar(
        modifier = Modifier.padding(16.dp),
        action = {
            TextButton(onClick = onDismiss) {
                Text("Schließen")
            }
        }
    ) {
        Text(message)
    }
}
