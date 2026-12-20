package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.MemberEntity
import com.example.ui.viewmodel.TradingCommissionModel
import com.example.ui.viewmodel.TradingTradeModel
import java.text.NumberFormat
import java.util.Locale

@Composable
fun MemberTradingStatementScreen(
    member: MemberEntity,
    trades: List<TradingTradeModel>,
    commissions: List<TradingCommissionModel>,
    language: String
) {
    val hi = language == "hi"
    val fmt = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply { maximumFractionDigits = 0 }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(if (hi) "मेरा ट्रेडिंग स्टेटमेंट" else "My Trading Statement", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("${member.name} · ${member.memberId}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Card {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (hi) "प्रॉफिट शेयर नियम" else "Profit-share terms", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(if (hi) "नेट प्रॉफिट का 80% क्लाइंट और 20% मैनेजमेंट फीस।" else "80% of net profit to client and 20% management fee.")
                    Text(if (hi) "ट्रेडिंग खर्च अलग से दर्ज किए जाते हैं।" else "Trading charges are shown separately in each statement.")
                }
            }
        }
        item { Text(if (hi) "मेरे ट्रेड" else "My trades", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        if (trades.isEmpty()) item { Text(if (hi) "अभी कोई ट्रेडिंग रिकॉर्ड उपलब्ध नहीं है।" else "No trading statement is available yet.") }
        items(trades, key = { it.tradeId }) { trade ->
            Card {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(trade.tradeDate, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    StatementRow(if (hi) "ग्रॉस प्रॉफिट" else "Gross profit", fmt.format(trade.grossProfit))
                    StatementRow(if (hi) "ट्रेडिंग खर्च" else "Trading charges", fmt.format(trade.tradingCharges))
                    StatementRow(if (hi) "नेट प्रॉफिट" else "Net profit", fmt.format(trade.netProfit), true)
                    StatementRow(if (hi) "मेरा 80% हिस्सा" else "My 80% share", fmt.format(trade.clientShare), true)
                }
            }
        }
        item { Text(if (hi) "मेरे रेफरल कमीशन" else "My referral commissions", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        if (commissions.isEmpty()) item { Text(if (hi) "अभी कोई रेफरल कमीशन दर्ज नहीं है।" else "No referral commissions recorded yet.") }
        items(commissions, key = { it.commissionId }) { commission ->
            Card {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    StatementRow((if (hi) "लेवल " else "Level ") + commission.level, fmt.format(commission.commissionAmount), true)
                    Text("${commission.date} · ${commission.status}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun StatementRow(label: String, value: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium)
    }
}
