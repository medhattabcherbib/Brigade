package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.KitchenStation
import com.example.data.model.Order
import com.example.data.model.OrderPriority
import com.example.data.model.OrderStatus
import com.example.data.model.UiState
import com.example.ui.components.EmptyKitchenState
import com.example.ui.components.ErrorKitchenState
import com.example.ui.components.FilterChipRow
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.LoadingKitchenState
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalBrigadeColors
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun KdsScreen(
    ordersState: UiState<List<Order>>,
    onCreateOrder: (String, String, KitchenStation, List<String>, String?, OrderPriority) -> Unit,
    onSetStatus: (Order, OrderStatus) -> Unit,
    onUpdateOrder: (String, String, String, KitchenStation, List<String>, String?, OrderPriority, OrderStatus) -> Unit,
    onDeleteOrder: (String) -> Unit,
    onSeedSampleShift: () -> Unit,
    showCreateDialog: Boolean,
    onDismissCreateDialog: () -> Unit,
    onOpenCreateDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedStation by remember { mutableStateOf<KitchenStation?>(null) }
    var editingOrder by remember { mutableStateOf<Order?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        when (ordersState) {
            is UiState.Loading -> LoadingKitchenState()
            is UiState.Error -> ErrorKitchenState(message = ordersState.message)
            is UiState.Success -> {
                val allOrders = ordersState.data
                if (allOrders.isEmpty()) {
                    EmptyKitchenState(
                        title = "Passe vide — Prêt pour le service",
                        subtitle = "Créez votre premier bon de commande ou chargez un service type pour tester le KDS en temps réel.",
                        primaryActionLabel = "Nouveau bon de cuisine",
                        onPrimaryAction = onOpenCreateDialog,
                        onSeedSampleShift = onSeedSampleShift
                    )
                } else {
                    val nowMillis by produceState(initialValue = System.currentTimeMillis()) {
                        while (true) {
                            kotlinx.coroutines.delay(15_000L)
                            value = System.currentTimeMillis()
                        }
                    }

                    val waitingCount = allOrders.count { it.statusEnum() == OrderStatus.EN_ATTENTE }
                    val overdueCount = allOrders.count { isOrderOverdue(it, nowMillis) }
                    val activeCount = allOrders.count { it.statusEnum() == OrderStatus.EN_COURS }
                    val readyCount = allOrders.count { it.statusEnum() == OrderStatus.PRET }

                    val filteredOrders = remember(allOrders, selectedStation) {
                        if (selectedStation == null) allOrders
                        else allOrders.filter { it.stationEnum() == selectedStation }
                    }

                    val stationFilters = remember { listOf<KitchenStation?>(null) + KitchenStation.entries }
                    val brigadeColors = LocalBrigadeColors.current

                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 310.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                KpiMetricCard(
                                    label = if (overdueCount > 0) "Retards ($overdueCount)" else "Attente",
                                    value = waitingCount.toString(),
                                    accentColor = if (overdueCount > 0) brigadeColors.kdsOverdue else MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.weight(1f)
                                )
                                KpiMetricCard(
                                    label = "En cours",
                                    value = activeCount.toString(),
                                    accentColor = brigadeColors.kdsInProgress,
                                    modifier = Modifier.weight(1f)
                                )
                                KpiMetricCard(
                                    label = "Prêts",
                                    value = readyCount.toString(),
                                    accentColor = brigadeColors.kdsReady,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        item(span = { GridItemSpan(maxLineSpan) }) {
                            KdsColorLegendBar()
                        }

                        item(span = { GridItemSpan(maxLineSpan) }) {
                            FilterChipRow(
                                items = stationFilters,
                                selectedItem = selectedStation,
                                labelProvider = { it?.label ?: "Tous les postes" },
                                onSelect = { selectedStation = it },
                                modifier = Modifier.padding(horizontal = 0.dp)
                            )
                        }

                        items(filteredOrders, key = { it.id }) { order ->
                            KdsTicketCard(
                                order = order,
                                nowMillis = nowMillis,
                                onSetStatus = { target -> onSetStatus(order, target) },
                                onEdit = { editingOrder = order },
                                onDelete = { onDeleteOrder(order.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        val nextNum = remember(ordersState) {
            val count = (ordersState as? UiState.Success)?.data?.size ?: 0
            "#${101 + count}"
        }
        OrderEditorDialog(
            initialOrder = null,
            suggestedTicketNumber = nextNum,
            onDismiss = onDismissCreateDialog,
            onSave = { ticket, tableNumber, station, dishes, notes, priority, _ ->
                onCreateOrder(ticket, tableNumber, station, dishes, notes, priority)
                onDismissCreateDialog()
            }
        )
    }

    editingOrder?.let { order ->
        OrderEditorDialog(
            initialOrder = order,
            suggestedTicketNumber = order.ticketNumber,
            onDismiss = { editingOrder = null },
            onSave = { ticket, tableNumber, station, dishes, notes, priority, status ->
                onUpdateOrder(order.id, ticket, tableNumber, station, dishes, notes, priority, status)
                editingOrder = null
            }
        )
    }
}

private const val OVERDUE_WAIT_MINUTES = 10L

private fun elapsedMinutesFor(order: Order, nowMillis: Long): Long {
    val createdMillis = (order.timestamp ?: order.updatedAt)?.toDate()?.time ?: return 0L
    return ((nowMillis - createdMillis) / 60_000L).coerceAtLeast(0L)
}

private fun isOrderOverdue(order: Order, nowMillis: Long): Boolean =
    order.statusEnum() == OrderStatus.EN_ATTENTE && elapsedMinutesFor(order, nowMillis) >= OVERDUE_WAIT_MINUTES

@Composable
private fun KdsColorLegendBar() {
    val brigadeColors = LocalBrigadeColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("kds_color_legend")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDotItem(color = brigadeColors.kdsOverdue, label = "Attente ≥10m")
            LegendDotItem(color = brigadeColors.kdsInProgress, label = "En cours")
            LegendDotItem(color = brigadeColors.kdsReady, label = "Prêt")
        }
    }
}

@Composable
private fun LegendDotItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun KdsTicketCard(
    order: Order,
    nowMillis: Long,
    onSetStatus: (OrderStatus) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val brigadeColors = LocalBrigadeColors.current
    val status = order.statusEnum()
    val priority = order.priorityEnum()
    val station = order.stationEnum()
    val elapsedMinutes = elapsedMinutesFor(order, nowMillis)
    val isOverdue = status == OrderStatus.EN_ATTENTE && elapsedMinutes >= OVERDUE_WAIT_MINUTES

    val (statusBg, statusFg, borderColor) = when {
        isOverdue -> Triple(
            brigadeColors.kdsOverdueContainer,
            brigadeColors.kdsOverdue,
            brigadeColors.kdsOverdue
        )
        status == OrderStatus.EN_ATTENTE -> Triple(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        )
        status == OrderStatus.EN_COURS -> Triple(
            brigadeColors.kdsInProgressContainer,
            brigadeColors.kdsInProgress,
            brigadeColors.kdsInProgress
        )
        status == OrderStatus.PRET -> Triple(
            brigadeColors.kdsReadyContainer,
            brigadeColors.kdsReady,
            brigadeColors.kdsReady
        )
        else -> Triple(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
        )
    }

    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.FRANCE) }
    val displayTime = remember(order.timestamp, order.updatedAt) {
        val ts = order.timestamp ?: order.updatedAt ?: Timestamp.now()
        timeFormatter.format(ts.toDate())
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(if (isOverdue) 2.dp else 1.5.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (status == OrderStatus.SERVI) 0.dp else 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("kds_ticket_card_${order.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .background(statusFg)
            )

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = order.ticketNumber,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = order.tableNumber,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (priority == OrderPriority.URGENT) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PriorityHigh,
                                        contentDescription = "Urgent",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "URGENT",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                        Text(
                            text = displayTime,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(
                        text = station.label,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    StatusBadge(
                        text = if (isOverdue) "En attente · ${elapsedMinutes} min" else status.label,
                        containerColor = statusBg,
                        contentColor = statusFg,
                        modifier = Modifier.testTag("kds_status_badge_${order.id}")
                    )
                    if (!isOverdue && status != OrderStatus.SERVI) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = statusFg,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${elapsedMinutes}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = statusFg
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    order.dishes.forEach { dish ->
                        Text(
                            text = "• $dish",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                val noteText = order.notes?.takeIf { it.isNotBlank() }
                if (noteText != null) {
                    Surface(
                        color = brigadeColors.warningContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WarningAmber,
                                contentDescription = "Consigne",
                                tint = brigadeColors.warning,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = noteText,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (status != OrderStatus.SERVI) {
                            IconButton(
                                onClick = onEdit,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("edit_order_${order.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Modifier le bon",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("delete_order_${order.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Supprimer le bon",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    when (status) {
                        OrderStatus.EN_ATTENTE -> {
                            Button(
                                onClick = { onSetStatus(OrderStatus.EN_COURS) },
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("start_order_${order.id}")
                            ) {
                                Text("En cours")
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        OrderStatus.EN_COURS -> {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilledTonalButton(
                                    onClick = { onSetStatus(OrderStatus.PRET) },
                                    shape = MaterialTheme.shapes.small,
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = brigadeColors.successContainer,
                                        contentColor = brigadeColors.success
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("mark_ready_${order.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Prêt", maxLines = 1)
                                }

                                Button(
                                    onClick = { onSetStatus(OrderStatus.SERVI) },
                                    shape = MaterialTheme.shapes.small,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("mark_done_${order.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DoneAll,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Terminé", maxLines = 1)
                                }
                            }
                        }

                        OrderStatus.PRET -> {
                            Button(
                                onClick = { onSetStatus(OrderStatus.SERVI) },
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = brigadeColors.success,
                                    contentColor = brigadeColors.onSuccess
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("mark_done_${order.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DoneAll,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Terminé", maxLines = 1)
                            }
                        }

                        OrderStatus.SERVI -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(end = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Restaurant,
                                    contentDescription = null,
                                    tint = brigadeColors.success,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Terminé",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = brigadeColors.success
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderEditorDialog(
    initialOrder: Order?,
    suggestedTicketNumber: String,
    onDismiss: () -> Unit,
    onSave: (String, String, KitchenStation, List<String>, String?, OrderPriority, OrderStatus) -> Unit
) {
    var ticketNumber by remember { mutableStateOf(initialOrder?.ticketNumber ?: suggestedTicketNumber) }
    var tableNumber by remember { mutableStateOf(initialOrder?.tableNumber ?: "") }
    var station by remember { mutableStateOf(initialOrder?.stationEnum() ?: KitchenStation.CHAUD) }
    var dishesText by remember {
        mutableStateOf(initialOrder?.dishes?.joinToString("\n") ?: "")
    }
    var notes by remember { mutableStateOf(initialOrder?.notes ?: "") }
    var priority by remember { mutableStateOf(initialOrder?.priorityEnum() ?: OrderPriority.NORMAL) }
    val status = initialOrder?.statusEnum() ?: OrderStatus.EN_ATTENTE
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialOrder == null) "Nouveau bon cuisine" else "Modifier le bon",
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = ticketNumber,
                        onValueChange = { if (it.length <= 20) ticketNumber = it },
                        label = { Text("N° Bon") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.4f)
                            .testTag("order_ticket_input")
                    )
                    OutlinedTextField(
                        value = tableNumber,
                        onValueChange = { if (it.length <= 40) tableNumber = it },
                        label = { Text("N° Table / Canal") },
                        placeholder = { Text("Table 12") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.6f)
                            .testTag("order_table_input")
                    )
                }

                Text(
                    text = "Poste principal",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    KitchenStation.entries.take(2).forEach { item ->
                        FilterChip(
                            selected = station == item,
                            onClick = { station = item },
                            label = { Text(item.label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    KitchenStation.entries.drop(2).forEach { item ->
                        FilterChip(
                            selected = station == item,
                            onClick = { station = item },
                            label = { Text(item.label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                OutlinedTextField(
                    value = dishesText,
                    onValueChange = { if (it.length <= 600) dishesText = it },
                    label = { Text("Liste des plats (un par ligne ou virgule)") },
                    placeholder = { Text("2x Magret de canard\n1x Risotto cèpes") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("order_items_input")
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { if (it.length <= 200) notes = it },
                    label = { Text("Allergènes / Cuissons (optionnel)") },
                    placeholder = { Text("Sans gluten, cuisson saignante…") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("order_notes_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OrderPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text("Priorité : ${p.label}") },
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
                    val parsedDishes = dishesText
                        .split('\n', ',')
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .take(30)
                    if (ticketNumber.isBlank() || tableNumber.isBlank() || parsedDishes.isEmpty()) {
                        validationError = "Veuillez renseigner le numéro, la table et au moins un plat."
                    } else {
                        onSave(ticketNumber, tableNumber, station, parsedDishes, notes, priority, status)
                    }
                },
                modifier = Modifier.testTag("save_order_button")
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
