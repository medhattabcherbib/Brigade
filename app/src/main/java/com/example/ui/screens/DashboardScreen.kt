package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.HaccpLog
import com.example.data.model.InventoryItem
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PrepTask
import com.example.data.model.UiState
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalBrigadeColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val DASHBOARD_OVERDUE_MINUTES = 10L

@Composable
fun DashboardScreen(
    userDisplayName: String,
    ordersState: UiState<List<Order>>,
    haccpState: UiState<List<HaccpLog>>,
    prepState: UiState<List<PrepTask>>,
    inventoryState: UiState<List<InventoryItem>>,
    onNavigateToKds: () -> Unit,
    onNavigateToHaccp: () -> Unit,
    onNavigateToPrep: () -> Unit,
    onNavigateToInventory: () -> Unit,
    onQuickCreateOrder: () -> Unit,
    onQuickCreateInventory: () -> Unit,
    onSeedSampleShift: () -> Unit,
    modifier: Modifier = Modifier
) {
    val brigadeColors = LocalBrigadeColors.current
    val nowMillis by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            kotlinx.coroutines.delay(15_000L)
            value = System.currentTimeMillis()
        }
    }

    val orders = (ordersState as? UiState.Success)?.data.orEmpty()
    val haccpLogs = (haccpState as? UiState.Success)?.data.orEmpty()
    val prepTasks = (prepState as? UiState.Success)?.data.orEmpty()
    val inventoryItems = (inventoryState as? UiState.Success)?.data.orEmpty()

    val isAllLoadedAndEmpty = ordersState is UiState.Success &&
        haccpState is UiState.Success &&
        prepState is UiState.Success &&
        inventoryState is UiState.Success &&
        orders.isEmpty() && haccpLogs.isEmpty() && prepTasks.isEmpty() && inventoryItems.isEmpty()

    // KDS live summary
    val waitingOrders = orders.count { it.statusEnum() == OrderStatus.EN_ATTENTE }
    val inProgressOrders = orders.count { it.statusEnum() == OrderStatus.EN_COURS }
    val readyOrders = orders.count { it.statusEnum() == OrderStatus.PRET }
    val activeOrders = waitingOrders + inProgressOrders + readyOrders
    val overdueOrders = orders.count { order ->
        if (order.statusEnum() != OrderStatus.EN_ATTENTE) return@count false
        val createdMs = (order.timestamp ?: order.updatedAt)?.toDate()?.time ?: return@count false
        ((nowMillis - createdMs) / 60_000L) >= DASHBOARD_OVERDUE_MINUTES
    }
    val nextTicket = orders.firstOrNull { it.statusEnum() != OrderStatus.SERVI }

    // HACCP live summary
    val todayHaccpCount = remember(haccpLogs) {
        val today = Calendar.getInstance()
        haccpLogs.count { log ->
            val ts = log.createdAt ?: log.updatedAt ?: return@count true
            val cal = Calendar.getInstance().apply { time = ts.toDate() }
            cal.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
                cal.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)
        }
    }
    val haccpAlerts = haccpLogs.count { !it.compliant }
    val haccpConformityLabel = if (haccpLogs.isEmpty()) {
        "—"
    } else {
        "${((haccpLogs.size - haccpAlerts) * 100) / haccpLogs.size}%"
    }
    val latestHaccp = haccpLogs.firstOrNull()

    // Inventory live summary
    val lowStockItems = remember(inventoryItems) { inventoryItems.filter { it.isLowStock() } }

    // Prep live summary
    val pendingPrepCount = prepTasks.count { !it.completed }

    val firstName = remember(userDisplayName) {
        userDisplayName.trim().substringBefore(' ').ifBlank { "Chef" }
    }
    val formattedDate = remember {
        SimpleDateFormat("EEEE d MMMM", Locale.FRANCE)
            .format(Date())
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.FRANCE) else it.toString() }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 310.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1040.dp)
                .testTag("dashboard_grid")
        ) {
            // Hero Banner
            item(span = { GridItemSpan(maxLineSpan) }) {
                DashboardHeroBanner(
                    firstName = firstName,
                    dateLabel = formattedDate,
                    activeOrders = activeOrders,
                    overdueOrders = overdueOrders,
                    haccpAlerts = haccpAlerts,
                    lowStockCount = lowStockItems.size
                )
            }

            // Live KPI Strip
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        label = if (overdueOrders > 0) "Retards KDS" else "Bons actifs",
                        value = if (overdueOrders > 0) overdueOrders.toString() else activeOrders.toString(),
                        accentColor = if (overdueOrders > 0) brigadeColors.kdsOverdue else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        label = "HACCP",
                        value = haccpConformityLabel,
                        accentColor = if (haccpAlerts > 0) MaterialTheme.colorScheme.error else brigadeColors.success,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        label = "Alertes stock",
                        value = lowStockItems.size.toString(),
                        accentColor = if (lowStockItems.isNotEmpty()) brigadeColors.warning else brigadeColors.success,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Section Title
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = "Accès rapide aux postes",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // Shortcut 1: Suivi des bons (KDS)
            item {
                val kdsAccent = if (overdueOrders > 0) brigadeColors.kdsOverdue else MaterialTheme.colorScheme.primary
                val kdsContainer = if (overdueOrders > 0) brigadeColors.kdsOverdueContainer else MaterialTheme.colorScheme.primaryContainer
                val kdsSummary = when {
                    orders.isEmpty() -> "Aucun bon en cours pour ce service."
                    else -> "$waitingOrders en attente · $inProgressOrders en cours · $readyOrders prêt(s)"
                }
                val kdsHighlight = when {
                    overdueOrders > 0 -> "$overdueOrders bon(s) en attente depuis plus de 10 min"
                    nextTicket != null -> "Prochain : ${nextTicket.ticketNumber} (${nextTicket.tableNumber}) · ${nextTicket.statusEnum().label}"
                    else -> "Passe à jour — prêt à recevoir les commandes"
                }

                DashboardShortcutCard(
                    title = "Suivi des bons (KDS)",
                    subtitle = "Cadence du passe & statuts cuisine",
                    metricHeadline = kdsSummary,
                    detailText = kdsHighlight,
                    badgeText = when {
                        overdueOrders > 0 -> "$overdueOrders retard"
                        activeOrders > 0 -> "$activeOrders actif(s)"
                        else -> "Prêt"
                    },
                    icon = Icons.Filled.RestaurantMenu,
                    accentColor = kdsAccent,
                    containerColor = kdsContainer,
                    isAlert = overdueOrders > 0,
                    primaryActionLabel = "Ouvrir le KDS",
                    secondaryActionLabel = "Nouveau bon",
                    onCardClick = onNavigateToKds,
                    onSecondaryAction = onQuickCreateOrder,
                    cardTestTag = "shortcut_kds",
                    secondaryTestTag = "dashboard_quick_new_order"
                )
            }

            // Shortcut 2: Relevés HACCP
            item {
                val haccpAccent = if (haccpAlerts > 0) MaterialTheme.colorScheme.error else brigadeColors.success
                val haccpContainer = if (haccpAlerts > 0) MaterialTheme.colorScheme.errorContainer else brigadeColors.successContainer
                val haccpSummary = "$todayHaccpCount relevé(s) aujourd'hui · ${haccpLogs.size} au total"
                val haccpHighlight = if (latestHaccp != null) {
                    val tempStr = String.format(Locale.FRANCE, "%.1f °C", latestHaccp.temperatureC)
                    val stateLabel = if (latestHaccp.compliant) "Conforme" else "Non conforme"
                    "Dernier : ${latestHaccp.equipmentName} · $tempStr ($stateLabel)"
                } else {
                    "Consignez vos températures quotidiennes en 1 geste"
                }

                DashboardShortcutCard(
                    title = "Relevés HACCP",
                    subtitle = "Contrôles de température & traçabilité",
                    metricHeadline = haccpSummary,
                    detailText = haccpHighlight,
                    badgeText = if (haccpAlerts > 0) "$haccpAlerts alerte(s)" else "Conforme",
                    icon = Icons.Filled.Thermostat,
                    accentColor = haccpAccent,
                    containerColor = haccpContainer,
                    isAlert = haccpAlerts > 0,
                    primaryActionLabel = "Saisir un relevé",
                    secondaryActionLabel = null,
                    onCardClick = onNavigateToHaccp,
                    onSecondaryAction = null,
                    cardTestTag = "shortcut_haccp",
                    secondaryTestTag = null
                )
            }

            // Shortcut 3: Gestion des stocks
            item {
                val stockAlert = lowStockItems.isNotEmpty()
                val stockAccent = if (stockAlert) brigadeColors.warning else MaterialTheme.colorScheme.tertiary
                val stockContainer = if (stockAlert) brigadeColors.warningContainer else MaterialTheme.colorScheme.tertiaryContainer
                val stockSummary = if (inventoryItems.isEmpty()) {
                    "Économat prêt à être configuré"
                } else {
                    "${inventoryItems.size} référence(s) suivie(s) · ${lowStockItems.size} sous seuil"
                }
                val stockHighlight = when {
                    stockAlert -> "À réapprovisionner : " + lowStockItems.take(2).joinToString(", ") { it.name }
                    inventoryItems.isNotEmpty() -> "Tous les niveaux de stock sont au-dessus du seuil"
                    else -> "Suivez vos denrées fraîches, surgelés et épicerie"
                }

                DashboardShortcutCard(
                    title = "Gestion des stocks",
                    subtitle = "Économat, seuils & approvisionnement",
                    metricHeadline = stockSummary,
                    detailText = stockHighlight,
                    badgeText = if (stockAlert) "${lowStockItems.size} bas" else "À niveau",
                    icon = Icons.Filled.Inventory2,
                    accentColor = stockAccent,
                    containerColor = stockContainer,
                    isAlert = stockAlert,
                    primaryActionLabel = "Ouvrir les stocks",
                    secondaryActionLabel = "Ajouter",
                    onCardClick = onNavigateToInventory,
                    onSecondaryAction = onQuickCreateInventory,
                    cardTestTag = "shortcut_inventory",
                    secondaryTestTag = "dashboard_quick_new_stock"
                )
            }

            // Shortcut 4: Mise en place
            item {
                val prepSummary = if (prepTasks.isEmpty()) {
                    "Aucune tâche planifiée pour le moment"
                } else {
                    "$pendingPrepCount tâche(s) à faire sur ${prepTasks.size}"
                }
                val nextPrep = prepTasks.firstOrNull { !it.completed }
                val prepHighlight = if (nextPrep != null) {
                    "À préparer : ${nextPrep.title} (${nextPrep.stationEnum().label})"
                } else if (prepTasks.isNotEmpty()) {
                    "Toute la mise en place est terminée"
                } else {
                    "Organisez les fiches de préparation par poste"
                }

                DashboardShortcutCard(
                    title = "Mise en place",
                    subtitle = "Check-lists par poste avant service",
                    metricHeadline = prepSummary,
                    detailText = prepHighlight,
                    badgeText = if (pendingPrepCount > 0) "$pendingPrepCount restante(s)" else "Terminée",
                    icon = Icons.Filled.Checklist,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    isAlert = false,
                    primaryActionLabel = "Voir les tâches",
                    secondaryActionLabel = null,
                    onCardClick = onNavigateToPrep,
                    onSecondaryAction = null,
                    cardTestTag = "shortcut_prep",
                    secondaryTestTag = null
                )
            }

            if (isAllLoadedAndEmpty) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Démarrer rapidement votre cuisine",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Chargez un exemple complet de service (bons KDS, relevés HACCP, tâches et stocks) pour explorer Brigade immédiatement.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = onSeedSampleShift,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("dashboard_seed_shift_button")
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
            }
        }
    }
}

@Composable
private fun DashboardHeroBanner(
    firstName: String,
    dateLabel: String,
    activeOrders: Int,
    overdueOrders: Int,
    haccpAlerts: Int,
    lowStockCount: Int
) {
    val totalAlerts = overdueOrders + haccpAlerts + lowStockCount
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_hero_banner")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 164.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_kitchen_hero),
                contentDescription = "Cuisine professionnelle Brigade",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF1A1D21).copy(alpha = 0.45f),
                                Color(0xFF1A1D21).copy(alpha = 0.88f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }

                    Surface(
                        color = if (totalAlerts > 0) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            Color(0xFF2D6A4F)
                        },
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (totalAlerts > 0) {
                                Icon(
                                    imageVector = Icons.Filled.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(14.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF74C69D))
                                )
                            }
                            Text(
                                text = if (totalAlerts > 0) {
                                    "$totalAlerts point(s) d'attention"
                                } else {
                                    "Service sous contrôle"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (totalAlerts > 0) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    Color.White
                                }
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Bonjour, $firstName",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = if (activeOrders > 0) {
                            "$activeOrders bon(s) actif(s) au passe · Synchronisé en temps réel"
                        } else {
                            "Tableau de bord de votre brigade · Synchronisé en temps réel"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardShortcutCard(
    title: String,
    subtitle: String,
    metricHeadline: String,
    detailText: String,
    badgeText: String,
    icon: ImageVector,
    accentColor: Color,
    containerColor: Color,
    isAlert: Boolean,
    primaryActionLabel: String,
    secondaryActionLabel: String?,
    onCardClick: () -> Unit,
    onSecondaryAction: (() -> Unit)?,
    cardTestTag: String,
    secondaryTestTag: String?
) {
    Card(
        onClick = onCardClick,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isAlert) 1.5.dp else 1.dp,
            color = if (isAlert) accentColor.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(cardTestTag)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = containerColor,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                StatusBadge(
                    text = badgeText,
                    containerColor = containerColor,
                    contentColor = accentColor
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = metricHeadline,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = detailText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isAlert) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onCardClick,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        text = primaryActionLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }

                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    OutlinedButton(
                        onClick = onSecondaryAction,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .then(
                                if (secondaryTestTag != null) Modifier.testTag(secondaryTestTag) else Modifier
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = secondaryActionLabel,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
