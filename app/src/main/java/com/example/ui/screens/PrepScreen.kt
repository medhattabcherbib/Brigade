package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PrepPriority
import com.example.data.model.PrepStation
import com.example.data.model.PrepTask
import com.example.data.model.UiState
import com.example.ui.components.EmptyKitchenState
import com.example.ui.components.ErrorKitchenState
import com.example.ui.components.FilterChipRow
import com.example.ui.components.LoadingKitchenState
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalBrigadeColors

@Composable
fun PrepScreen(
    prepState: UiState<List<PrepTask>>,
    onCreateTask: (String, PrepStation, String, PrepPriority) -> Unit,
    onToggleTask: (PrepTask) -> Unit,
    onUpdateTask: (String, String, PrepStation, String, PrepPriority, Boolean) -> Unit,
    onDeleteTask: (String) -> Unit,
    onSeedSampleShift: () -> Unit,
    showCreateDialog: Boolean,
    onDismissCreateDialog: () -> Unit,
    onOpenCreateDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedStation by remember { mutableStateOf<PrepStation?>(null) }
    var editingTask by remember { mutableStateOf<PrepTask?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        when (prepState) {
            is UiState.Loading -> LoadingKitchenState()
            is UiState.Error -> ErrorKitchenState(message = prepState.message)
            is UiState.Success -> {
                val tasks = prepState.data
                if (tasks.isEmpty()) {
                    EmptyKitchenState(
                        title = "Aucune tâche de mise en place",
                        subtitle = "Planifiez les découpes, sauces, fonds et nettoyages par partie avant le coup de feu.",
                        primaryActionLabel = "Ajouter une préparation",
                        onPrimaryAction = onOpenCreateDialog,
                        onSeedSampleShift = onSeedSampleShift
                    )
                } else {
                    val doneCount = tasks.count { it.completed }
                    val progressTarget = doneCount.toFloat() / tasks.size.toFloat()
                    val animatedProgress by animateFloatAsState(
                        targetValue = progressTarget,
                        animationSpec = spring(),
                        label = "prep_progress"
                    )
                    val filteredTasks = remember(tasks, selectedStation) {
                        if (selectedStation == null) tasks
                        else tasks.filter { it.stationEnum() == selectedStation }
                    }
                    val stationFilters = remember { listOf<PrepStation?>(null) + PrepStation.entries }
                    val brigadeColors = LocalBrigadeColors.current

                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Card(
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Avancement du service",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "$doneCount / ${tasks.size} terminées",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = brigadeColors.success
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { animatedProgress },
                                        color = brigadeColors.success,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(10.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                    )
                                }
                            }
                        }

                        item {
                            FilterChipRow(
                                items = stationFilters,
                                selectedItem = selectedStation,
                                labelProvider = { it?.label ?: "Toutes parties" },
                                onSelect = { selectedStation = it }
                            )
                        }

                        items(filteredTasks, key = { it.id }) { task ->
                            PrepTaskRow(
                                task = task,
                                onToggle = { onToggleTask(task) },
                                onEdit = { editingTask = task },
                                onDelete = { onDeleteTask(task.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        PrepTaskEditorDialog(
            initialTask = null,
            onDismiss = onDismissCreateDialog,
            onSave = { title, station, qty, priority, _ ->
                onCreateTask(title, station, qty, priority)
                onDismissCreateDialog()
            }
        )
    }

    editingTask?.let { task ->
        PrepTaskEditorDialog(
            initialTask = task,
            onDismiss = { editingTask = null },
            onSave = { title, station, qty, priority, completed ->
                onUpdateTask(task.id, title, station, qty, priority, completed)
                editingTask = null
            }
        )
    }
}

@Composable
private fun PrepTaskRow(
    task: PrepTask,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val brigadeColors = LocalBrigadeColors.current
    val station = task.stationEnum()
    val priority = task.priorityEnum()

    val (priorityBg, priorityFg) = when (priority) {
        PrepPriority.HAUTE -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
        PrepPriority.NORMALE -> brigadeColors.warningContainer to brigadeColors.warning
        PrepPriority.BASSE -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (task.completed) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (task.completed) 0.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .testTag("prep_card_${task.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = task.completed,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(checkedColor = brigadeColors.success),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("toggle_prep_${task.id}")
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (task.completed) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(
                        text = station.label,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    StatusBadge(
                        text = task.quantityLabel,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    if (!task.completed) {
                        StatusBadge(
                            text = priority.label,
                            containerColor = priorityBg,
                            contentColor = priorityFg
                        )
                    }
                }
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = "Modifier la tâche",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Supprimer la tâche",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun PrepTaskEditorDialog(
    initialTask: PrepTask?,
    onDismiss: () -> Unit,
    onSave: (String, PrepStation, String, PrepPriority, Boolean) -> Unit
) {
    var title by remember { mutableStateOf(initialTask?.title ?: "") }
    var station by remember { mutableStateOf(initialTask?.stationEnum() ?: PrepStation.CHAUD) }
    var quantityLabel by remember { mutableStateOf(initialTask?.quantityLabel ?: "") }
    var priority by remember { mutableStateOf(initialTask?.priorityEnum() ?: PrepPriority.NORMALE) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialTask == null) "Nouvelle mise en place" else "Modifier la tâche",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("Préparation / Tâche") },
                    placeholder = { Text("Ex : Tailler mirepoix de légumes") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("prep_title_input")
                )

                OutlinedTextField(
                    value = quantityLabel,
                    onValueChange = { if (it.length <= 40) quantityLabel = it },
                    label = { Text("Quantité / Volume") },
                    placeholder = { Text("Ex : 4 kg, 30 portions") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("prep_qty_input")
                )

                Text(
                    text = "Partie / Poste",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PrepStation.entries.take(2).forEach { s ->
                        FilterChip(
                            selected = station == s,
                            onClick = { station = s },
                            label = { Text(s.label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PrepStation.entries.drop(2).forEach { s ->
                        FilterChip(
                            selected = station == s,
                            onClick = { station = s },
                            label = { Text(s.label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text(
                    text = "Priorité",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PrepPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) {
                        validationError = "Indiquez l'intitulé de la tâche."
                    } else {
                        onSave(title, station, quantityLabel.ifBlank { "1 lot" }, priority, initialTask?.completed ?: false)
                    }
                },
                modifier = Modifier.testTag("save_prep_button")
            ) {
                Text(stringResource(id = R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(id = R.string.action_cancel))
            }
        }
    )
}
