package com.example.data.model

data class ShopSettings(
    val appLanguage: String = "BN", // "BN" (বাংলা) or "EN" (English)
    val textScale: Float = 0.85f, // Interface text scale factor
    val shopName: String = "Apple Area Shop",
    val shopTagline: String = "Buy Sell & Exchange",
    val shopPhone: String = "01930833375, 01758596640",
    val shopAddress: String = "Shop No # 100, Basement - 1, Bashundhara City Shopping Mall, Panthapath, Dhaka- 1205",
    val warrantyReplacement: String = "7 Days Replacement Guarantee Without physical Damage & Touch Display.",
    val warrantyService: String = "2 Years Service Warranty Without Parts & update issue.",
    val warrantyExchangeDeduction: String = "30% - 35% Deducted From Sell Amount and Exchange.",
    val memoFooterNote: String = "ধন্যবাদ, আবার আসবেন! যেকোনো প্রয়োজনে আমাদের সাথে যোগাযোগ করুন।",
    val themePrimaryColorHex: String = "#0071E3",
    val customTabDashboard: String = "",
    val customTabStock: String = "",
    val customTabExpenses: String = "",
    val customTabEmployees: String = "",
    val customTabSales: String = "",
    val customTabSettings: String = "",
    val showDashboardTab: Boolean = true,
    val showStockTab: Boolean = true,
    val showSalesTab: Boolean = true,
    val showExpensesTab: Boolean = true,
    val showEmployeesTab: Boolean = true,
    val showReportsTab: Boolean = true,
    val showSettingsTab: Boolean = true,
    val companyPresets: List<String> = listOf("Apple", "Samsung", "Google", "Xiaomi", "OnePlus", "Vivo", "Oppo", "Realme"),
    val modelPresets: List<String> = emptyList(),
    val variantPresets: List<String> = listOf("64GB", "128GB", "256GB", "512GB", "1TB"),
    val colorPresets: List<String> = listOf("Natural Titanium", "Desert Titanium", "Black Titanium", "White Titanium", "Deep Purple", "Midnight", "Starlight", "Blue", "Space Gray"),
    val batteryPresets: List<String> = listOf("100% (Brand New)", "98%", "95%", "92%", "89%", "85%"),
    val boxConditionPresets: List<String> = listOf("সিল প্যাক (Sealed Box)", "বক্স সহ (Original Box)", "আইএমইআই ম্যাচিং বক্স", "বক্স ছাড়া (Device Only)", "চার্জার সহ"),
    val supplierPresets: List<String> = listOf("Dubai Stock", "USA LL/A", "Singapore ZP/A", "Japan J/A", "Local Dealer", "Customer Exchange"),
    val paymentMethodPresets: List<String> = listOf("ক্যাশ (Cash)", "বিকাশ (bKash)", "নগদ (Nagad)", "ব্যাংক কার্ড", "ক্যাশ + বিকাশ", "Bank Transfer"),
    val bankAccounts: List<String> = emptyList(),
    val bKashAccounts: List<String> = emptyList(),
    val nagadAccounts: List<String> = emptyList(),
    val customExpenseCategories: List<String> = emptyList()
) {
    val fullWarrantyText: String
        get() = "• $warrantyReplacement\n• $warrantyService\n• $warrantyExchangeDeduction"
}
