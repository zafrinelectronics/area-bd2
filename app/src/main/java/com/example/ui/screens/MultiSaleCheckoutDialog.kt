package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.Product
import com.example.data.model.ShopSettings
import com.example.ui.theme.AppleBlue
import com.example.viewmodel.InventoryViewModel

private fun saleTimestampForSelectedDate(selectedDateMillis: Long?): Long {
    if (selectedDateMillis == null) return System.currentTimeMillis()
    val selectedUtcDate = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = selectedDateMillis
    }
    val currentLocalTime = java.util.Calendar.getInstance()
    return java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.YEAR, selectedUtcDate.get(java.util.Calendar.YEAR))
        set(java.util.Calendar.MONTH, selectedUtcDate.get(java.util.Calendar.MONTH))
        set(java.util.Calendar.DAY_OF_MONTH, selectedUtcDate.get(java.util.Calendar.DAY_OF_MONTH))
        set(java.util.Calendar.HOUR_OF_DAY, currentLocalTime.get(java.util.Calendar.HOUR_OF_DAY))
        set(java.util.Calendar.MINUTE, currentLocalTime.get(java.util.Calendar.MINUTE))
        set(java.util.Calendar.SECOND, currentLocalTime.get(java.util.Calendar.SECOND))
        set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MultiSaleCheckoutDialog(
    initialProduct: Product,
    availableProducts: List<Product>,
    shopSettings: ShopSettings,
    onDismiss: () -> Unit,
    onConfirmSale: (
        products: List<Product>, prices: Map<Long, Double>,
        customerName: String, customerPhone: String, customerAddress: String,
        paidAmount: Double, paymentMethod: String, warranty: String, remarks: String,
        paymentBreakdown: String, soldAt: Long
    ) -> Unit
) {
    var selected by remember { mutableStateOf(listOf(initialProduct)) }
    var prices by remember { mutableStateOf(mapOf(initialProduct.id to initialProduct.targetSalePrice.toString())) }
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var customerAddress by remember { mutableStateOf("") }
    var warranty by remember { mutableStateOf(shopSettings.fullWarrantyText) }
    var remarks by remember { mutableStateOf("") }
    var selectedMethods by remember { mutableStateOf(setOf("Cash")) }
    var amounts by remember { mutableStateOf(mapOf("Cash" to initialProduct.targetSalePrice.toString())) }
    var accountSelections by remember { mutableStateOf(mapOf(
        "Bank Transfer" to shopSettings.bankAccounts.firstOrNull().orEmpty(),
        "bKash" to shopSettings.bKashAccounts.firstOrNull().orEmpty(),
        "Nagad" to shopSettings.nagadAccounts.firstOrNull().orEmpty()
    )) }
    var expanded by remember { mutableStateOf(false) }
    var imeiSearch by remember { mutableStateOf("") }
    var showSaleDatePicker by remember { mutableStateOf(false) }
    val saleDateState = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
    var error by remember { mutableStateOf<String?>(null) }

    val total = selected.sumOf { prices[it.id]?.toDoubleOrNull() ?: 0.0 }
    val paid = selectedMethods.sumOf { amounts[it]?.toDoubleOrNull() ?: 0.0 }
    val due = (total - paid).coerceAtLeast(0.0)
    val profit = selected.sumOf { (prices[it.id]?.toDoubleOrNull() ?: 0.0) - it.purchasePrice }
    val methods = listOf("Cash", "bKash", "Nagad", "Bank Transfer", "Other")

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.96f).imePadding().padding(vertical = 12.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("New Sale", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text("One invoice • Multiple products", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
                }

                Text("Products (${selected.size})", fontWeight = FontWeight.Bold)
                selected.forEach { product ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${product.company} ${product.model}", fontWeight = FontWeight.SemiBold)
                                    Text("IMEI: ${product.imei}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("${product.variant} • ${product.color}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (selected.size > 1) IconButton(onClick = {
                                    selected = selected.filterNot { it.id == product.id }
                                    prices = prices - product.id
                                }) { Icon(Icons.Default.Delete, contentDescription = "Remove item", tint = MaterialTheme.colorScheme.error) }
                            }
                            OutlinedTextField(
                                value = prices[product.id].orEmpty(),
                                onValueChange = { prices = prices + (product.id to it) },
                                label = { Text("Sale price (৳)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true, modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                OutlinedTextField(imeiSearch, { imeiSearch = it.filter(Char::isDigit).take(15); expanded = true }, label = { Text("Search by IMEI") }, placeholder = { Text("Enter IMEI to find an in-stock phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = "Add another in-stock product",
                        onValueChange = {}, readOnly = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        availableProducts.filter { p -> selected.none { it.id == p.id } && (imeiSearch.isBlank() || p.imei.contains(imeiSearch)) }.forEach { product ->
                            DropdownMenuItem(
                                text = { Text("${product.company} ${product.model} • ${product.imei}") },
                                onClick = {
                                    selected = selected + product
                                    prices = prices + (product.id to product.targetSalePrice.toString())
                                    expanded = false
                                    imeiSearch = ""
                                }
                            )
                        }
                    }
                }

                OutlinedButton(onClick = { showSaleDatePicker = true }, modifier = Modifier.fillMaxWidth()) { Text("Sale date: ${java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date(saleDateState.selectedDateMillis?.let { selectedDate ->
                                        val utc = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = selectedDate }
                                        val now = java.util.Calendar.getInstance()
                                        java.util.Calendar.getInstance().apply {
                                            set(java.util.Calendar.YEAR, utc.get(java.util.Calendar.YEAR))
                                            set(java.util.Calendar.MONTH, utc.get(java.util.Calendar.MONTH))
                                            set(java.util.Calendar.DAY_OF_MONTH, utc.get(java.util.Calendar.DAY_OF_MONTH))
                                            set(java.util.Calendar.HOUR_OF_DAY, now.get(java.util.Calendar.HOUR_OF_DAY))
                                            set(java.util.Calendar.MINUTE, now.get(java.util.Calendar.MINUTE))
                                            set(java.util.Calendar.SECOND, now.get(java.util.Calendar.SECOND))
                                            set(java.util.Calendar.MILLISECOND, 0)
                                        }.timeInMillis
                                    } ?: System.currentTimeMillis()))}") }
                if (showSaleDatePicker) DatePickerDialog(onDismissRequest = { showSaleDatePicker = false }, confirmButton = { TextButton(onClick = { showSaleDatePicker = false }) { Text("OK") } }, dismissButton = { TextButton(onClick = { showSaleDatePicker = false }) { Text("Cancel") } }) { DatePicker(state = saleDateState) }
                HorizontalDivider()
                Text("Customer details", fontWeight = FontWeight.Bold)
                OutlinedTextField(customerName, { customerName = it }, label = { Text("Customer name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(customerPhone, { customerPhone = it }, label = { Text("Phone number") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(customerAddress, { customerAddress = it }, label = { Text("Address / ID (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Invoice total: ৳ ${InventoryViewModel.formatBdt(total)}", fontWeight = FontWeight.Bold)
                        Text("Paid: ৳ ${InventoryViewModel.formatBdt(paid)}")
                        Text("Due: ৳ ${InventoryViewModel.formatBdt(due)}", color = if (due > 0) Color(0xFFB45309) else Color(0xFF047857), fontWeight = FontWeight.Bold)
                        Text("Estimated profit: ৳ ${InventoryViewModel.formatBdt(profit)}", color = Color(0xFF047857))
                    }
                }

                Text("Payment methods", fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    methods.forEach { method ->
                        FilterChip(
                            selected = method in selectedMethods,
                            onClick = {
                                selectedMethods = if (method in selectedMethods) {
                                    if (selectedMethods.size > 1) selectedMethods - method else selectedMethods
                                } else selectedMethods + method
                                if (method !in amounts) amounts = amounts + (method to "")
                            },
                            label = { Text(method) }
                        )
                    }
                }
                selectedMethods.sorted().forEach { method ->
                    OutlinedTextField(
                        value = amounts[method].orEmpty(),
                        onValueChange = { amounts = amounts + (method to it) },
                        label = { Text("$method amount (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
                selectedMethods.filter { it in listOf("Bank Transfer", "bKash", "Nagad") }.forEach { method ->
                    if ((amounts[method]?.toDoubleOrNull() ?: 0.0) > 0.0) {
                        val savedAccounts = when (method) {
                            "Bank Transfer" -> shopSettings.bankAccounts
                            "bKash" -> shopSettings.bKashAccounts
                            else -> shopSettings.nagadAccounts
                        }
                        Text("$method account", fontWeight = FontWeight.Medium)
                        if (savedAccounts.isEmpty()) Text("Add a $method account in Accounts first.", color = MaterialTheme.colorScheme.error)
                        else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            savedAccounts.forEach { account ->
                                FilterChip(selected = accountSelections[method] == account, onClick = { accountSelections = accountSelections + (method to account) }, label = { Text(account) })
                            }
                        }
                    }
                }
                OutlinedTextField(warranty, { warranty = it }, label = { Text("Warranty information") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(remarks, { remarks = it }, label = { Text("Notes (optional)") }, modifier = Modifier.fillMaxWidth())

                error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                Button(
                    onClick = {
                        val finalPrices = selected.associate { it.id to (prices[it.id]?.toDoubleOrNull() ?: 0.0) }
                        when {
                            selected.isEmpty() -> error = "Select at least one product."
                            finalPrices.values.any { it <= 0.0 } -> error = "Enter a valid sale price for every product."
                            paid < 0.0 || paid > total -> error = "Paid amount cannot exceed the invoice total."
                            selectedMethods.any { method -> method in listOf("Bank Transfer", "bKash", "Nagad") && (amounts[method]?.toDoubleOrNull() ?: 0.0) > 0.0 && accountSelections[method].isNullOrBlank() } -> error = "Select the account for each selected payment method."
                            else -> {
                                val breakdown = org.json.JSONArray().apply {
                                    selectedMethods.sorted().forEach { method ->
                                        val amount = amounts[method]?.toDoubleOrNull() ?: 0.0
                                        if (amount > 0) put(org.json.JSONObject().apply {
                                            put("method", method); put("amount", amount)
                                            put("account", accountSelections[method].orEmpty())
                                        })
                                    }
                                }.toString()
                                if (kotlin.math.abs((selectedMethods.sumOf { amounts[it]?.toDoubleOrNull() ?: 0.0 }) - paid) > 0.001) {
                                    error = "Check payment amounts."
                                } else {
                                    error = null
                                    onConfirmSale(selected, finalPrices, customerName.ifBlank { "Walk-in Customer" }, customerPhone.ifBlank { "N/A" }, customerAddress, paid, selectedMethods.sorted().joinToString(" + "), warranty, remarks, breakdown, saleTimestampForSelectedDate(saleDateState.selectedDateMillis))
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("confirm_multi_sale_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = AppleBlue),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.PointOfSale, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Complete Sale", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
