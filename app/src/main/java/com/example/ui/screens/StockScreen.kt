package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Product
import com.example.data.model.ProductStatus
import com.example.data.model.Sale
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.example.ui.theme.AppleBlue
import com.example.viewmodel.InventoryViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StockScreen(
    products: List<Product>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    selectedBrandFilter: String,
    onBrandFilterChange: (String) -> Unit,
    onAddProductClick: () -> Unit,
    onBulkAddClick: () -> Unit = {},
    onGitHubSyncClick: () -> Unit = {},
    lastSyncTime: Long = 0L,
    isSyncing: Boolean = false,
    hasGitHubConfigured: Boolean = false,
    onTriggerSyncNow: () -> Unit = {},
    onOpenScanner: () -> Unit,
    onSellProduct: (Product) -> Unit,
    onEditProduct: (Product) -> Unit,
    onDeleteProduct: (Product) -> Unit,
    onReturnProduct: (Product) -> Unit = {},
    onRestoreProduct: (Product) -> Unit = {},
    selectedStatusFilter: String = "IN_STOCK",
    onStatusFilterChange: (String) -> Unit = {},
    selectedStockGroup: String = "Model",
    selectedStockGroupValue: String? = null,
    allProductsForHistory: List<Product> = products,
    sales: List<Sale> = emptyList()
) {
    val strings = com.example.ui.LocalAppStrings.current
    val isEnglish = strings.tabDashboard == "Dashboard"
    val lang = if (isEnglish) "EN" else "BN"
    var showStockDatePicker by remember { mutableStateOf(false) }
    var selectedStockDate by remember { mutableStateOf<Long?>(null) }
    val stockDatePickerState = rememberDatePickerState(initialSelectedDateMillis = selectedStockDate)
    var showSortMenu by remember { mutableStateOf(false) }
    var selectedSortBy by remember { mutableStateOf("Date") }
    var sortDescending by remember { mutableStateOf(true) }
    val stockDateSummary = remember(selectedStockDate, allProductsForHistory, sales) {
        selectedStockDate?.let { selected ->
            val endCalendar = Calendar.getInstance().apply {
                timeInMillis = selected
                set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
            }
            val end = endCalendar.timeInMillis
            val existed = allProductsForHistory.filter { it.createdAt <= end }
            val soldIds = sales.filter { it.soldAt <= end }.map { it.productId }.toSet()
            val returnedIds = existed.filter { it.returnedAt != null && it.returnedAt!! <= end }.map { it.id }.toSet()
            val countAtDate = existed.count { it.id !in soldIds && it.id !in returnedIds }
            val laterAdded = allProductsForHistory.count { it.createdAt > end }
            Triple(countAtDate, laterAdded, SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(selected)))
        }
    }
    if (showStockDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showStockDatePicker = false },
            confirmButton = { TextButton(onClick = { selectedStockDate = stockDatePickerState.selectedDateMillis; showStockDatePicker = false }) { Text("ঠিক আছে") } },
            dismissButton = { TextButton(onClick = { showStockDatePicker = false }) { Text("বাতিল") } }
        ) { DatePicker(state = stockDatePickerState) }
    }

    val brands = listOf("ALL", "Apple", "Samsung", "Google", "Xiaomi", "OnePlus")
    val groupBy = selectedStockGroup
    val selectedGroupValue = selectedStockGroupValue
    val displayedProducts = remember(products, groupBy, selectedGroupValue) {
        val typeFiltered = when (groupBy) {
            "New" -> products.filter { it.productType.equals("New", ignoreCase = true) || it.productType.isBlank() }
            "Used" -> products.filter { it.productType.equals("Used", ignoreCase = true) }
            else -> products
        }
        if (selectedGroupValue == null) typeFiltered else typeFiltered.filter { product ->
            val value = when (groupBy) {
                "Model" -> product.model.ifBlank { "Unknown Model" }
                "Supplier" -> product.supplier.ifBlank { "Unknown Supplier" }
                "Company" -> product.company.ifBlank { "Unknown Company" }
                else -> selectedGroupValue
            }
            value.equals(selectedGroupValue, ignoreCase = true)
        }
    }
    val sortOptions = listOf("Date", "Supplier", "Model", "Company", "Purchase Price", "Selling Price", "IMEI")
    val productComparator = remember(selectedSortBy, sortDescending) {
        Comparator<Product> { first, second ->
            val result = when (selectedSortBy) {
                "Supplier" -> first.supplier.compareTo(second.supplier, ignoreCase = true)
                "Model" -> first.model.compareTo(second.model, ignoreCase = true)
                "Company" -> first.company.compareTo(second.company, ignoreCase = true)
                "Purchase Price" -> first.purchasePrice.compareTo(second.purchasePrice)
                "Selling Price" -> first.targetSalePrice.compareTo(second.targetSalePrice)
                "IMEI" -> first.imei.compareTo(second.imei, ignoreCase = true)
                else -> first.createdAt.compareTo(second.createdAt)
            }
            if (sortDescending) -result else result
        }
    }
    val sortedDisplayedProducts = remember(displayedProducts, selectedSortBy, sortDescending) {
        displayedProducts.sortedWith(productComparator)
    }
    val groupedProducts = remember(sortedDisplayedProducts, groupBy, selectedGroupValue, productComparator) {
        if (selectedGroupValue != null) {
            listOf(selectedGroupValue to sortedDisplayedProducts)
        } else {
            val groups = sortedDisplayedProducts.groupBy { product ->
                when (groupBy) {
                    "New" -> "New"
                    "Used" -> "Used"
                    "Model" -> product.model.ifBlank { "Unknown Model" }
                    "Supplier" -> product.supplier.ifBlank { "Unknown Supplier" }
                    "Company" -> product.company.ifBlank { "Unknown Company" }
                    else -> product.model.ifBlank { "Unknown Model" }
                }
            }
            groups.entries.sortedWith { first, second ->
                val firstProduct = first.value.minWithOrNull(productComparator)
                val secondProduct = second.value.minWithOrNull(productComparator)
                if (firstProduct == null || secondProduct == null) first.key.compareTo(second.key, ignoreCase = true)
                else productComparator.compare(firstProduct, secondProduct)
            }.map { it.key to it.value.sortedWith(productComparator) }
        }
    }
    val inStockCount = products.count { it.status == ProductStatus.IN_STOCK.name }
    val inStockValue = products.filter { it.status == ProductStatus.IN_STOCK.name }.sumOf { it.purchasePrice }

    Scaffold(
        floatingActionButton = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Bulk Stock FAB
                FloatingActionButton(
                    onClick = onBulkAddClick,
                    containerColor = Color(0xFF4F46E5),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("stock_fab_bulk_add_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Default.Layers, contentDescription = "Bulk Add", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isEnglish) "Bulk Add" else "বাল্ক স্টক যোগ", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                // Single Stock FAB
                FloatingActionButton(
                    onClick = onAddProductClick,
                    containerColor = AppleBlue,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("stock_fab_add_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Add", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.actionAddStock, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(10.dp))
                // Search & Scanner Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text(strings.searchPlaceholder, fontSize = 13.sp) },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.Search, contentDescription = "Search", tint = AppleBlue)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(imageVector = Icons.Default.Clear, contentDescription = "Clear")
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stock_search_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        )
                    )

                    IconButton(
                        onClick = onOpenScanner,
                        modifier = Modifier
                            .size(52.dp)
                            .background(AppleBlue.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                            .testTag("stock_scanner_icon_button")
                    ) {
                        Icon(imageVector = Icons.Default.QrCodeScanner, contentDescription = "Scan", tint = AppleBlue)
                    }
                }
            }

            // Quick Dual Add & Google Drive Sync Action Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onAddProductClick,
                        modifier = Modifier.weight(1f).height(44.dp).testTag("stock_add_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = AppleBlue),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isEnglish) "Add Single" else "স্টক যোগ", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onBulkAddClick,
                        modifier = Modifier.weight(1.2f).height(44.dp).testTag("stock_bulk_add_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isEnglish) "Bulk Add (Multiple)" else "বাল্ক স্টক যোগ", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Historical stock snapshot by selected date
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("তারিখ অনুযায়ী স্টক হিসাব", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(onClick = { showStockDatePicker = true }, modifier = Modifier.weight(1f)) {
                                Text(selectedStockDate?.let { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(it)) } ?: "তারিখ নির্বাচন করুন")
                            }
                            if (selectedStockDate != null) TextButton(onClick = { selectedStockDate = null }) { Text("রিসেট") }
                        }
                        stockDateSummary?.let { (count, added, dateLabel) ->
                            Text("$dateLabel তারিখে স্টকে ছিল: $count টি", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            Text("এর পর নতুন যোগ হয়েছে: $added টি", fontSize = 12.sp, color = AppleBlue)
                        } ?: Text("একটি তারিখ নির্বাচন করলে ওই দিনের স্টক ও পরবর্তী সংযোজন দেখা যাবে।", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // In-stock active badge
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF10B981).copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(Color(0xFF10B981), CircleShape)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isEnglish) "Available In-Stock Devices ($inStockCount)" else "দোকানের সক্রিয় স্টক পণ্য ($inStockCount টি)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF047857)
                            )
                        }
                        Text(
                            text = if (isEnglish) "Sold items go to Sales page" else "বিক্রি হলে অটো সেলস পেইজে যাবে",
                            fontSize = 11.sp,
                            color = Color(0xFF047857).copy(alpha = 0.8f)
                        )
                    }
                }
            }

            // Stock sorting controls
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        Button(
                            onClick = { showSortMenu = true },
                            colors = ButtonDefaults.buttonColors(containerColor = AppleBlue.copy(alpha = 0.12f), contentColor = AppleBlue),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(imageVector = Icons.Default.FilterList, contentDescription = "Sort By", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isEnglish) "Sort By: $selectedSortBy" else "সাজান: $selectedSortBy", fontSize = 12.sp)
                        }
                        DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            sortOptions.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option) },
                                    onClick = {
                                        selectedSortBy = option
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }
                    TextButton(onClick = { sortDescending = !sortDescending }) {
                        Text(if (sortDescending) {
                            if (isEnglish) "Descending ↓" else "অধঃক্রম ↓"
                        } else {
                            if (isEnglish) "Ascending ↑" else "ঊর্ধ্বক্রম ↑"
                        }, fontSize = 11.sp)
                    }
                }
            }

            // Status Filter Chips (স্টক vs রিটার্নড)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val statusOptions = listOf(
                        "IN_STOCK" to if (isEnglish) "In Stock" else "স্টকে সক্রিয়",
                        "RETURNED" to if (isEnglish) "Returned" else "রিটার্নড ডিভাইস",
                        "ALL" to if (isEnglish) "All" else "সকল পণ্য"
                    )
                    statusOptions.forEach { (key, label) ->
                        val isSelected = selectedStatusFilter == key
                        FilterChip(
                            selected = isSelected,
                            onClick = { onStatusFilterChange(key) },
                            label = { Text(label, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (key == "RETURNED") Color(0xFFD97706) else AppleBlue,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            // Brand Chips
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(brands) { brand ->
                        val isSelected = selectedBrandFilter == brand
                        val label = if (brand == "ALL") strings.allBrandsLabel else brand
                        FilterChip(
                            selected = isSelected,
                            onClick = { onBrandFilterChange(brand) },
                            label = { Text(label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            // Stock Summary Banner
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${strings.totalUnitsLabel} $inStockCount",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${strings.currentStockValueLabel} ${strings.currencySymbol} ${InventoryViewModel.formatAmount(inStockValue, lang)}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppleBlue
                        )
                    }
                }
            }

            // Selected group breadcrumb and return-to-groups action
            if (selectedGroupValue != null) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isEnglish) "‹ Back to ${groupBy}" else "‹ ${groupBy} তালিকায় ফিরে যান",
                            color = AppleBlue,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { /* use the side drawer to change the selected stock group */ }.padding(vertical = 8.dp)
                        )
                        Text(" / ${selectedGroupValue}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Empty state or Items
            if (groupedProducts.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Inventory,
                                contentDescription = "Empty",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = strings.noProducts,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = onAddProductClick,
                                colors = ButtonDefaults.buttonColors(containerColor = AppleBlue),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(strings.actionAddStock)
                            }
                        }
                    }
                }
            } else {
                items(groupedProducts, key = { it.first }) { (groupName, groupItems) ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (selectedGroupValue == null && groupBy in listOf("Model", "Supplier", "Company")) {
                                        Modifier.clickable { /* choose a group from the side menu */ }
                                    } else Modifier
                                ),
                            shape = RoundedCornerShape(10.dp),
                            color = AppleBlue.copy(alpha = 0.10f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(groupName, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AppleBlue)
                                Text(
                                    text = if (isEnglish) "${groupItems.size} items" else "${groupItems.size} টি পণ্য",
                                    fontSize = 11.sp,
                                    color = AppleBlue
                                )
                            }
                        }
                        groupItems.forEach { product ->
                            ProductItemCard(
                                product = product,
                                onSellClick = { onSellProduct(product) },
                                onEditClick = { onEditProduct(product) },
                                onDeleteClick = { onDeleteProduct(product) },
                                onReturnClick = { onReturnProduct(product) },
                                onRestoreClick = { onRestoreProduct(product) }
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(80.dp))
            }
        }
    }
}
