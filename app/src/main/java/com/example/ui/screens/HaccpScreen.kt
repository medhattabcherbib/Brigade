package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.HaccpControlType
import com.example.data.model.HaccpLog
import com.example.data.model.UiState
import com.example.ui.components.ErrorKitchenState
import com.example.ui.components.FilterChipRow
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.LoadingKitchenState
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalBrigadeColors
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HaccpScreen(
    haccpState: UiState<List<HaccpLog>>,
    defaultOperatorName: String,
    onCreateLog: (String, HaccpControlType, Double, String?, String) -> Unit,
    onUpdateLog: (String, String, HaccpControlType, Double, String?, String) -> Unit,
    onDeleteLog: (String) -> Unit,
    onSeedSampleShift: () -> Unit,
    showCreateDialog: Boolean,
    onDismissCreateDialog: () -> Unit,
    onOpenCreateDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedType by remember { mutableStateOf<HaccpControlType?>(null) }
    var editingLog by remember { mutableStateOf<HaccpLog?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        when (haccpState) {
            is UiState.Loading -> LoadingKitchenState()
            is UiState.Error -> ErrorKitchenState(message = haccpState.message)
            is UiState.Success -> {
                val logs = haccpState.data
                val todayCount = remember(logs) {
                    val todayCal = Calendar.getInstance()
                    logs.count { log ->
                        val ts = log.createdAt ?: log.updatedAt
                        if (ts == null) {
                            true
                        } else {
                            val logCal = Calendar.getInstance().apply { time = ts.toDate() }
                            logCal.get(Calendar.YEAR) == todayCal.get(Calendar.YEAR) &&
                                logCal.get(Calendar.DAY_OF_YEAR) == todayCal.get(Calendar.DAY_OF_YEAR)
                        }
                    }
                }
                val compliantCount = logs.count { it.compliant }
                val alertCount = logs.size - compliantCount
                val rateLabel = if (logs.isEmpty()) "—" else "${(compliantCount * 100) / logs.size}%"

                val filteredLogs = remember(logs, selectedType) {
                    if (selectedType == null) logs
                    else logs.filter { it.controlTypeEnum() == selectedType }
                }

                val typeFilters = remember { listOf<HaccpControlType?>(null) + HaccpControlType.entries }
                val brigadeColors = LocalBrigadeColors.current

                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiMetricCard(
                                label = "Aujourd'hui",
                                value = todayCount.toString(),
                                accentColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMetricCard(
                                label = "Conformité",
                                value = rateLabel,
                                accentColor = brigadeColors.success,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMetricCard(
                                label = "Alertes",
                                value = alertCount.toString(),
                                accentColor = if (alertCount > 0) MaterialTheme.colorScheme.error else brigadeColors.success,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    item {
                        DailyHaccpQuickEntryCard(
                            defaultOperatorName = defaultOperatorName,
                            onSave = { equipment, type, temp, action, operator ->
                                onCreateLog(equipment, type, temp, action, operator)
                            }
                        )
                    }

                    if (logs.isEmpty()) {
                        item {
                            Card(
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "Aucun relevé enregistré pour le moment",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "Utilisez le formulaire ci-dessus pour enregistrer vos contrôles quotidiens (froid positif, congélation, maintien au chaud, réception).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    OutlinedButton(
                                        onClick = onSeedSampleShift,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("haccp_seed_shift_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AutoAwesome,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(stringResource(id = R.string.action_seed_shift))
                                    }
                                }
                            }
                        }
                    } else {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Historique des relevés (${filteredLogs.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    TextButton(
                                        onClick = onOpenCreateDialog,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("haccp_open_full_dialog_button")
                                    ) {
                                        Text("Saisie détaillée")
                                    }
                                }
                                FilterChipRow(
                                    items = typeFilters,
                                    selectedItem = selectedType,
                                    labelProvider = { it?.label ?: "Tous contrôles" },
                                    onSelect = { selectedType = it }
                                )
                            }
                        }

                        items(filteredLogs, key = { it.id }) { log ->
                            HaccpLogCard(
                                log = log,
                                onEdit = { editingLog = log },
                                onDelete = { onDeleteLog(log.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        HaccpEditorDialog(
            initialLog = null,
            initialType = HaccpControlType.FROID_POSITIF,
            defaultOperatorName = defaultOperatorName,
            onDismiss = onDismissCreateDialog,
            onSave = { equipment, type, temp, action, operator ->
                onCreateLog(equipment, type, temp, action, operator)
                onDismissCreateDialog()
            }
        )
    }

    editingLog?.let { log ->
        HaccpEditorDialog(
            initialLog = log,
            initialType = log.controlTypeEnum(),
            defaultOperatorName = defaultOperatorName,
            onDismiss = { editingLog = null },
            onSave = { equipment, type, temp, action, operator ->
                onUpdateLog(log.id, equipment, type, temp, action, operator)
                editingLog = null
            }
        )
    }
}

@Composable
private fun DailyHaccpQuickEntryCard(
    defaultOperatorName: String,
    onSave: (String, HaccpControlType, Double, String?, String) -> Unit
) {
    val brigadeColors = LocalBrigadeColors.current
    var controlType by remember { mutableStateOf(HaccpControlType.FROID_POSITIF) }
    var equipmentName by remember { mutableStateOf(HaccpControlType.FROID_POSITIF.defaultEquipment) }
    var tempText by remember { mutableStateOf(formatEditableTemp(HaccpControlType.FROID_POSITIF.defaultTemp)) }
    var correctiveAction by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val parsedTemp = tempText.replace(',', '.').toDoubleOrNull()
    val previewCompliant = parsedTemp?.let { controlType.isTemperatureCompliant(it) }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("haccp_quick_entry_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Thermostat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Relevé de température quotidien",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Contrôle rapide · Norme ${controlType.normLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(HaccpControlType.entries) { type ->
                    FilterChip(
                        selected = controlType == type,
                        onClick = {
                            controlType = type
                            equipmentName = type.defaultEquipment
                            tempText = formatEditableTemp(type.defaultTemp)
                            validationError = null
                        },
                        label = {
                            Text(
                                text = type.label,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("haccp_zone_chip_${type.name}")
                    )
                }
            }

            OutlinedTextField(
                value = equipmentName,
                onValueChange = {
                    if (it.length <= 80) {
                        equipmentName = it
                        validationError = null
                    }
                },
                label = { Text("Équipement / Zone") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("haccp_quick_equipment_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalIconButton(
                    onClick = {
                        tempText = stepTemperature(tempText, -0.5, controlType.defaultTemp)
                        validationError = null
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("haccp_quick_temp_minus")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Remove,
                        contentDescription = "Diminuer de 0,5 °C"
                    )
                }

                OutlinedTextField(
                    value = tempText,
                    onValueChange = {
                        tempText = it
                        validationError = null
                    },
                    label = { Text("Température (°C)") },
                    suffix = { Text("°C") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("haccp_quick_temp_input")
                )

                FilledTonalIconButton(
                    onClick = {
                        tempText = stepTemperature(tempText, 0.5, controlType.defaultTemp)
                        validationError = null
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("haccp_quick_temp_plus")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Augmenter de 0,5 °C"
                    )
                }
            }

            if (previewCompliant != null) {
                Surface(
                    color = if (previewCompliant) {
                        brigadeColors.successContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (previewCompliant) Icons.Filled.CheckCircle else Icons.Filled.ReportProblem,
                            contentDescription = null,
                            tint = if (previewCompliant) brigadeColors.success else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (previewCompliant) {
                                "Conforme à la norme (${controlType.normLabel})"
                            } else {
                                "Hors tolérance (${controlType.normLabel}) : action corrective recommandée"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (previewCompliant) brigadeColors.success else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            OutlinedTextField(
                value = correctiveAction,
                onValueChange = { if (it.length <= 250) correctiveAction = it },
                label = {
                    Text(
                        if (previewCompliant == false) {
                            "Action corrective (recommandée)"
                        } else {
                            "Action corrective (optionnel)"
                        }
                    )
                },
                placeholder = { Text("Ex : réglage thermostat, transfert denrées…") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("haccp_quick_action_input")
            )

            if (validationError != null) {
                Text(
                    text = validationError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val temp = tempText.replace(',', '.').toDoubleOrNull()
                    when {
                        equipmentName.isBlank() ->
                            validationError = "Indiquez l'équipement ou la zone contrôlée."
                        temp == null || temp !in -50.0..250.0 ->
                            validationError = "Saisissez une température valide entre -50 et 250 °C."
                        else -> {
                            onSave(
                                equipmentName.trim(),
                                controlType,
                                temp,
                                correctiveAction.trim().ifBlank { null },
                                defaultOperatorName
                            )
                            correctiveAction = ""
                            validationError = null
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("haccp_quick_save_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Enregistrer le relevé")
            }
        }
    }
}

private fun stepTemperature(currentText: String, delta: Double, fallback: Double): String {
    val base = currentText.replace(',', '.').toDoubleOrNull() ?: fallback
    val stepped = (((base + delta).coerceIn(-50.0, 250.0)) * 10.0).roundToInt() / 10.0
    return formatEditableTemp(stepped)
}

private fun formatEditableTemp(value: Double): String =
    String.format(Locale.US, "%.1f", value)

@Composable
private fun HaccpLogCard(
    log: HaccpLog,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val brigadeColors = LocalBrigadeColors.current
    val controlType = log.controlTypeEnum()
    val dateFormatter = remember { SimpleDateFormat("dd/MM · HH:mm", Locale.FRANCE) }
    val timestampText = remember(log.createdAt, log.updatedAt) {
        val ts = log.updatedAt ?: log.createdAt ?: Timestamp.now()
        dateFormatter.format(ts.toDate())
    }
    val formattedTemp = remember(log.temperatureC) {
        String.format(Locale.FRANCE, "%.1f °C", log.temperatureC)
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("haccp_card_${log.id}")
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = log.equipmentName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${controlType.label} · Norme ${controlType.normLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    color = if (log.compliant) brigadeColors.successContainer else MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = formattedTemp,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = MaterialTheme.typography.labelSmall.fontFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (log.compliant) brigadeColors.success else MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (log.compliant) Icons.Filled.CheckCircle else Icons.Filled.ReportProblem,
                        contentDescription = null,
                        tint = if (log.compliant) brigadeColors.success else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    StatusBadge(
                        text = if (log.compliant) "Conforme" else "Non conforme",
                        containerColor = if (log.compliant) brigadeColors.successContainer else MaterialTheme.colorScheme.errorContainer,
                        contentColor = if (log.compliant) brigadeColors.success else MaterialTheme.colorScheme.error
                    )
                }

                Text(
                    text = "${log.operatorName} · $timestampText",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val corrective = log.correctiveAction?.takeIf { it.isNotBlank() }
            if (corrective != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Action corrective : $corrective",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("haccp_edit_${log.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Modifier le relevé",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("haccp_delete_${log.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Supprimer le relevé",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun HaccpEditorDialog(
    initialLog: HaccpLog?,
    initialType: HaccpControlType,
    defaultOperatorName: String,
    onDismiss: () -> Unit,
    onSave: (String, HaccpControlType, Double, String?, String) -> Unit
) {
    var controlType by remember { mutableStateOf(initialLog?.controlTypeEnum() ?: initialType) }
    var equipmentName by remember {
        mutableStateOf(initialLog?.equipmentName ?: initialType.defaultEquipment)
    }
    var tempText by remember {
        mutableStateOf(formatEditableTemp(initialLog?.temperatureC ?: initialType.defaultTemp))
    }
    var correctiveAction by remember { mutableStateOf(initialLog?.correctiveAction ?: "") }
    var operatorName by remember { mutableStateOf(initialLog?.operatorName ?: defaultOperatorName) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val parsedTemp = tempText.replace(',', '.').toDoubleOrNull()
    val previewCompliant = parsedTemp?.let { controlType.isTemperatureCompliant(it) }
    val brigadeColors = LocalBrigadeColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialLog == null) "Nouveau relevé HACCP" else "Modifier le relevé HACCP",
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
                Text(
                    text = "Type de contrôle",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(HaccpControlType.entries) { type ->
                        FilterChip(
                            selected = controlType == type,
                            onClick = {
                                controlType = type
                                if (initialLog == null) {
                                    equipmentName = type.defaultEquipment
                                    tempText = formatEditableTemp(type.defaultTemp)
                                }
                            },
                            label = { Text(type.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = equipmentName,
                    onValueChange = { if (it.length <= 80) equipmentName = it },
                    label = { Text("Équipement / Zone") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("haccp_equipment_input")
                )

                OutlinedTextField(
                    value = tempText,
                    onValueChange = { tempText = it },
                    label = { Text("Température relevée (°C)") },
                    supportingText = { Text("Seuil réglementaire : ${controlType.normLabel}") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("haccp_temp_input")
                )

                if (previewCompliant != null) {
                    Surface(
                        color = if (previewCompliant) brigadeColors.successContainer else MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (previewCompliant) {
                                "Statut estimé : Conforme aux normes HACCP"
                            } else {
                                "Hors tolérance : précisez une action corrective ci-dessous"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (previewCompliant) brigadeColors.success else MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = correctiveAction,
                    onValueChange = { if (it.length <= 250) correctiveAction = it },
                    label = { Text("Action corrective (optionnel)") },
                    placeholder = { Text("Ex : réglage thermostat, transfert denrées…") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("haccp_action_input")
                )

                OutlinedTextField(
                    value = operatorName,
                    onValueChange = { if (it.length <= 60) operatorName = it },
                    label = { Text("Opérateur / Chef") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("haccp_operator_input")
                )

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
                    val temp = tempText.replace(',', '.').toDoubleOrNull()
                    when {
                        equipmentName.isBlank() -> validationError = "Indiquez l'équipement contrôlé."
                        temp == null || temp !in -50.0..250.0 -> validationError = "Température valide entre -50 et 250 °C requise."
                        else -> onSave(
                            equipmentName.trim(),
                            controlType,
                            temp,
                            correctiveAction.trim().ifBlank { null },
                            operatorName.trim().ifBlank { defaultOperatorName }
                        )
                    }
                },
                modifier = Modifier.testTag("save_haccp_button")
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
