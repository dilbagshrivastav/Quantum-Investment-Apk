package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.MemberEntity
import com.example.ui.viewmodel.SchemeCommissionModel
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminSchemeCommissionScreen(
    members: List<MemberEntity>,
    entries: List<SchemeCommissionModel>,
    language: String,
    onRecordEarned: (String, Double, String, String) -> Unit,
    onPayCommission: (String, Double, String, String, String, String) -> Unit
) {
    val hi = language == "hi"
    val currency = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply { maximumFractionDigits = 0 }
    var search by remember { mutableStateOf("") }
    var selectedMember by remember { mutableStateOf<MemberEntity?>(null) }
    var dialogMode by remember { mutableStateOf("EARN") }
    var amount by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("UPI") }
    var txn by remember { mutableStateOf("") }
    var remarks by remember { mutableStateOf("") }
    var showHistory by remember { mutableStateOf(false) }

    val activeMembers = members.filter { !it.isAdmin }
    val rows = activeMembers.filter { it.name.contains(search, true) || it.memberId.contains(search, true) || it.mobile.contains(search) }
        .map { member ->
            val own = entries.filter { it.memberId.equals(member.memberId, true) }
            val earned = own.filter { it.entryType.equals("EARNED", true) }.sumOf { it.amount }
            val paid = own.filter { it.entryType.equals("PAID", true) }.sumOf { it.amount }
            CommissionRow(member, earned, paid, (earned - paid).coerceAtLeast(0.0))
        }
    val totalEarned = entries.filter { it.entryType.equals("EARNED", true) }.sumOf { it.amount }
    val totalPaid = entries.filter { it.entryType.equals("PAID", true) }.sumOf { it.amount }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (hi) "₹500 मासिक प्लान कमीशन" else "₹500 Monthly Plan Commission", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(if (hi) "यह ट्रेडिंग कमीशन से अलग रिकॉर्ड है। अर्जित कमीशन और हर भुगतान अलग-अलग Google Sheet में दर्ज होगा।" else "Separate from trading commissions. Every earned amount and payout is recorded as an individual Google Sheet entry.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryCard(if (hi) "कुल बना" else "Total Earned", currency.format(totalEarned), Modifier.weight(1f))
            SummaryCard(if (hi) "कुल दिया" else "Total Paid", currency.format(totalPaid), Modifier.weight(1f))
            SummaryCard(if (hi) "बाकी" else "Pending", currency.format((totalEarned-totalPaid).coerceAtLeast(0.0)), Modifier.weight(1f))
        }
        OutlinedTextField(search, { search = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text(if (hi) "नाम / ID / मोबाइल खोजें" else "Search name / ID / mobile") }, leadingIcon = { Icon(Icons.Default.Search, null) })
        LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            items(rows, key = { it.member.memberId }) { row ->
                Card(shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${row.member.name}  •  ${row.member.memberId}", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) { Text(if (hi) "कमीशन बना" else "Earned", style = MaterialTheme.typography.labelSmall); Text(currency.format(row.earned), fontWeight = FontWeight.SemiBold) }
                            Column(Modifier.weight(1f)) { Text(if (hi) "भुगतान" else "Paid", style = MaterialTheme.typography.labelSmall); Text(currency.format(row.paid), fontWeight = FontWeight.SemiBold) }
                            Column(Modifier.weight(1f)) { Text(if (hi) "बाकी" else "Pending", style = MaterialTheme.typography.labelSmall); Text(currency.format(row.pending), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { selectedMember=row.member; dialogMode="EARN"; amount=""; remarks=""; txn=""; showHistory=false }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Add, null); Spacer(Modifier.width(4.dp)); Text(if (hi) "कमीशन दर्ज" else "Record Earned")
                            }
                            Button(onClick = { selectedMember=row.member; dialogMode="PAY"; amount=row.pending.toString(); remarks=""; txn=""; showHistory=false }, enabled=row.pending>0.0, modifier=Modifier.weight(1f)) {
                                Icon(Icons.Default.Payments, null); Spacer(Modifier.width(4.dp)); Text(if (hi) "भुगतान दर्ज" else "Record Payout")
                            }
                        }
                        TextButton(onClick = { selectedMember=row.member; showHistory=true }) { Text(if (hi) "लेन-देन इतिहास देखें" else "View ledger history") }
                    }
                }
            }
        }
    }

    val member = selectedMember
    if (member != null) {
        val ledger = entries.filter { it.memberId.equals(member.memberId, true) }.sortedByDescending { it.date }
        AlertDialog(
            onDismissRequest = { selectedMember=null },
            title = { Text(if (showHistory) (if (hi) "कमीशन लेजर" else "Commission Ledger") else if (dialogMode=="EARN") (if (hi) "कमीशन दर्ज करें" else "Record Commission Earned") else (if (hi) "कमीशन भुगतान दर्ज करें" else "Record Commission Payout")) },
            text = {
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text("${member.name} • ${member.memberId}", fontWeight=FontWeight.Bold)
                    if (showHistory) {
                        if (ledger.isEmpty()) Text(if (hi) "कोई रिकॉर्ड नहीं।" else "No ledger entries yet.")
                        else LazyColumn(Modifier.heightIn(max=320.dp)) {
                            items(ledger) { item ->
                                Text("${item.entryType}  ${currency.format(item.amount)}  •  ${item.date}", fontWeight=FontWeight.SemiBold)
                                if (item.paymentMethod.isNotBlank() || item.transactionNumber.isNotBlank()) Text("${item.paymentMethod} ${item.transactionNumber}", style=MaterialTheme.typography.bodySmall)
                                if (item.remarks.isNotBlank()) Text(item.remarks, style=MaterialTheme.typography.bodySmall)
                                HorizontalDivider()
                            }
                        }
                    } else {
                        OutlinedTextField(amount, { amount=it }, label={Text(if (hi) "राशि ₹" else "Amount ₹")}, singleLine=true)
                        if (dialogMode=="PAY") {
                            OutlinedTextField(method, {method=it}, label={Text(if (hi) "भुगतान माध्यम" else "Payment method")}, singleLine=true)
                            OutlinedTextField(txn, {txn=it}, label={Text(if (hi) "UPI / बैंक रेफरेंस" else "UPI / bank reference")}, singleLine=true)
                        }
                        OutlinedTextField(remarks, {remarks=it}, label={Text(if (hi) "टिप्पणी" else "Remarks")})
                    }
                }
            },
            confirmButton = {
                if (showHistory) TextButton(onClick={selectedMember=null}) { Text(if (hi) "बंद करें" else "Close") }
                else Button(onClick={
                    val value=amount.toDoubleOrNull()
                    if(value!=null && value>0.0) {
                        val today=SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
                        if(dialogMode=="EARN") onRecordEarned(member.memberId,value,today,remarks)
                        else onPayCommission(member.memberId,value,today,method,txn,remarks)
                        selectedMember=null
                    }
                }, enabled=(amount.toDoubleOrNull() ?: 0.0)>0.0) { Text(if (hi) "Google Sheet में सेव करें" else "Save to Google Sheet") }
            },
            dismissButton = { if(!showHistory) TextButton(onClick={selectedMember=null}) { Text(if (hi) "रद्द करें" else "Cancel") } }
        )
    }
}

private data class CommissionRow(val member: MemberEntity, val earned: Double, val paid: Double, val pending: Double)

@Composable
private fun SummaryCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(10.dp)) {
            Text(title, style=MaterialTheme.typography.labelSmall)
            Text(value, fontWeight=FontWeight.Bold, style=MaterialTheme.typography.titleSmall)
        }
    }
}
