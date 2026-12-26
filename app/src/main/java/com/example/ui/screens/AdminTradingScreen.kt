package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import com.example.data.db.MemberEntity
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.viewmodel.TradingTradeModel
import com.example.ui.viewmodel.TradingCommissionModel
import java.text.NumberFormat
import java.util.Locale

@Composable
fun AdminTradingScreen(
    members: List<MemberEntity>,
    trades: List<TradingTradeModel>,
    commissions: List<TradingCommissionModel>,
    language: String,
    onSaveTrade: (String, String, String, String, Double, Double, String, String, (Boolean, String) -> Unit) -> Unit,
    onPayCommission: (String, Double, String, String, String, (Boolean, String) -> Unit) -> Unit
) {
    val hi = language == "hi"
    val eligibleMembers = members.filter { !it.isAdmin }
    var selectedMember by remember { mutableStateOf<MemberEntity?>(null) }
    var selectedReferral by remember { mutableStateOf<MemberEntity?>(null) }
    var referralMenuExpanded by remember { mutableStateOf(false) }
    var memberMenuExpanded by remember { mutableStateOf(false) }
    var gross by remember { mutableStateOf("") }
    var entryMonth by remember { mutableStateOf(java.text.SimpleDateFormat("MM-yyyy", Locale.getDefault()).format(java.util.Date())) }
    var remarks by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var commissionToPay by remember { mutableStateOf<TradingCommissionModel?>(null) }
    var payoutAmount by remember { mutableStateOf("") }
    var payoutMethod by remember { mutableStateOf("UPI") }
    var payoutReference by remember { mutableStateOf("") }
    var payoutMessage by remember { mutableStateOf<String?>(null) }
    val grossValue = gross.toDoubleOrNull() ?: 0.0
    val net = grossValue.coerceAtLeast(0.0)
    val fmt = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply { maximumFractionDigits = 0 }
    fun monthKey(date: String): String = runCatching {
        java.text.SimpleDateFormat("MM-yyyy", Locale.getDefault()).format(
            java.text.SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).parse(date)!!
        )
    }.getOrDefault("")
    fun monthTitle(key: String): String = runCatching {
        java.text.SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(
            java.text.SimpleDateFormat("MM-yyyy", Locale.getDefault()).parse(key)!!
        )
    }.getOrDefault(key)
    val monthOptions = (trades.map { monthKey(it.tradeDate) }.filter { it.isNotBlank() } +
        java.text.SimpleDateFormat("MM-yyyy", Locale.getDefault()).format(java.util.Date()))
        .distinct().sortedDescending()
    var selectedMonth by remember { mutableStateOf(java.text.SimpleDateFormat("MM-yyyy", Locale.getDefault()).format(java.util.Date())) }
    var monthMenuExpanded by remember { mutableStateOf(false) }
    val monthlyTrades = trades.filter { monthKey(it.tradeDate) == selectedMonth }
    val monthNetProfit = monthlyTrades.sumOf { it.netProfit }
    val monthClientShare = monthlyTrades.sumOf { it.clientShare }
    val monthManagementFee = monthlyTrades.sumOf { it.managementFee }

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(if (hi) "मासिक ट्रेडिंग प्रॉफिट और कमीशन" else "Monthly Trading Profit & Commission", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(if (hi) "महीने के अंत में हर सदस्य का कुल नेट प्रॉफिट एक बार दर्ज करें। 80% क्लाइंट, 20% मैनेजमेंट और रेफरल कमीशन अपने आप निकलेगा।" else "At month-end, enter each member's consolidated net profit once. The 80/20 split and referral commissions are calculated automatically.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Card {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (hi) "महीने के अंत में मासिक एंट्री" else "Month-end profit entry", style = MaterialTheme.typography.titleLarge)
                    Text(if (hi) "हर सदस्य के लिए महीने में एक बार कुल नेट प्रॉफिट दर्ज करें। यह Google Sheet में सेव होगा और कमीशन अपने आप बनेगा।" else "Enter one consolidated net profit per member for each month. It is saved to Google Sheets and referral commissions are calculated automatically.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    Box {
                        OutlinedTextField(
                            value = selectedMember?.let { "${it.name} • ${it.memberId}" }.orEmpty(),
                            onValueChange = {},
                            modifier = Modifier.fillMaxWidth(),
                            readOnly = true,
                            label = { Text(if (hi) "मेंबर चुनें" else "Select member") },
                            trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) }
                        )
                        Box(Modifier.matchParentSize().clickable { memberMenuExpanded = true })
                        DropdownMenu(expanded = memberMenuExpanded, onDismissRequest = { memberMenuExpanded = false }, modifier = Modifier.fillMaxWidth(0.9f)) {
                            eligibleMembers.forEach { member ->
                                DropdownMenuItem(text = { Text("${member.name} • ${member.memberId}") }, onClick = { selectedMember = member; memberMenuExpanded = false })
                            }
                        }
                    }
                    Box {
                        OutlinedTextField(
                            value = selectedReferral?.let { "${it.name} • ${it.memberId}" }.orEmpty(),
                            onValueChange = {},
                            modifier = Modifier.fillMaxWidth(),
                            readOnly = true,
                            label = { Text(if (hi) "ट्रेडिंग रेफरल (वैकल्पिक)" else "Trading referral (optional)") },
                            placeholder = { Text(if (hi) "खाली छोड़ें = कोई रेफरल कमीशन नहीं" else "Leave blank = no referral commission") },
                            trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) }
                        )
                        Box(Modifier.matchParentSize().clickable { referralMenuExpanded = true })
                        DropdownMenu(expanded = referralMenuExpanded, onDismissRequest = { referralMenuExpanded = false }, modifier = Modifier.fillMaxWidth(0.9f)) {
                            DropdownMenuItem(
                                text = { Text(if (hi) "कोई रेफरल नहीं" else "No referral") },
                                onClick = { selectedReferral = null; referralMenuExpanded = false }
                            )
                            eligibleMembers.filter { it.memberId != selectedMember?.memberId }.forEach { member ->
                                DropdownMenuItem(text = { Text("${member.name} • ${member.memberId}") }, onClick = { selectedReferral = member; referralMenuExpanded = false })
                            }
                        }
                    }
                    OutlinedTextField(gross, { gross = it.filter { ch -> ch.isDigit() || ch == '.' } }, Modifier.fillMaxWidth(), label = { Text(if (hi) "नेट प्रॉफिट (₹)" else "Net profit (₹)") }, singleLine = true)
                    OutlinedTextField(entryMonth, { entryMonth = it.filter { ch -> ch.isDigit() || ch == '-' } }, Modifier.fillMaxWidth(), label = { Text(if (hi) "महीना (MM-YYYY)" else "Month (MM-YYYY)") }, singleLine = true)
                    Text(if (hi) "उदाहरण: दिसंबर 2026 के लिए 12-2026 लिखें। सेव होने पर महीने की आखिरी तारीख दर्ज होगी।" else "Example: enter 12-2026 for December 2026. The saved record uses the last calendar day of that month.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(remarks, { remarks = it }, Modifier.fillMaxWidth(), label = { Text(if (hi) "टिप्पणी" else "Remarks") }, minLines = 2)
                    Divider()
                    SplitRow(if (hi) "नेट प्रॉफिट" else "Net profit", fmt.format(net), true)
                    SplitRow(if (hi) "क्लाइंट 80%" else "Client 80%", fmt.format(net * 0.8))
                    SplitRow(if (hi) "मैनेजमेंट फीस 20%" else "Management fee 20%", fmt.format(net * 0.2))
                    SplitRow(if (hi) "रेफरल पूल (मैनेजमेंट फीस का 50%)" else "Referral pool (50% of management fee)", fmt.format(net * 0.1))
                    Text(
                        if (hi) "सुझाव: रेफरल पूल में L1 50%, L2 30%, L3 20%। यह क्रमशः नेट प्रॉफिट का 5%, 3%, 2% है।"
                        else "Suggested referral pool split: L1 50%, L2 30%, L3 20% of the referral pool (equivalent to 5%, 3%, 2% of net profit).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (message != null) Text(message!!, color = MaterialTheme.colorScheme.primary)
                    Button(
                        enabled = !saving && selectedMember != null && grossValue > 0,
                        onClick = {
                            saving = true
                            message = null
                            val parsedMonth = runCatching { java.text.SimpleDateFormat("MM-yyyy", Locale.getDefault()).apply { isLenient = false }.parse(entryMonth) }.getOrNull()
                            if (parsedMonth == null) {
                                saving = false
                                message = if (hi) "महीना MM-YYYY में सही भरें।" else "Enter month in MM-YYYY format."
                                return@Button
                            }
                            val monthCalendar = java.util.Calendar.getInstance().apply { time = parsedMonth; set(java.util.Calendar.DAY_OF_MONTH, getActualMaximum(java.util.Calendar.DAY_OF_MONTH)) }
                            val monthEndDate = java.text.SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(monthCalendar.time)
                            val monthMarker = java.text.SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(parsedMonth)
                            val monthlyRemarks = "[MONTHLY:$monthMarker] " + remarks.trim()
                            onSaveTrade(selectedMember!!.memberId, selectedMember!!.name, selectedMember!!.memberId, selectedReferral?.memberId.orEmpty(), grossValue, 0.0, monthEndDate, monthlyRemarks) { ok, msg ->
                                saving = false
                                message = msg
                                if (ok) {
                                    selectedMember = null
                                    selectedReferral = null
                                    gross = ""; remarks = ""
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (saving) (if (hi) "सेव हो रहा है…" else "Saving…") else (if (hi) "Google Sheet में सेव करें" else "Save to Google Sheet")) }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (hi) "मासिक ट्रेडिंग रिपोर्ट" else "Monthly trading report", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Box {
                        OutlinedButton(onClick = { monthMenuExpanded = true }) {
                            Text(monthTitle(selectedMonth))
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(expanded = monthMenuExpanded, onDismissRequest = { monthMenuExpanded = false }) {
                            monthOptions.forEach { key ->
                                DropdownMenuItem(text = { Text(monthTitle(key)) }, onClick = { selectedMonth = key; monthMenuExpanded = false })
                            }
                        }
                    }
                    SplitRow(if (hi) "कुल ट्रेड" else "Trades", monthlyTrades.size.toString(), true)
                    SplitRow(if (hi) "नेट प्रॉफिट" else "Net profit", fmt.format(monthNetProfit), true)
                    SplitRow(if (hi) "क्लाइंट हिस्सा 80%" else "Client share 80%", fmt.format(monthClientShare))
                    SplitRow(if (hi) "मैनेजमेंट 20%" else "Management 20%", fmt.format(monthManagementFee))
                }
            }
        }
        item {
            Text(if (hi) "ट्रेडिंग रिकॉर्ड · " + monthTitle(selectedMonth) else "Trading records · " + monthTitle(selectedMonth), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        if (monthlyTrades.isEmpty()) item { Text(if (hi) "इस महीने का कोई ट्रेडिंग रिकॉर्ड नहीं है।" else "No trading records for this month.") }
        items(monthlyTrades, key = { it.tradeId }) { trade ->
            Card {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${trade.clientName} · ${trade.clientId}", fontWeight = FontWeight.Bold)
                    Text("${trade.tradeDate}  |  ${trade.tradeId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SplitRow(if (hi) "नेट प्रॉफिट" else "Net profit", fmt.format(trade.netProfit), true)
                    SplitRow(if (hi) "क्लाइंट हिस्सा" else "Client share", fmt.format(trade.clientShare))
                    SplitRow(if (hi) "मैनेजमेंट फीस" else "Management fee", fmt.format(trade.managementFee))
                    SplitRow(if (hi) "रेफरल पूल" else "Referral pool", fmt.format(trade.referralPool))
                    commissions.filter { it.tradeId == trade.tradeId }.forEach { commission ->
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            SplitRow(
                                (if (hi) "लेवल " else "Level ") + commission.level + " · " + commission.referrerMemberId,
                                fmt.format(commission.commissionAmount)
                            )
                            Text(
                                "Paid: ${fmt.format(commission.paidAmount)}  •  Balance: ${fmt.format(commission.balanceAmount)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "${if (hi) "स्थिति" else "Status"}: ${commission.status}${if (commission.paidDate.isNotBlank()) " • ${commission.paidDate}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (commission.balanceAmount > 0.009) {
                                OutlinedButton(onClick = { commissionToPay = commission; payoutAmount = (commission.balanceAmount.takeIf { it > 0.0 } ?: commission.commissionAmount).toString(); payoutReference = ""; payoutMessage = null }) {
                                    Text(if (hi) "कमीशन भुगतान दर्ज करें" else "Record commission payout")
                                }
                            } else {
                                Text("${commission.paymentMethod} ${commission.transactionNumber}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    SplitRow(if (hi) "Quantum के पास" else "Retained by Quantum", fmt.format(trade.quantumRetainedFee))
                }
            }
        }
    }

    val payingCommission = commissionToPay
    if (payingCommission != null) {
        AlertDialog(
            onDismissRequest = { commissionToPay = null },
            title = { Text(if (hi) "ट्रेडिंग कमीशन भुगतान" else "Pay Trading Commission") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Level ${payingCommission.level} • ${payingCommission.referrerMemberId}")
                    Text("Total: ${fmt.format(payingCommission.commissionAmount)} • Paid: ${fmt.format(payingCommission.paidAmount)} • Balance: ${fmt.format(payingCommission.balanceAmount)}", fontWeight = FontWeight.Bold)
                    OutlinedTextField(payoutAmount, { payoutAmount = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text(if (hi) "इस बार भुगतान राशि" else "Amount to pay now") }, singleLine = true)
                    OutlinedTextField(payoutMethod, { payoutMethod = it }, label = { Text(if (hi) "भुगतान माध्यम" else "Payment method") }, singleLine = true)
                    OutlinedTextField(payoutReference, { payoutReference = it }, label = { Text(if (hi) "UPI / बैंक रेफरेंस" else "UPI / bank reference") }, singleLine = true)
                    if (payoutMessage != null) Text(payoutMessage!!, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val date = java.text.SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(java.util.Date())
                    onPayCommission(payingCommission.commissionId, payoutAmount.toDoubleOrNull() ?: 0.0, payoutMethod, payoutReference, date) { ok, msg ->
                        payoutMessage = msg
                        if (ok) commissionToPay = null
                    }
                }, enabled = payoutMethod.isNotBlank() && (payoutAmount.toDoubleOrNull() ?: 0.0) > 0.0 && (payoutAmount.toDoubleOrNull() ?: 0.0) <= payingCommission.balanceAmount + 0.009) { Text(if (hi) "भुगतान सेव करें" else "Save payout") }
            },
            dismissButton = { TextButton(onClick = { commissionToPay = null }) { Text(if (hi) "रद्द करें" else "Cancel") } }
        )
    }
}

@Composable
private fun SplitRow(label: String, value: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium)
    }
}
