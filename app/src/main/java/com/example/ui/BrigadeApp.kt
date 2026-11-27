package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.SpaceDashboard
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.SpaceDashboard
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import com.example.R
import com.example.auth.signOut
import com.example.data.model.OrderStatus
import com.example.data.model.UiState
import com.example.data.repository.KitchenRepository
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HaccpScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.KdsScreen
import com.example.ui.screens.PrepScreen
import com.example.ui.viewmodel.BrigadeViewModel
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_KDS = "kds"
const val ROUTE_HACCP = "haccp"
const val ROUTE_PREP = "prep"
const val ROUTE_INVENTORY = "inventory"

private enum class BrigadeTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val fabDescription: String
) {
    DASHBOARD(
        route = ROUTE_DASHBOARD,
        labelRes = R.string.nav_dashboard,
        selectedIcon = Icons.Filled.SpaceDashboard,
        unselectedIcon = Icons.Outlined.SpaceDashboard,
        fabDescription = ""
    ),
    KDS(
        route = ROUTE_KDS,
        labelRes = R.string.nav_kds,
        selectedIcon = Icons.Filled.RestaurantMenu,
        unselectedIcon = Icons.Outlined.RestaurantMenu,
        fabDescription = "Nouveau bon"
    ),
    HACCP(
        route = ROUTE_HACCP,
        labelRes = R.string.nav_haccp,
        selectedIcon = Icons.Filled.Thermostat,
        unselectedIcon = Icons.Outlined.Thermostat,
        fabDescription = "Nouveau relevé HACCP"
    ),
    PREP(
        route = ROUTE_PREP,
        labelRes = R.string.nav_prep,
        selectedIcon = Icons.Filled.Checklist,
        unselectedIcon = Icons.Outlined.Checklist,
        fabDescription = "Nouvelle tâche"
    ),
    INVENTORY(
        route = ROUTE_INVENTORY,
        labelRes = R.string.nav_inventory,
        selectedIcon = Icons.Filled.Inventory2,
        unselectedIcon = Icons.Outlined.Inventory2,
        fabDescription = "Nouvel article"
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrigadeApp(
    currentUserId: String,
    userDisplayName: String,
    userPhotoUrl: String?
) {
    val viewModel: BrigadeViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY manquant"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                BrigadeViewModel(KitchenRepository(db), currentUserId)
            }
        }
    )

    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val haccpState by viewModel.haccpState.collectAsStateWithLifecycle()
    val prepState by viewModel.prepState.collectAsStateWithLifecycle()
    val inventoryState by viewModel.inventoryState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.feedbackMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD
    val currentTab = remember(currentRoute) {
        BrigadeTab.entries.firstOrNull { it.route == currentRoute } ?: BrigadeTab.DASHBOARD
    }
    val navigateToTab: (String) -> Unit = remember(navController) {
        { route ->
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    var showCreateOrderDialog by remember { mutableStateOf(false) }
    var showCreateHaccpDialog by remember { mutableStateOf(false) }
    var showCreatePrepDialog by remember { mutableStateOf(false) }
    var showCreateInventoryDialog by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val activeOrdersCount = (ordersState as? UiState.Success)?.data
        ?.count { it.statusEnum() != OrderStatus.SERVI } ?: 0
    val lowStockCount = (inventoryState as? UiState.Success)?.data
        ?.count { it.isLowStock() } ?: 0

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column {
                                Text(
                                    text = stringResource(id = R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = stringResource(id = currentTab.labelRes),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    actions = {
                        if (userPhotoUrl != null) {
                            AsyncImage(
                                model = userPhotoUrl,
                                contentDescription = userDisplayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = userDisplayName.take(1).uppercase(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("top_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = "Menu brigade"
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(id = R.string.action_seed_shift)) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        viewModel.loadStarterShift(userDisplayName)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(id = R.string.action_sign_out)) },
                                    leadingIcon = {
                                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        signOut(credentialManager = credentialManager, scope = scope)
                                    }
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            floatingActionButton = {
                if (currentTab != BrigadeTab.DASHBOARD) {
                    FloatingActionButton(
                        onClick = {
                            when (currentTab) {
                                BrigadeTab.DASHBOARD -> Unit
                                BrigadeTab.KDS -> showCreateOrderDialog = true
                                BrigadeTab.HACCP -> showCreateHaccpDialog = true
                                BrigadeTab.PREP -> showCreatePrepDialog = true
                                BrigadeTab.INVENTORY -> showCreateInventoryDialog = true
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("primary_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = currentTab.fabDescription
                        )
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        BrigadeTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val badgeCount = when (tab) {
                                BrigadeTab.KDS -> activeOrdersCount
                                BrigadeTab.INVENTORY -> lowStockCount
                                else -> 0
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    TabIconWithBadge(
                                        icon = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(id = tab.labelRes),
                                        badgeCount = badgeCount
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(id = tab.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.weight(0.1f))
                        BrigadeTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val badgeCount = when (tab) {
                                BrigadeTab.KDS -> activeOrdersCount
                                BrigadeTab.INVENTORY -> lowStockCount
                                else -> 0
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    TabIconWithBadge(
                                        icon = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(id = tab.labelRes),
                                        badgeCount = badgeCount
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(id = tab.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_DASHBOARD,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(ROUTE_DASHBOARD) {
                            DashboardScreen(
                                userDisplayName = userDisplayName,
                                ordersState = ordersState,
                                haccpState = haccpState,
                                prepState = prepState,
                                inventoryState = inventoryState,
                                onNavigateToKds = { navigateToTab(ROUTE_KDS) },
                                onNavigateToHaccp = { navigateToTab(ROUTE_HACCP) },
                                onNavigateToPrep = { navigateToTab(ROUTE_PREP) },
                                onNavigateToInventory = { navigateToTab(ROUTE_INVENTORY) },
                                onQuickCreateOrder = {
                                    navigateToTab(ROUTE_KDS)
                                    showCreateOrderDialog = true
                                },
                                onQuickCreateInventory = {
                                    navigateToTab(ROUTE_INVENTORY)
                                    showCreateInventoryDialog = true
                                },
                                onSeedSampleShift = { viewModel.loadStarterShift(userDisplayName) }
                            )
                        }
                        composable(ROUTE_KDS) {
                            KdsScreen(
                                ordersState = ordersState,
                                onCreateOrder = viewModel::createOrder,
                                onSetStatus = viewModel::setOrderStatus,
                                onUpdateOrder = viewModel::updateOrder,
                                onDeleteOrder = viewModel::deleteOrder,
                                onSeedSampleShift = { viewModel.loadStarterShift(userDisplayName) },
                                showCreateDialog = showCreateOrderDialog,
                                onDismissCreateDialog = { showCreateOrderDialog = false },
                                onOpenCreateDialog = { showCreateOrderDialog = true }
                            )
                        }
                        composable(ROUTE_HACCP) {
                            HaccpScreen(
                                haccpState = haccpState,
                                defaultOperatorName = userDisplayName,
                                onCreateLog = viewModel::createHaccpLog,
                                onUpdateLog = viewModel::updateHaccpLog,
                                onDeleteLog = viewModel::deleteHaccpLog,
                                onSeedSampleShift = { viewModel.loadStarterShift(userDisplayName) },
                                showCreateDialog = showCreateHaccpDialog,
                                onDismissCreateDialog = { showCreateHaccpDialog = false },
                                onOpenCreateDialog = { showCreateHaccpDialog = true }
                            )
                        }
                        composable(ROUTE_PREP) {
                            PrepScreen(
                                prepState = prepState,
                                onCreateTask = viewModel::createPrepTask,
                                onToggleTask = viewModel::togglePrepTask,
                                onUpdateTask = viewModel::updatePrepTask,
                                onDeleteTask = viewModel::deletePrepTask,
                                onSeedSampleShift = { viewModel.loadStarterShift(userDisplayName) },
                                showCreateDialog = showCreatePrepDialog,
                                onDismissCreateDialog = { showCreatePrepDialog = false },
                                onOpenCreateDialog = { showCreatePrepDialog = true }
                            )
                        }
                        composable(ROUTE_INVENTORY) {
                            InventoryScreen(
                                inventoryState = inventoryState,
                                onCreateItem = viewModel::createInventoryItem,
                                onAdjustQuantity = viewModel::adjustInventoryQuantity,
                                onUpdateItem = viewModel::updateInventoryItem,
                                onDeleteItem = viewModel::deleteInventoryItem,
                                onSeedSampleShift = { viewModel.loadStarterShift(userDisplayName) },
                                showCreateDialog = showCreateInventoryDialog,
                                onDismissCreateDialog = { showCreateInventoryDialog = false },
                                onOpenCreateDialog = { showCreateInventoryDialog = true }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIconWithBadge(
    icon: ImageVector,
    contentDescription: String,
    badgeCount: Int
) {
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(if (badgeCount > 99) "99+" else badgeCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = contentDescription)
        }
    } else {
        Icon(imageVector = icon, contentDescription = contentDescription)
    }
}
