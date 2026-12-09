package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.AuthScreen
import com.example.data.PosRepository
import com.example.ui.kasir.KasirScreen
import com.example.ui.receipt.ReceiptBottomSheet
import com.example.ui.reports.ReportsScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.stok.InventoryScreen
import com.example.util.LowStockNotifier
import com.example.viewmodel.PosViewModel
import com.example.viewmodel.StokFilter
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class PosTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    KASIR("kasir", "Kasir", Icons.Rounded.PointOfSale, Icons.Outlined.PointOfSale),
    STOK("stok", "Produk & Stok", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
    LAPORAN("laporan", "Laporan", Icons.Rounded.Assessment, Icons.Outlined.Assessment),
    PENGATURAN("pengaturan", "Pengaturan", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

@Composable
fun GrosirPosApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            val posViewModel: PosViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        PosViewModel(
                            repository = PosRepository(db),
                            currentUserId = uid
                        )
                    }
                }
            )
            AuthenticatedPosShell(
                viewModel = posViewModel,
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@Composable
private fun AuthenticatedPosShell(
    viewModel: PosViewModel,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    var activeTab by rememberSaveable { mutableStateOf(PosTab.KASIR) }
    var showImportSheet by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val lowStockList by viewModel.lowStockProducts.collectAsStateWithLifecycle()
    val activeReceiptOrder by viewModel.activeReceiptOrder.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()

    if (activeTab != PosTab.KASIR) {
        BackHandler {
            activeTab = PosTab.KASIR
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.lowStockAlertEvents.collect { lowItems ->
            LowStockNotifier.notifyLowStock(context, lowItems)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.statusBars,
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        PosTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = activeTab == tab,
                                        lowStockCount = lowStockList.size
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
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
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        PosTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = activeTab == tab,
                                        lowStockCount = lowStockList.size
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_tab_${tab.route}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier
                        .widthIn(max = 840.dp)
                        .fillMaxSize()

                    when (activeTab) {
                        PosTab.KASIR -> KasirScreen(
                            viewModel = viewModel,
                            onOpenImport = {
                                activeTab = PosTab.STOK
                                showImportSheet = true
                            },
                            onOpenLowStockTab = {
                                viewModel.setStokFilter(StokFilter.LOW_STOCK)
                                activeTab = PosTab.STOK
                            },
                            modifier = contentModifier
                        )
                        PosTab.STOK -> InventoryScreen(
                            viewModel = viewModel,
                            showImportSheet = showImportSheet,
                            onToggleImportSheet = { showImportSheet = it },
                            modifier = contentModifier
                        )
                        PosTab.LAPORAN -> ReportsScreen(
                            viewModel = viewModel,
                            modifier = contentModifier
                        )
                        PosTab.PENGATURAN -> SettingsScreen(
                            viewModel = viewModel,
                            onSignedOut = onSignedOut,
                            modifier = contentModifier
                        )
                    }
                }
            }
        }
    }

    activeReceiptOrder?.let { order ->
        ReceiptBottomSheet(
            order = order,
            settings = settings,
            onDismiss = viewModel::dismissReceipt
        )
    }
}

@Composable
private fun TabIconWithBadge(
    tab: PosTab,
    selected: Boolean,
    lowStockCount: Int
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (tab == PosTab.STOK && lowStockCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(if (lowStockCount > 99) "99+" else lowStockCount.toString())
                }
            }
        ) {
            Icon(icon, contentDescription = tab.label)
        }
    } else {
        Icon(icon, contentDescription = tab.label)
    }
}
