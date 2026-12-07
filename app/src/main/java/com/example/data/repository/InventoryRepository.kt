package com.example.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.data.db.AppDatabase
import com.example.data.db.EmployeeDao
import com.example.data.db.ExpenseDao
import com.example.data.db.ProductDao
import com.example.data.db.SaleDao
import com.example.data.model.Employee
import com.example.data.model.Expense
import com.example.data.model.Product
import com.example.data.model.ProductStatus
import com.example.data.model.SalaryPayment
import com.example.data.model.Sale
import com.example.data.model.TransactionType
import com.example.data.db.UserDao
import com.example.data.model.AppUser
import kotlinx.coroutines.flow.Flow

class InventoryRepository(
    private val context: Context,
    private val productDao: ProductDao,
    private val saleDao: SaleDao,
    private val expenseDao: ExpenseDao,
    private val employeeDao: EmployeeDao,
    private val userDao: UserDao,
    private val database: AppDatabase
) {
    private val prefs = context.getSharedPreferences("apple_area_bd_prefs", Context.MODE_PRIVATE)

    // Flow streams
    val allProducts: Flow<List<Product>> = productDao.getAllProducts()
    val inStockProducts: Flow<List<Product>> = productDao.getInStockProducts()
    val returnedProducts: Flow<List<Product>> = productDao.getReturnedProducts()
    val allSales: Flow<List<Sale>> = saleDao.getAllSales()
    val allExpenses: Flow<List<Expense>> = expenseDao.getAllExpenses()
    val allEmployees: Flow<List<Employee>> = employeeDao.getAllEmployees()
    val activeEmployees: Flow<List<Employee>> = employeeDao.getActiveEmployees()
    val allSalaryPayments: Flow<List<SalaryPayment>> = employeeDao.getAllSalaryPayments()
    val allUsers: Flow<List<AppUser>> = userDao.getAllUsers()

    // Product methods
    suspend fun addProduct(product: Product): Long = productDao.insertProduct(product)
    suspend fun addProducts(products: List<Product>) = productDao.insertAll(products)
    suspend fun updateProduct(product: Product) = productDao.updateProduct(product)
    suspend fun deleteProduct(product: Product) = productDao.deleteProduct(product)
    suspend fun getProductById(id: Long): Product? = productDao.getProductById(id)
    suspend fun getProductByImei(imei: String): Product? = productDao.getProductByImei(imei)
    suspend fun getInStockProductByImei(imei: String): Product? = productDao.getInStockProductByImei(imei)

    /**
     * Returns a product from stock with reason and records refund from supplier if any.
     */
    suspend fun returnProduct(
        productId: Long,
        reason: String,
        refundAmount: Double = 0.0,
        notes: String = ""
    ) {
        val product = productDao.getProductById(productId) ?: return
        val updatedProduct = product.copy(
            status = ProductStatus.RETURNED.name,
            returnReason = reason,
            returnedAt = System.currentTimeMillis(),
            returnRefundAmount = refundAmount,
            returnNotes = notes
        )
        productDao.updateProduct(updatedProduct)

        // If refund amount is received from supplier, record as Income
        if (refundAmount > 0.0) {
            val income = Expense(
                type = TransactionType.INCOME.name,
                category = "সাপ্লায়ার রিটার্ন রিফান্ড",
                amount = refundAmount,
                note = "রিটার্ন: ${product.model} (${product.imei}) - $reason",
                dateMillis = System.currentTimeMillis(),
                paymentMethod = "Cash",
                referenceId = "RETURN_$productId"
            )
            expenseDao.insertExpense(income)
        }
    }

    // User Authentication & Management methods
    suspend fun authenticate(username: String, password: String): AppUser? {
        return userDao.authenticate(username.trim(), password.trim())
    }

    suspend fun getUserByUsername(username: String): AppUser? {
        return userDao.getUserByUsername(username.trim())
    }

    suspend fun addUser(user: AppUser): Long {
        return userDao.insertUser(user)
    }

    suspend fun updateUser(user: AppUser) {
        userDao.updateUser(user)
    }

    suspend fun deleteUser(user: AppUser) {
        userDao.deleteUser(user)
    }

    suspend fun replaceCloudStaffUsers(users: List<AppUser>) {
        userDao.deleteNonAdminUsers()
        if (users.isNotEmpty()) {
            userDao.insertAll(users.map { it.copy(id = 0L, password = "") })
        }
    }

    suspend fun clearLegacyStaffUsers() {
        userDao.deleteNonAdminUsers()
    }

    suspend fun seedAdminUserIfEmpty() {
        val existingAdmin = userDao.getPrimaryAdmin()
        if (existingAdmin != null) {
            // Keep the oldest Admin record (the original owner account) and remove
            // any duplicate default Admin that may have been seeded after a rename.
            userDao.deleteOtherAdmins(existingAdmin.id)
        } else {
            val adminUser = AppUser(
                username = "CONOCK",
                password = "1219",
                fullName = "CONOCK (Admin)",
                role = "ADMIN",
                phone = "01930833375",
                isActive = true,
                canAddStock = true,
                canEditStock = true,
                canDeleteStock = true,
                canSellProduct = true,
                canEditSale = true,
                canDeleteSale = true,
                canManageExpenses = true,
                canManageEmployees = true,
                canViewReports = true,
                canAccessSettings = true
            )
            userDao.insertUser(adminUser)
        }
    }

    suspend fun setUserActiveStatus(userId: Long, isActive: Boolean) {
        userDao.setUserActiveStatus(userId, isActive)
    }

    /**
     * Completes a sale transaction: marks product as SOLD and inserts the Sale record.
     */
    suspend fun recordSale(
        product: Product,
        customerName: String,
        customerPhone: String,
        customerAddress: String,
        salePrice: Double,
        paidAmount: Double,
        paymentMethod: String,
        warrantyInfo: String,
        remarks: String = "",
        paymentBreakdown: String = ""
    ): Long {
        val invoiceNumber = "AABD-" + (System.currentTimeMillis() % 1000000).toString()
        val dueAmount = (salePrice - paidAmount).coerceAtLeast(0.0)
        
        // Update product status to SOLD
        productDao.updateProductStatus(product.id, ProductStatus.SOLD.name)

        val sale = Sale(
            productId = product.id,
            invoiceNumber = invoiceNumber,
            productDetails = "${product.company} ${product.model} (${product.variant}, ${product.color})",
            imei = product.imei,
            batteryHealth = product.batteryHealth,
            boxCondition = product.boxCondition,
            customerName = customerName,
            customerPhone = customerPhone,
            customerAddress = customerAddress,
            costPrice = product.purchasePrice,
            salePrice = salePrice,
            paidAmount = paidAmount,
            dueAmount = dueAmount,
            paymentMethod = paymentMethod,
            paymentBreakdown = paymentBreakdown,
            warrantyInfo = warrantyInfo,
            soldAt = System.currentTimeMillis(),
            remarks = remarks
        )
        val saleId = saleDao.insertSale(sale)
        val allocations = try {
            val json = org.json.JSONArray(paymentBreakdown)
            (0 until json.length()).mapNotNull { index ->
                val item = json.optJSONObject(index) ?: return@mapNotNull null
                val amount = item.optDouble("amount", 0.0)
                if (amount <= 0.0) null else Triple(item.optString("method", paymentMethod), amount, item.optString("account", ""))
            }
        } catch (_: Exception) { emptyList() }
        val finalAllocations = allocations.ifEmpty { if (paidAmount > 0.0) listOf(Triple(paymentMethod, paidAmount, "")) else emptyList() }
        finalAllocations.forEachIndexed { index, allocation ->
            val (method, amount, account) = allocation
            val ledgerMethod = if (account.isBlank()) method else "$method • $account"
            expenseDao.insertExpense(Expense(
                type = TransactionType.INCOME.name,
                category = "বিক্রয় পেমেন্ট",
                amount = amount,
                note = "বিক্রয়: ${product.model} (${product.imei}) / $invoiceNumber",
                dateMillis = sale.soldAt,
                paymentMethod = ledgerMethod,
                referenceId = "SALE_${saleId}_$index"
            ))
        }
        return saleId
    }

    /**
     * Records every device in one invoice. Payment channels are split across item rows
     * so invoice totals reconcile and the cashbook receives each collected amount once.
     */
    suspend fun recordSales(
        products: List<Product>,
        customerName: String,
        customerPhone: String,
        customerAddress: String,
        salePrices: Map<Long, Double>,
        paidAmount: Double,
        paymentMethod: String,
        warrantyInfo: String,
        remarks: String = "",
        paymentBreakdown: String = "",
        soldAt: Long = System.currentTimeMillis()
    ): List<Sale> {
        require(products.isNotEmpty()) { "At least one product is required." }
        require(products.map { it.id }.distinct().size == products.size) { "Duplicate products are not allowed." }
        val ordered = products.map { product ->
            val price = salePrices[product.id] ?: error("Missing sale price for ${product.imei}")
            require(price > 0.0) { "Sale price must be greater than zero." }
            product to price
        }
        val total = ordered.sumOf { it.second }
        require(paidAmount >= 0.0 && paidAmount <= total) { "Paid amount is outside the invoice total." }

        val parsedChannels = try {
            val json = org.json.JSONArray(paymentBreakdown)
            (0 until json.length()).mapNotNull { index ->
                val item = json.optJSONObject(index) ?: return@mapNotNull null
                val amount = item.optDouble("amount", 0.0)
                if (amount <= 0.0) null else Triple(
                    item.optString("method", paymentMethod),
                    amount,
                    item.optString("account", "")
                )
            }
        } catch (_: Exception) { emptyList() }
        val channels = parsedChannels.ifEmpty {
            if (paidAmount > 0.0) listOf(Triple(paymentMethod, paidAmount, "")) else emptyList()
        }
        val channelTotal = channels.sumOf { it.second }
        require(kotlin.math.abs(channelTotal - paidAmount) < 0.01 || channels.isEmpty()) {
            "Payment breakdown must equal the paid amount."
        }

        val invoiceNumber = "AABD-${System.currentTimeMillis()}-${java.util.UUID.randomUUID().toString().take(6).uppercase()}"
        val itemPaid = DoubleArray(ordered.size)
        val itemChannels = Array(ordered.size) { mutableListOf<Triple<String, Double, String>>() }

        var itemIndex = 0
        var itemRemaining = ordered.first().second
        channels.forEach { channel ->
            var channelRemaining = channel.second
            while (channelRemaining > 0.000001 && itemIndex < ordered.size) {
                val allocated = minOf(channelRemaining, itemRemaining)
                itemPaid[itemIndex] += allocated
                itemChannels[itemIndex].add(Triple(channel.first, allocated, channel.third))
                channelRemaining -= allocated
                itemRemaining -= allocated
                if (itemRemaining <= 0.000001 && itemIndex < ordered.lastIndex) {
                    itemIndex++
                    itemRemaining = ordered[itemIndex].second
                }
            }
        }

        return database.withTransaction {
            ordered.mapIndexed { index, (product, price) ->
                val current = productDao.getProductById(product.id)
                    ?: error("A selected product is no longer available.")
                require(current.status == ProductStatus.IN_STOCK.name) {
                    "Product ${product.imei} is no longer in stock."
                }
                productDao.updateProductStatus(product.id, ProductStatus.SOLD.name)
                val rowChannels = itemChannels[index]
                val rowBreakdown = org.json.JSONArray().apply {
                    rowChannels.forEach { (method, amount, account) ->
                        put(org.json.JSONObject().apply {
                            put("method", method)
                            put("amount", amount)
                            put("account", account)
                        })
                    }
                }.toString()
                val rowMethod = rowChannels.map { it.first }.distinct().joinToString(" + ").ifBlank { paymentMethod }
                val row = Sale(
                    productId = product.id,
                    invoiceNumber = invoiceNumber,
                    productDetails = "${product.company} ${product.model} (${product.variant}, ${product.color})",
                    imei = product.imei,
                    batteryHealth = product.batteryHealth,
                    boxCondition = product.boxCondition,
                    customerName = customerName,
                    customerPhone = customerPhone,
                    customerAddress = customerAddress,
                    costPrice = product.purchasePrice,
                    salePrice = price,
                    paidAmount = itemPaid[index],
                    dueAmount = (price - itemPaid[index]).coerceAtLeast(0.0),
                    paymentMethod = rowMethod,
                    paymentBreakdown = rowBreakdown,
                    warrantyInfo = warrantyInfo,
                    soldAt = soldAt,
                    remarks = remarks
                )
                val id = saleDao.insertSale(row)
                row.copy(id = id).also { inserted ->
                    rowChannels.forEachIndexed { allocationIndex, allocation ->
                        val (method, amount, account) = allocation
                        val ledgerMethod = if (account.isBlank()) method else "$method • $account"
                        expenseDao.insertExpense(Expense(
                            type = TransactionType.INCOME.name,
                            category = "বিক্রয় পেমেন্ট",
                            amount = amount,
                            note = "বিক্রয়: ${product.model} (${product.imei}) / $invoiceNumber",
                            dateMillis = soldAt,
                            paymentMethod = ledgerMethod,
                            referenceId = "SALE_${id}_$allocationIndex"
                        ))
                    }
                }
            }
        }
    }

    suspend fun getSalesForInvoice(invoiceNumber: String): List<Sale> =
        saleDao.getSalesByInvoiceNumber(invoiceNumber)

    suspend fun updateInvoiceDuePayment(invoiceNumber: String, additionalPayment: Double, paymentMethod: String, bankAccount: String = "") {
        require(additionalPayment > 0.0) { "Payment must be greater than zero." }
        database.withTransaction {
            val rows = saleDao.getSalesByInvoiceNumber(invoiceNumber)
            val outstanding = rows.sumOf { it.dueAmount }
            require(rows.isNotEmpty() && additionalPayment <= outstanding + 0.001) {
                "Payment exceeds the invoice due balance."
            }
            var remaining = additionalPayment
            val paidAt = System.currentTimeMillis()
            rows.forEach { row ->
                if (remaining > 0.000001 && row.dueAmount > 0.0) {
                    val allocation = minOf(remaining, row.dueAmount)
                    saleDao.updateDuePayment(
                        row.id,
                        row.paidAmount + allocation,
                        (row.dueAmount - allocation).coerceAtLeast(0.0)
                    )
                    expenseDao.insertExpense(Expense(
                        type = TransactionType.INCOME.name,
                        category = "বকেয়া বিক্রয় আদায়",
                        amount = allocation,
                        note = "Due payment: ${row.productDetails} / $invoiceNumber",
                        dateMillis = paidAt,
                        paymentMethod = if (bankAccount.isBlank()) paymentMethod else "$paymentMethod • $bankAccount",
                        referenceId = "SALE_${row.id}_DUE_${paidAt}"
                    ))
                    remaining -= allocation
                }
            }
        }
    }

    suspend fun updateDuePayment(saleId: Long, newPaidAmount: Double, newDueAmount: Double) {
        saleDao.updateDuePayment(saleId, newPaidAmount, newDueAmount)
    }

    suspend fun updateSale(sale: Sale) {
        saleDao.updateSale(sale)
    }

    suspend fun deleteSale(sale: Sale, restoreStock: Boolean = true) {
        deleteInvoice(sale.invoiceNumber, restoreStock)
    }

    suspend fun deleteInvoice(invoiceNumber: String, restoreStock: Boolean = true) {
        database.withTransaction {
            val rows = saleDao.getSalesByInvoiceNumber(invoiceNumber)
            rows.forEach { row ->
                saleDao.deleteSale(row)
                expenseDao.deleteExpensesByReferencePrefix("SALE_${row.id}_")
                if (restoreStock) {
                    productDao.updateProductStatus(row.productId, ProductStatus.IN_STOCK.name)
                }
            }
        }
    }

    // Expense & Income methods
    suspend fun addExpense(expense: Expense): Long = expenseDao.insertExpense(expense)
    suspend fun updateExpense(expense: Expense) = expenseDao.updateExpense(expense)
    suspend fun deleteExpense(expense: Expense) = expenseDao.deleteExpense(expense)
    suspend fun deleteExpenseById(id: Long) = expenseDao.deleteExpenseById(id)

    // Employee & Salary methods
    suspend fun addEmployee(employee: Employee): Long = employeeDao.insertEmployee(employee)
    suspend fun updateEmployee(employee: Employee) = employeeDao.updateEmployee(employee)
    suspend fun deleteEmployee(employee: Employee) = employeeDao.deleteEmployee(employee)
    suspend fun deleteEmployeeById(id: Long) = employeeDao.deleteEmployeeById(id)

    suspend fun recordSalaryPayment(
        payment: SalaryPayment,
        recordAsShopExpense: Boolean = true
    ): Long {
        val paymentId = employeeDao.insertSalaryPayment(payment)
        if (recordAsShopExpense) {
            val expense = Expense(
                type = TransactionType.EXPENSE.name,
                category = "কর্মচারীর বেতন",
                amount = payment.amountPaid,
                note = "বেতন: ${payment.employeeName} (${payment.monthYear}) - ${payment.paymentType}",
                dateMillis = payment.paymentDateMillis,
                paymentMethod = payment.paymentMethod,
                referenceId = "SALARY_$paymentId"
            )
            expenseDao.insertExpense(expense)
        }
        return paymentId
    }

    suspend fun deleteSalaryPayment(payment: SalaryPayment) {
        employeeDao.deleteSalaryPayment(payment)
        // Also remove matching expense if auto-recorded
        expenseDao.deleteExpenseByReferenceId("SALARY_${payment.id}")
    }

    /**
     * Seeds initial realistic mock inventory, expenses, and staff for APPLE AREA BD
     */
    suspend fun seedInitialDataIfEmpty(force: Boolean = false) {
        val hasSeeded = prefs.getBoolean("has_seeded_initial_data_v2", false)
        if (!hasSeeded || force) {
            val currentCount = productDao.getProductCount()
            if (currentCount == 0 || force) {
                val sampleProducts = listOf(
                    Product(
                        company = "Apple",
                        model = "iPhone 15 Pro Max",
                        variant = "256GB",
                        color = "Natural Titanium",
                        batteryHealth = "100%",
                        boxCondition = "সিল প্যাক (Sealed Box)",
                        supplier = "Dubai Stock",
                        purchasePrice = 138000.0,
                        targetSalePrice = 148000.0,
                        imei = "354891098234125",
                        notes = "USA LL/A, 1 Year International Warranty",
                        status = ProductStatus.IN_STOCK.name
                    ),
                    Product(
                        company = "Apple",
                        model = "iPhone 15",
                        variant = "128GB",
                        color = "Blue",
                        batteryHealth = "98%",
                        boxCondition = "আইএমইআই ম্যাচিং বক্স (Matching Box)",
                        supplier = "Singapore ZP/A",
                        purchasePrice = 78000.0,
                        targetSalePrice = 85000.0,
                        imei = "359871023456789",
                        notes = "Very fresh, 10 days replacement",
                        status = ProductStatus.IN_STOCK.name
                    ),
                    Product(
                        company = "Apple",
                        model = "iPhone 14 Pro",
                        variant = "128GB",
                        color = "Deep Purple",
                        batteryHealth = "89%",
                        boxCondition = "বক্স সহ (With Original Box)",
                        supplier = "Local Exchange",
                        purchasePrice = 88000.0,
                        targetSalePrice = 96000.0,
                        imei = "351234567890123",
                        notes = "No scratches, full body lamination",
                        status = ProductStatus.IN_STOCK.name
                    ),
                    Product(
                        company = "Apple",
                        model = "iPhone 13",
                        variant = "128GB",
                        color = "Midnight Black",
                        batteryHealth = "86%",
                        boxCondition = "বক্স ছাড়া (Device Only)",
                        supplier = "Dhaka Wholesaler",
                        purchasePrice = 54000.0,
                        targetSalePrice = 61000.0,
                        imei = "356789012345678",
                        notes = "Only original charger included",
                        status = ProductStatus.IN_STOCK.name
                    ),
                    Product(
                        company = "Samsung",
                        model = "Galaxy S24 Ultra",
                        variant = "512GB",
                        color = "Titanium Black",
                        batteryHealth = "100%",
                        boxCondition = "সিল প্যাক (Sealed Box)",
                        supplier = "Dubai Stock",
                        purchasePrice = 125000.0,
                        targetSalePrice = 135000.0,
                        imei = "359012345678901",
                        notes = "Snapdragon Edition, Official BTRC Approved",
                        status = ProductStatus.IN_STOCK.name
                    ),
                    Product(
                        company = "Google",
                        model = "Pixel 8 Pro",
                        variant = "128GB",
                        color = "Obsidian",
                        batteryHealth = "95%",
                        boxCondition = "বক্স সহ (With Original Box)",
                        supplier = "USA LL/A",
                        purchasePrice = 72000.0,
                        targetSalePrice = 79000.0,
                        imei = "353456789012345",
                        notes = "Mint condition, eSIM active",
                        status = ProductStatus.IN_STOCK.name
                    )
                )
                productDao.insertAll(sampleProducts)

                // Seed sample sale
                val soldItem = Product(
                    company = "Apple",
                    model = "iPhone 14 Pro Max",
                    variant = "256GB",
                    color = "Space Black",
                    batteryHealth = "91%",
                    boxCondition = "বক্স সহ (With Box)",
                    supplier = "Dubai Stock",
                    purchasePrice = 105000.0,
                    targetSalePrice = 117000.0,
                    imei = "357890123456780",
                    notes = "Sold with silicone case",
                    status = ProductStatus.SOLD.name
                )
                val soldItemId = productDao.insertProduct(soldItem)
                val sampleSale = Sale(
                    productId = soldItemId,
                    invoiceNumber = "AABD-100234",
                    productDetails = "Apple iPhone 14 Pro Max (256GB, Space Black)",
                    imei = "357890123456780",
                    batteryHealth = "91%",
                    boxCondition = "বক্স সহ (With Box)",
                    customerName = "তানভীর আহমেদ (Tanvir Ahmed)",
                    customerPhone = "01711223344",
                    customerAddress = "ধানমন্ডি, ঢাকা",
                    costPrice = 105000.0,
                    salePrice = 116000.0,
                    paidAmount = 110000.0,
                    dueAmount = 6000.0,
                    paymentMethod = "ক্যাশ + বিকাশ",
                    warrantyInfo = "১০ দিনের রিপ্লেসমেন্ট এবং ১ বছর ফ্রি সার্ভিস ওয়ারেন্টি",
                    soldAt = System.currentTimeMillis() - 86400000L * 2,
                    remarks = "বাকি ৬,০০০ টাকা আগামী মাসের ১ তারিখে দেবে।"
                )
                saleDao.insertSale(sampleSale)

                // Seed sample employees
                val emp1 = Employee(
                    name = "মোঃ আরিফুল ইসলাম (Arif)",
                    designation = "ম্যানেজার (Store Manager)",
                    phone = "01758596640",
                    monthlySalary = 28000.0,
                    joiningDateMillis = System.currentTimeMillis() - 86400000L * 180,
                    isActive = true,
                    address = "পান্থপথ, ঢাকা",
                    notes = "ক্যাশ ও ইনভেন্টরি তদারকি"
                )
                val emp2 = Employee(
                    name = "তানজিল আহমেদ (Tanjil)",
                    designation = "সিনিয়র সেলস এক্সিকিউটিভ",
                    phone = "01930833375",
                    monthlySalary = 20000.0,
                    joiningDateMillis = System.currentTimeMillis() - 86400000L * 90,
                    isActive = true,
                    address = "ফার্মগেট, ঢাকা",
                    notes = "কাস্টমার ডিলিং এবং ডিভাইস চেক"
                )
                val emp3 = Employee(
                    name = "সাকিবুল হাসান (Sakib)",
                    designation = "হার্ডওয়্যার ও টেকনিশিয়ান",
                    phone = "01812345678",
                    monthlySalary = 22000.0,
                    joiningDateMillis = System.currentTimeMillis() - 86400000L * 60,
                    isActive = true,
                    address = "মিরপুর, ঢাকা",
                    notes = "স্ক্রিন, ব্যাটারি ও সার্ভিসিং"
                )
                val emp1Id = employeeDao.insertEmployee(emp1)
                val emp2Id = employeeDao.insertEmployee(emp2)
                val emp3Id = employeeDao.insertEmployee(emp3)

                // Seed sample salary payment
                val salary1 = SalaryPayment(
                    employeeId = emp1Id,
                    employeeName = emp1.name,
                    monthYear = "অক্টোবর ২০২৬",
                    amountPaid = 28000.0,
                    paymentDateMillis = System.currentTimeMillis() - 86400000L * 3,
                    paymentMethod = "ব্যাংক ট্রান্সফার",
                    paymentType = "FULL",
                    note = "অক্টোবর মাসের পূর্ণ বেতন পরিশোধিত"
                )
                val salary2 = SalaryPayment(
                    employeeId = emp2Id,
                    employeeName = emp2.name,
                    monthYear = "অক্টোবর ২০২৬",
                    amountPaid = 15000.0,
                    paymentDateMillis = System.currentTimeMillis() - 86400000L * 2,
                    paymentMethod = "ক্যাশ",
                    paymentType = "PARTIAL",
                    note = "অক্টোবর মাসের আংশিক বেতন (বাকি ৫,০০০)"
                )
                val sal1Id = employeeDao.insertSalaryPayment(salary1)
                val sal2Id = employeeDao.insertSalaryPayment(salary2)

                // Seed sample expenses
                val sampleExpenses = listOf(
                    Expense(
                        type = TransactionType.EXPENSE.name,
                        category = "দোকান ভাড়া",
                        amount = 35000.0,
                        note = "বসুন্ধরা সিটি শপ নং ১০০ এর চলতি মাসের ভাড়া",
                        dateMillis = System.currentTimeMillis() - 86400000L * 5,
                        paymentMethod = "ব্যাংক চেক"
                    ),
                    Expense(
                        type = TransactionType.EXPENSE.name,
                        category = "বিদ্যুৎ ও ইউটিলিটি",
                        amount = 4500.0,
                        note = "দোকানের বিদ্যুৎ বিল পরিশোধ",
                        dateMillis = System.currentTimeMillis() - 86400000L * 4,
                        paymentMethod = "বিকাশ"
                    ),
                    Expense(
                        type = TransactionType.EXPENSE.name,
                        category = "নাস্তা ও আপ্যায়ন",
                        amount = 650.0,
                        note = "কাস্টমার এবং স্টাফদের দুপুরের নাস্তা ও চা",
                        dateMillis = System.currentTimeMillis() - 86400000L * 1,
                        paymentMethod = "Cash"
                    ),
                    Expense(
                        type = TransactionType.EXPENSE.name,
                        category = "ওয়াইফাই ও ইন্টারনেট",
                        amount = 1200.0,
                        note = "দোকানের হাইস্পিড ব্রডব্যান্ড বিল",
                        dateMillis = System.currentTimeMillis() - 86400000L * 6,
                        paymentMethod = "বিকাশ"
                    ),
                    Expense(
                        type = TransactionType.EXPENSE.name,
                        category = "কর্মচারীর বেতন",
                        amount = 28000.0,
                        note = "বেতন: ${emp1.name} (অক্টোবর ২০২৬) - FULL",
                        dateMillis = System.currentTimeMillis() - 86400000L * 3,
                        paymentMethod = "ব্যাংক ট্রান্সফার",
                        referenceId = "SALARY_$sal1Id"
                    ),
                    Expense(
                        type = TransactionType.EXPENSE.name,
                        category = "কর্মচারীর বেতন",
                        amount = 15000.0,
                        note = "বেতন: ${emp2.name} (অক্টোবর ২০২৬) - PARTIAL",
                        dateMillis = System.currentTimeMillis() - 86400000L * 2,
                        paymentMethod = "ক্যাশ",
                        referenceId = "SALARY_$sal2Id"
                    ),
                    Expense(
                        type = TransactionType.INCOME.name,
                        category = "সার্ভিসিং বিল",
                        amount = 3500.0,
                        note = "iPhone 13 ব্যাটারি পরিবর্তন সার্ভিস চার্জ",
                        dateMillis = System.currentTimeMillis() - 86400000L * 1,
                        paymentMethod = "Cash"
                    )
                )
                expenseDao.insertAll(sampleExpenses)
            }
            prefs.edit().putBoolean("has_seeded_initial_data_v2", true).apply()
        }
    }

    suspend fun clearAllData() {
        productDao.deleteAllProducts()
        saleDao.deleteAllSales()
        expenseDao.deleteAllExpenses()
        employeeDao.deleteAllEmployees()
        employeeDao.deleteAllSalaryPayments()
        // Do not delete admin user so user can still log in
        seedAdminUserIfEmpty()
        prefs.edit().putBoolean("has_seeded_initial_data_v2", true).apply()
    }

    suspend fun seedDemoData() {
        seedAdminUserIfEmpty()
        seedInitialDataIfEmpty(force = true)
    }

    suspend fun getAllProductsSync(): List<Product> = productDao.getAllProductsSync()
    suspend fun getAllSalesSync(): List<Sale> = saleDao.getAllSalesSync()
    suspend fun getAllExpensesSync(): List<Expense> = expenseDao.getAllExpensesSync()
    suspend fun getAllEmployeesSync(): List<Employee> = employeeDao.getAllEmployeesSync()
    suspend fun getAllSalaryPaymentsSync(): List<SalaryPayment> = employeeDao.getAllSalaryPaymentsSync()
    suspend fun getAllUsersSync(): List<AppUser> = userDao.getAllUsersSync()

    suspend fun restoreDatabase(
        products: List<Product>,
        sales: List<Sale>,
        expenses: List<Expense>,
        employees: List<Employee>,
        salaryPayments: List<SalaryPayment>,
        users: List<AppUser> = emptyList()
    ) {
        val localProducts = productDao.getAllProductsSync()
        if (localProducts.isEmpty()) {
            // Fresh local database, insert all remote
            if (products.isNotEmpty()) productDao.insertAll(products)
        } else {
            // Smart Merge Products by IMEI / ID
            val localImeiMap = localProducts.filter { it.imei.isNotBlank() }.associateBy { it.imei }.toMutableMap()
            val localIdMap = localProducts.associateBy { it.id }.toMutableMap()

            for (remoteProd in products) {
                val matched = if (remoteProd.imei.isNotBlank()) localImeiMap[remoteProd.imei] else localIdMap[remoteProd.id]
                if (matched != null) {
                    // Conflict resolution:
                    // If either is SOLD, the device is definitely SOLD!
                    val resolvedStatus = if (matched.status == ProductStatus.SOLD.name || remoteProd.status == ProductStatus.SOLD.name) {
                        ProductStatus.SOLD.name
                    } else if (matched.status == ProductStatus.RETURNED.name || remoteProd.status == ProductStatus.RETURNED.name) {
                        ProductStatus.RETURNED.name
                    } else {
                        ProductStatus.IN_STOCK.name
                    }
                    val updated = matched.copy(
                        status = resolvedStatus,
                        company = remoteProd.company.ifBlank { matched.company },
                        model = remoteProd.model.ifBlank { matched.model },
                        variant = remoteProd.variant.ifBlank { matched.variant },
                        color = remoteProd.color.ifBlank { matched.color },
                        purchasePrice = if (remoteProd.purchasePrice > 0) remoteProd.purchasePrice else matched.purchasePrice,
                        targetSalePrice = if (remoteProd.targetSalePrice > 0) remoteProd.targetSalePrice else matched.targetSalePrice,
                        notes = remoteProd.notes.ifBlank { matched.notes }
                    )
                    productDao.updateProduct(updated)
                } else {
                    // New product from remote device: insert it!
                    productDao.insertProduct(remoteProd.copy(id = 0L))
                }
            }
        }

        // Remap product references by IMEI because Room IDs can differ by device.
        val mergedProducts = productDao.getAllProductsSync()
        val productIdByImei = mergedProducts.filter { it.imei.isNotBlank() }.associate { it.imei to it.id }

        // Smart Merge Sales by invoiceNumber, preserving local product references.
        val localSales = saleDao.getAllSalesSync()
        val localInvoiceSet = localSales.map { it.invoiceNumber }.toSet()
        sales.filter { it.invoiceNumber !in localInvoiceSet }.forEach { remoteSale ->
            val localProductId = productIdByImei[remoteSale.imei] ?: remoteSale.productId
            saleDao.insertSale(remoteSale.copy(id = 0L, productId = localProductId))
        }

        // Smart Merge Expenses without replacing existing local rows.
        if (expenses.isNotEmpty()) {
            val localExpenses = expenseDao.getAllExpensesSync()
            val localKeys = localExpenses.map { "${it.dateMillis}_${it.amount}_${it.category}_${it.note}" }.toSet()
            val expensesToInsert = expenses.filter {
                "${it.dateMillis}_${it.amount}_${it.category}_${it.note}" !in localKeys
            }
            if (expensesToInsert.isNotEmpty()) {
                expenseDao.insertAll(expensesToInsert.map { it.copy(id = 0L) })
            }
        }

        // Merge employees and retain a mapping from remote IDs to this device's Room IDs.
        val localEmps = employeeDao.getAllEmployeesSync()
        val employeeIdMap = mutableMapOf<Long, Long>()
        for (remoteEmployee in employees) {
            val matched = localEmps.firstOrNull {
                (remoteEmployee.phone.isNotBlank() && it.phone == remoteEmployee.phone) ||
                    it.name.trim().equals(remoteEmployee.name.trim(), ignoreCase = true)
            }
            val localId = matched?.id ?: employeeDao.insertEmployee(remoteEmployee.copy(id = 0L))
            employeeIdMap[remoteEmployee.id] = localId
        }

        // Salary payments are merged by their business details, not device-local IDs.
        val localSalaryPayments = employeeDao.getAllSalaryPaymentsSync()
        val localSalaryKeys = localSalaryPayments.map {
            "${it.employeeName}|${it.monthYear}|${it.paymentDateMillis}|${it.amountPaid}|${it.paymentType}"
        }.toSet()
        salaryPayments.filter {
            "${it.employeeName}|${it.monthYear}|${it.paymentDateMillis}|${it.amountPaid}|${it.paymentType}" !in localSalaryKeys
        }.forEach { remotePayment ->
            val mappedEmployeeId = employeeIdMap[remotePayment.employeeId]
                ?: localEmps.firstOrNull { it.name.equals(remotePayment.employeeName, ignoreCase = true) }?.id
                ?: remotePayment.employeeId
            employeeDao.insertSalaryPayment(remotePayment.copy(id = 0L, employeeId = mappedEmployeeId))
        }

        // Staff accounts are now Firebase Authentication accounts. Never restore
        // legacy local staff usernames or passwords from backup files.

        seedAdminUserIfEmpty()
        prefs.edit().putBoolean("has_seeded_initial_data_v2", true).apply()
    }
}
