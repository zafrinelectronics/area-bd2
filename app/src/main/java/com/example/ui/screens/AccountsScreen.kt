package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.ShopSettings
import com.example.data.model.Expense
import com.example.data.model.TransactionType
import com.example.ui.theme.AppleBlue

private data class TrackedAccount(val title: String, val method: String, val entry: String = "", val savedValue: String? = null) {
    val ledgerKey: String get() = if (entry.isBlank()) method else "$method • $entry"
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun AccountsScreen(
    settings: ShopSettings,
    expenses: List<Expense> = emptyList(),
    onSave: (ShopSettings) -> Unit,
    onWithdraw: (paymentMethod: String, amount: Double, note: String) -> Unit = { _, _, _ -> },
    onRenameAccount: (oldPaymentMethod: String, newPaymentMethod: String) -> Unit = { _, _ -> }
) {
    var accountType by remember { mutableStateOf("Bank Transfer") }
    var institution by remember { mutableStateOf("") }
    var accountName by remember { mutableStateOf("") }
    var accountNumber by remember { mutableStateOf("") }
    var withdrawTarget by remember { mutableStateOf<TrackedAccount?>(null) }
    var withdrawAmount by remember { mutableStateOf("") }
    var withdrawNote by remember { mutableStateOf("") }
    var withdrawError by remember { mutableStateOf<String?>(null) }
    var accountAction by remember { mutableStateOf<TrackedAccount?>(null) }
    var editingAccount by remember { mutableStateOf<TrackedAccount?>(null) }
    var deletingAccount by remember { mutableStateOf<TrackedAccount?>(null) }
    var editInstitution by remember { mutableStateOf("") }
    var editAccountName by remember { mutableStateOf("") }
    var editAccountNumber by remember { mutableStateOf("") }
    var accountEditError by remember { mutableStateOf<String?>(null) }

    val tracked = buildList {
        add(TrackedAccount("Cash", "Cash"))
        add(TrackedAccount("Other", "Other"))
        settings.bankAccounts.forEach { add(TrackedAccount(it, "Bank Transfer", it, it)) }
        settings.bKashAccounts.forEach { add(TrackedAccount("bKash • $it", "bKash", it, it)) }
        settings.nagadAccounts.forEach { add(TrackedAccount("Nagad • $it", "Nagad", it, it)) }
        if (settings.bKashAccounts.isEmpty() && expenses.any { it.paymentMethod == "bKash" }) add(TrackedAccount("bKash (unassigned)", "bKash"))
        if (settings.nagadAccounts.isEmpty() && expenses.any { it.paymentMethod == "Nagad" }) add(TrackedAccount("Nagad (unassigned)", "Nagad"))
    }.distinctBy { it.ledgerKey }

    fun balanceFor(account: TrackedAccount): Double = expenses
        .filter { it.paymentMethod == account.ledgerKey }
        .sumOf { if (it.type == TransactionType.INCOME.name || it.type == TransactionType.LOAN_RECEIVED.name) it.amount else -it.amount }

    Scaffold(topBar = { TopAppBar(title = { Text("Accounts", fontWeight = FontWeight.Bold) }) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row {
                            Icon(Icons.Default.AccountBalance, contentDescription = null, tint = AppleBlue)
                            Text("  Add Account", fontWeight = FontWeight.Bold)
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Bank Transfer", "bKash", "Nagad").forEach { type ->
                                FilterChip(selected = accountType == type, onClick = { accountType = type }, label = { Text(type) })
                            }
                        }
                        if (accountType == "Bank Transfer") {
                            OutlinedTextField(institution, { institution = it }, label = { Text("Bank Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        }
                        OutlinedTextField(accountName, { accountName = it }, label = { Text("Account Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(accountNumber, { accountNumber = it }, label = { Text(if (accountType == "Bank Transfer") "Account Number" else "$accountType Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = {
                                val saved = (if (accountType == "Bank Transfer") listOf(institution, accountName, accountNumber) else listOf(accountName, accountNumber)).joinToString(" | ") { it.trim().replace("|", "") }
                                when (accountType) {
                                    "Bank Transfer" -> onSave(settings.copy(bankAccounts = settings.bankAccounts + saved))
                                    "bKash" -> onSave(settings.copy(bKashAccounts = settings.bKashAccounts + saved))
                                    "Nagad" -> onSave(settings.copy(nagadAccounts = settings.nagadAccounts + saved))
                                }
                                institution = ""; accountName = ""; accountNumber = ""
                            },
                            enabled = accountName.isNotBlank() && accountNumber.isNotBlank() && (accountType != "Bank Transfer" || institution.isNotBlank()) &&
                                when (accountType) {
                                    "Bank Transfer" -> !settings.bankAccounts.contains(listOf(institution, accountName, accountNumber).joinToString(" | "))
                                    "bKash" -> !settings.bKashAccounts.contains("$accountName | $accountNumber")
                                    else -> !settings.nagadAccounts.contains("$accountName | $accountNumber")
                                },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Save Account") }
                    }
                }
            }
            item { Text("Account Balances", fontWeight = FontWeight.Bold) }
            items(tracked, key = { it.ledgerKey }) { account ->
                val balance = balanceFor(account)
                Card(modifier = Modifier.combinedClickable(onClick = { }, onLongClick = { if (account.savedValue != null) accountAction = account }), shape = RoundedCornerShape(12.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(account.title, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                            Text("৳ ${String.format("%.2f", balance)}", fontWeight = FontWeight.Bold, color = AppleBlue)
                        }
                        OutlinedButton(
                            onClick = {
                                withdrawTarget = account
                                withdrawAmount = ""
                                withdrawNote = ""
                                withdrawError = null
                            },
                            enabled = balance > 0.0,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Payments, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Withdraw")
                        }
                    }
                }
            }
            item { Text("Saved Accounts", fontWeight = FontWeight.Bold) }
            items(settings.bankAccounts, key = { "bank:$it" }) { account ->
                SavedAccountRow(account) { onSave(settings.copy(bankAccounts = settings.bankAccounts - account)) }
            }
            items(settings.bKashAccounts, key = { "bkash:$it" }) { account ->
                SavedAccountRow("bKash • $account") { onSave(settings.copy(bKashAccounts = settings.bKashAccounts - account)) }
            }
            items(settings.nagadAccounts, key = { "nagad:$it" }) { account ->
                SavedAccountRow("Nagad • $account") { onSave(settings.copy(nagadAccounts = settings.nagadAccounts - account)) }
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }

    accountAction?.let { account ->
        AlertDialog(
            onDismissRequest = { accountAction = null },
            title = { Text(account.title) },
            text = { Text("Choose an action for this account.") },
            confirmButton = {
                TextButton(onClick = {
                    val parts = account.savedValue.orEmpty().split(" | ")
                    editInstitution = if (account.method == "Bank Transfer") parts.getOrNull(0).orEmpty() else ""
                    editAccountName = if (account.method == "Bank Transfer") parts.getOrNull(1).orEmpty() else parts.getOrNull(0).orEmpty()
                    editAccountNumber = if (account.method == "Bank Transfer") parts.getOrNull(2).orEmpty() else parts.getOrNull(1).orEmpty()
                    accountEditError = null
                    editingAccount = account
                    accountAction = null
                }) {
                    Icon(Icons.Default.Edit, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Edit")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { deletingAccount = account; accountAction = null }) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(4.dp))
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { accountAction = null }) { Text("Cancel") }
                }
            }
        )
    }

    editingAccount?.let { account ->
        AlertDialog(
            onDismissRequest = { editingAccount = null },
            title = { Text("Edit " + account.method + " Account") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (account.method == "Bank Transfer") {
                        OutlinedTextField(editInstitution, { editInstitution = it }, label = { Text("Bank Name") }, singleLine = true)
                    }
                    OutlinedTextField(editAccountName, { editAccountName = it }, label = { Text("Account Name") }, singleLine = true)
                    OutlinedTextField(editAccountNumber, { editAccountNumber = it }, label = { Text(account.method + " Number") }, singleLine = true)
                    accountEditError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val oldValue = account.savedValue.orEmpty()
                    val newValue = (if (account.method == "Bank Transfer") listOf(editInstitution, editAccountName, editAccountNumber) else listOf(editAccountName, editAccountNumber))
                        .joinToString(" | ") { it.trim().replace("|", "") }
                    val valid = editAccountName.isNotBlank() && editAccountNumber.isNotBlank() &&
                        (account.method != "Bank Transfer" || editInstitution.isNotBlank())
                    val existing = when (account.method) {
                        "Bank Transfer" -> settings.bankAccounts
                        "bKash" -> settings.bKashAccounts
                        else -> settings.nagadAccounts
                    }
                    when {
                        !valid -> accountEditError = "Please complete all account fields."
                        newValue != oldValue && existing.any { it.equals(newValue, true) } -> accountEditError = "This account already exists."
                        else -> {
                            when (account.method) {
                                "Bank Transfer" -> onSave(settings.copy(bankAccounts = settings.bankAccounts.map { if (it == oldValue) newValue else it }))
                                "bKash" -> onSave(settings.copy(bKashAccounts = settings.bKashAccounts.map { if (it == oldValue) newValue else it }))
                                else -> onSave(settings.copy(nagadAccounts = settings.nagadAccounts.map { if (it == oldValue) newValue else it }))
                            }
                            if (newValue != oldValue) onRenameAccount(account.ledgerKey, account.method + " • " + newValue)
                            editingAccount = null
                        }
                    }
                }) { Text("Save Changes") }
            },
            dismissButton = { TextButton(onClick = { editingAccount = null }) { Text("Cancel") } }
        )
    }

    deletingAccount?.let { account ->
        AlertDialog(
            onDismissRequest = { deletingAccount = null },
            title = { Text("Delete Account?") },
            text = { Text("Remove " + account.title + " from saved accounts? Existing transaction records will be kept.") },
            confirmButton = {
                TextButton(onClick = {
                    when (account.method) {
                        "Bank Transfer" -> onSave(settings.copy(bankAccounts = settings.bankAccounts - account.savedValue.orEmpty()))
                        "bKash" -> onSave(settings.copy(bKashAccounts = settings.bKashAccounts - account.savedValue.orEmpty()))
                        "Nagad" -> onSave(settings.copy(nagadAccounts = settings.nagadAccounts - account.savedValue.orEmpty()))
                    }
                    deletingAccount = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deletingAccount = null }) { Text("Cancel") } }
        )
    }

    withdrawTarget?.let { target ->
        val available = balanceFor(target)
        AlertDialog(
            onDismissRequest = { withdrawTarget = null },
            title = { Text("Withdraw from ${target.title}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Available balance: ৳ ${String.format("%.2f", available)}")
                    OutlinedTextField(withdrawAmount, { withdrawAmount = it }, label = { Text("Withdraw amount (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(withdrawNote, { withdrawNote = it }, label = { Text("Note (optional)") }, singleLine = true)
                    withdrawError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val amount = withdrawAmount.toDoubleOrNull()
                    when {
                        amount == null || amount <= 0.0 -> withdrawError = "Enter a valid withdrawal amount."
                        amount > available + 0.0001 -> withdrawError = "Withdrawal cannot exceed available balance."
                        else -> {
                            onWithdraw(target.ledgerKey, amount, withdrawNote.trim())
                            withdrawTarget = null
                        }
                    }
                }) { Text("Confirm Withdraw") }
            },
            dismissButton = { TextButton(onClick = { withdrawTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SavedAccountRow(title: String, onDelete: () -> Unit) {
    Card(shape = RoundedCornerShape(12.dp)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete account", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}
