package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.InventoryCategory
import com.example.data.model.InventoryItem
import com.example.data.model.UiState
import com.example.ui.components.EmptyKitchenState
import com.example.ui.components.ErrorKitchenState
import com.example.ui.components.FilterChipRow
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.LoadingKitchenState
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalBrigadeColors
import java.util.Locale

@Composable
fun InventoryScreen(
    inventoryState: UiState<List<InventoryItem>>,
    onCreateItem: (String, InventoryCategory, Double, Double, String, String?) -> Unit,
    onAdjustQuantity: (InventoryItem, Double) -> Unit,
    onUpdateItem: (String, String, InventoryCategory, Double, Double, String, String?) -> Unit,
    onDeleteItem: (String) -> Unit,
    onSeedSampleShift: () -> Unit,
    showCreateDialog: Boolean,
    onDismissCreateDialog: () -> Unit,
    onOpenCreateDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf<InventoryCategory?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var editingItem by remember { mutableStateOf<InventoryItem?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        when (inventoryState) {
            is UiState.Loading -> LoadingKitchenState()
            is UiState.Error -> ErrorKitchenState(message = inventoryState.message)
            is UiState.Success -> {
                val allItems = inventoryState.data
                if (allItems.isEmpty()) {
                    EmptyKitchenState(
                        title = "Économat vide",
                        subtitle = "Suivez vos matières premières en temps réel et recevez une alerte dès qu'un produit passe sous son seuil critique.",
                        primaryActionLabel = "Ajouter un article",
                        onPrimaryAction = onOpenCreateDialog,
                        onSeedSampleShift = onSeedSampleShift
                    )
                } else {
                    val lowStockCount = allItems.count { it.isLowStock() }
                    val filteredItems = remember(allItems, selectedCategory, searchQuery) {
                        allItems.filter { item ->
                            val matchesCat = selectedCategory == null || item.categoryEnum() == selectedCategory
                            val matchesQuery = searchQuery.isBlank() ||
                                item.name.contains(searchQuery, ignoreCase = true) ||
                                (item.supplier?.contains(searchQuery, ignoreCase = true) == true)
                            matchesCat && matchesQuery
                        }
                    }
                    val categoryFilters = remember { listOf<InventoryCategory?>(null) + InventoryCategory.entries }
                    val brigadeColors = LocalBrigadeColors.current

                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                KpiMetricCard(
                                    label = "Références",
                                    value = allItems.size.toString(),
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                KpiMetricCard(
                                    label = "Alertes stock",
                                    value = lowStockCount.toString(),
                                    accentColor = if (lowStockCount > 0) MaterialTheme.colorScheme.error else brigadeColors.success,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        item {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Rechercher un produit ou fournisseur…") },
                                leadingIcon = {
                                    Icon(imageVector = Icons.Filled.Search, contentDescription = null)
                                },
                                singleLine = true,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("inventory_search_input")
                            )
                        }

                        item {
                            FilterChipRow(
                                items = categoryFilters,
                                selectedItem = selectedCategory,
                                labelProvider = { it?.label ?: "Tout l'économat" },
                                onSelect = { selectedCategory = it }
                            )
                        }

                        items(filteredItems, key = { it.id }) { item ->
                            InventoryItemCard(
                                item = item,
                                onDecrement = { onAdjustQuantity(item, -1.0) },
                                onIncrement = { onAdjustQuantity(item, 1.0) },
                                onEdit = { editingItem = item },
                                onDelete = { onDeleteItem(item.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        InventoryEditorDialog(
            initialItem = null,
            onDismiss = onDismissCreateDialog,
            onSave = { name, cat, qty, minThreshold, unit, supplier ->
                onCreateItem(name, cat, qty, minThreshold, unit, supplier)
                onDismissCreateDialog()
            }
        )
    }

    editingItem?.let { item ->
        InventoryEditorDialog(
            initialItem = item,
            onDismiss = { editingItem = null },
            onSave = { name, cat, qty, minThreshold, unit, supplier ->
                onUpdateItem(item.id, name, cat, qty, minThreshold, unit, supplier)
                editingItem = null
            }
        )
    }
}

@Composable
private fun InventoryItemCard(
    item: InventoryItem,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val brigadeColors = LocalBrigadeColors.current
    val isLow = item.isLowStock()
    val qtyText = remember(item.quantity, item.unit) {
        val num = if (item.quantity % 1.0 == 0.0) {
            item.quantity.toInt().toString()
        } else {
            String.format(Locale.FRANCE, "%.1f", item.quantity)
        }
        "$num ${item.unit}"
    }
    val thresholdText = remember(item.minThreshold, item.unit) {
        val num = if (item.minThreshold % 1.0 == 0.0) {
            item.minThreshold.toInt().toString()
        } else {
            String.format(Locale.FRANCE, "%.1f", item.minThreshold)
        }
        "Seuil min : $num ${item.unit}"
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("inventory_card_${item.id}")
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
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val supplierText = item.supplier?.takeIf { it.isNotBlank() }
                    Text(
                        text = if (supplierText != null) "$thresholdText · $supplierText" else thresholdText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                StatusBadge(
                    text = item.categoryEnum().label,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isLow) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WarningAmber,
                            contentDescription = "Alerte stock bas",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Stock critique — À recommander",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = onDecrement,
                        enabled = item.quantity > 0.0,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dec_stock_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Remove,
                            contentDescription = "Diminuer le stock"
                        )
                    }
                    Text(
                        text = qtyText,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = MaterialTheme.typography.labelSmall.fontFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (isLow) MaterialTheme.colorScheme.error else brigadeColors.success
                    )
                    FilledTonalIconButton(
                        onClick = onIncrement,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("inc_stock_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Augmenter le stock"
                        )
                    }
                }

                Row {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Modifier l'article",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Supprimer l'article",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InventoryEditorDialog(
    initialItem: InventoryItem?,
    onDismiss: () -> Unit,
    onSave: (String, InventoryCategory, Double, Double, String, String?) -> Unit
) {
    var name by remember { mutableStateOf(initialItem?.name ?: "") }
    var category by remember { mutableStateOf(initialItem?.categoryEnum() ?: InventoryCategory.FRAIS) }
    var qtyText by remember { mutableStateOf((initialItem?.quantity ?: 1.0).toString()) }
    var thresholdText by remember { mutableStateOf((initialItem?.minThreshold ?: 2.0).toString()) }
    var unit by remember { mutableStateOf(initialItem?.unit ?: "kg") }
    var supplier by remember { mutableStateOf(initialItem?.supplier ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialItem == null) "Nouvel article économat" else "Modifier l'article",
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
                    value = name,
                    onValueChange = { if (it.length <= 100) name = it },
                    label = { Text("Désignation") },
                    placeholder = { Text("Ex : Beurre AOP, Crème 35%…") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("inv_name_input")
                )

                Text(
                    text = "Famille de stockage",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(InventoryCategory.entries) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text("Quantité") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("inv_qty_input")
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { if (it.length <= 20) unit = it },
                        label = { Text("Unité") },
                        placeholder = { Text("kg, L…") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = thresholdText,
                    onValueChange = { thresholdText = it },
                    label = { Text("Seuil d'alerte minimum") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = supplier,
                    onValueChange = { if (it.length <= 80) supplier = it },
                    label = { Text("Fournisseur (optionnel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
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
                    val qty = qtyText.replace(',', '.').toDoubleOrNull()
                    val threshold = thresholdText.replace(',', '.').toDoubleOrNull()
                    when {
                        name.isBlank() -> validationError = "Indiquez le nom du produit."
                        qty == null || qty < 0.0 || qty > 100000.0 -> validationError = "Quantité invalide."
                        threshold == null || threshold < 0.0 || threshold > 100000.0 -> validationError = "Seuil invalide."
                        else -> onSave(name, category, qty, threshold, unit.ifBlank { "unités" }, supplier)
                    }
                },
                modifier = Modifier.testTag("save_inv_button")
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
