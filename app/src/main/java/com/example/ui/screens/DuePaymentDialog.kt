package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.Sale
import com.example.data.model.ShopSettings
import com.example.viewmodel.InventoryViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DuePaymentDialog(
    sale: Sale,
    shopSettings: ShopSettings = ShopSettings(),
    onDismiss: () -> Unit,
    onPaymentConfirmed: (additionalAmount: Double, paymentMethod: String, bankAccount: String) -> Unit
) {
    val strings = com.example.ui.LocalAppStrings.current
    val isEnglish = strings.tabDashboard == "Dashboard"
    val lang = if (isEnglish) "EN" else "BN"

    var paymentAmountStr by remember { mutableStateOf(sale.dueAmount.toLong().toString()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var selectedMethod by remember { mutableStateOf("Cash") }
    var selectedAccounts by remember { mutableStateOf(mapOf(
        "Bank Transfer" to shopSettings.bankAccounts.firstOrNull().orEmpty(),
        "bKash" to shopSettings.bKashAccounts.firstOrNull().orEmpty(),
        "Nagad" to shopSettings.nagadAccounts.firstOrNull().orEmpty()
    )) }
    val paymentMethods = listOf("Cash", "bKash", "Nagad", "Bank Transfer", "Other")

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.duePaymentDialogTitle,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${if (isEnglish) "Customer:" else "ক্রেতা:"} ${sale.customerName}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "${if (isEnglish) "Device:" else "ডিভাইস:"} ${sale.productDetails}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${strings.totalDueNowLabel} ${strings.currencySymbol} ${InventoryViewModel.formatAmount(sale.dueAmount, lang)}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color(0xFFD97706)
                        )
                    }
                }

                OutlinedTextField(
                    value = paymentAmountStr,
                    onValueChange = { paymentAmountStr = it },
                    label = { Text(strings.amountToPayLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("due_amount_pay_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                Text(if (isEnglish) "Payment method" else "পেমেন্ট মাধ্যম", fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    paymentMethods.forEach { method ->
                        FilterChip(selected = selectedMethod == method, onClick = { selectedMethod = method }, label = { Text(method) })
                    }
                }
                if (selectedMethod in listOf("Bank Transfer", "bKash", "Nagad")) {
                    val savedAccounts = when (selectedMethod) {
                        "Bank Transfer" -> shopSettings.bankAccounts
                        "bKash" -> shopSettings.bKashAccounts
                        else -> shopSettings.nagadAccounts
                    }
                    Text(if (isEnglish) "$selectedMethod account" else "$selectedMethod অ্যাকাউন্ট", fontWeight = FontWeight.Medium)
                    if (savedAccounts.isEmpty()) {
                        Text(if (isEnglish) "Add a $selectedMethod account in Accounts first." else "আগে Accounts থেকে $selectedMethod অ্যাকাউন্ট যোগ করুন।", color = MaterialTheme.colorScheme.error)
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            savedAccounts.forEach { account ->
                                FilterChip(selected = selectedAccounts[selectedMethod] == account, onClick = { selectedAccounts = selectedAccounts + (selectedMethod to account) }, label = { Text(account) })
                            }
                        }
                    }
                }
                errorMessage?.let { err ->
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp
                    )
                }

                Button(
                    onClick = {
                        val amount = paymentAmountStr.toDoubleOrNull()
                        if (amount == null || amount <= 0) {
                            errorMessage = if (isEnglish) "Please enter a valid amount." else "সঠিক টাকার পরিমাণ লিখুন।"
                            return@Button
                        }
                        if (amount > sale.dueAmount) {
                            errorMessage = if (isEnglish) "Amount cannot exceed current due balance." else "টাকার পরিমাণ বকেয়া পরিমাণের চেয়ে বেশি হতে পারে না।"
                            return@Button
                        }
                        errorMessage = null
                        if (selectedMethod in listOf("Bank Transfer", "bKash", "Nagad") && selectedAccounts[selectedMethod].isNullOrBlank()) {
                            errorMessage = if (isEnglish) "Please select the receiving account." else "টাকা গ্রহণের অ্যাকাউন্ট নির্বাচন করুন।"
                            return@Button
                        }
                        onPaymentConfirmed(amount, selectedMethod, selectedAccounts[selectedMethod].orEmpty())
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("confirm_due_pay_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(imageVector = Icons.Default.Payments, contentDescription = "Confirm")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.btnConfirmDuePayment, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
