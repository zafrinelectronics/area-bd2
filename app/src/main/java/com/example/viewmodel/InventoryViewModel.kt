package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.AppDatabase
import com.example.data.model.Employee
import com.example.data.model.Expense
import com.example.data.model.Product
import com.example.data.model.ProductStatus
import com.example.data.model.SalaryPayment
import com.example.data.model.Sale
import com.example.data.model.ShopSettings
import com.example.data.model.TransactionType
import android.content.Context
import android.net.Uri
import com.example.data.repository.InventoryRepository
import com.example.data.repository.SettingsManager
import com.example.util.GitHubBackupConfig
import com.example.util.GitHubBackupManager
import com.example.util.GitHubSyncResult
import com.example.util.NotificationHelper
import com.example.util.ParsedBackupData
import com.example.util.TelegramBackupManager
import com.example.util.TelegramBackupScheduler
import com.example.data.model.AppUser
import com.example.data.cloud.FirebaseCloudAuth
import com.example.data.cloud.FirebaseCloudSync
import com.example.data.cloud.FirebaseStaffAuth
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

enum class AppTab {
    DASHBOARD,
    STOCK,
    EXPENSES,
    EMPLOYEES,
    SALES,
    PURCHASE,
    CUSTOMERS,
    SUPPLIERS,
    TRANSACTIONS,
    REPORTS,
    SETTINGS,
    ACCOUNTS,
    MORE
}

data class DashboardMetrics(
    val inStockCount: Int = 0,
    val totalStockValue: Double = 0.0,
    val totalTargetValue: Double = 0.0,
    val totalSalesCount: Int = 0,
    val totalRevenue: Double = 0.0,
    val totalProfit: Double = 0.0,
    val totalDue: Double = 0.0,
    val todayNetBalance: Double = 0.0,
    val totalStaffCount: Int = 0
)

data class CashbookMetrics(
    val todayIncome: Double = 0.0,
    val todayExpense: Double = 0.0,
    val todayBalance: Double = 0.0,
    val periodIncome: Double = 0.0,
    val periodExpense: Double = 0.0,
    val periodBalance: Double = 0.0,
    val todayLoanReceived: Double = 0.0,
    val todayLoanRepaid: Double = 0.0,
    val periodLoanReceived: Double = 0.0,
    val periodLoanRepaid: Double = 0.0
)

data class MonthlyReport(
    val periodName: String,
    val unitsSold: Int,
    val totalRevenue: Double,
    val totalCost: Double,
    val totalProfit: Double,
    val totalPaid: Double,
    val totalDue: Double,
    val profitMarginPercent: Double,
    val topSellingModels: List<Pair<String, Int>>
)

class InventoryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: InventoryRepository
    private val settingsManager: SettingsManager = SettingsManager(application)

    val allProducts: StateFlow<List<Product>>
    val allSales: StateFlow<List<Sale>>
    val allExpenses: StateFlow<List<Expense>>
    val allEmployees: StateFlow<List<Employee>>
    val allSalaryPayments: StateFlow<List<SalaryPayment>>
    val allUsers: StateFlow<List<AppUser>>
    val returnedProducts: StateFlow<List<Product>>
    val shopSettings: StateFlow<ShopSettings> = settingsManager.settings

    // Authentication & User Session State
    private val loginPrefs = application.getSharedPreferences("apple_area_bd_login_prefs", Context.MODE_PRIVATE)

    private val _isLoggedIn = MutableStateFlow(false)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _currentUser = MutableStateFlow<AppUser?>(null)
    val currentUser: StateFlow<AppUser?> = _currentUser.asStateFlow()

    private val _loginError = MutableStateFlow<String?>(null)
    val loginError: StateFlow<String?> = _loginError.asStateFlow()

    // Navigation Tab
    private val _currentTab = MutableStateFlow(AppTab.DASHBOARD)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    // Search and Filters for Stock
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedStatusFilter = MutableStateFlow("IN_STOCK")
    val selectedStatusFilter: StateFlow<String> = _selectedStatusFilter.asStateFlow()

    private val _selectedBrandFilter = MutableStateFlow("ALL")
    val selectedBrandFilter: StateFlow<String> = _selectedBrandFilter.asStateFlow()

    // Expense Period Filter: "TODAY", "THIS_WEEK", "THIS_MONTH", "ALL"
    private val _expenseFilterPeriod = MutableStateFlow("THIS_MONTH")
    val expenseFilterPeriod: StateFlow<String> = _expenseFilterPeriod.asStateFlow()

    // Add / Edit Product Dialog / Screen State
    private val _isAddEditOpen = MutableStateFlow(false)
    val isAddEditOpen: StateFlow<Boolean> = _isAddEditOpen.asStateFlow()

    private val _isBatchMode = MutableStateFlow(false)
    val isBatchMode: StateFlow<Boolean> = _isBatchMode.asStateFlow()

    private val _editingProduct = MutableStateFlow<Product?>(null)
    val editingProduct: StateFlow<Product?> = _editingProduct.asStateFlow()

    // Product Return Dialog State
    private val _productToReturn = MutableStateFlow<Product?>(null)
    val productToReturn: StateFlow<Product?> = _productToReturn.asStateFlow()

    // User Management Dialog State (for Admin)
    private val _isUserManagementOpen = MutableStateFlow(false)
    val isUserManagementOpen: StateFlow<Boolean> = _isUserManagementOpen.asStateFlow()

    // GitHub Cloud Sync & Automated Backup State
    private val _githubConfig = MutableStateFlow(GitHubBackupManager.loadConfig(application))
    val githubConfig: StateFlow<GitHubBackupConfig> = _githubConfig.asStateFlow()

    private val _isGitHubSyncing = MutableStateFlow(false)
    val isGitHubSyncing: StateFlow<Boolean> = _isGitHubSyncing.asStateFlow()

    private val _lastGitHubSyncTime = MutableStateFlow(GitHubBackupManager.getLastSyncTime(application))
    val lastGitHubSyncTime: StateFlow<Long> = _lastGitHubSyncTime.asStateFlow()

    private val _lastGitHubCommitSha = MutableStateFlow(GitHubBackupManager.getLastCommitSha(application))
    val lastGitHubCommitSha: StateFlow<String> = _lastGitHubCommitSha.asStateFlow()

    private val _lastGitHubSyncStatus = MutableStateFlow(GitHubBackupManager.getLastSyncStatus(application))
    val lastGitHubSyncStatus: StateFlow<String> = _lastGitHubSyncStatus.asStateFlow()

    
    // Firebase owner account is separate from the app's local staff login.
    private val firebaseCloudAuth = FirebaseCloudAuth()
    private val firebaseCloudSync = FirebaseCloudSync()
    private val firebaseStaffAuth = FirebaseStaffAuth(application)
    private val _cloudAccountEmail = MutableStateFlow(firebaseCloudAuth.currentEmail ?: if (firebaseCloudAuth.isSignedIn) "Automatic cloud sync" else null)
    val cloudAccountEmail: StateFlow<String?> = _cloudAccountEmail.asStateFlow()
    private val _isCloudAuthBusy = MutableStateFlow(false)
    val isCloudAuthBusy: StateFlow<Boolean> = _isCloudAuthBusy.asStateFlow()
    private val _cloudAuthMessage = MutableStateFlow<String?>(null)
    val cloudAuthMessage: StateFlow<String?> = _cloudAuthMessage.asStateFlow()

    private val _telegramBackupMessage = MutableStateFlow<String?>(null)
    val telegramBackupMessage: StateFlow<String?> = _telegramBackupMessage.asStateFlow()

    private val cloudPrefs = application.getSharedPreferences("apple_area_bd_cloud_prefs", Context.MODE_PRIVATE)
    private val cloudDeviceId: String = cloudPrefs.getString("device_id", null)
        ?: UUID.randomUUID().toString().also {
            cloudPrefs.edit().putString("device_id", it).apply()
        }
    private val _activeShopUid = MutableStateFlow(cloudPrefs.getString("active_shop_uid", null))
    val activeShopUid: StateFlow<String?> = _activeShopUid.asStateFlow()
    private val _shopPairingCode = MutableStateFlow<String?>(null)
    val shopPairingCode: StateFlow<String?> = _shopPairingCode.asStateFlow()
    private var cloudListener: ListenerRegistration? = null
    private var cloudPullJob: Job? = null
    private var staffProfileListener: ListenerRegistration? = null

    // Sale Checkout Dialog State
    private val _productToSell = MutableStateFlow<Product?>(null)
    val productToSell: StateFlow<Product?> = _productToSell.asStateFlow()

    // Cash Memo / Invoice Dialog State
    private val _activeInvoiceSale = MutableStateFlow<Sale?>(null)
    val activeInvoiceSale: StateFlow<Sale?> = _activeInvoiceSale.asStateFlow()

    // Sale Edit Dialog State
    private val _editingSale = MutableStateFlow<Sale?>(null)
    val editingSale: StateFlow<Sale?> = _editingSale.asStateFlow()

    // Scanner Dialog State
    private val _isScannerOpen = MutableStateFlow(false)
    val isScannerOpen: StateFlow<Boolean> = _isScannerOpen.asStateFlow()

    // Due Payment Update Dialog
    private val _saleForDuePayment = MutableStateFlow<Sale?>(null)
    val saleForDuePayment: StateFlow<Sale?> = _saleForDuePayment.asStateFlow()

    // Report Period: "THIS_MONTH", "LAST_MONTH", "ALL_TIME"
    private val _reportPeriod = MutableStateFlow("THIS_MONTH")
    val reportPeriod: StateFlow<String> = _reportPeriod.asStateFlow()

    // User Feedback Message
    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        val db = AppDatabase.getDatabase(application)
        repository = InventoryRepository(
            application,
            db.productDao(),
            db.saleDao(),
            db.expenseDao(),
            db.employeeDao(),
            db.userDao(),
            db
        )

        allProducts = repository.allProducts.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        returnedProducts = repository.returnedProducts.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        allSales = repository.allSales.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        allExpenses = repository.allExpenses.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        allEmployees = repository.allEmployees.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        allSalaryPayments = repository.allSalaryPayments.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        allUsers = repository.allUsers.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        viewModelScope.launch {
            repository.seedAdminUserIfEmpty()
            repository.clearLegacyStaffUsers()
            repository.seedInitialDataIfEmpty()

            // Connect this installation to its saved shop before restoring any login.
            // This prevents a paired member device from restoring its locally seeded Admin account.
            try {
                firebaseCloudAuth.ensureAnonymousSignedIn()
                _cloudAccountEmail.value = firebaseCloudAuth.currentEmail ?: "Automatic cloud sync"
                val firebaseUid = firebaseCloudAuth.currentUid
                    ?: throw IllegalStateException("Firebase anonymous authentication is unavailable.")
                val savedShopUid = cloudPrefs.getString("active_shop_uid", null)
                val shopUid = if (!savedShopUid.isNullOrBlank() &&
                    firebaseCloudSync.isMember(savedShopUid, firebaseUid)
                ) {
                    savedShopUid
                } else {
                    firebaseCloudSync.ensureOwnerShop(firebaseUid)
                    firebaseUid
                }
                cloudPrefs.edit().putString("active_shop_uid", shopUid).apply()
                _activeShopUid.value = shopUid
                attachCloudListener(shopUid)
                try {
                    refreshCloudStaffUsers(shopUid)
                } catch (staffError: Exception) {
                    _cloudAuthMessage.value = staffError.localizedMessage
                        ?: "Could not load staff accounts. Check the published Firestore rules."
                }
                val memberRole = firebaseCloudSync.getMemberRole(shopUid, firebaseUid)
                restoreSavedLogin(shopUid, memberRole)
                triggerAutoCloudBackup()
            } catch (cloudError: Exception) {
                _cloudAuthMessage.value = cloudError.localizedMessage
                    ?: "Could not connect to Firebase. Publish the updated Firestore rules to enable secure shop pairing."
            }
        }

        // Real-time Cloud Synchronization Polling (syncs every 5s if GitHub configured)
        viewModelScope.launch(Dispatchers.IO) {
            val cfg = _githubConfig.value
            if (cfg.autoSyncEnabled && cfg.token.isNotBlank() && cfg.owner.isNotBlank() && cfg.repo.isNotBlank()) {
                syncFromGitHubSilently(force = true)
            }
            while (isActive) {
                delay(5_000)
                val currentCfg = _githubConfig.value
                if (currentCfg.autoSyncEnabled && currentCfg.token.isNotBlank() && currentCfg.owner.isNotBlank() && currentCfg.repo.isNotBlank()) {
                    syncFromGitHubSilently()
                }
            }
        }
    }

    private suspend fun refreshCloudStaffUsers(shopUid: String) {
        val staffUsers = firebaseStaffAuth.listStaff(shopUid)
        repository.replaceCloudStaffUsers(staffUsers)
    }

    private suspend fun restoreSavedLogin(shopUid: String, memberRole: String?) {
        val savedUsername = loginPrefs.getString("logged_in_username", null)
        if (savedUsername.isNullOrBlank()) return
        val localUser = repository.getUserByUsername(savedUsername)
        val restoredUser = when {
            memberRole == "owner" && localUser?.isAdmin == true && localUser.isActive -> localUser
            memberRole in listOf("owner", "member") && localUser?.isAdmin != true ->
                firebaseStaffAuth.restoreSession(shopUid, savedUsername)
            else -> null
        }
        if (restoredUser != null) {
            _currentUser.value = restoredUser
            _isLoggedIn.value = true
            if (!restoredUser.isAdmin) attachStaffProfileListener(shopUid, restoredUser.username)
            else {
                staffProfileListener?.remove()
                staffProfileListener = null
                firebaseStaffAuth.signOut()
            }
        } else {
            loginPrefs.edit().remove("logged_in_username").apply()
            firebaseStaffAuth.signOut()
        }
    }

    private fun attachStaffProfileListener(shopUid: String, username: String) {
        staffProfileListener?.remove()
        staffProfileListener = firebaseStaffAuth.listenForStaffProfile(shopUid, username) { updated ->
            val active = _currentUser.value
            if (active?.username.equals(username, ignoreCase = true)) {
                if (updated == null) {
                    staffProfileListener?.remove()
                    staffProfileListener = null
                    firebaseStaffAuth.signOut()
                    loginPrefs.edit().remove("logged_in_username").apply()
                    _currentUser.value = null
                    _isLoggedIn.value = false
                    _snackbarMessage.value = "Admin আপনার স্টাফ অ্যাকাউন্ট বন্ধ বা মুছে দিয়েছেন।"
                } else {
                    _currentUser.value = updated
                }
            }
        }
    }

    // Filtered Products (Supports In-Stock, Returned, and All with Search & Brand filter)
    val filteredProducts: StateFlow<List<Product>> = combine(
        allProducts,
        _searchQuery,
        _selectedBrandFilter,
        _selectedStatusFilter
    ) { products, query, brand, statusFilter ->
        products.filter { product ->
            val matchesStatus = when (statusFilter) {
                "IN_STOCK" -> product.status == ProductStatus.IN_STOCK.name
                "RETURNED" -> product.status == ProductStatus.RETURNED.name
                "ALL" -> product.status != ProductStatus.SOLD.name
                else -> product.status == statusFilter
            }
            val matchesQuery = query.isBlank() ||
                    product.model.contains(query, ignoreCase = true) ||
                    product.company.contains(query, ignoreCase = true) ||
                    product.variant.contains(query, ignoreCase = true) ||
                    product.imei.contains(query, ignoreCase = true) ||
                    product.color.contains(query, ignoreCase = true) ||
                    product.supplier.contains(query, ignoreCase = true)

            val matchesBrand = if (brand == "ALL") true else product.company.equals(brand, ignoreCase = true)

            matchesStatus && matchesQuery && matchesBrand
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Filtered Expenses by selected period
    val filteredExpenses: StateFlow<List<Expense>> = combine(
        allExpenses,
        _expenseFilterPeriod
    ) { expenses, period ->
        val cal = Calendar.getInstance()
        val now = System.currentTimeMillis()

        when (period) {
            "TODAY" -> {
                cal.timeInMillis = now
                val currentDay = cal.get(Calendar.DAY_OF_YEAR)
                val currentYear = cal.get(Calendar.YEAR)
                expenses.filter {
                    cal.timeInMillis = it.dateMillis
                    cal.get(Calendar.DAY_OF_YEAR) == currentDay && cal.get(Calendar.YEAR) == currentYear
                }
            }
            "THIS_WEEK" -> {
                cal.timeInMillis = now
                val currentWeek = cal.get(Calendar.WEEK_OF_YEAR)
                val currentYear = cal.get(Calendar.YEAR)
                expenses.filter {
                    cal.timeInMillis = it.dateMillis
                    cal.get(Calendar.WEEK_OF_YEAR) == currentWeek && cal.get(Calendar.YEAR) == currentYear
                }
            }
            "THIS_MONTH" -> {
                cal.timeInMillis = now
                val currentMonth = cal.get(Calendar.MONTH)
                val currentYear = cal.get(Calendar.YEAR)
                expenses.filter {
                    cal.timeInMillis = it.dateMillis
                    cal.get(Calendar.MONTH) == currentMonth && cal.get(Calendar.YEAR) == currentYear
                }
            }
            else -> expenses
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Cashbook metrics calculation
    val cashbookMetrics: StateFlow<CashbookMetrics> = combine(
        allExpenses,
        allSales,
        _expenseFilterPeriod
    ) { expenses, sales, period ->
        val cal = Calendar.getInstance()
        val now = System.currentTimeMillis()
        cal.timeInMillis = now
        val todayDay = cal.get(Calendar.DAY_OF_YEAR)
        val todayYear = cal.get(Calendar.YEAR)

        // Today calculations
        val todaySalesTotal = sales.filter {
            cal.timeInMillis = it.soldAt
            cal.get(Calendar.DAY_OF_YEAR) == todayDay && cal.get(Calendar.YEAR) == todayYear
        }.sumOf { it.paidAmount }

        val todayExtraIncome = expenses.filter {
            it.type == TransactionType.INCOME.name && run {
                cal.timeInMillis = it.dateMillis
                cal.get(Calendar.DAY_OF_YEAR) == todayDay && cal.get(Calendar.YEAR) == todayYear
            }
        }.sumOf { it.amount }

        val todayTotalIncome = todaySalesTotal + todayExtraIncome

        val todayTotalExpense = expenses.filter {
            it.type == TransactionType.EXPENSE.name && run {
                cal.timeInMillis = it.dateMillis
                cal.get(Calendar.DAY_OF_YEAR) == todayDay && cal.get(Calendar.YEAR) == todayYear
            }
        }.sumOf { it.amount }

        val todayLoanReceived = expenses.filter {
            it.type == TransactionType.LOAN_RECEIVED.name && run {
                cal.timeInMillis = it.dateMillis
                cal.get(Calendar.DAY_OF_YEAR) == todayDay && cal.get(Calendar.YEAR) == todayYear
            }
        }.sumOf { it.amount }
        val todayLoanRepaid = expenses.filter {
            it.type == TransactionType.LOAN_REPAYMENT.name && run {
                cal.timeInMillis = it.dateMillis
                cal.get(Calendar.DAY_OF_YEAR) == todayDay && cal.get(Calendar.YEAR) == todayYear
            }
        }.sumOf { it.amount }
        val todayBalance = todayTotalIncome - todayTotalExpense + todayLoanReceived - todayLoanRepaid

        // Period calculations
        val periodExpenses = when (period) {
            "TODAY" -> expenses.filter {
                cal.timeInMillis = it.dateMillis
                cal.get(Calendar.DAY_OF_YEAR) == todayDay && cal.get(Calendar.YEAR) == todayYear
            }
            "THIS_WEEK" -> {
                cal.timeInMillis = now
                val week = cal.get(Calendar.WEEK_OF_YEAR)
                val year = cal.get(Calendar.YEAR)
                expenses.filter {
                    cal.timeInMillis = it.dateMillis
                    cal.get(Calendar.WEEK_OF_YEAR) == week && cal.get(Calendar.YEAR) == year
                }
            }
            "THIS_MONTH" -> {
                cal.timeInMillis = now
                val month = cal.get(Calendar.MONTH)
                val year = cal.get(Calendar.YEAR)
                expenses.filter {
                    cal.timeInMillis = it.dateMillis
                    cal.get(Calendar.MONTH) == month && cal.get(Calendar.YEAR) == year
                }
            }
            else -> expenses
        }

        val periodSales = when (period) {
            "TODAY" -> sales.filter {
                cal.timeInMillis = it.soldAt
                cal.get(Calendar.DAY_OF_YEAR) == todayDay && cal.get(Calendar.YEAR) == todayYear
            }
            "THIS_WEEK" -> {
                cal.timeInMillis = now
                val week = cal.get(Calendar.WEEK_OF_YEAR)
                val year = cal.get(Calendar.YEAR)
                sales.filter {
                    cal.timeInMillis = it.soldAt
                    cal.get(Calendar.WEEK_OF_YEAR) == week && cal.get(Calendar.YEAR) == year
                }
            }
            "THIS_MONTH" -> {
                cal.timeInMillis = now
                val month = cal.get(Calendar.MONTH)
                val year = cal.get(Calendar.YEAR)
                sales.filter {
                    cal.timeInMillis = it.soldAt
                    cal.get(Calendar.MONTH) == month && cal.get(Calendar.YEAR) == year
                }
            }
            else -> sales
        }

        val pIncome = periodSales.sumOf { it.paidAmount } + periodExpenses.filter { it.type == TransactionType.INCOME.name }.sumOf { it.amount }
        val pExpense = periodExpenses.filter { it.type == TransactionType.EXPENSE.name }.sumOf { it.amount }
        val pLoanReceived = periodExpenses.filter { it.type == TransactionType.LOAN_RECEIVED.name }.sumOf { it.amount }
        val pLoanRepaid = periodExpenses.filter { it.type == TransactionType.LOAN_REPAYMENT.name }.sumOf { it.amount }
        val pBalance = pIncome - pExpense + pLoanReceived - pLoanRepaid

        CashbookMetrics(
            todayIncome = todayTotalIncome,
            todayExpense = todayTotalExpense,
            todayBalance = todayBalance,
            periodIncome = pIncome,
            periodExpense = pExpense,
            periodBalance = pBalance,
            todayLoanReceived = todayLoanReceived,
            todayLoanRepaid = todayLoanRepaid,
            periodLoanReceived = pLoanReceived,
            periodLoanRepaid = pLoanRepaid
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CashbookMetrics())

    // Metrics for Dashboard
    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        allProducts,
        allSales,
        cashbookMetrics,
        allEmployees
    ) { products, sales, cash, employees ->
        val inStock = products.filter { it.status == ProductStatus.IN_STOCK.name }
        val inStockCount = inStock.size
        val stockVal = inStock.sumOf { it.purchasePrice }
        val targetVal = inStock.sumOf { it.targetSalePrice }

        val totalSalesCount = sales.size
        val totalRevenue = sales.sumOf { it.salePrice }
        val totalProfit = sales.sumOf { it.profit }
        val totalDue = sales.sumOf { it.dueAmount }

        DashboardMetrics(
            inStockCount = inStockCount,
            totalStockValue = stockVal,
            totalTargetValue = targetVal,
            totalSalesCount = totalSalesCount,
            totalRevenue = totalRevenue,
            totalProfit = totalProfit,
            totalDue = totalDue,
            todayNetBalance = cash.todayBalance,
            totalStaffCount = employees.count { it.isActive }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardMetrics())

    // Monthly Report calculation
    val reportData: StateFlow<MonthlyReport> = combine(
        allSales,
        _reportPeriod
    ) { sales, period ->
        val cal = Calendar.getInstance()
        val now = System.currentTimeMillis()

        val filteredSales = when (period) {
            "THIS_MONTH" -> {
                cal.timeInMillis = now
                val currentMonth = cal.get(Calendar.MONTH)
                val currentYear = cal.get(Calendar.YEAR)
                sales.filter {
                    cal.timeInMillis = it.soldAt
                    cal.get(Calendar.MONTH) == currentMonth && cal.get(Calendar.YEAR) == currentYear
                }
            }
            "LAST_MONTH" -> {
                cal.timeInMillis = now
                cal.add(Calendar.MONTH, -1)
                val targetMonth = cal.get(Calendar.MONTH)
                val targetYear = cal.get(Calendar.YEAR)
                sales.filter {
                    cal.timeInMillis = it.soldAt
                    cal.get(Calendar.MONTH) == targetMonth && cal.get(Calendar.YEAR) == targetYear
                }
            }
            else -> sales
        }

        val units = filteredSales.size
        val revenue = filteredSales.sumOf { it.salePrice }
        val cost = filteredSales.sumOf { it.costPrice }
        val profit = filteredSales.sumOf { it.profit }
        val paid = filteredSales.sumOf { it.paidAmount }
        val due = filteredSales.sumOf { it.dueAmount }
        val margin = if (revenue > 0) (profit / revenue) * 100 else 0.0

        val topModels = filteredSales
            .groupBy { it.productDetails.substringBefore("(") }
            .mapValues { it.value.size }
            .toList()
            .sortedByDescending { it.second }
            .take(5)

        val periodName = when (period) {
            "THIS_MONTH" -> "চলতি মাস"
            "LAST_MONTH" -> "গত মাস"
            else -> "সব সময়"
        }

        MonthlyReport(
            periodName = periodName,
            unitsSold = units,
            totalRevenue = revenue,
            totalCost = cost,
            totalProfit = profit,
            totalPaid = paid,
            totalDue = due,
            profitMarginPercent = margin,
            topSellingModels = topModels
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        MonthlyReport("চলতি মাস", 0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, emptyList())
    )

    // Navigation and Tab controls
    fun setTab(tab: AppTab) {
        _currentTab.value = tab
        syncFromGitHubSilently()
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setStatusFilter(status: String) {
        _selectedStatusFilter.value = status
    }

    fun setBrandFilter(brand: String) {
        _selectedBrandFilter.value = brand
    }

    fun setReportPeriod(period: String) {
        _reportPeriod.value = period
    }

    fun setExpenseFilterPeriod(period: String) {
        _expenseFilterPeriod.value = period
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    // Add / Edit Product Actions
    fun openAddProduct(batchMode: Boolean = false) {
        _editingProduct.value = null
        _isBatchMode.value = batchMode
        _isAddEditOpen.value = true
    }

    fun openEditProduct(product: Product) {
        _editingProduct.value = product
        _isBatchMode.value = false
        _isAddEditOpen.value = true
    }

    fun closeAddEdit() {
        _isAddEditOpen.value = false
        _isBatchMode.value = false
        _editingProduct.value = null
    }

    fun saveProduct(
        company: String,
        model: String,
        variant: String,
        color: String,
        batteryHealth: String,
        boxCondition: String,
        supplier: String,
        purchasePrice: Double,
        targetSalePrice: Double,
        imei: String,
        notes: String,
        productType: String,
        purchasePaymentStatus: String = "Paid",
        purchasePaidAmount: Double = purchasePrice,
        stockAddedAt: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch {
            val current = _editingProduct.value
            val cleanImei = imei.trim()
            if (cleanImei.length != 15 || !cleanImei.all { it.isDigit() }) {
                _snackbarMessage.value = "IMEI অবশ্যই ঠিক ১৫ ডিজিটের হতে হবে।"
                return@launch
            }
            val duplicateInStock = repository.getInStockProductByImei(cleanImei)
            if (duplicateInStock != null && duplicateInStock.id != current?.id) {
                _snackbarMessage.value = "এই IMEI টি ইতিমধ্যে স্টকে আছে: $cleanImei"
                return@launch
            }
            if (current != null) {
                val updated = current.copy(
                    company = company.trim(),
                    model = model.trim(),
                    variant = variant.trim(),
                    color = color.trim(),
                    batteryHealth = batteryHealth.trim(),
                    boxCondition = boxCondition.trim(),
                    supplier = supplier.trim(),
                    purchasePrice = purchasePrice,
                    targetSalePrice = targetSalePrice,
                    imei = imei.trim(),
                    notes = notes.trim(),
                    productType = productType,
                    purchasePaymentStatus = purchasePaymentStatus,
                    purchasePaidAmount = purchasePaidAmount.coerceIn(0.0, purchasePrice),
                    createdAt = stockAddedAt
                )
                repository.updateProduct(updated)
                triggerAutoCloudBackup()
                _snackbarMessage.value = "${updated.model} আপডেট করা হয়েছে!"
            } else {
                val newProduct = Product(
                    company = company.trim(),
                    model = model.trim(),
                    variant = variant.trim(),
                    color = color.trim(),
                    batteryHealth = batteryHealth.trim(),
                    boxCondition = boxCondition.trim(),
                    supplier = supplier.trim(),
                    purchasePrice = purchasePrice,
                    targetSalePrice = targetSalePrice,
                    imei = imei.trim(),
                    notes = notes.trim(),
                    status = ProductStatus.IN_STOCK.name,
                    productType = productType,
                    purchasePaymentStatus = purchasePaymentStatus,
                    purchasePaidAmount = purchasePaidAmount.coerceIn(0.0, purchasePrice),
                    createdAt = stockAddedAt
                )
                repository.addProduct(newProduct)
                if (purchasePaidAmount > 0.0) {
                    repository.addExpense(Expense(
                        type = TransactionType.EXPENSE.name,
                        category = "Stock Purchase",
                        amount = purchasePaidAmount.coerceAtMost(purchasePrice),
                        note = "Supplier: ${supplier.trim()} | ${model.trim()} / ${cleanImei}",
                        paymentMethod = "Cash",
                        dateMillis = stockAddedAt,
                        referenceId = "STOCK_PURCHASE_${System.currentTimeMillis()}"
                    ))
                }
                NotificationHelper.notifyStockAdded(getApplication(), newProduct.model, newProduct.imei)
                triggerAutoCloudBackup()
                val isEn = shopSettings.value.appLanguage.equals("EN", ignoreCase = true)
                _snackbarMessage.value = if (isEn) "${newProduct.model} added to stock & uploaded to cloud!" else "${newProduct.model} স্টকে যুক্ত হয়েছে এবং অনলাইনে আপলোড হয়েছে!"
            }
            closeAddEdit()
        }
    }

    fun saveBatchProducts(
        company: String,
        model: String,
        variant: String,
        color: String,
        batteryHealth: String,
        boxCondition: String,
        supplier: String,
        purchasePrice: Double,
        targetSalePrice: Double,
        imeis: List<String>,
        notes: String,
        productType: String,
        purchasePaymentStatus: String = "Paid",
        purchasePaidAmount: Double = purchasePrice,
        stockAddedAt: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch {
            val cleanImeis = imeis.map { it.trim() }
            if (cleanImeis.any { it.length != 15 || !it.all(Char::isDigit) }) {
                _snackbarMessage.value = "প্রতিটি IMEI অবশ্যই ঠিক ১৫ ডিজিটের হতে হবে।"
                return@launch
            }
            val duplicateInBatch = cleanImeis.groupingBy { it }.eachCount().entries.firstOrNull { it.value > 1 }?.key
            if (duplicateInBatch != null) {
                _snackbarMessage.value = "একই IMEI একাধিকবার দেওয়া হয়েছে: $duplicateInBatch"
                return@launch
            }
            for (imeiItem in cleanImeis) {
                if (repository.getInStockProductByImei(imeiItem) != null) {
                    _snackbarMessage.value = "এই IMEI টি ইতিমধ্যে স্টকে আছে: $imeiItem"
                    return@launch
                }
            }
            val products = cleanImeis.mapIndexed { index, imeiItem ->
                Product(
                    company = company.trim(),
                    model = model.trim(),
                    variant = variant.trim(),
                    color = color.trim(),
                    batteryHealth = batteryHealth.trim(),
                    boxCondition = boxCondition.trim(),
                    supplier = supplier.trim(),
                    purchasePrice = purchasePrice,
                    targetSalePrice = targetSalePrice,
                    imei = imeiItem.trim(),
                    notes = if (imeis.size > 1) "$notes (Item #${index + 1} of ${imeis.size})" else notes,
                    status = ProductStatus.IN_STOCK.name,
                    productType = productType,
                    purchasePaymentStatus = purchasePaymentStatus,
                    purchasePaidAmount = purchasePaidAmount.coerceIn(0.0, purchasePrice),
                    createdAt = stockAddedAt
                )
            }
            repository.addProducts(products)
            val totalPaidNow = purchasePaidAmount.coerceAtMost(purchasePrice) * products.size
            if (totalPaidNow > 0.0) {
                repository.addExpense(Expense(
                    type = TransactionType.EXPENSE.name,
                    category = "Stock Purchase",
                    amount = totalPaidNow,
                    note = "Supplier: ${supplier.trim()} | ${model.trim()} batch purchase (${products.size} pcs)",
                    paymentMethod = "Cash",
                    dateMillis = stockAddedAt,
                    referenceId = "STOCK_PURCHASE_${System.currentTimeMillis()}"
                ))
            }
            triggerAutoCloudBackup()
            val isEn = shopSettings.value.appLanguage.equals("EN", ignoreCase = true)
            _snackbarMessage.value = if (isEn) {
                "${products.size} units of $model added to stock & uploaded to cloud!"
            } else {
                "একসাথে ${products.size}টি $model স্টকে যুক্ত হয়েছে এবং অনলাইনে আপলোড হয়েছে!"
            }
            closeAddEdit()
        }
    }

    fun deleteProduct(product: Product) {
        viewModelScope.launch {
            repository.deleteProduct(product)
            triggerAutoCloudBackup()
            _snackbarMessage.value = "${product.model} মুছে ফেলা হয়েছে।"
        }
    }

    // Sale & Checkout Actions
    fun openSaleCheckout(product: Product) {
        _productToSell.value = product
    }

    fun closeSaleCheckout() {
        _productToSell.value = null
    }

    fun completeSale(
        customerName: String,
        customerPhone: String,
        customerAddress: String,
        salePrice: Double,
        paidAmount: Double,
        paymentMethod: String,
        warrantyInfo: String,
        remarks: String,
        paymentBreakdown: String = ""
    ) {
        val product = _productToSell.value ?: return
        viewModelScope.launch {
            val saleId = repository.recordSale(
                product = product,
                customerName = customerName.trim(),
                customerPhone = customerPhone.trim(),
                customerAddress = customerAddress.trim(),
                salePrice = salePrice,
                paidAmount = paidAmount,
                paymentMethod = paymentMethod,
                warrantyInfo = warrantyInfo,
                remarks = remarks,
                paymentBreakdown = paymentBreakdown
            )
            _productToSell.value = null
            val isEn = shopSettings.value.appLanguage.equals("EN", ignoreCase = true)
            _snackbarMessage.value = if (isEn) {
                "${product.model} sold successfully! Invoice generated & uploaded to cloud."
            } else {
                "${product.model} বিক্রি সফল হয়েছে! ক্যাশমেমো তৈরি ও অনলাইনে আপলোড হয়েছে।"
            }

            val sale = Sale(
                id = saleId,
                productId = product.id,
                invoiceNumber = "AABD-" + (System.currentTimeMillis() % 1000000).toString(),
                productDetails = "${product.company} ${product.model} (${product.variant}, ${product.color})",
                imei = product.imei,
                batteryHealth = product.batteryHealth,
                boxCondition = product.boxCondition,
                customerName = customerName.trim(),
                customerPhone = customerPhone.trim(),
                customerAddress = customerAddress.trim(),
                costPrice = product.purchasePrice,
                salePrice = salePrice,
                paidAmount = paidAmount,
                dueAmount = (salePrice - paidAmount).coerceAtLeast(0.0),
                paymentMethod = paymentMethod,
                paymentBreakdown = paymentBreakdown,
                warrantyInfo = warrantyInfo,
                soldAt = System.currentTimeMillis(),
                remarks = remarks
            )
            _activeInvoiceSale.value = sale
            NotificationHelper.notifySale(getApplication(), product.model, salePrice, sale.invoiceNumber)
            triggerAutoCloudBackup()
        }
    }

    fun completeMultiSale(
        products: List<Product>,
        salePrices: Map<Long, Double>,
        customerName: String,
        customerPhone: String,
        customerAddress: String,
        paidAmount: Double,
        paymentMethod: String,
        warrantyInfo: String,
        remarks: String,
        paymentBreakdown: String,
        soldAt: Long = System.currentTimeMillis()
    ) {
        if (products.isEmpty()) return
        viewModelScope.launch {
            try {
                val recorded = repository.recordSales(
                    products = products,
                    customerName = customerName.trim(),
                    customerPhone = customerPhone.trim(),
                    customerAddress = customerAddress.trim(),
                    salePrices = salePrices,
                    paidAmount = paidAmount,
                    paymentMethod = paymentMethod,
                    warrantyInfo = warrantyInfo,
                    remarks = remarks,
                    paymentBreakdown = paymentBreakdown,
                    soldAt = soldAt
                )
                _productToSell.value = null
                val firstSale = recorded.first()
                _activeInvoiceSale.value = firstSale.copy(
                    productDetails = if (recorded.size == 1) firstSale.productDetails else "${recorded.size} products",
                    imei = if (recorded.size == 1) firstSale.imei else "See itemized invoice pages",
                    batteryHealth = if (recorded.size == 1) firstSale.batteryHealth else "",
                    boxCondition = if (recorded.size == 1) firstSale.boxCondition else "",
                    costPrice = recorded.sumOf { it.costPrice },
                    salePrice = recorded.sumOf { it.salePrice },
                    paidAmount = recorded.sumOf { it.paidAmount },
                    dueAmount = recorded.sumOf { it.dueAmount },
                    paymentMethod = recorded.map { it.paymentMethod }.distinct().joinToString(" + ")
                )
                val total = recorded.sumOf { it.salePrice }
                _snackbarMessage.value = "${recorded.size} item(s) sold successfully. Invoice generated."
                recorded.forEach { sale ->
                    NotificationHelper.notifySale(getApplication(), sale.productDetails, sale.salePrice, sale.invoiceNumber)
                }
                triggerAutoCloudBackup()
            } catch (error: Exception) {
                _snackbarMessage.value = error.localizedMessage ?: "Could not complete this sale. Please check stock and payment details."
            }
        }
    }

    // Invoice View / Dialog
    fun openInvoice(sale: Sale) {
        _activeInvoiceSale.value = sale
    }

    fun closeInvoice() {
        _activeInvoiceSale.value = null
    }

    // Edit Sale / Memo
    fun openEditSale(sale: Sale) {
        _editingSale.value = sale
    }

    fun closeEditSale() {
        _editingSale.value = null
    }

    fun saveEditedSale(sale: Sale) {
        viewModelScope.launch {
            repository.updateSale(sale)
            triggerAutoCloudBackup()
            _editingSale.value = null
            if (_activeInvoiceSale.value?.id == sale.id) {
                _activeInvoiceSale.value = sale
            }
            _snackbarMessage.value = "বিক্রয় মেমো সফলভাবে আপডেট করা হয়েছে!"
        }
    }

    fun deleteSale(sale: Sale, restoreStock: Boolean) {
        viewModelScope.launch {
            repository.deleteInvoice(sale.invoiceNumber, restoreStock)
            triggerAutoCloudBackup()
            _editingSale.value = null
            _activeInvoiceSale.value = null
            _snackbarMessage.value = if (restoreStock) "Invoice deleted and all devices returned to stock." else "Invoice deleted."
        }
    }

    // Due Payment Update
    fun openDuePayment(sale: Sale) {
        _saleForDuePayment.value = sale
    }

    fun closeDuePayment() {
        _saleForDuePayment.value = null
    }

    fun recordDuePayment(sale: Sale, additionalPayment: Double, paymentMethod: String, bankAccount: String) {
        viewModelScope.launch {
            try {
                repository.updateInvoiceDuePayment(sale.invoiceNumber, additionalPayment, paymentMethod, bankAccount)
                triggerAutoCloudBackup()
                NotificationHelper.notifyDueCollected(getApplication(), sale.customerName, additionalPayment)
                _saleForDuePayment.value = null
                _snackbarMessage.value = "৳ ${formatBdt(additionalPayment)} due payment received successfully!"
            } catch (error: Exception) {
                _snackbarMessage.value = error.localizedMessage ?: "Could not record due payment."
            }
        }
    }

    // Expense & Income Actions
    fun addExpense(
        type: String,
        category: String,
        amount: Double,
        note: String,
        paymentMethod: String,
        dateMillis: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch {
            val item = Expense(
                type = type,
                category = category.trim(),
                amount = amount,
                note = note.trim(),
                paymentMethod = paymentMethod,
                dateMillis = dateMillis
            )
            repository.addExpense(item)
            triggerAutoCloudBackup()
            val label = when (type) { TransactionType.EXPENSE.name -> "খরচ"; TransactionType.INCOME.name -> "আয়"; TransactionType.LOAN_RECEIVED.name -> "ধার গ্রহণ"; else -> "ধার ফেরত" }
            _snackbarMessage.value = "৳ ${formatBdt(amount)} $label সফলভাবে যুক্ত হয়েছে!"
        }
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch {
            repository.deleteExpense(expense)
            triggerAutoCloudBackup()
            _snackbarMessage.value = "হিসাব এন্ট্রি মুছে ফেলা হয়েছে।"
        }
    }

    // Employee & Salary Actions
    fun addEmployee(
        name: String,
        designation: String,
        phone: String,
        salary: Double,
        address: String = "",
        notes: String = ""
    ) {
        viewModelScope.launch {
            val emp = Employee(
                name = name.trim(),
                designation = designation.trim(),
                phone = phone.trim(),
                monthlySalary = salary,
                address = address.trim(),
                notes = notes.trim(),
                joiningDateMillis = System.currentTimeMillis(),
                isActive = true
            )
            repository.addEmployee(emp)
            triggerAutoCloudBackup()
            _snackbarMessage.value = "${emp.name} কে কর্মচারী হিসেবে যুক্ত করা হয়েছে!"
        }
    }

    fun updateEmployee(employee: Employee) {
        viewModelScope.launch {
            repository.updateEmployee(employee)
            triggerAutoCloudBackup()
            _snackbarMessage.value = "${employee.name} এর তথ্য আপডেট করা হয়েছে!"
        }
    }

    fun deleteEmployee(employee: Employee) {
        viewModelScope.launch {
            repository.deleteEmployee(employee)
            triggerAutoCloudBackup()
            _snackbarMessage.value = "${employee.name} কে মুছে ফেলা হয়েছে।"
        }
    }

    fun recordSalaryPayment(
        employee: Employee,
        monthYear: String,
        amountPaid: Double,
        paymentType: String,
        paymentMethod: String,
        note: String,
        recordAsShopExpense: Boolean = true
    ) {
        viewModelScope.launch {
            val payment = SalaryPayment(
                employeeId = employee.id,
                employeeName = employee.name,
                monthYear = monthYear.trim(),
                amountPaid = amountPaid,
                paymentDateMillis = System.currentTimeMillis(),
                paymentMethod = paymentMethod,
                paymentType = paymentType,
                note = note.trim()
            )
            repository.recordSalaryPayment(payment, recordAsShopExpense)
            triggerAutoCloudBackup()
            _snackbarMessage.value = "${employee.name} কে ৳ ${formatBdt(amountPaid)} বেতন পরিশোধ সফল হয়েছে!"
        }
    }

    fun deleteSalaryPayment(payment: SalaryPayment) {
        viewModelScope.launch {
            repository.deleteSalaryPayment(payment)
            triggerAutoCloudBackup()
            _snackbarMessage.value = "বেতন পরিশোধের রেকর্ড মুছে ফেলা হয়েছে।"
        }
    }

    fun renameAccountPaymentMethod(oldPaymentMethod: String, newPaymentMethod: String) {
        if (oldPaymentMethod == newPaymentMethod) return
        viewModelScope.launch(Dispatchers.IO) {
            allExpenses.value.filter { it.paymentMethod == oldPaymentMethod }.forEach { expense ->
                repository.updateExpense(expense.copy(paymentMethod = newPaymentMethod))
            }
            triggerAutoCloudBackup()
            _snackbarMessage.value = "Account updated. Existing transaction balances were preserved."
        }
    }

    // Settings Customization
    fun updateShopSettings(settings: ShopSettings) {
        settingsManager.saveSettings(settings)
        triggerAutoCloudBackup()
        _snackbarMessage.value = "দোকান ও মেমো সেটিংস সংরক্ষিত হয়েছে!"
    }

    fun resetShopSettings() {
        settingsManager.resetToDefaults()
        triggerAutoCloudBackup()
        _snackbarMessage.value = "ডিফল্ট সেটিংস সফলভাবে রিস্টোর হয়েছে!"
    }

    fun clearAllDatabaseData() {
        viewModelScope.launch {
            repository.clearAllData()
            triggerAutoCloudBackup()
            _snackbarMessage.value = "সকল স্টক, বিক্রি, খরচ এবং কর্মচারীর তথ্য মুছে ফেলা হয়েছে।"
        }
    }

    fun loadDemoData() {
        viewModelScope.launch {
            repository.seedDemoData()
            val current = shopSettings.value
            val demoSettings = current.copy(
                shopName = "APPLE AREA BD",
                shopTagline = "Buy Sell & Exchange",
                shopPhone = "01930833375, 01758596640",
                shopAddress = "Shop No # 100, Basement - 1, Bashundhara City Shopping Mall, Panthapath, Dhaka- 1205"
            )
            settingsManager.saveSettings(demoSettings)
            triggerAutoCloudBackup()
            _snackbarMessage.value = "APPLE AREA BD এর ডেমো ডাটা এবং শপ ইনফো সফলভাবে লোড হয়েছে।"
        }
    }

    // GitHub.com Synchronization & Automated Cloud Backup
    fun getFullBackupJsonSync(): String {
        return GitHubBackupManager.createFullBackupJson(
            products = allProducts.value,
            sales = allSales.value,
            expenses = allExpenses.value,
            employees = allEmployees.value,
            salaryPayments = allSalaryPayments.value,
            users = emptyList(),
            settings = shopSettings.value
        )
    }

    suspend fun getFullBackupJson(): String = withContext(Dispatchers.IO) {
        val prods = repository.getAllProductsSync().ifEmpty { allProducts.value }
        val salesList = repository.getAllSalesSync().ifEmpty { allSales.value }
        val expList = repository.getAllExpensesSync().ifEmpty { allExpenses.value }
        val empList = repository.getAllEmployeesSync().ifEmpty { allEmployees.value }
        val salaryList = repository.getAllSalaryPaymentsSync().ifEmpty { allSalaryPayments.value }
        GitHubBackupManager.createFullBackupJson(
            products = prods,
            sales = salesList,
            expenses = expList,
            employees = empList,
            salaryPayments = salaryList,
            users = emptyList(),
            settings = shopSettings.value
        )
    }

    fun renameSupplier(oldName: String, newName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val old = oldName.trim()
                val new = newName.trim()
                require(new.isNotBlank()) { "Supplier name cannot be empty." }
                require(allProducts.value.none { it.supplier.trim().equals(new, true) && !it.supplier.trim().equals(old, true) }) { "A supplier with this name already exists." }
                allProducts.value.filter { it.supplier.trim().equals(old, true) }.forEach { repository.updateProduct(it.copy(supplier = new)) }
                allExpenses.value.filter { it.category == "Supplier Payment" && it.note.startsWith("Supplier: $old |") }.forEach { expense ->
                    repository.updateExpense(expense.copy(note = expense.note.replaceFirst("Supplier: $old |", "Supplier: $new |")))
                }
                triggerAutoCloudBackup()
                _snackbarMessage.value = "Supplier renamed successfully."
            } catch (error: Exception) {
                _snackbarMessage.value = error.localizedMessage ?: "Could not rename supplier."
            }
        }
    }

    fun deleteSupplier(name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val supplier = name.trim()
                allProducts.value.filter { it.supplier.trim().equals(supplier, true) }.forEach { repository.updateProduct(it.copy(supplier = "")) }
                triggerAutoCloudBackup()
                _snackbarMessage.value = "Supplier removed. Stock records were kept."
            } catch (error: Exception) {
                _snackbarMessage.value = error.localizedMessage ?: "Could not delete supplier."
            }
        }
    }

    fun saveTelegramBackupSettings(token: String, chatId: String, password: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                TelegramBackupManager.saveCredentials(getApplication(), token, chatId, password)
                val snapshot = getFullBackupJson()
                GitHubBackupManager.saveAutoBackupSnapshot(getApplication(), snapshot)
                TelegramBackupScheduler.scheduleDaily(getApplication())
                TelegramBackupScheduler.enqueueAfterSuccessfulSync(getApplication())
                _telegramBackupMessage.value = "Telegram backup settings saved. An initial backup is queued and daily backup is scheduled near midnight."
            } catch (error: Exception) {
                _telegramBackupMessage.value = error.localizedMessage ?: "Could not save Telegram backup settings."
            }
        }
    }

    fun detectTelegramChatId(token: String, onDetected: (String) -> Unit) {
        viewModelScope.launch {
            val result = TelegramBackupManager.detectChatId(token)
            result.onSuccess { chatId ->
                onDetected(chatId)
                _telegramBackupMessage.value = "Telegram Chat ID detected."
            }.onFailure { error ->
                _telegramBackupMessage.value = error.localizedMessage ?: "Could not detect Telegram Chat ID."
            }
        }
    }

    fun testTelegramBot(token: String) {
        viewModelScope.launch {
            val result = TelegramBackupManager.testBot(token)
            _telegramBackupMessage.value = result.fold(
                onSuccess = { "Telegram bot connected: @$it" },
                onFailure = { it.localizedMessage ?: "Telegram bot connection failed." }
            )
        }
    }

    fun sendTelegramBackupNow() {
        viewModelScope.launch(Dispatchers.IO) {
            _telegramBackupMessage.value = "Preparing encrypted backup..."
            val json = getFullBackupJson()
            GitHubBackupManager.saveAutoBackupSnapshot(getApplication(), json)
            val result = TelegramBackupManager.sendEncryptedBackup(getApplication(), json)
            _telegramBackupMessage.value = result.fold(
                onSuccess = { it },
                onFailure = { it.localizedMessage ?: "Telegram backup failed." }
            )
        }
    }

    fun restoreTelegramBackup(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            _telegramBackupMessage.value = "Reading encrypted backup..."
            try {
                val encrypted = getApplication<Application>().contentResolver
                    .openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Could not open the selected backup file.")
                val raw = TelegramBackupManager.decryptBackup(getApplication(), encrypted).getOrThrow()
                val backup = GitHubBackupManager.parseBackupJson(raw)
                    ?: throw IllegalStateException("The backup file could not be read.")
                repository.restoreDatabase(
                    products = backup.products,
                    sales = backup.sales,
                    expenses = backup.expenses,
                    employees = backup.employees,
                    salaryPayments = backup.salaryPayments,
                    users = emptyList()
                )
                backup.shopSettings?.let { saveRestoredSettingsPreservingTabVisibility(it) }
                _telegramBackupMessage.value = "Telegram backup restored. Existing data was merged where supported."
                triggerAutoCloudBackup()
            } catch (error: Exception) {
                _telegramBackupMessage.value = error.localizedMessage ?: "Telegram backup restore failed."
            }
        }
    }

    fun saveGitHubConfig(config: GitHubBackupConfig) {
        _githubConfig.value = config
        GitHubBackupManager.saveConfig(getApplication(), config)
        if (config.autoSyncEnabled && config.token.isNotBlank() && config.owner.isNotBlank() && config.repo.isNotBlank()) {
            syncFromGitHubSilently(force = true) { synced ->
                if (!synced) {
                    triggerAutoCloudBackup()
                }
            }
        }
    }

    private fun saveRestoredSettingsPreservingTabVisibility(restored: ShopSettings) {
        val local = settingsManager.settings.value
        settingsManager.saveSettings(restored.copy(
            showDashboardTab = local.showDashboardTab,
            showStockTab = local.showStockTab,
            showSalesTab = local.showSalesTab,
            showExpensesTab = local.showExpensesTab,
            showEmployeesTab = local.showEmployeesTab,
            showReportsTab = local.showReportsTab,
            showSettingsTab = local.showSettingsTab
        ))
    }

    private var autoBackupJob: Job? = null

    /**
     * Automatically saves a complete snapshot of all shop data in the background
     * and pushes to GitHub.com if configured.
     */
    fun triggerAutoCloudBackup() {
        autoBackupJob?.cancel()
        autoBackupJob = viewModelScope.launch(Dispatchers.IO) {
            _isGitHubSyncing.value = true
            try {
                // Ensure room writes complete and fetch the true latest state
                val json = getFullBackupJson()
                GitHubBackupManager.saveAutoBackupSnapshot(getApplication(), json)

                // Firebase sync runs automatically after local data changes when
                // the separate owner account is connected.
                val firebaseUid = firebaseCloudAuth.currentUid ?: try {
                    firebaseCloudAuth.ensureAnonymousSignedIn()
                    _cloudAccountEmail.value = firebaseCloudAuth.currentEmail ?: "Automatic cloud sync"
                    firebaseCloudAuth.currentUid
                } catch (authError: Exception) {
                    _cloudAuthMessage.value = authError.localizedMessage
                        ?: "Enable Anonymous sign-in in Firebase Authentication."
                    null
                }
                val ownerUid = _activeShopUid.value ?: firebaseUid?.also { uid ->
                    firebaseCloudSync.ensureOwnerShop(uid)
                    cloudPrefs.edit().putString("active_shop_uid", uid).apply()
                    _activeShopUid.value = uid
                    attachCloudListener(uid)
                }
                if (!ownerUid.isNullOrBlank()) {
                    try {
                        val mergedJson = firebaseCloudSync.sync(ownerUid, json, deviceId = cloudDeviceId)
                        val cloudData = GitHubBackupManager.parseBackupJson(mergedJson)
                        if (cloudData != null) {
                            repository.restoreDatabase(
                                products = cloudData.products,
                                sales = cloudData.sales,
                                expenses = cloudData.expenses,
                                employees = cloudData.employees,
                                salaryPayments = cloudData.salaryPayments,
                                users = emptyList()
                            )
                            cloudData.shopSettings?.let { saveRestoredSettingsPreservingTabVisibility(it) }
                            val finalSyncedJson = getFullBackupJson()
                            firebaseCloudSync.sync(ownerUid, finalSyncedJson, deviceId = cloudDeviceId)
                            GitHubBackupManager.saveAutoBackupSnapshot(getApplication(), finalSyncedJson)
                            _cloudAuthMessage.value = "Automatic Firebase cloud sync completed."
                            val memberRole = firebaseCloudSync.getMemberRole(ownerUid, firebaseUid.orEmpty())
                            if (memberRole == "owner" && TelegramBackupManager.isConfigured(getApplication())) {
                                TelegramBackupScheduler.enqueueAfterSuccessfulSync(getApplication())
                            }
                        }
                    } catch (cloudError: Exception) {
                        _cloudAuthMessage.value = cloudError.localizedMessage
                            ?: "Firebase cloud sync failed. Check Firestore rules and connection."
                    }
                }

                val config = _githubConfig.value
                if (config.autoSyncEnabled && config.token.isNotBlank() && config.owner.isNotBlank() && config.repo.isNotBlank()) {
                    val result = GitHubBackupManager.pushBackupToGitHub(getApplication(), config, json)
                    if (result.success) {
                        _lastGitHubSyncTime.value = result.timestamp
                        _lastGitHubCommitSha.value = result.commitSha.orEmpty()
                        _lastGitHubSyncStatus.value = result.message
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _isGitHubSyncing.value = false
            }
        }
    }

    /**
     * Pushes current database backup to GitHub.com manually.
     */
    fun pushBackupToGitHub(isManual: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            _isGitHubSyncing.value = true
            val json = getFullBackupJson()
            val config = _githubConfig.value
            val result = GitHubBackupManager.pushBackupToGitHub(getApplication(), config, json)
            _isGitHubSyncing.value = false

            _lastGitHubSyncTime.value = result.timestamp
            _lastGitHubCommitSha.value = result.commitSha.orEmpty()
            _lastGitHubSyncStatus.value = result.message

            if (isManual) {
                _snackbarMessage.value = if (result.success) {
                    "GitHub.com এ সফলভাবে ডাটা ব্যাকআপ হয়েছে!"
                } else {
                    result.message
                }
            }
        }
    }

    /**
     * Fetches and restores backup directly from GitHub repository.
     */
    fun restoreFromGitHub() {
        viewModelScope.launch(Dispatchers.IO) {
            _isGitHubSyncing.value = true
            val config = _githubConfig.value
            val result = GitHubBackupManager.fetchBackupFromGitHub(config)
            _isGitHubSyncing.value = false

            result.onSuccess { backupData ->
                repository.restoreDatabase(
                    products = backupData.products,
                    sales = backupData.sales,
                    expenses = backupData.expenses,
                    employees = backupData.employees,
                    salaryPayments = backupData.salaryPayments,
                    users = backupData.users
                )
                backupData.shopSettings?.let {
                    saveRestoredSettingsPreservingTabVisibility(it)
                }
                _snackbarMessage.value = "GitHub থেকে ${backupData.products.size}টি প্রোডাক্ট ও সকল ডাটা সফলভাবে রিস্টোর হয়েছে!"
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "GitHub থেকে রিস্টোর করতে সমস্যা হয়েছে।"
            }
        }
    }

    /**
     * Silently synchronizes data from GitHub in real-time.
     * If changes are detected from other devices, merges them into local Room database.
     */
    fun syncFromGitHubSilently(force: Boolean = false, onComplete: ((Boolean) -> Unit)? = null) {
        val config = _githubConfig.value
        if (!config.autoSyncEnabled || config.token.isBlank() || config.owner.isBlank() || config.repo.isBlank()) {
            onComplete?.invoke(false)
            return
        }

        if (_isGitHubSyncing.value) {
            onComplete?.invoke(false)
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val shaResult = GitHubBackupManager.checkRemoteSha(config)
                val remoteSha = shaResult.getOrNull()

                if (remoteSha != null && (force || remoteSha != _lastGitHubCommitSha.value)) {
                    _isGitHubSyncing.value = true
                    val fetchResult = GitHubBackupManager.fetchBackupFromGitHub(config)
                    _isGitHubSyncing.value = false

                    fetchResult.onSuccess { backupData ->
                        repository.restoreDatabase(
                            products = backupData.products,
                            sales = backupData.sales,
                            expenses = backupData.expenses,
                            employees = backupData.employees,
                            salaryPayments = backupData.salaryPayments,
                            users = backupData.users
                        )
                        backupData.shopSettings?.let {
                            saveRestoredSettingsPreservingTabVisibility(it)
                        }
                        _lastGitHubSyncTime.value = System.currentTimeMillis()
                        _lastGitHubCommitSha.value = backupData.sha.ifBlank { remoteSha }
                        _lastGitHubSyncStatus.value = "Synced with GitHub"
                        onComplete?.invoke(true)
                    }.onFailure {
                        onComplete?.invoke(false)
                    }
                } else {
                    onComplete?.invoke(false)
                }
            } catch (e: Exception) {
                _isGitHubSyncing.value = false
                onComplete?.invoke(false)
            }
        }
    }

    fun restoreRawBackup(backupData: ParsedBackupData) {
        viewModelScope.launch {
            repository.restoreDatabase(
                products = backupData.products,
                sales = backupData.sales,
                expenses = backupData.expenses,
                employees = backupData.employees,
                salaryPayments = backupData.salaryPayments,
                users = backupData.users
            )
            backupData.shopSettings?.let {
                saveRestoredSettingsPreservingTabVisibility(it)
            }
            triggerAutoCloudBackup()
            _snackbarMessage.value = "ব্যাকআপ ডাটা সফলভাবে রিস্টোর হয়েছে!"
        }
    }

    // Product Return Management (স্টক লিস্ট থেকে প্রোডাক্ট রিটার্ন)
    fun openReturnProduct(product: Product) {
        _productToReturn.value = product
    }

    fun closeReturnProduct() {
        _productToReturn.value = null
    }

    fun confirmReturnProduct(
        productId: Long,
        reason: String,
        refundAmount: Double = 0.0,
        notes: String = ""
    ) {
        viewModelScope.launch {
            repository.returnProduct(productId, reason, refundAmount, notes)
            closeReturnProduct()
            triggerAutoCloudBackup()
            _snackbarMessage.value = "প্রোডাক্টটি সফলভাবে রিটার্ন হিসেবে রেকর্ড করা হয়েছে!"
        }
    }

    fun restoreReturnedProductToStock(product: Product) {
        viewModelScope.launch {
            val restored = product.copy(
                status = ProductStatus.IN_STOCK.name,
                returnReason = "",
                returnedAt = null,
                returnRefundAmount = 0.0,
                returnNotes = ""
            )
            repository.updateProduct(restored)
            triggerAutoCloudBackup()
            _snackbarMessage.value = "${product.model} পুনরায় স্টকে সক্রিয় করা হয়েছে!"
        }
    }

    // Admin login remains local to the original shop-owner device.
    // Staff accounts authenticate against Firebase and never use local legacy passwords.
    fun login(username: String, password: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _loginError.value = null
            val isEn = shopSettings.value.appLanguage.equals("EN", ignoreCase = true)
            val trimmedUser = username.trim()
            val trimmedPass = password.trim()
            if (trimmedUser.isBlank() || trimmedPass.isBlank()) {
                _loginError.value = if (isEn) "Please enter both username and password." else "ইউজার নেম ও পাসওয়ার্ড উভয়ই লিখুন।"
                onResult(false)
                return@launch
            }

            try {
                firebaseCloudAuth.ensureAnonymousSignedIn()
                val deviceUid = firebaseCloudAuth.currentUid
                    ?: throw IllegalStateException("Firebase device authentication is unavailable.")
                val shopUid = _activeShopUid.value
                    ?: cloudPrefs.getString("active_shop_uid", null)
                    ?: deviceUid
                val memberRole = firebaseCloudSync.getMemberRole(shopUid, deviceUid)
                val localUser = repository.getUserByUsername(trimmedUser)

                val authenticatedUser = if (localUser?.isAdmin == true) {
                    if (deviceUid != shopUid || memberRole != "owner") {
                        throw IllegalStateException("Owner device check failed.\nDevice UID: $deviceUid\nActive Shop UID: $shopUid\nMember role: ${memberRole ?: "not found"}")
                    }
                    if (!localUser.isActive || localUser.password != trimmedPass) {
                        throw IllegalStateException(if (isEn) "Incorrect username or password." else "ইউজারনেম অথবা পাসওয়ার্ড ভুল হয়েছে।")
                    }
                    localUser
                } else {
                    if (memberRole !in listOf("owner", "member")) {
                        throw IllegalStateException("এই ডিভাইসটি দোকানের সঙ্গে যুক্ত নয়। আগে Pairing Code দিয়ে যুক্ত করুন।")
                    }
                    firebaseStaffAuth.signIn(shopUid, trimmedUser, trimmedPass)
                }

                _currentUser.value = authenticatedUser
                _isLoggedIn.value = true
                if (authenticatedUser.isAdmin) {
                    staffProfileListener?.remove()
                    staffProfileListener = null
                    firebaseStaffAuth.signOut()
                } else {
                    attachStaffProfileListener(shopUid, authenticatedUser.username)
                }
                loginPrefs.edit().putString("logged_in_username", authenticatedUser.username).apply()
                _snackbarMessage.value = if (isEn) "Welcome, ${authenticatedUser.fullName}!" else "স্বাগতম, ${authenticatedUser.fullName}!"
                onResult(true)
            } catch (error: Exception) {
                _loginError.value = error.localizedMessage
                    ?: if (isEn) "Login failed. Check your connection and credentials." else "লগইন হয়নি। ইন্টারনেট ও তথ্য যাচাই করুন।"
                onResult(false)
            }
        }
    }

    fun logout() {
        loginPrefs.edit().remove("logged_in_username").apply()
        staffProfileListener?.remove()
        staffProfileListener = null
        firebaseStaffAuth.signOut()
        _currentUser.value = null
        _isLoggedIn.value = false
        _snackbarMessage.value = "লগআউট সফল হয়েছে।"
    }

    fun clearLoginError() {
        _loginError.value = null
    }

    fun openUserManagement() {
        _isUserManagementOpen.value = true
    }

    fun closeUserManagement() {
        _isUserManagementOpen.value = false
    }

    private suspend fun requireShopOwnerAdmin(): String {
        val current = _currentUser.value
            ?: throw IllegalStateException("প্রথমে Admin হিসেবে লগইন করুন।")
        require(current.isAdmin) { "শুধুমাত্র Admin এই কাজটি করতে পারবেন।" }
        firebaseCloudAuth.ensureAnonymousSignedIn()
        val uid = firebaseCloudAuth.currentUid
            ?: throw IllegalStateException("Firebase সংযোগ পাওয়া যায়নি।")
        val shopUid = _activeShopUid.value ?: uid
        require(uid == shopUid && firebaseCloudSync.getMemberRole(shopUid, uid) == "owner") {
            "শুধুমাত্র মূল Shop Owner ডিভাইস থেকে স্টাফ অ্যাকাউন্ট পরিচালনা করা যাবে।"
        }
        return shopUid
    }

    fun updateAdminCredentials(newUsername: String, newPassword: String, fullName: String) {
        viewModelScope.launch {
            val current = _currentUser.value ?: return@launch
            if (!current.isAdmin) {
                _snackbarMessage.value = "শুধুমাত্র এডমিন ইউজার ও পাসওয়ার্ড পরিবর্তন করতে পারেন।"
                return@launch
            }
            val trimmedUser = newUsername.trim()
            val trimmedPass = newPassword.trim()
            if (trimmedUser.isBlank() || trimmedPass.isBlank()) {
                _snackbarMessage.value = "ইউজারনেম ও পাসওয়ার্ড খালি রাখা যাবে না।"
                return@launch
            }
            val existing = repository.getUserByUsername(trimmedUser)
            if (existing != null && existing.id != current.id) {
                _snackbarMessage.value = "ইউজারনেম '$trimmedUser' ইতিমধ্যে ব্যবহৃত হয়েছে।"
                return@launch
            }
            val updated = current.copy(
                username = trimmedUser,
                password = trimmedPass,
                fullName = fullName.trim().ifBlank { current.fullName }
            )
            repository.updateUser(updated)
            _currentUser.value = updated
            loginPrefs.edit().putString("logged_in_username", updated.username).apply()
            triggerAutoCloudBackup()
            _snackbarMessage.value = "এডমিন ইউজারনেম ও পাসওয়ার্ড সফলভাবে পরিবর্তন করা হয়েছে!"
        }
    }

    fun toggleUserActive(user: AppUser, isActive: Boolean) {
        viewModelScope.launch {
            try {
                if (user.isAdmin) throw IllegalStateException("এডমিন অ্যাকাউন্ট বন্ধ করা যাবে না।")
                val shopUid = requireShopOwnerAdmin()
                val updated = user.copy(isActive = isActive, password = "")
                firebaseStaffAuth.updateStaff(shopUid, updated)
                repository.updateUser(updated)
                refreshCloudStaffUsers(shopUid)
                _snackbarMessage.value = if (isActive) {
                    "ইউজার '${user.fullName}'-এর অ্যাকাউন্ট চালু করা হয়েছে।"
                } else {
                    "ইউজার '${user.fullName}'-এর অ্যাকাউন্ট বন্ধ (Deactivated) করা হয়েছে।"
                }
            } catch (error: Exception) {
                _snackbarMessage.value = error.localizedMessage ?: "স্টাফ অ্যাকাউন্ট আপডেট করা যায়নি।"
            }
        }
    }

    fun addUser(
        fullName: String,
        username: String,
        password: String,
        role: String,
        phone: String,
        canAddStock: Boolean = true,
        canEditStock: Boolean = true,
        canDeleteStock: Boolean = false,
        canSellProduct: Boolean = true,
        canEditSale: Boolean = false,
        canDeleteSale: Boolean = false,
        canManageExpenses: Boolean = false,
        canManageEmployees: Boolean = false,
        canViewReports: Boolean = false,
        canAccessSettings: Boolean = false
    ) {
        viewModelScope.launch {
            try {
                val shopUid = requireShopOwnerAdmin()
                val trimmedUser = username.trim()
                val trimmedPass = password.trim()
                val trimmedName = fullName.trim()
                require(trimmedUser.isNotBlank() && trimmedPass.isNotBlank() && trimmedName.isNotBlank()) {
                    "ইউজার তৈরির জন্য নাম, ইউজারনেম ও পাসওয়ার্ড আবশ্যক।"
                }
                require(!role.equals("ADMIN", ignoreCase = true)) {
                    "স্টাফ অ্যাকাউন্টকে Admin role দেওয়া যাবে না।"
                }
                val existing = repository.getUserByUsername(trimmedUser)
                require(existing == null || !existing.isAdmin) {
                    "এই ইউজারনেমটি Admin অ্যাকাউন্টের জন্য সংরক্ষিত।"
                }
                val newUser = AppUser(
                    username = trimmedUser,
                    password = "",
                    fullName = trimmedName,
                    role = role,
                    phone = phone.trim(),
                    isActive = true,
                    canAddStock = canAddStock,
                    canEditStock = canEditStock,
                    canDeleteStock = canDeleteStock,
                    canSellProduct = canSellProduct,
                    canEditSale = canEditSale,
                    canDeleteSale = canDeleteSale,
                    canManageExpenses = canManageExpenses,
                    canManageEmployees = canManageEmployees,
                    canViewReports = canViewReports,
                    canAccessSettings = canAccessSettings
                )
                firebaseStaffAuth.createStaff(shopUid, newUser, trimmedPass)
                repository.addUser(newUser)
                refreshCloudStaffUsers(shopUid)
                _snackbarMessage.value = "নতুন ইউজার '$trimmedName' Firebase-এ তৈরি হয়েছে!"
            } catch (error: Exception) {
                _snackbarMessage.value = error.localizedMessage ?: "নতুন ইউজার তৈরি করা যায়নি।"
            }
        }
    }

    fun updateUser(user: AppUser) {
        viewModelScope.launch {
            try {
                if (user.isAdmin) throw IllegalStateException("Admin প্রোফাইল এখানে পরিবর্তন করা যাবে না।")
                require(!user.role.equals("ADMIN", ignoreCase = true)) {
                    "স্টাফ অ্যাকাউন্টকে Admin role দেওয়া যাবে না।"
                }
                val shopUid = requireShopOwnerAdmin()
                val safeUser = user.copy(password = "")
                firebaseStaffAuth.updateStaff(shopUid, safeUser)
                repository.updateUser(safeUser)
                refreshCloudStaffUsers(shopUid)
                _snackbarMessage.value = "ইউজার '${user.fullName}' আপডেট করা হয়েছে।"
            } catch (error: Exception) {
                _snackbarMessage.value = error.localizedMessage ?: "ইউজার আপডেট করা যায়নি।"
            }
        }
    }

    fun deleteUser(user: AppUser) {
        viewModelScope.launch {
            try {
                if (user.isAdmin) throw IllegalStateException("এডমিন অ্যাকাউন্ট মুছে ফেলা সম্ভব নয়!")
                if (_currentUser.value?.username.equals(user.username, ignoreCase = true)) {
                    throw IllegalStateException("বর্তমান লগইন করা অ্যাকাউন্ট মুছে ফেলা যাবে না!")
                }
                val shopUid = requireShopOwnerAdmin()
                firebaseStaffAuth.deleteStaff(shopUid, user)
                repository.deleteUser(user)
                refreshCloudStaffUsers(shopUid)
                _snackbarMessage.value = "ইউজার '${user.fullName}' সফলভাবে ডিলিট করা হয়েছে।"
            } catch (error: Exception) {
                _snackbarMessage.value = error.localizedMessage ?: "ইউজার ডিলিট করা যায়নি।"
            }
        }
    }

    // Scanner
    fun openScanner() {
        _isScannerOpen.value = true
    }

    fun closeScanner() {
        _isScannerOpen.value = false
    }

    companion object {
        fun formatAmount(amount: Double, language: String = "BN"): String {
            val locale = if (language.equals("EN", ignoreCase = true)) Locale.US else Locale("bn", "BD")
            val format = NumberFormat.getNumberInstance(locale)
            return format.format(amount.toLong())
        }

        fun formatBdt(amount: Double): String {
            return formatAmount(amount, "BN")
        }
    }

    
    private fun attachCloudListener(shopUid: String) {
        cloudListener?.remove()
        val uid = firebaseCloudAuth.currentUid ?: return
        cloudListener = firebaseCloudSync.listenForChanges(shopUid, cloudDeviceId) {
            if (cloudPullJob?.isActive == true) return@listenForChanges
            cloudPullJob = viewModelScope.launch(Dispatchers.IO) {
                try {
                    val mergedJson = firebaseCloudSync.sync(
                        shopUid,
                        getFullBackupJson(),
                        preferRemote = true,
                        deviceId = cloudDeviceId
                    )
                    val cloudData = GitHubBackupManager.parseBackupJson(mergedJson)
                    if (cloudData != null) {
                        repository.restoreDatabase(
                            products = cloudData.products,
                            sales = cloudData.sales,
                            expenses = cloudData.expenses,
                            employees = cloudData.employees,
                            salaryPayments = cloudData.salaryPayments,
                            users = emptyList()
                        )
                        cloudData.shopSettings?.let { saveRestoredSettingsPreservingTabVisibility(it) }
                    }
                } catch (error: Exception) {
                    _cloudAuthMessage.value = error.localizedMessage ?: "Could not receive updates from the paired shop."
                }
            }
        }
    }

    fun createShopPairingCode() {
        viewModelScope.launch(Dispatchers.IO) {
            _isCloudAuthBusy.value = true
            _cloudAuthMessage.value = null
            try {
                firebaseCloudAuth.ensureAnonymousSignedIn()
                val uid = firebaseCloudAuth.currentUid
                    ?: throw IllegalStateException("Firebase is not connected.")
                val shopUid = _activeShopUid.value ?: uid
                // Recover the current installation as owner only for its own UID.
                // Never grant owner rights on another shop's UID.
                if (shopUid == uid) {
                    firebaseCloudSync.ensureOwnerShop(uid)
                    cloudPrefs.edit().putString("active_shop_uid", uid).apply()
                    _activeShopUid.value = uid
                } else if (!firebaseCloudSync.isMember(shopUid, uid)) {
                    throw IllegalStateException("This device is not a member of the selected shop. Do not reset shop data; contact support to recover ownership.")
                }
                _shopPairingCode.value = firebaseCloudSync.createPairingCode(shopUid, uid)
                _cloudAuthMessage.value = "Pairing code created. It expires in 10 minutes and can be used once."
            } catch (error: Exception) {
                _cloudAuthMessage.value = error.localizedMessage ?: "Could not create a pairing code."
            } finally {
                _isCloudAuthBusy.value = false
            }
        }
    }

    fun joinShopWithPairingCode(code: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _isCloudAuthBusy.value = true
            _cloudAuthMessage.value = null
            try {
                firebaseCloudAuth.ensureAnonymousSignedIn()
                val uid = firebaseCloudAuth.currentUid
                    ?: throw IllegalStateException("Firebase is not connected.")
                val shopUid = firebaseCloudSync.joinShopWithCode(code, uid)
                cloudPrefs.edit().putString("active_shop_uid", shopUid).apply()
                _activeShopUid.value = shopUid
                _shopPairingCode.value = null

                val mergedJson = firebaseCloudSync.sync(
                    shopUid,
                    getFullBackupJson(),
                    preferRemote = true,
                    deviceId = cloudDeviceId
                )
                val cloudData = GitHubBackupManager.parseBackupJson(mergedJson)
                if (cloudData != null) {
                    repository.restoreDatabase(
                        products = cloudData.products,
                        sales = cloudData.sales,
                        expenses = cloudData.expenses,
                        employees = cloudData.employees,
                        salaryPayments = cloudData.salaryPayments,
                        users = emptyList()
                    )
                    cloudData.shopSettings?.let { saveRestoredSettingsPreservingTabVisibility(it) }
                }
                attachCloudListener(shopUid)
                _cloudAuthMessage.value = "This device is now paired with the shop. Cloud updates are enabled."
            } catch (error: Exception) {
                _cloudAuthMessage.value = error.localizedMessage ?: "Could not join this shop."
            } finally {
                _isCloudAuthBusy.value = false
            }
        }
    }

    fun signInToFirebaseCloud(email: String, password: String) {
        viewModelScope.launch {
            _isCloudAuthBusy.value = true
            _cloudAuthMessage.value = null
            try {
                firebaseCloudAuth.signIn(email, password)
                _cloudAccountEmail.value = firebaseCloudAuth.currentEmail ?: "Automatic cloud sync"
                val ownerUid = firebaseCloudAuth.currentUid
                if (!ownerUid.isNullOrBlank()) {
                    val localJson = getFullBackupJson()
                    val mergedJson = firebaseCloudSync.sync(ownerUid, localJson, deviceId = cloudDeviceId)
                    val cloudData = GitHubBackupManager.parseBackupJson(mergedJson)
                    if (cloudData != null) {
                        repository.restoreDatabase(
                            products = cloudData.products,
                            sales = cloudData.sales,
                            expenses = cloudData.expenses,
                            employees = cloudData.employees,
                            salaryPayments = cloudData.salaryPayments,
                            users = emptyList()
                        )
                        cloudData.shopSettings?.let { saveRestoredSettingsPreservingTabVisibility(it) }
                        firebaseCloudSync.sync(ownerUid, getFullBackupJson(), deviceId = cloudDeviceId)
                    }
                }
                _cloudAuthMessage.value = "Firebase account connected. Automatic cloud sync is active."
            } catch (error: Exception) {
                _cloudAuthMessage.value = error.localizedMessage ?: "Could not connect to Firebase."
            } finally {
                _isCloudAuthBusy.value = false
            }
        }
    }

    fun createNewCloudShop(username: String, password: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _isCloudAuthBusy.value = true
            _cloudAuthMessage.value = null
            try {
                val localAdmin = repository.getUserByUsername(username.trim())
                require(localAdmin?.isAdmin == true && localAdmin.isActive &&
                    localAdmin.password == password.trim()) {
                    "Admin ইউজারনেম বা পাসওয়ার্ড সঠিক নয়।"
                }

                cloudListener?.remove()
                cloudListener = null
                cloudPullJob?.cancel()
                cloudPullJob = null
                staffProfileListener?.remove()
                staffProfileListener = null
                firebaseStaffAuth.signOut()

                val newUid = firebaseCloudAuth.startFreshAnonymousSession()
                firebaseCloudSync.ensureOwnerShop(newUid)
                check(firebaseCloudSync.getMemberRole(newUid, newUid) == "owner") {
                    "নতুন Shop-এর Owner পরিচয় নিশ্চিত করা যায়নি।"
                }

                cloudPrefs.edit().putString("active_shop_uid", newUid).apply()
                _activeShopUid.value = newUid
                _cloudAccountEmail.value = "Automatic cloud sync"
                _shopPairingCode.value = null
                attachCloudListener(newUid)
                triggerAutoCloudBackup()
                _cloudAuthMessage.value = "নতুন Shop তৈরি হয়েছে। এখন আপনার Admin ইউজারনেম ও পাসওয়ার্ড দিয়ে লগইন করুন। স্থানীয় ডাটা অক্ষত আছে।"
            } catch (error: Exception) {
                _cloudAuthMessage.value = error.localizedMessage
                    ?: "নতুন Shop তৈরি করা যায়নি। Firebase সংযোগ পরীক্ষা করুন।"
            } finally {
                _isCloudAuthBusy.value = false
            }
        }
    }

    fun createNewCloudShop() {
        val current = _currentUser.value
        if (current?.isAdmin != true) {
            _cloudAuthMessage.value = "শুধুমাত্র Admin নতুন Shop তৈরি করতে পারবেন।"
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _isCloudAuthBusy.value = true
            _cloudAuthMessage.value = null
            try {
                // Stop listening to the previous shop before changing Firebase identity.
                cloudListener?.remove()
                cloudListener = null
                cloudPullJob?.cancel()
                cloudPullJob = null
                staffProfileListener?.remove()
                staffProfileListener = null
                firebaseStaffAuth.signOut()

                val newUid = firebaseCloudAuth.startFreshAnonymousSession()
                firebaseCloudSync.ensureOwnerShop(newUid)
                check(firebaseCloudSync.getMemberRole(newUid, newUid) == "owner") {
                    "নতুন Shop-এর Owner পরিচয় নিশ্চিত করা যায়নি।"
                }

                cloudPrefs.edit().putString("active_shop_uid", newUid).apply()
                _activeShopUid.value = newUid
                _cloudAccountEmail.value = "Automatic cloud sync"
                _shopPairingCode.value = null
                attachCloudListener(newUid)
                triggerAutoCloudBackup()
                _cloudAuthMessage.value = "নতুন Shop তৈরি হয়েছে। এই ফোন এখন Owner। আপনার ফোনের স্থানীয় পণ্য, বিক্রয় ও Admin লগইন অক্ষত আছে।"
            } catch (error: Exception) {
                _cloudAuthMessage.value = error.localizedMessage
                    ?: "নতুন Shop তৈরি করা যায়নি। Firebase সংযোগ পরীক্ষা করুন।"
            } finally {
                _isCloudAuthBusy.value = false
            }
        }
    }

    fun signOutFromFirebaseCloud() {
        firebaseCloudAuth.signOut()
        _cloudAccountEmail.value = null
        _cloudAuthMessage.value = "Firebase account disconnected."
    }
}
