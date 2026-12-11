package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ProductStatus
import com.example.ui.EnglishStrings
import com.example.ui.LocalAppStrings
import com.example.ui.components.GitHubSyncDialog
import com.example.ui.components.ScannerDialog
import com.example.ui.screens.AddEditProductScreen
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DuePaymentDialog
import com.example.ui.screens.EditSaleDialog
import com.example.ui.screens.EmployeeScreen
import com.example.ui.screens.ExpenseScreen
import com.example.ui.screens.InvoiceMemoDialog
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.ReturnProductDialog
import com.example.ui.screens.MultiSaleCheckoutDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StockScreen
import com.example.ui.screens.SalesScreen
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.PurchaseScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.SuppliersScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.NoInternetScreen
import com.example.util.NetworkMonitor
import com.example.util.NotificationHelper
import com.example.ui.screens.UserManagementDialog
import com.example.ui.theme.AppleBlue
import com.example.ui.theme.MyApplicationTheme
import com.example.util.ParsedBackupData
import com.example.util.AppPdfReports
import com.example.viewmodel.AppTab
import com.example.viewmodel.InventoryViewModel

import androidx.compose.foundation.layout.imePadding

class MainActivity : ComponentActivity() {
    private val viewModel: InventoryViewModel by viewModels()
    private lateinit var networkMonitor: NetworkMonitor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        networkMonitor = NetworkMonitor(applicationContext)
        NotificationHelper.createNotificationChannel(applicationContext)
        enableEdgeToEdge()
        setContent {
            val shopSettings by viewModel.shopSettings.collectAsStateWithLifecycle()
            val currentStrings = EnglishStrings
            LaunchedEffect(shopSettings.appLanguage) {
                if (!shopSettings.appLanguage.equals("EN", ignoreCase = true)) {
                    viewModel.updateShopSettings(shopSettings.copy(appLanguage = "EN"))
                }
            }
            val currentDensity = LocalDensity.current
            val customDensity = remember(currentDensity) {
                Density(
                    density = currentDensity.density,
                    fontScale = currentDensity.fontScale
                )
            }

            MyApplicationTheme(primaryColorHex = shopSettings.themePrimaryColorHex) {
                CompositionLocalProvider(
                    LocalDensity provides customDensity,
                    LocalAppStrings provides currentStrings
                ) {
                    val isOnline by networkMonitor.isOnline.collectAsStateWithLifecycle()
                    if (!isOnline) {
                        NoInternetScreen(
                            onRetry = { networkMonitor.checkConnectivity() }
                        )
                    } else {
                        val isLoggedIn by viewModel.isLoggedIn.collectAsStateWithLifecycle()
                        if (!isLoggedIn) {
                            var showLoginGitHubDialog by remember { mutableStateOf(false) }
                            val isGitHubSyncing by viewModel.isGitHubSyncing.collectAsStateWithLifecycle()
                            val lastGitHubSyncTime by viewModel.lastGitHubSyncTime.collectAsStateWithLifecycle()
                            val lastGitHubCommitSha by viewModel.lastGitHubCommitSha.collectAsStateWithLifecycle()
                            val lastGitHubSyncStatus by viewModel.lastGitHubSyncStatus.collectAsStateWithLifecycle()
    val cloudAccountEmail by viewModel.cloudAccountEmail.collectAsStateWithLifecycle()
    val isCloudAuthBusy by viewModel.isCloudAuthBusy.collectAsStateWithLifecycle()
    val cloudAuthMessage by viewModel.cloudAuthMessage.collectAsStateWithLifecycle()
    val telegramBackupMessage by viewModel.telegramBackupMessage.collectAsStateWithLifecycle()

                            if (showLoginGitHubDialog) {
                                GitHubSyncDialog(
                                    lastSyncTime = lastGitHubSyncTime,
                                    lastCommitSha = lastGitHubCommitSha,
                                    lastSyncStatus = lastGitHubSyncStatus,
                                    isSyncing = isGitHubSyncing,
                                    onDismiss = { showLoginGitHubDialog = false },
                                    onPushNow = { viewModel.pushBackupToGitHub(isManual = true) },
                                    onFetchAndRestore = { viewModel.restoreFromGitHub() },
                                    onSaveConfig = { cfg -> viewModel.saveGitHubConfig(cfg) },
                                    onRestoreRawJson = { raw -> viewModel.restoreRawBackup(raw) },
                                    currentFullBackupJson = { viewModel.getFullBackupJsonSync() }
                                )
                            }

                            LoginScreen(
                                viewModel = viewModel,
                                onOpenGitHubSync = { showLoginGitHubDialog = true },
                                onToggleLanguage = {
                                    val newLang = if (shopSettings.appLanguage.equals("EN", ignoreCase = true)) "BN" else "EN"
                                    viewModel.updateShopSettings(shopSettings.copy(appLanguage = newLang))
                                }
                            )
                        } else {
                            MainAppContent(viewModel = viewModel)
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.syncFromGitHubSilently()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppContent(viewModel: InventoryViewModel) {
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val telegramRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.restoreTelegramBackup(uri)
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val isAddEditOpen by viewModel.isAddEditOpen.collectAsStateWithLifecycle()
    val editingProduct by viewModel.editingProduct.collectAsStateWithLifecycle()
    val productToSell by viewModel.productToSell.collectAsStateWithLifecycle()
    val activeInvoiceSale by viewModel.activeInvoiceSale.collectAsStateWithLifecycle()
    val editingSale by viewModel.editingSale.collectAsStateWithLifecycle()
    val isScannerOpen by viewModel.isScannerOpen.collectAsStateWithLifecycle()
    val saleForDuePayment by viewModel.saleForDuePayment.collectAsStateWithLifecycle()
    val shopSettings by viewModel.shopSettings.collectAsStateWithLifecycle()
    val visibleBottomTabs = buildList {
        if (shopSettings.showDashboardTab) add(Triple(AppTab.DASHBOARD, shopSettings.customTabDashboard.ifBlank { "Dashboard" }, Icons.Default.Dashboard))
        if (shopSettings.showStockTab) add(Triple(AppTab.STOCK, shopSettings.customTabStock.ifBlank { "Stock" }, Icons.Default.Inventory2))
        if (shopSettings.showSalesTab) add(Triple(AppTab.SALES, shopSettings.customTabSales.ifBlank { "Sell" }, Icons.Default.PointOfSale))
        if (shopSettings.showExpensesTab) add(Triple(AppTab.EXPENSES, shopSettings.customTabExpenses.ifBlank { "Expenses" }, Icons.Default.Payments))
        if (shopSettings.showEmployeesTab) add(Triple(AppTab.EMPLOYEES, shopSettings.customTabEmployees.ifBlank { "Staff" }, Icons.Default.Badge))
        if (shopSettings.showReportsTab) add(Triple(AppTab.REPORTS, "Reports", Icons.Default.Assessment))
        if (shopSettings.showSettingsTab) add(Triple(AppTab.SETTINGS, shopSettings.customTabSettings.ifBlank { "Settings" }, Icons.Default.Settings))
    }

    // Hiding a destination only removes its bottom navigation item.
    // Every destination remains accessible from the side quick menu.
    val drawerOnlyTabs = setOf(
        AppTab.DASHBOARD,
        AppTab.STOCK,
        AppTab.SALES,
        AppTab.EXPENSES,
        AppTab.EMPLOYEES,
        AppTab.REPORTS,
        AppTab.SETTINGS,
        AppTab.PURCHASE,
        AppTab.CUSTOMERS,
        AppTab.SUPPLIERS,
        AppTab.TRANSACTIONS,
        AppTab.ACCOUNTS,
        AppTab.MORE
    )
    LaunchedEffect(currentTab, visibleBottomTabs) {
        if (currentTab !in drawerOnlyTabs && visibleBottomTabs.none { it.first == currentTab }) {
            viewModel.setTab(visibleBottomTabs.firstOrNull()?.first ?: AppTab.SETTINGS)
        }
    }


    val filteredProducts by viewModel.filteredProducts.collectAsStateWithLifecycle()
    val allProducts by viewModel.allProducts.collectAsStateWithLifecycle()
    val allSales by viewModel.allSales.collectAsStateWithLifecycle()
    val allExpenses by viewModel.allExpenses.collectAsStateWithLifecycle()
    val dashboardMetrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val reportData by viewModel.reportData.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedStatusFilter by viewModel.selectedStatusFilter.collectAsStateWithLifecycle()
    val selectedBrandFilter by viewModel.selectedBrandFilter.collectAsStateWithLifecycle()
    val reportPeriod by viewModel.reportPeriod.collectAsStateWithLifecycle()

    val filteredExpenses by viewModel.filteredExpenses.collectAsStateWithLifecycle()
    val cashbookMetrics by viewModel.cashbookMetrics.collectAsStateWithLifecycle()
    val expenseFilterPeriod by viewModel.expenseFilterPeriod.collectAsStateWithLifecycle()
    val allEmployees by viewModel.allEmployees.collectAsStateWithLifecycle()
    val allSalaryPayments by viewModel.allSalaryPayments.collectAsStateWithLifecycle()

    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val productToReturn by viewModel.productToReturn.collectAsStateWithLifecycle()
    val isUserManagementOpen by viewModel.isUserManagementOpen.collectAsStateWithLifecycle()
    val allUsers by viewModel.allUsers.collectAsStateWithLifecycle()

    val cloudAccountEmail by viewModel.cloudAccountEmail.collectAsStateWithLifecycle()
    val isCloudAuthBusy by viewModel.isCloudAuthBusy.collectAsStateWithLifecycle()
    val cloudAuthMessage by viewModel.cloudAuthMessage.collectAsStateWithLifecycle()
    val telegramBackupMessage by viewModel.telegramBackupMessage.collectAsStateWithLifecycle()
    val shopPairingCode by viewModel.shopPairingCode.collectAsStateWithLifecycle()

    val isBatchMode by viewModel.isBatchMode.collectAsStateWithLifecycle()
    val githubConfig by viewModel.githubConfig.collectAsStateWithLifecycle()
    val isGitHubSyncing by viewModel.isGitHubSyncing.collectAsStateWithLifecycle()
    val lastGitHubSyncTime by viewModel.lastGitHubSyncTime.collectAsStateWithLifecycle()
    val lastGitHubCommitSha by viewModel.lastGitHubCommitSha.collectAsStateWithLifecycle()
    val lastGitHubSyncStatus by viewModel.lastGitHubSyncStatus.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var showGitHubSyncDialog by remember { mutableStateOf(false) }
    var isStockMenuExpanded by remember { mutableStateOf(false) }
    var selectedStockGroup by remember { mutableStateOf("Model") }
    var expandedStockSubmenu by remember { mutableStateOf<String?>(null) }
    var selectedStockGroupValue by remember { mutableStateOf<String?>(null) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()

    val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMsg) {
        snackbarMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    val currentDensity = LocalDensity.current
    val customDensity = remember(currentDensity) {
        Density(
            density = currentDensity.density,
            fontScale = currentDensity.fontScale
        )
    }

    val currentStrings = EnglishStrings

    CompositionLocalProvider(
        LocalDensity provides customDensity,
        LocalAppStrings provides currentStrings
    ) {
        // Modal Dialogs
        // GitHub.com Sync & Backup Dialog
        if (showGitHubSyncDialog) {
            GitHubSyncDialog(
                lastSyncTime = lastGitHubSyncTime,
                lastCommitSha = lastGitHubCommitSha,
                lastSyncStatus = lastGitHubSyncStatus,
                isSyncing = isGitHubSyncing,
                onDismiss = { showGitHubSyncDialog = false },
                onPushNow = { viewModel.pushBackupToGitHub(isManual = true) },
                onFetchAndRestore = { viewModel.restoreFromGitHub() },
                onSaveConfig = { cfg -> viewModel.saveGitHubConfig(cfg) },
                onRestoreRawJson = { backupData -> viewModel.restoreRawBackup(backupData) },
                currentFullBackupJson = { viewModel.getFullBackupJsonSync() }
            )
        }

        // 1. Live CameraX Barcode / IMEI Scanner Dialog
        if (isScannerOpen) {
            ScannerDialog(
                onDismiss = { viewModel.closeScanner() },
                onBarcodeScanned = { scannedImei ->
                    viewModel.closeScanner()
                    viewModel.setSearchQuery(scannedImei)
                    viewModel.setTab(AppTab.STOCK)
                }
            )
        }

        // 2. Multi-item Sale Checkout Dialog
        productToSell?.let { product ->
            MultiSaleCheckoutDialog(
                initialProduct = product,
                availableProducts = allProducts.filter { it.status == ProductStatus.IN_STOCK.name },
                shopSettings = shopSettings,
                onDismiss = { viewModel.closeSaleCheckout() },
                onConfirmSale = { products, prices, name, phone, address, paidAmount, paymentMethod, warranty, remarks, paymentBreakdown, soldAt ->
                    viewModel.completeMultiSale(
                        products = products,
                        salePrices = prices,
                        customerName = name,
                        customerPhone = phone,
                        customerAddress = address,
                        paidAmount = paidAmount,
                        paymentMethod = paymentMethod,
                        warrantyInfo = warranty,
                        remarks = remarks,
                        paymentBreakdown = paymentBreakdown,
                        soldAt = soldAt
                    )
                }
            )
        }

        // 3. Digital Cash Memo / Invoice Dialog
        activeInvoiceSale?.let { sale ->
            InvoiceMemoDialog(
                sale = sale,
                invoiceItems = allSales.filter { it.invoiceNumber == sale.invoiceNumber }.ifEmpty { listOf(sale) },
                shopSettings = shopSettings,
                onDismiss = { viewModel.closeInvoice() },
                onCollectDue = { s ->
                    viewModel.closeInvoice()
                    viewModel.openDuePayment(s)
                },
                onEditSale = { s ->
                    viewModel.closeInvoice()
                    viewModel.openEditSale(s)
                },
                onDeleteSale = { s, restoreStock ->
                    viewModel.deleteSale(s, restoreStock)
                }
            )
        }

        // 4. Edit Sale / Invoice Memo Dialog
        editingSale?.let { sale ->
            EditSaleDialog(
                sale = sale,
                onDismiss = { viewModel.closeEditSale() },
                onSaveSale = { updatedSale -> viewModel.saveEditedSale(updatedSale) },
                onDeleteSale = { s, restoreStock -> viewModel.deleteSale(s, restoreStock) }
            )
        }

        // 5. Due Payment Dialog
        saleForDuePayment?.let { sale ->
            DuePaymentDialog(
                sale = sale,
                shopSettings = shopSettings,
                onDismiss = { viewModel.closeDuePayment() },
                onPaymentConfirmed = { additionalPaid, method, account ->
                    viewModel.recordDuePayment(sale, additionalPaid, method, account)
                }
            )
        }

        // 6. Return Product Dialog
        productToReturn?.let { product ->
            ReturnProductDialog(
                product = product,
                onDismiss = { viewModel.closeReturnProduct() },
                onConfirmReturn = { productId, reason, refundAmount, notes ->
                    viewModel.confirmReturnProduct(productId, reason, refundAmount, notes)
                }
            )
        }

        // 7. User Management Dialog (Admin)
        if (isUserManagementOpen) {
            UserManagementDialog(
                users = allUsers,
                currentUser = currentUser,
                onDismiss = { viewModel.closeUserManagement() },
                onAddUser = { fullName, username, password, role, phone, canAdd, canEdit, canDel, canSell, canEditSale, canDelSale, canExp, canEmp, canRep, canSet ->
                    viewModel.addUser(
                        fullName, username, password, role, phone,
                        canAdd, canEdit, canDel, canSell, canEditSale, canDelSale,
                        canExp, canEmp, canRep, canSet
                    )
                },
                onUpdateUser = { user -> viewModel.updateUser(user) },
                onToggleActive = { user, active -> viewModel.toggleUserActive(user, active) },
                onUpdateAdminCredentials = { uName, pass, name -> viewModel.updateAdminCredentials(uName, pass, name) },
                onDeleteUser = { user -> viewModel.deleteUser(user) }
            )
        }

        // If Add/Edit Product is open, show the dedicated full-screen form with BackHandler
        if (isAddEditOpen) {
            BackHandler {
                viewModel.closeAddEdit()
            }
            AddEditProductScreen(
                editingProduct = editingProduct,
                initialBatchMode = isBatchMode,
                shopSettings = shopSettings,
                onUpdateShopSettings = { viewModel.updateShopSettings(it) },
                onSave = { company, model, variant, color, battery, box, supplier, purchasePrice, targetPrice, imei, notes, productType, purchasePaymentStatus, purchasePaidAmount, stockAddedAt ->
                    viewModel.saveProduct(
                        company = company,
                        model = model,
                        variant = variant,
                        color = color,
                        batteryHealth = battery,
                        boxCondition = box,
                        supplier = supplier,
                        purchasePrice = purchasePrice,
                        targetSalePrice = targetPrice,
                        imei = imei,
                        notes = notes,
                        productType = productType,
                        purchasePaymentStatus = purchasePaymentStatus,
                        purchasePaidAmount = purchasePaidAmount,
                        stockAddedAt = stockAddedAt
                    )
                },
                onSaveBatch = { company, model, variant, color, battery, box, supplier, purchasePrice, targetPrice, imeis, notes, productType, purchasePaymentStatus, purchasePaidAmount, stockAddedAt ->
                    viewModel.saveBatchProducts(
                        company = company,
                        model = model,
                        variant = variant,
                        color = color,
                        batteryHealth = battery,
                        boxCondition = box,
                        supplier = supplier,
                        purchasePrice = purchasePrice,
                        targetSalePrice = targetPrice,
                        imeis = imeis,
                        notes = notes,
                        productType = productType,
                        purchasePaymentStatus = purchasePaymentStatus,
                        purchasePaidAmount = purchasePaidAmount,
                        stockAddedAt = stockAddedAt
                    )
                },
                onBack = { viewModel.closeAddEdit() }
            )
            return@CompositionLocalProvider
        }

        // Normal Tab Navigation BackHandler
        if (currentTab != AppTab.DASHBOARD) {
            BackHandler {
                viewModel.setTab(AppTab.DASHBOARD)
            }
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet {
                    androidx.compose.foundation.layout.Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
                        Text("Apple Area Shop", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(16.dp))
                        val menuItems = listOf(
                            "Dashboard" to AppTab.DASHBOARD,
                            "Sell" to AppTab.SALES,
                            "Purchase" to AppTab.PURCHASE,
                            "Customers" to AppTab.CUSTOMERS,
                            "Suppliers" to AppTab.SUPPLIERS,
                            "Transactions" to AppTab.TRANSACTIONS,
                            "Expenses / Cashbook" to AppTab.EXPENSES,
                            "Employees & Salary" to AppTab.EMPLOYEES,
                            "Reports" to AppTab.REPORTS,
                            "Settings" to AppTab.SETTINGS,
                            "Accounts" to AppTab.ACCOUNTS,
                            "More" to AppTab.MORE
                        )
                        menuItems.forEach { (label, tab) ->
                            NavigationDrawerItem(
                                label = { Text(label) },
                                selected = currentTab == tab,
                                onClick = { viewModel.setTab(tab); drawerScope.launch { drawerState.close() } },
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                            if (tab == AppTab.DASHBOARD) {
                                NavigationDrawerItem(
                                    label = {
                                        androidx.compose.foundation.layout.Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween
                                        ) {
                                            Text("Stock")
                                            Text(if (isStockMenuExpanded) "⌃" else "⌄")
                                        }
                                    },
                                    selected = currentTab == AppTab.STOCK,
                                    onClick = {
                                        isStockMenuExpanded = !isStockMenuExpanded
                                        viewModel.setTab(AppTab.STOCK)
                                    },
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                                if (isStockMenuExpanded) {
                                    listOf("New", "Used", "Model", "Supplier", "Company").forEach { group ->
                                        val isExpandable = group in listOf("Model", "Supplier", "Company")
                                        NavigationDrawerItem(
                                            label = {
                                                androidx.compose.foundation.layout.Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween
                                                ) {
                                                    Text(group, fontSize = 13.sp)
                                                    if (isExpandable) Text(if (expandedStockSubmenu == group) "⌃" else "⌄")
                                                }
                                            },
                                            selected = currentTab == AppTab.STOCK && selectedStockGroup == group && selectedStockGroupValue == null,
                                            onClick = {
                                                selectedStockGroup = group
                                                selectedStockGroupValue = null
                                                if (isExpandable) {
                                                    expandedStockSubmenu = if (expandedStockSubmenu == group) null else group
                                                } else {
                                                    expandedStockSubmenu = null
                                                    viewModel.setTab(AppTab.STOCK)
                                                    drawerScope.launch { drawerState.close() }
                                                }
                                            },
                                            modifier = Modifier.padding(start = 24.dp, top = 1.dp, bottom = 1.dp)
                                        )
                                        if (isExpandable && expandedStockSubmenu == group) {
                                            val names = when (group) {
                                                "Model" -> allProducts.filter { it.status == ProductStatus.IN_STOCK.name }.map { it.model.trim() }.filter { it.isNotBlank() }.distinct().sortedBy { it.lowercase() }
                                                "Supplier" -> allProducts.map { it.supplier.trim() }.filter { it.isNotBlank() }.distinct().sortedBy { it.lowercase() }
                                                else -> allProducts.map { it.company.trim() }.filter { it.isNotBlank() }.distinct().sortedBy { it.lowercase() }
                                            }
                                            if (names.isEmpty()) {
                                                Text("কোনো নাম পাওয়া যায়নি", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 52.dp, top = 4.dp, bottom = 8.dp))
                                            } else {
                                                names.forEach { name ->
                                                    NavigationDrawerItem(
                                                        label = { Text(name, fontSize = 12.sp, maxLines = 1) },
                                                        selected = currentTab == AppTab.STOCK && selectedStockGroup == group && selectedStockGroupValue == name,
                                                        onClick = {
                                                            selectedStockGroup = group
                                                            selectedStockGroupValue = name
                                                            viewModel.setTab(AppTab.STOCK)
                                                            drawerScope.launch { drawerState.close() }
                                                        },
                                                        modifier = Modifier.padding(start = 44.dp, top = 0.dp, bottom = 0.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        NavigationDrawerItem(
                            label = { Text("Logout") },
                            selected = false,
                            onClick = { viewModel.logout(); drawerScope.launch { drawerState.close() } },
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        ) {
        Scaffold(
            modifier = Modifier.fillMaxSize().imePadding(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                NavigationBar {
                    visibleBottomTabs.forEach { (tab, label, icon) ->
                        NavigationBarItem(
                            selected = currentTab == tab,
                            onClick = { viewModel.setTab(tab) },
                            icon = { Icon(imageVector = icon, contentDescription = label) },
                            label = { Text(label, fontSize = 9.sp, maxLines = 1) },
                            alwaysShowLabel = true
                        )
                    }
                }
            },
            topBar = {
                TopAppBar(
                    title = { Text("Apple Area Shop") },
                    navigationIcon = {
                        IconButton(onClick = { drawerScope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Open menu")
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            AppPdfReports.export(
                                context = context,
                                tab = currentTab,
                                settings = shopSettings,
                                products = allProducts,
                                sales = allSales,
                                expenses = allExpenses,
                                employees = allEmployees,
                                salaries = allSalaryPayments,
                                metrics = dashboardMetrics,
                                report = reportData
                            )
                        }) { Text("PDF", fontWeight = FontWeight.Bold) }
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (currentTab) {
                    AppTab.DASHBOARD -> DashboardScreen(
                        metrics = dashboardMetrics,
                        products = filteredProducts,
                        searchQuery = searchQuery,
                        onSearchChange = { viewModel.setSearchQuery(it) },
                        shopSettings = shopSettings,
                        onAddProductClick = { viewModel.openAddProduct() },
                        onOpenScanner = { viewModel.openScanner() },
                        onNavigateTab = { viewModel.setTab(it) },
                        onSellProduct = { viewModel.openSaleCheckout(it) },
                        onEditProduct = { viewModel.openEditProduct(it) },
                        onDeleteProduct = { viewModel.deleteProduct(it) },
                        onReturnProduct = { viewModel.openReturnProduct(it) },
                        currentUser = currentUser,
                        onOpenUserManagement = { viewModel.openUserManagement() },
                        onLogout = { viewModel.logout() },
                        isGitHubSyncing = isGitHubSyncing,
                        lastGitHubSyncTime = lastGitHubSyncTime,
                        hasGitHubConfigured = githubConfig.token.isNotBlank() && githubConfig.owner.isNotBlank() && githubConfig.repo.isNotBlank(),
                        onOpenGitHubSync = { showGitHubSyncDialog = true },
                        onTriggerSyncNow = { viewModel.syncFromGitHubSilently(force = true) }
                    )
                    AppTab.STOCK -> StockScreen(
                        products = filteredProducts,
                        searchQuery = searchQuery,
                        onSearchChange = { viewModel.setSearchQuery(it) },
                        selectedBrandFilter = selectedBrandFilter,
                        onBrandFilterChange = { viewModel.setBrandFilter(it) },
                        onAddProductClick = { viewModel.openAddProduct(batchMode = false) },
                        onBulkAddClick = { viewModel.openAddProduct(batchMode = true) },
                        onGitHubSyncClick = { showGitHubSyncDialog = true },
                        lastSyncTime = lastGitHubSyncTime,
                        isSyncing = isGitHubSyncing,
                        hasGitHubConfigured = githubConfig.token.isNotBlank() && githubConfig.owner.isNotBlank() && githubConfig.repo.isNotBlank(),
                        onTriggerSyncNow = { viewModel.syncFromGitHubSilently(force = true) },
                        onOpenScanner = { viewModel.openScanner() },
                        onSellProduct = { viewModel.openSaleCheckout(it) },
                        onEditProduct = { viewModel.openEditProduct(it) },
                        onDeleteProduct = { viewModel.deleteProduct(it) },
                        onReturnProduct = { viewModel.openReturnProduct(it) },
                        onRestoreProduct = { viewModel.restoreReturnedProductToStock(it) },
                        selectedStatusFilter = selectedStatusFilter,
                        onStatusFilterChange = { viewModel.setStatusFilter(it) },
                        selectedStockGroup = selectedStockGroup,
                        selectedStockGroupValue = selectedStockGroupValue,
                        allProductsForHistory = allProducts,
                        sales = allSales
                    )
                    AppTab.EXPENSES -> ExpenseScreen(
                        expenses = filteredExpenses,
                        cashbookMetrics = cashbookMetrics,
                        selectedPeriod = expenseFilterPeriod,
                        onPeriodSelect = { viewModel.setExpenseFilterPeriod(it) },
                        onAddTransaction = { type, cat, amt, note, method, dateMillis ->
                            viewModel.addExpense(type, cat, amt, note, method, dateMillis)
                        },
                        onDeleteExpense = { viewModel.deleteExpense(it) },
                        customExpenseCategories = shopSettings.customExpenseCategories,
                        supplierNames = allProducts.map { it.supplier.trim() }.filter { it.isNotBlank() }.distinct().sorted(),
                        onSaveExpenseCategories = { categories -> viewModel.updateShopSettings(shopSettings.copy(customExpenseCategories = categories)) }
                    )
                    AppTab.EMPLOYEES -> EmployeeScreen(
                        employees = allEmployees,
                        salaryPayments = allSalaryPayments,
                        onAddEmployee = { name, desig, phone, sal, addr, notes ->
                            viewModel.addEmployee(name, desig, phone, sal, addr, notes)
                        },
                        onUpdateEmployee = { viewModel.updateEmployee(it) },
                        onDeleteEmployee = { viewModel.deleteEmployee(it) },
                        onPaySalary = { emp, month, amt, type, method, note, recExp ->
                            viewModel.recordSalaryPayment(emp, month, amt, type, method, note, recExp)
                        },
                        onDeleteSalaryPayment = { viewModel.deleteSalaryPayment(it) }
                    )
                    AppTab.SALES -> SalesScreen(
                        sales = allSales,
                        onViewInvoice = { viewModel.openInvoice(it) },
                        onCollectDue = { viewModel.openDuePayment(it) },
                        onEditSale = { viewModel.openEditSale(it) }
                    )
                    AppTab.PURCHASE -> PurchaseScreen(
                        products = allProducts,
                        onAddPurchase = { viewModel.openAddProduct() }
                    )
                    AppTab.CUSTOMERS -> CustomersScreen(sales = allSales)
                    AppTab.SUPPLIERS -> SuppliersScreen(
                        products = allProducts,
                        expenses = allExpenses,
                        onAddPayment = { supplier, amount, method, note ->
                            viewModel.addExpense("EXPENSE", "Supplier Payment", amount, "Supplier: $supplier | $note", method)
                        },
                        onRenameSupplier = { oldName, newName -> viewModel.renameSupplier(oldName, newName) },
                        onDeleteSupplier = { name -> viewModel.deleteSupplier(name) }
                    )
                    AppTab.TRANSACTIONS -> TransactionsScreen(sales = allSales, expenses = allExpenses)
                    AppTab.REPORTS -> ReportsScreen(
                        report = reportData,
                        metrics = dashboardMetrics,
                        selectedPeriod = reportPeriod,
                        onPeriodSelect = { viewModel.setReportPeriod(it) }
                    )
                    AppTab.ACCOUNTS -> AccountsScreen(
                        settings = shopSettings,
                        expenses = allExpenses,
                        onSave = { viewModel.updateShopSettings(it) },
                        onRenameAccount = { oldKey, newKey -> viewModel.renameAccountPaymentMethod(oldKey, newKey) },
                        onWithdraw = { accountKey, amount, note ->
                            viewModel.addExpense(
                                type = com.example.data.model.TransactionType.EXPENSE.name,
                                category = "Account Withdrawal",
                                amount = amount,
                                note = note.ifBlank { "Withdrawn from account" },
                                paymentMethod = accountKey
                            )
                            if (accountKey != "Cash") {
                                viewModel.addExpense(
                                    type = com.example.data.model.TransactionType.INCOME.name,
                                    category = "Cash Transfer In",
                                    amount = amount,
                                    note = "Cash received from $accountKey",
                                    paymentMethod = "Cash"
                                )
                            }
                        }
                    )
                    AppTab.MORE -> MoreScreen(
                        onNavigate = { viewModel.setTab(it) },
                        onLogout = { viewModel.logout() }
                    )
                    AppTab.SETTINGS -> SettingsScreen(
                        currentSettings = shopSettings,
                        onSaveSettings = { viewModel.updateShopSettings(it) },
                        onResetDefaults = { viewModel.resetShopSettings() },
                        onClearAllData = { viewModel.clearAllDatabaseData() },
                        onLoadDemoData = { viewModel.loadDemoData() },
                        onOpenGitHubSync = { showGitHubSyncDialog = true },
                        lastSyncTime = lastGitHubSyncTime,
                        currentUser = currentUser,
                        onOpenUserManagement = { viewModel.openUserManagement() },
                        onLogout = { viewModel.logout() },
                        cloudAccountEmail = cloudAccountEmail,
                        isCloudAuthBusy = isCloudAuthBusy,
                        cloudAuthMessage = cloudAuthMessage,
                        shopPairingCode = shopPairingCode,
                        onCreateShopPairingCode = { viewModel.createShopPairingCode() },
                        onJoinShopWithPairingCode = { code -> viewModel.joinShopWithPairingCode(code) },
                        onCloudSignIn = { email, password -> viewModel.signInToFirebaseCloud(email, password) },
                        onCloudSignOut = { viewModel.signOutFromFirebaseCloud() },
                        onCreateNewCloudShop = { viewModel.createNewCloudShop() },
                        telegramBackupMessage = telegramBackupMessage,
                        onSaveTelegramBackup = { token, chatId, password ->
                            viewModel.saveTelegramBackupSettings(token, chatId, password)
                        },
                        onDetectTelegramChatId = { token, onDetected ->
                            viewModel.detectTelegramChatId(token, onDetected)
                        },
                        onTestTelegramBot = { token -> viewModel.testTelegramBot(token) },
                        onSendTelegramBackupNow = { viewModel.sendTelegramBackupNow() },
                        onRestoreTelegramBackup = {
                            telegramRestoreLauncher.launch(arrayOf("application/octet-stream", "*/*"))
                        }
                    )
                }
            }
        }
        }
    }
}