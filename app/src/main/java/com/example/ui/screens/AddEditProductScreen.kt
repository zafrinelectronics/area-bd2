package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Product
import com.example.data.model.ShopSettings
import com.example.ui.components.ScannerDialog
import com.example.ui.theme.AppleBlue
import com.example.viewmodel.InventoryViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditProductScreen(
    editingProduct: Product?,
    shopSettings: ShopSettings = ShopSettings(),
    onUpdateShopSettings: ((ShopSettings) -> Unit)? = null,
    onSave: (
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
        purchasePaymentStatus: String,
        purchasePaidAmount: Double,
        stockAddedAt: Long
    ) -> Unit,
    onSaveBatch: (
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
        purchasePaymentStatus: String,
        purchasePaidAmount: Double,
        stockAddedAt: Long
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    initialBatchMode: Boolean = false,
    onBack: () -> Unit
) {
    // Mode toggle: Single vs Batch (only when adding new, not editing)
    var isBatchMode by remember { mutableStateOf(initialBatchMode && editingProduct == null) }
    var showStockDatePicker by remember { mutableStateOf(false) }
    val stockDateState = rememberDatePickerState(initialSelectedDateMillis = editingProduct?.createdAt ?: System.currentTimeMillis())

    var productType by remember { mutableStateOf(editingProduct?.productType ?: "New") }

    // 1. কোম্পানি (Company)
    var company by remember { mutableStateOf(editingProduct?.company ?: (shopSettings.companyPresets.firstOrNull() ?: "Apple")) }
    // 2. মডেল (Model)
    var model by remember { mutableStateOf(editingProduct?.model ?: "") }
    // 3. ভ্যারিয়েন্ট (Variant)
    var variant by remember { mutableStateOf(editingProduct?.variant ?: (shopSettings.variantPresets.getOrNull(2) ?: "256GB")) }
    // 4. কালার (Color)
    var color by remember { mutableStateOf(editingProduct?.color ?: (shopSettings.colorPresets.firstOrNull() ?: "Natural Titanium")) }
    // 5. ব্যাটারি হেল্থ (Battery Health)
    var batteryHealth by remember { mutableStateOf(editingProduct?.batteryHealth ?: "100%") }
    // 6. বক্সের অবস্থা (Box Condition)
    var boxCondition by remember { mutableStateOf(editingProduct?.boxCondition ?: (shopSettings.boxConditionPresets.firstOrNull() ?: "সিল প্যাক (Sealed Box)")) }
    // 7. সাপ্লায়ার (Supplier)
    var supplier by remember { mutableStateOf(editingProduct?.supplier ?: (shopSettings.supplierPresets.firstOrNull() ?: "Dubai Stock")) }
    // 8. কেনা মূল্য (Purchase Price)
    var purchasePriceStr by remember { mutableStateOf(editingProduct?.purchasePrice?.let { if (it > 0) it.toLong().toString() else "" } ?: "") }
    // 9. প্রস্তাবিত বিক্রয় মূল্য (Target Sale Price)
    var targetSalePriceStr by remember { mutableStateOf(editingProduct?.targetSalePrice?.let { if (it > 0) it.toLong().toString() else "" } ?: "") }
    var purchasePaymentStatus by remember { mutableStateOf(editingProduct?.purchasePaymentStatus ?: "Paid") }
    var purchasePaidAmountStr by remember { mutableStateOf(editingProduct?.purchasePaidAmount?.let { it.toLong().toString() } ?: "") }
    // 10. আইএমইআই / বারকোড (IMEI / Barcode) for single item
    var imei by remember { mutableStateOf(editingProduct?.imei ?: "") }
    // Batch IMEIs list (defaults to 5 slots for typical 5-10 piece supplier purchases)
    var batchImeis by remember { mutableStateOf(listOf("", "", "", "", "")) }
    var scanningIndex by remember { mutableStateOf<Int?>(null) }
    var showBulkPasteDialog by remember { mutableStateOf(false) }
    var bulkPasteText by remember { mutableStateOf("") }

    // 11. নোট / ওয়ারেন্টি
    var notes by remember { mutableStateOf(editingProduct?.notes ?: "USA LL/A, 1 Year Service Warranty") }

    var isScannerOpen by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    // Preset options from customizable settings
    val companyPresets = shopSettings.companyPresets
    val modelPresets = shopSettings.modelPresets
    val variantPresets = shopSettings.variantPresets
    val colorPresets = shopSettings.colorPresets
    val batteryPresets = shopSettings.batteryPresets
    val boxConditionPresets = shopSettings.boxConditionPresets
    val supplierPresets = shopSettings.supplierPresets

    if (isScannerOpen) {
        ScannerDialog(
            onDismiss = {
                isScannerOpen = false
                scanningIndex = null
            },
            onBarcodeScanned = { scannedImei ->
                val idx = scanningIndex
                if (idx != null) {
                    val updated = batchImeis.toMutableList()
                    if (idx < updated.size) {
                        updated[idx] = scannedImei.filter { it.isDigit() }.take(15)
                    } else {
                        updated.add(scannedImei)
                    }
                    batchImeis = updated
                    scanningIndex = null
                } else {
                    imei = scannedImei.filter { it.isDigit() }.take(15)
                }
                isScannerOpen = false
            }
        )
    }

    val strings = com.example.ui.LocalAppStrings.current
    val isEnglish = strings.tabDashboard == "Dashboard"

    // Dialog for Bulk Pasting multiple IMEIs at once
    if (showBulkPasteDialog) {
        AlertDialog(
            onDismissRequest = { showBulkPasteDialog = false },
            title = {
                Text(
                    text = if (isEnglish) "Paste Multiple IMEIs" else "একসাথে একাধিক IMEI পেস্ট করুন",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isEnglish) "Paste IMEIs (one per line, comma or space separated):" else "প্রতি লাইনে একটি করে অথবা কমা দিয়ে একাধিক IMEI পেস্ট করুন (যেমন সাপ্লায়ার মেসেজ বা মেমো থেকে):",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = bulkPasteText,
                        onValueChange = { bulkPasteText = it },
                        placeholder = { Text("354891098234125\n354891098234126\n354891098234127...", fontSize = 12.sp) },
                        minLines = 5,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = bulkPasteText
                            .split("\n", ",", " ", "\t")
                            .map { it.trim().filter { ch -> ch.isDigit() }.take(15) }
                            .filter { it.isNotBlank() }
                        if (parsed.isNotEmpty()) {
                            batchImeis = parsed
                        }
                        showBulkPasteDialog = false
                        bulkPasteText = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppleBlue)
                ) {
                    Text(if (isEnglish) "Confirm Import" else "পেস্ট কনফার্ম করুন", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showBulkPasteDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    var quickAddCategory by remember { mutableStateOf<String?>(null) }
    var quickAddText by remember { mutableStateOf("") }

    if (quickAddCategory != null) {
        val catLabel = when (quickAddCategory) {
            "company" -> if (isEnglish) "New Company Brand" else "নতুন কোম্পানি (Company)"
            "variant" -> if (isEnglish) "New Storage Variant" else "নতুন স্টোরেজ ভ্যারিয়েন্ট (Variant)"
            "color" -> if (isEnglish) "New Color" else "নতুন কালার (Color)"
            "battery" -> if (isEnglish) "New Battery Preset" else "নতুন ব্যাটারি হেলথ প্রিসেট"
            "box" -> if (isEnglish) "New Box Condition" else "নতুন বক্সের অবস্থা"
            "supplier" -> if (isEnglish) "New Supplier / Source" else "নতুন সাপ্লায়ার / সোর্স"
            else -> ""
        }
        AlertDialog(
            onDismissRequest = { quickAddCategory = null; quickAddText = "" },
            title = { Text(catLabel, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isEnglish) "Enter name to add to dropdown buttons:" else "বাটন ও তালিকায় যুক্ত করার জন্য নাম লিখুন:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = quickAddText,
                        onValueChange = { quickAddText = it },
                        placeholder = { Text(if (isEnglish) "e.g. Lavender, Dubai Stock..." else "যেমন: নতুন নাম লিখুন...") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = quickAddText.trim()
                        if (trimmed.isNotBlank()) {
                            when (quickAddCategory) {
                                "company" -> {
                                    company = trimmed
                                    if (!companyPresets.contains(trimmed)) {
                                        onUpdateShopSettings?.invoke(shopSettings.copy(companyPresets = companyPresets + trimmed))
                                    }
                                }
                                "variant" -> {
                                    variant = trimmed
                                    if (!variantPresets.contains(trimmed)) {
                                        onUpdateShopSettings?.invoke(shopSettings.copy(variantPresets = variantPresets + trimmed))
                                    }
                                }
                                "color" -> {
                                    color = trimmed
                                    if (!colorPresets.contains(trimmed)) {
                                        onUpdateShopSettings?.invoke(shopSettings.copy(colorPresets = colorPresets + trimmed))
                                    }
                                }
                                "battery" -> {
                                    batteryHealth = trimmed
                                    if (!batteryPresets.contains(trimmed)) {
                                        onUpdateShopSettings?.invoke(shopSettings.copy(batteryPresets = batteryPresets + trimmed))
                                    }
                                }
                                "box" -> {
                                    boxCondition = trimmed
                                    if (!boxConditionPresets.contains(trimmed)) {
                                        onUpdateShopSettings?.invoke(shopSettings.copy(boxConditionPresets = boxConditionPresets + trimmed))
                                    }
                                }
                                "supplier" -> {
                                    supplier = trimmed
                                    if (!supplierPresets.contains(trimmed)) {
                                        onUpdateShopSettings?.invoke(shopSettings.copy(supplierPresets = supplierPresets + trimmed))
                                    }
                                }
                            }
                        }
                        quickAddCategory = null
                        quickAddText = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppleBlue)
                ) {
                    Text(if (isEnglish) "Add & Select" else "যোগ ও সিলেক্ট করুন", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { quickAddCategory = null; quickAddText = "" }) {
                    Text(if (isEnglish) "Cancel" else "বাতিল")
                }
            }
        )
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (editingProduct == null) {
                                if (isBatchMode) (if (isEnglish) "Add Batch Stock (Multiple)" else "একসাথে একাধিক স্টক এন্ট্রি") else strings.addProductTitle
                            } else strings.editProductTitle,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${strings.appTitle} • ${strings.productFormSubtitle}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("add_product_back_button")
                    ) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Entry Mode Selector (Single item vs Multiple Batch items)
            if (editingProduct == null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isEnglish) "Stock Entry Mode:" else "স্টক এন্ট্রি মোড (একক নাকি একসাথে একাধিক):",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { isBatchMode = false },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("mode_single_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (!isBatchMode) AppleBlue else MaterialTheme.colorScheme.surface,
                                        contentColor = if (!isBatchMode) Color.White else MaterialTheme.colorScheme.onSurface
                                    ),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = if (isEnglish) "Single Item (1 pc)" else "একক প্রোডাক্ট (১ পিস)",
                                        fontSize = 12.sp,
                                        fontWeight = if (!isBatchMode) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                                Button(
                                    onClick = { isBatchMode = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("mode_batch_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isBatchMode) AppleBlue else MaterialTheme.colorScheme.surface,
                                        contentColor = if (isBatchMode) Color.White else MaterialTheme.colorScheme.onSurface
                                    ),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Inventory2,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (isEnglish) "Batch Lot (5-10 pcs)" else "একসাথে একাধিক (৫-১০ পিস)",
                                            fontSize = 11.5.sp,
                                            fontWeight = if (isBatchMode) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Header instruction
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = AppleBlue.copy(alpha = 0.08f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(AppleBlue, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("1", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (isBatchMode) {
                                    if (isEnglish) "Batch Lot Specifications" else "সাপ্লায়ার লট ও পণ্যের সাধারণ তথ্য"
                                } else {
                                    if (isEnglish) "Fill Product Information" else "প্রোডাক্ট ইনফরমেশন পূরণ করুন"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = AppleBlue
                            )
                            Text(
                                text = if (isBatchMode) {
                                    if (isEnglish) "Enter common phone specs once, then add IMEIs below" else "একই মডেলের তথ্য একবার দিয়ে নিচে প্রতিটি ফোনের IMEI দিন"
                                } else {
                                    if (isEnglish) "Company > Model > Variant > Color > Battery > Box > Supplier > Price" else "কোম্পানি > মডেল > ভ্যারিয়েন্ট > কালার > ব্যাটারি > বক্স > সাপ্লায়ার > মূল্য"
                                },
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Product type selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (isEnglish) "Product Category" else "পণ্যের ধরন", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("New", "Used").forEach { type ->
                            FilterChip(
                                selected = productType == type,
                                onClick = { productType = type },
                                label = { Text(if (type == "New") (if (isEnglish) "New" else "নতুন") else (if (isEnglish) "Used" else "ব্যবহৃত")) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AppleBlue, selectedLabelColor = Color.White)
                            )
                        }
                    }
                }
            }

            // 1. কোম্পানি (Company)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isEnglish) "1. Company Brand *" else "১. কোম্পানি (Company) *",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        companyPresets.forEach { preset ->
                            FilterChip(
                                selected = company.equals(preset, ignoreCase = true),
                                onClick = { company = preset },
                                label = { Text(preset, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AppleBlue,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                        if (onUpdateShopSettings != null) {
                            FilterChip(
                                selected = false,
                                onClick = { quickAddCategory = "company"; quickAddText = "" },
                                label = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text(if (isEnglish) "New" else "নতুন", fontSize = 11.5.sp)
                                    }
                                },
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = company,
                        onValueChange = { company = it },
                        label = { Text(if (isEnglish) "Enter Company Name" else "কোম্পানির নাম লিখুন") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_company_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // 2. মডেল (Model)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isEnglish) "2. Model Name *" else "২. মডেল (Model) *",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (modelPresets.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            modelPresets.forEach { preset ->
                                FilterChip(
                                    selected = model.equals(preset, ignoreCase = true),
                                    onClick = { model = preset },
                                    label = { Text(preset, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AppleBlue,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        placeholder = { Text(if (isEnglish) "e.g. iPhone 15 Pro Max, iPhone 14 Pro, Galaxy S24..." else "যেমন: iPhone 15 Pro Max, iPhone 14 Pro, Galaxy S24...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_model_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // 3. ভ্যারিয়েন্ট (Variant)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isEnglish) "3. Storage Variant *" else "৩. ভ্যারিয়েন্ট (Variant) *",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        variantPresets.forEach { preset ->
                            FilterChip(
                                selected = variant == preset,
                                onClick = { variant = preset },
                                label = { Text(preset, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AppleBlue,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                        if (onUpdateShopSettings != null) {
                            FilterChip(
                                selected = false,
                                onClick = { quickAddCategory = "variant"; quickAddText = "" },
                                label = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text(if (isEnglish) "New" else "নতুন", fontSize = 11.5.sp)
                                    }
                                },
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = variant,
                        onValueChange = { variant = it },
                        label = { Text(if (isEnglish) "Storage Variant" else "স্টোরেজ ভ্যারিয়েন্ট") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_variant_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // 4. কালার (Color)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isEnglish) "4. Color *" else "৪. কালার (Color) *",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        colorPresets.forEach { preset ->
                            FilterChip(
                                selected = color == preset,
                                onClick = { color = preset },
                                label = { Text(preset, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AppleBlue,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                        if (onUpdateShopSettings != null) {
                            FilterChip(
                                selected = false,
                                onClick = { quickAddCategory = "color"; quickAddText = "" },
                                label = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text(if (isEnglish) "New" else "নতুন", fontSize = 11.5.sp)
                                    }
                                },
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = color,
                        onValueChange = { color = it },
                        label = { Text(if (isEnglish) "Device Color" else "ডিভাইসের রঙ") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_color_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // 5. ব্যাটারি হেল্থ (Battery Health)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isEnglish) "5. Battery Health *" else "৫. ব্যাটারি হেল্থ (Battery Health) *",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        batteryPresets.forEach { preset ->
                            FilterChip(
                                selected = batteryHealth == preset,
                                onClick = { batteryHealth = preset },
                                label = { Text(preset, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AppleBlue,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                        if (onUpdateShopSettings != null) {
                            FilterChip(
                                selected = false,
                                onClick = { quickAddCategory = "battery"; quickAddText = "" },
                                label = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text(if (isEnglish) "New" else "নতুন", fontSize = 11.5.sp)
                                    }
                                },
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = batteryHealth,
                        onValueChange = { batteryHealth = it },
                        placeholder = { Text(if (isEnglish) "e.g. 100%, 94%, Brand New..." else "যেমন: 100%, 94%, Brand New...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_battery_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // 6. বক্সের অবস্থা (Box Condition)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isEnglish) "6. Box Condition *" else "৬. বক্সের অবস্থা (Box Condition) *",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        boxConditionPresets.forEach { preset ->
                            FilterChip(
                                selected = boxCondition == preset,
                                onClick = { boxCondition = preset },
                                label = { Text(preset, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AppleBlue,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                        if (onUpdateShopSettings != null) {
                            FilterChip(
                                selected = false,
                                onClick = { quickAddCategory = "box"; quickAddText = "" },
                                label = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text(if (isEnglish) "New" else "নতুন", fontSize = 11.5.sp)
                                    }
                                },
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = boxCondition,
                        onValueChange = { boxCondition = it },
                        label = { Text(if (isEnglish) "Box Condition" else "বক্সের ধরণ") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_box_condition_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // 7. সাপ্লায়ার (Supplier)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isEnglish) "7. Supplier / Source *" else "৭. সাপ্লায়ার (Supplier) *",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        supplierPresets.forEach { preset ->
                            FilterChip(
                                selected = supplier == preset,
                                onClick = { supplier = preset },
                                label = { Text(preset, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AppleBlue,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                        if (onUpdateShopSettings != null) {
                            FilterChip(
                                selected = false,
                                onClick = { quickAddCategory = "supplier"; quickAddText = "" },
                                label = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text(if (isEnglish) "New" else "নতুন", fontSize = 11.5.sp)
                                    }
                                },
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = supplier,
                        onValueChange = { supplier = it },
                        label = { Text(if (isEnglish) "Supplier Name or Source" else "সাপ্লায়ারের নাম বা সোর্স") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_supplier_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // 8. কেনা মূল্য & 9. প্রস্তাবিত বিক্রয় মূল্য (Prices)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = if (isBatchMode) {
                                if (isEnglish) "8 & 9. Per-Piece Pricing" else "৮ ও ৯. প্রতি পিসের মূল্য (Per-Piece Pricing)"
                            } else {
                                if (isEnglish) "8 & 9. Pricing Details" else "৮ ও ৯. মূল্য সংক্রান্ত তথ্য (Pricing)"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = purchasePriceStr,
                                onValueChange = { purchasePriceStr = it },
                                label = {
                                    Text(
                                        if (isBatchMode) {
                                            if (isEnglish) "Per Piece Cost (৳) *" else "প্রতি পিস কেনা (৳) *"
                                        } else {
                                            if (isEnglish) "Purchase Cost (৳) *" else "কেনা মূল্য (৳) *"
                                        }
                                    )
                                },
                                placeholder = { Text(if (isEnglish) "e.g., 125000" else "যেমন: 125000") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("product_purchase_price_input"),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )

                            OutlinedTextField(
                                value = targetSalePriceStr,
                                onValueChange = { targetSalePriceStr = it },
                                label = {
                                    Text(
                                        if (isBatchMode) {
                                            if (isEnglish) "Per Piece Target (৳) *" else "প্রতি পিস টার্গেট (৳) *"
                                        } else {
                                            if (isEnglish) "Target Price (৳) *" else "টার্গেট মূল্য (৳) *"
                                        }
                                    )
                                },
                                placeholder = { Text(if (isEnglish) "e.g., 135000" else "যেমন: 135000") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("product_target_price_input"),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                        }

                        val cost = purchasePriceStr.toDoubleOrNull() ?: 0.0
                        val target = targetSalePriceStr.toDoubleOrNull() ?: 0.0
                        if (target > 0 && cost > 0) {
                            val estimatedProfit = target - cost
                            Text(
                                text = if (isEnglish) {
                                    "Est. profit per piece: ৳ ${InventoryViewModel.formatBdt(estimatedProfit)} (${String.format("%.1f", (estimatedProfit / target) * 100)}%)"
                                } else {
                                    "প্রতি পিসে সম্ভাব্য লাভ: ৳ ${InventoryViewModel.formatBdt(estimatedProfit)} (${String.format("%.1f", (estimatedProfit / target) * 100)}%)"
                                },
                                color = if (estimatedProfit >= 0) Color(0xFF10B981) else Color.Red,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // Supplier bill payment status for this stock purchase
            if (editingProduct == null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (isEnglish) "Supplier Bill Payment" else "সাপ্লায়ার বিলের পেমেন্ট", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Paid", "Unpaid", "Cash Due").forEach { status ->
                                FilterChip(selected = purchasePaymentStatus == status, onClick = {
                                    purchasePaymentStatus = status
                                    if (status == "Paid") purchasePaidAmountStr = purchasePriceStr
                                    if (status == "Unpaid") purchasePaidAmountStr = "0"
                                }, label = { Text(if (isEnglish) status else when(status) { "Paid" -> "পরিশোধিত"; "Unpaid" -> "বাকি"; else -> "আংশিক / Cash Due" }) })
                            }
                        }
                        if (purchasePaymentStatus == "Cash Due") {
                            OutlinedTextField(
                                value = purchasePaidAmountStr,
                                onValueChange = { purchasePaidAmountStr = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = { Text(if (isEnglish) "Amount Paid Now (৳ per item)" else "এখন পরিশোধ (প্রতি পিসে ৳)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth(), singleLine = true
                            )
                        }
                        val paidNow = when (purchasePaymentStatus) { "Paid" -> (purchasePriceStr.toDoubleOrNull() ?: 0.0); "Unpaid" -> 0.0; else -> purchasePaidAmountStr.toDoubleOrNull() ?: 0.0 }
                        Text(if (isEnglish) "Supplier due per item: ৳ ${((purchasePriceStr.toDoubleOrNull() ?: 0.0) - paidNow).coerceAtLeast(0.0)}" else "প্রতি পিস সাপ্লায়ারের বাকি: ৳ ${((purchasePriceStr.toDoubleOrNull() ?: 0.0) - paidNow).coerceAtLeast(0.0)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                }
            }

            // 10. আইএমইআই / বারকোড সেকশন: SINGLE MODE vs BATCH MODE
            if (!isBatchMode) {
                // SINGLE PRODUCT IMEI
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isEnglish) "10. IMEI / Barcode *" else "১০. আইএমইআই / বারকোড স্ক্যানার (IMEI / Barcode) *",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = imei,
                                onValueChange = { imei = it.filter { ch -> ch.isDigit() }.take(15) },
                                placeholder = { Text(if (isEnglish) "Enter or scan 15-digit IMEI" else "15 ডিজিট আইএমইআই লিখুন বা স্ক্যান করুন") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("product_imei_input"),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )

                            Button(
                                onClick = {
                                    scanningIndex = null
                                    isScannerOpen = true
                                },
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("open_scanner_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = AppleBlue),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(imageVector = Icons.Default.QrCodeScanner, contentDescription = "Scan")
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isEnglish) "Scan" else "স্ক্যান", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                // BATCH MODE: Multiple IMEIs for 5 to 10+ devices
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (isEnglish) {
                                        "10. Lot Device IMEI List (${batchImeis.size} pcs) *"
                                    } else {
                                        "১০. লট প্রোডাক্টসমূহের IMEI তালিকা (${batchImeis.size} পিস) *"
                                    },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (isEnglish) {
                                        "Enter or scan IMEI for each unit in this lot"
                                    } else {
                                        "একসাথে কেনা প্রতিটি ডিভাইসের IMEI লিখুন বা ক্যামেরা দিয়ে স্ক্যান করুন"
                                    },
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Quick Action Buttons Row
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { batchImeis = batchImeis + "" },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isEnglish) "+ 1 Piece" else "+ ১ পিস যোগ", fontSize = 11.sp)
                            }
                            OutlinedButton(
                                onClick = { batchImeis = batchImeis + listOf("", "", "", "", "") },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isEnglish) "+ 5 Pieces" else "+ ৫ পিস যোগ", fontSize = 11.sp)
                            }
                            OutlinedButton(
                                onClick = { showBulkPasteDialog = true },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(imageVector = Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isEnglish) "Bulk Paste" else "বাল্ক পেস্ট", fontSize = 11.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    batchImeis = batchImeis.map {
                                        if (it.isBlank()) "35" + (1000000000000L..9999999999999L).random().toString() else it
                                    }
                                },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isEnglish) "Auto Serial" else "অটো সিরিয়াল", fontSize = 11.sp)
                            }
                        }

                        // List of Device IMEI Rows
                        batchImeis.forEachIndexed { index, currentImei ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = AppleBlue.copy(alpha = 0.15f),
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "#${index + 1}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = AppleBlue
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = currentImei,
                                    onValueChange = { newVal ->
                                        val updated = batchImeis.toMutableList()
                                        updated[index] = newVal.filter { ch -> ch.isDigit() }.take(15)
                                        batchImeis = updated
                                    },
                                    placeholder = {
                                        Text(
                                            if (isEnglish) "Device #${index + 1} IMEI" else "ডিভাইস #${index + 1} এর IMEI",
                                            fontSize = 12.sp
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("batch_imei_input_$index"),
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp)
                                )

                                IconButton(
                                    onClick = {
                                        scanningIndex = index
                                        isScannerOpen = true
                                    },
                                    modifier = Modifier
                                        .size(42.dp)
                                        .background(AppleBlue, RoundedCornerShape(10.dp))
                                        .testTag("scan_batch_imei_$index")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.QrCodeScanner,
                                        contentDescription = "Scan",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                if (batchImeis.size > 1) {
                                    IconButton(
                                        onClick = {
                                            val updated = batchImeis.toMutableList()
                                            updated.removeAt(index)
                                            batchImeis = updated
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove",
                                            tint = Color.Red.copy(alpha = 0.7f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Batch Summary Calculation Box
                        val validCount = batchImeis.count { it.isNotBlank() }
                        val unitCost = purchasePriceStr.toDoubleOrNull() ?: 0.0
                        val unitTarget = targetSalePriceStr.toDoubleOrNull() ?: 0.0
                        val totalBatchCost = unitCost * validCount
                        val totalBatchTarget = unitTarget * validCount
                        val totalBatchProfit = totalBatchTarget - totalBatchCost

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = AppleBlue.copy(alpha = 0.08f)),
                            border = CardDefaults.outlinedCardBorder()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (isEnglish) "Ready Devices:" else "মোট রেডি ডিভাইস:",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (isEnglish) "$validCount pcs" else "$validCount পিস",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AppleBlue
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (isEnglish) "Total Cost to Supplier:" else "সাপ্লায়ারকে মোট প্রদেয় ক্রয় মূল্য:",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "৳ ${InventoryViewModel.formatBdt(totalBatchCost)}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (isEnglish) "Est. Total Sale Target:" else "সম্ভাব্য মোট বিক্রয় মূল্য:",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "৳ ${InventoryViewModel.formatBdt(totalBatchTarget)}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (isEnglish) "Total Est. Lot Profit:" else "লটে মোট সম্ভাব্য লাভ:",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF047857)
                                    )
                                    Text(
                                        text = "+ ৳ ${InventoryViewModel.formatBdt(totalBatchProfit)}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF047857)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 11. ওয়ারেন্টি ও নোট
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isEnglish) "11. Warranty & Special Notes" else "১১. ওয়ারেন্টি ও বিশেষ নোট (Warranty & Notes)",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        placeholder = {
                            Text(
                                if (isEnglish) "e.g., USA LL/A, 10 Days Replacement, 1 Year Service Warranty..."
                                else "যেমন: USA LL/A, 10 Days Replacement, 1 Year Service..."
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_notes_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // Stock entry date selector
            item {
                OutlinedButton(
                    onClick = { showStockDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Stock date: ${java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date(stockDateState.selectedDateMillis ?: System.currentTimeMillis()))}")
                }
                if (showStockDatePicker) {
                    DatePickerDialog(
                        onDismissRequest = { showStockDatePicker = false },
                        confirmButton = { TextButton(onClick = { showStockDatePicker = false }) { Text("OK") } },
                        dismissButton = { TextButton(onClick = { showStockDatePicker = false }) { Text("Cancel") } }
                    ) { DatePicker(state = stockDateState) }
                }
            }

            // Validation error message if any
            validationError?.let { err ->
                item {
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Save / Update Button
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        val cost = purchasePriceStr.toDoubleOrNull()
                        val target = targetSalePriceStr.toDoubleOrNull()
                        if (company.isBlank() || model.isBlank()) {
                            validationError = if (isEnglish) "Please enter company name and model." else "অনুগ্রহ করে কোম্পানির নাম ও মডেল উল্লেখ করুন।"
                            return@Button
                        }
                        if (cost == null || cost <= 0) {
                            validationError = if (isEnglish) "Please enter a valid purchase/cost price." else "অনুগ্রহ করে সঠিক কেনা মূল্য উল্লেখ করুন।"
                            return@Button
                        }
                        if (target == null || target <= 0) {
                            validationError = if (isEnglish) "Please enter a valid target sale price." else "অনুগ্রহ করে সঠিক বিক্রয় মূল্য উল্লেখ করুন।"
                            return@Button
                        }

                        if (!isBatchMode) {
                            if (imei.isNotBlank() && (imei.length != 15 || !imei.all { it.isDigit() })) {
                                validationError = if (isEnglish) "IMEI must contain exactly 15 digits." else "IMEI অবশ্যই ঠিক ১৫ ডিজিটের হতে হবে।"
                                return@Button
                            }
                            // Single item save: if IMEI is blank, auto-generate a valid 15-digit serial
                            val finalImei = imei.trim().ifBlank {
                                "35" + (1000000000000L..9999999999999L).random().toString()
                            }
                            validationError = null
                            onSave(
                                company,
                                model,
                                variant,
                                color,
                                batteryHealth,
                                boxCondition,
                                supplier,
                                cost,
                                target,
                                finalImei,
                                notes,
                                productType,
                                purchasePaymentStatus,
                                when (purchasePaymentStatus) { "Paid" -> cost; "Unpaid" -> 0.0; else -> (purchasePaidAmountStr.toDoubleOrNull() ?: 0.0).coerceIn(0.0, cost) },
                                stockDateState.selectedDateMillis ?: System.currentTimeMillis()
                            )
                        } else {
                            // Batch multiple items save: fill blank IMEIs with auto-generated serials
                            if (batchImeis.any { it.isNotBlank() && (it.length != 15 || !it.all { ch -> ch.isDigit() }) }) {
                                validationError = if (isEnglish) "Every IMEI must contain exactly 15 digits." else "প্রতিটি IMEI অবশ্যই ঠিক ১৫ ডিজিটের হতে হবে।"
                                return@Button
                            }
                            val validImeis = batchImeis.map {
                                it.trim().ifBlank { "35" + (1000000000000L..9999999999999L).random().toString() }
                            }.ifEmpty {
                                listOf("35" + (1000000000000L..9999999999999L).random().toString())
                            }
                            validationError = null
                            onSaveBatch(
                                company,
                                model,
                                variant,
                                color,
                                batteryHealth,
                                boxCondition,
                                supplier,
                                cost,
                                target,
                                validImeis,
                                notes,
                                productType,
                                purchasePaymentStatus,
                                when (purchasePaymentStatus) { "Paid" -> cost; "Unpaid" -> 0.0; else -> (purchasePaidAmountStr.toDoubleOrNull() ?: 0.0).coerceIn(0.0, cost) },
                                stockDateState.selectedDateMillis ?: System.currentTimeMillis()
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_product_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = AppleBlue),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(imageVector = Icons.Default.Check, contentDescription = "Save")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (editingProduct == null) {
                            if (isBatchMode) {
                                val validCount = batchImeis.count { it.isNotBlank() }
                                if (isEnglish) "Save $validCount Products to Stock" else "একসাথে $validCount টি প্রোডাক্ট স্টকে সেভ করুন"
                            } else {
                                strings.btnSaveProduct
                            }
                        } else {
                            if (isEnglish) "Update Product" else "তথ্য আপডেট করুন"
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(100.dp))
            }
        }
    }
}
