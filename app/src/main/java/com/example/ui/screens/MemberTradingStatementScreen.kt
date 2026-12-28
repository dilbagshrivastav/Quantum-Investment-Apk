package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.MemberEntity
import com.example.ui.viewmodel.TradingCommissionModel
import com.example.ui.viewmodel.TradingTradeModel
import java.text.NumberFormat
import java.text.SimpleDateFormat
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
    val netProfit = trades.sumOf { it.netProfit }
    val clientShare = trades.sumOf { it.clientShare }
    val managementShare = trades.sumOf { it.managementFee }
    val referralEarned = commissions.sumOf { it.commissionAmount }
    val referralPaid = commissions.sumOf { it.paidAmount }
    val referralBalance = commissions.sumOf { it.balanceAmount }
    val monthGroups = trades.groupBy { trade ->
        runCatching { SimpleDateFormat("dd-MM-yyyy", Locale.US).parse(trade.tradeDate)?.let { SimpleDateFormat("MMM yy", Locale.US).format(it) } }.getOrNull()
            ?: trade.tradeDate
    }.toList().takeLast(6)
    val maxMonthProfit = (monthGroups.maxOfOrNull { group -> group.second.sumOf { it.netProfit } } ?: 0.0).coerceAtLeast(1.0)

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(
                    Modifier.background(Brush.linearGradient(listOf(Color(0xFF102A43), Color(0xFF155E75), Color(0xFF236B57))))
                        .fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(if (hi) "QUANTUM INVESTMENT · ट्रेडिंग" else "QUANTUM INVESTMENT · TRADING", color = Color(0xFFB7E4D2), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text(if (hi) "मेरा ट्रेडिंग स्टेटमेंट" else "My Trading Statement", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                    Text("${member.name}  •  ${member.memberId}", color = Color.White.copy(alpha = 0.82f), style = MaterialTheme.typography.bodyMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                        Column {
                            Text(if (hi) "कुल नेट प्रॉफिट" else "Total net profit", color = Color.White.copy(alpha = .78f), style = MaterialTheme.typography.labelMedium)
                            Text(fmt.format(netProfit), color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                        }
                        Surface(color = Color.White.copy(alpha = .15f), shape = RoundedCornerShape(14.dp)) {
                            Text("80 / 20", Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                TradingSummaryTile(if (hi) "मेरा 80% हिस्सा" else "My 80% share", fmt.format(clientShare), Icons.Default.AccountBalanceWallet, Color(0xFF16866A), Modifier.weight(1f))
                TradingSummaryTile(if (hi) "ट्रेडिंग रिकॉर्ड" else "Trade records", trades.size.toString(), Icons.Default.ShowChart, Color(0xFF315BCB), Modifier.weight(1f))
            }
        }
        item {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .72f))) {
                Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (hi) "प्रॉफिट शेयर का विवरण" else "Profit-share breakdown", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TradingValueRow(if (hi) "कुल नेट प्रॉफिट" else "Total net profit", fmt.format(netProfit), true)
                    TradingValueRow(if (hi) "क्लाइंट हिस्सा · 80%" else "Client share · 80%", fmt.format(clientShare))
                    TradingValueRow(if (hi) "मैनेजमेंट हिस्सा · 20%" else "Management share · 20%", fmt.format(managementShare))
                    Text(if (hi) "₹500 प्लान कमीशन इस ट्रेडिंग सेक्शन से पूरी तरह अलग है।" else "₹500 Plan Commission is separate and is not included in Trading.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (hi) "मासिक प्रॉफिट ट्रेंड" else "Monthly profit trend", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (monthGroups.isEmpty()) {
                        Text(if (hi) "रिपोर्ट दिखाने के लिए अभी ट्रेडिंग रिकॉर्ड नहीं हैं।" else "No trading records available for a trend yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        monthGroups.forEach { (month, rows) ->
                            val amount = rows.sumOf { it.netProfit }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(month, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                    Text(fmt.format(amount), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                                Box(Modifier.fillMaxWidth().height(9.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(20.dp))) {
                                    Box(Modifier.fillMaxWidth((amount / maxMonthProfit).toFloat().coerceIn(0f, 1f)).fillMaxHeight().background(Brush.horizontalGradient(listOf(Color(0xFF16866A), Color(0xFF3D79D8))), RoundedCornerShape(20.dp)))
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Text(if (hi) "मेरे ट्रेडिंग रिकॉर्ड" else "My trading records", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        if (trades.isEmpty()) item { Text(if (hi) "अभी कोई ट्रेडिंग रिकॉर्ड उपलब्ध नहीं है।" else "No trading statement is available yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(trades, key = { it.tradeId }) { trade ->
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(trade.clientName.ifBlank { member.name }, fontWeight = FontWeight.Bold)
                            Text("${trade.tradeDate}  •  ${trade.tradeId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(color = Color(0xFF16866A).copy(alpha = .12f), shape = RoundedCornerShape(10.dp)) {
                            Text(if (hi) "80% हिस्सा" else "80% share", Modifier.padding(horizontal = 9.dp, vertical = 5.dp), color = Color(0xFF16866A), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                    TradingValueRow(if (hi) "ग्रॉस प्रॉफिट" else "Gross profit", fmt.format(trade.grossProfit))
                    TradingValueRow(if (hi) "ट्रेडिंग खर्च" else "Trading charges", fmt.format(trade.tradingCharges))
                    TradingValueRow(if (hi) "नेट प्रॉफिट" else "Net profit", fmt.format(trade.netProfit), true)
                    TradingValueRow(if (hi) "आपका हिस्सा" else "Your share", fmt.format(trade.clientShare), true)
                    if (trade.remarks.isNotBlank()) Text(trade.remarks, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF6D4CC2).copy(alpha = .08f))) {
                Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(if (hi) "मेरी ट्रेडिंग रेफरल आय" else "My Trading referral income", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(if (hi) "यह केवल ट्रेडिंग रेफरल कमीशन है; ₹500 प्लान कमीशन इसमें शामिल नहीं है।" else "This is Trading referral commission only. ₹500 Plan Commission is not included.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TradingValueRow(if (hi) "कुल बना कमीशन" else "Total accrued", fmt.format(referralEarned), true)
                    TradingValueRow(if (hi) "भुगतान हुआ" else "Paid", fmt.format(referralPaid))
                    TradingValueRow(if (hi) "बाकी भुगतान" else "Balance pending", fmt.format(referralBalance))
                }
            }
        }
        if (commissions.isEmpty()) item { Text(if (hi) "अभी कोई ट्रेडिंग रेफरल कमीशन दर्ज नहीं है।" else "No Trading referral income has been recorded yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(commissions, key = { it.commissionId }) { commission ->
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text((if (hi) "लेवल " else "Level ") + commission.level, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        Text(commission.status, color = if (commission.balanceAmount > 0.009) Color(0xFFB7791F) else Color(0xFF16866A), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium)
                    }
                    TradingValueRow(if (hi) "रेफरल से आय" else "Referral earned", fmt.format(commission.commissionAmount), true)
                    TradingValueRow(if (hi) "भुगतान" else "Paid", fmt.format(commission.paidAmount))
                    TradingValueRow(if (hi) "बैलेंस" else "Balance", fmt.format(commission.balanceAmount))
                    Text("${commission.date}  •  ${commission.clientId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (commission.paidDate.isNotBlank()) Text((if (hi) "भुगतान तिथि: " else "Paid on: ") + commission.paidDate, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun TradingSummaryTile(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, accent: Color, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = .10f))) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(icon, contentDescription = null, tint = accent)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = accent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TradingValueRow(label: String, value: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Text(value, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium, style = MaterialTheme.typography.bodyMedium)
    }
}
