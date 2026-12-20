package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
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
    trades: List<TradingTradeModel>,
    commissions: List<TradingCommissionModel>,
    language: String,
    onSaveTrade: (String, String, String, String, Double, Double, String, String, (Boolean, String) -> Unit) -> Unit
) {
    val hi = language == "hi"
    var clientId by remember { mutableStateOf("") }
    var clientName by remember { mutableStateOf("") }
    var memberId by remember { mutableStateOf("") }
    var referralId by remember { mutableStateOf("") }
    var gross by remember { mutableStateOf("") }
    var charges by remember { mutableStateOf("0") }
    var tradeDate by remember { mutableStateOf(java.text.SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(java.util.Date())) }
    var remarks by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val grossValue = gross.toDoubleOrNull() ?: 0.0
    val chargeValue = charges.toDoubleOrNull() ?: 0.0
    val net = (grossValue - chargeValue).coerceAtLeast(0.0)
    val fmt = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply { maximumFractionDigits = 0 }

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(if (hi) "ट्रेडिंग क्लाइंट और प्रॉफिट रिकॉर्ड" else "Trading Client & Profit Ledger", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(if (hi) "प्रॉफिट में से ट्रेडिंग खर्च घटाकर 80% क्लाइंट और 20% मैनेजमेंट फीस का हिसाब।" else "Trading charges are deducted first; the remaining net profit is split 80% to the client and 20% as management fee.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Card {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (hi) "नया ट्रेड रिकॉर्ड" else "Record a trade", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(clientId, { clientId = it }, Modifier.fillMaxWidth(), label = { Text(if (hi) "क्लाइंट ID" else "Client ID") }, singleLine = true)
                    OutlinedTextField(clientName, { clientName = it }, Modifier.fillMaxWidth(), label = { Text(if (hi) "क्लाइंट का नाम" else "Client name") }, singleLine = true)
                    OutlinedTextField(memberId, { memberId = it }, Modifier.fillMaxWidth(), label = { Text(if (hi) "क्लाइंट का Member ID" else "Client Member ID (required)") }, singleLine = true)
                    OutlinedTextField(referralId, { referralId = it }, Modifier.fillMaxWidth(), label = { Text(if (hi) "रेफर करने वाले का Member ID" else "Referrer Member ID") }, singleLine = true)
                    OutlinedTextField(gross, { gross = it.filter { c -> c.isDigit() || c == '.' } }, Modifier.fillMaxWidth(), label = { Text(if (hi) "ग्रॉस प्रॉफिट (₹)" else "Gross profit (₹)") }, singleLine = true)
                    OutlinedTextField(charges, { charges = it.filter { c -> c.isDigit() || c == '.' } }, Modifier.fillMaxWidth(), label = { Text(if (hi) "ट्रेडिंग चार्ज (₹)" else "Trading charges (₹)") }, singleLine = true)
                    OutlinedTextField(tradeDate, { tradeDate = it }, Modifier.fillMaxWidth(), label = { Text(if (hi) "तिथि (DD-MM-YYYY)" else "Trade date (DD-MM-YYYY)") }, singleLine = true)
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
                        enabled = !saving && clientId.isNotBlank() && clientName.isNotBlank() && memberId.isNotBlank() && grossValue >= 0 && chargeValue in 0.0..grossValue,
                        onClick = {
                            saving = true
                            message = null
                            onSaveTrade(clientId, clientName, memberId, referralId, grossValue, chargeValue, tradeDate, remarks) { ok, msg ->
                                saving = false
                                message = msg
                                if (ok) {
                                    clientId = ""; clientName = ""; memberId = ""; referralId = ""
                                    gross = ""; charges = "0"; remarks = ""
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (saving) (if (hi) "सेव हो रहा है…" else "Saving…") else (if (hi) "Google Sheet में सेव करें" else "Save to Google Sheet")) }
                }
            }
        }
        item {
            Text(if (hi) "ट्रेडिंग रिकॉर्ड" else "Trading records", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        if (trades.isEmpty()) item { Text(if (hi) "अभी कोई ट्रेडिंग रिकॉर्ड नहीं है।" else "No trading records yet.") }
        items(trades, key = { it.tradeId }) { trade ->
            Card {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${trade.clientName} · ${trade.clientId}", fontWeight = FontWeight.Bold)
                    Text("${trade.tradeDate}  |  ${trade.tradeId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SplitRow(if (hi) "नेट प्रॉफिट" else "Net profit", fmt.format(trade.netProfit), true)
                    SplitRow(if (hi) "क्लाइंट हिस्सा" else "Client share", fmt.format(trade.clientShare))
                    SplitRow(if (hi) "मैनेजमेंट फीस" else "Management fee", fmt.format(trade.managementFee))
                    SplitRow(if (hi) "रेफरल पूल" else "Referral pool", fmt.format(trade.referralPool))
                    commissions.filter { it.tradeId == trade.tradeId }.forEach { commission ->
                        SplitRow(
                            (if (hi) "लेवल " else "Level ") + commission.level + " · " + commission.referrerMemberId,
                            fmt.format(commission.commissionAmount)
                        )
                    }
                    SplitRow(if (hi) "Quantum के पास" else "Retained by Quantum", fmt.format(trade.quantumRetainedFee))
                }
            }
        }
    }
}

@Composable
private fun SplitRow(label: String, value: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium)
    }
}
