package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.InstallmentEntity
import com.example.data.db.MemberEntity
import com.example.data.db.PlanEntity
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.NavyPrimary
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordPaymentDialog(
    members: List<MemberEntity>,
    plans: List<PlanEntity>,
    installments: List<InstallmentEntity>,
    preselectedMember: MemberEntity? = null,
    language: String = "en",
    onDismiss: () -> Unit,
    onConfirmPayment: (
        memberId: String,
        planId: Long,
        monthNumber: Int,
        amount: Double,
        paymentDate: String,
        txnNumber: String,
        paymentType: String,
        remarks: String?
    ) -> Unit
) {
    val isHindi = language == "hi"
    val nonAdminMembers = remember(members) { members.filter { !it.isAdmin } }

    var selectedMemberId by remember { mutableStateOf(preselectedMember?.memberId ?: nonAdminMembers.firstOrNull()?.memberId ?: "") }
    var searchQuery by remember { mutableStateOf("") }
    
    val selectedMember = nonAdminMembers.find { it.memberId == selectedMemberId }
    val memberPlans = remember(selectedMemberId, plans) { plans.filter { it.memberId == selectedMemberId } }
    var selectedPlanId by remember(selectedMemberId, memberPlans) { mutableStateOf(memberPlans.firstOrNull()?.planId ?: 0L) }

    val memberInstallments = remember(selectedPlanId, installments) { installments.filter { it.planId == selectedPlanId } }
    
    val todayFormatted = remember { LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy")) }
    
    var selectedMonths by remember(selectedPlanId) { mutableStateOf(setOf<Int>()) }
    var monthDates by remember(selectedPlanId) { mutableStateOf(mapOf<Int, String>()) }
    
    LaunchedEffect(selectedPlanId, memberInstallments) {
        val firstPending = memberInstallments.firstOrNull { it.status == "Pending" || it.status == "Late" || it.status == "Unpaid" }?.monthNumber
        if (firstPending != null) {
            selectedMonths = setOf(firstPending)
            monthDates = mapOf(firstPending to todayFormatted)
        } else {
            selectedMonths = emptySet()
            monthDates = emptyMap()
        }
    }
    
    var amountInput by remember { mutableStateOf("500") }
    
    val randomTxn = remember { "TXN${System.currentTimeMillis() % 1000000}" }
    var txnInput by remember { mutableStateOf(randomTxn) }
    
    var selectedPaymentType by remember { mutableStateOf("UPI") }
    var remarksInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var sendWhatsAppReceipt by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.AddCard, contentDescription = null, tint = NavyPrimary)
                Text(
                    text = if (isHindi) "➕ नया सदस्य भुगतान जोड़ें" else "➕ Record Member Payment",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = NavyPrimary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (errorMessage != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage ?: "",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Member Selection Field
                Text(
                    text = if (isHindi) "1. सदस्य चुनें (Select Member) *" else "1. Select Member *",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = NavyPrimary
                )

                if (preselectedMember != null) {
                    Surface(
                        color = NavyPrimary.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(preselectedMember.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("ID: ${preselectedMember.memberId} | Mob: ${preselectedMember.mobile}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldPaid)
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(if (isHindi) "सदस्य नाम या ID खोजें..." else "Search member name or ID...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    )

                    val filteredM = nonAdminMembers.filter { m ->
                        searchQuery.isBlank() ||
                                m.name.contains(searchQuery, ignoreCase = true) ||
                                m.memberId.contains(searchQuery, ignoreCase = true) ||
                                m.mobile.contains(searchQuery)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        filteredM.take(3).forEach { m ->
                            val isSel = selectedMemberId == m.memberId
                            FilterChip(
                                selected = isSel,
                                onClick = {
                                    selectedMemberId = m.memberId
                                    val firstPlan = plans.firstOrNull { it.memberId == m.memberId }
                                    selectedPlanId = firstPlan?.planId ?: 0L
                                },
                                label = { Text("${m.name} (${m.memberId})", fontSize = 11.sp) }
                            )
                        }
                    }
                }

                HorizontalDivider()

                // Month Selection Grid
                Text(
                    text = if (isHindi) "महीने चुनें (Select Months) *" else "Select Months *",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = NavyPrimary
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val chunks = (1..24).chunked(4)
                    chunks.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            rowItems.forEach { month ->
                                val isPaid = memberInstallments.find { it.monthNumber == month }?.status == "Paid"
                                val isSelected = selectedMonths.contains(month)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        if (!isPaid) {
                                            if (isSelected) {
                                                selectedMonths = selectedMonths - month
                                                monthDates = monthDates - month
                                            } else {
                                                selectedMonths = selectedMonths + month
                                                monthDates = monthDates + (month to todayFormatted)
                                            }
                                        }
                                    },
                                    label = { Text("M$month", fontSize = 11.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center) },
                                    enabled = !isPaid,
                                    modifier = Modifier.weight(1f),
                                    colors = FilterChipDefaults.filterChipColors(
                                        disabledContainerColor = EmeraldPaid.copy(alpha = 0.2f),
                                        disabledLabelColor = EmeraldPaid,
                                        selectedContainerColor = NavyPrimary,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                            repeat(4 - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = { Text(if (isHindi) "राशि प्रति माह (₹) *" else "Amount per month (₹) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                if (selectedMonths.isNotEmpty()) {
                    Text(
                        text = if (isHindi) "चुने गए महीनों की भुगतान तिथियां *" else "Payment Dates for Selected Months *",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = NavyPrimary
                    )
                    selectedMonths.sorted().forEach { month ->
                        OutlinedTextField(
                            value = monthDates[month] ?: "",
                            onValueChange = { newDate -> monthDates = monthDates + (month to newDate) },
                            label = { Text(if (isHindi) "महीना $month तिथि (DD-MM-YYYY)" else "Month $month Date (DD-MM-YYYY)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        )
                    }
                }

                // Payment Type Chips
                Text(
                    text = if (isHindi) "भुगतान का प्रकार (Payment Method) *" else "Payment Method *",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = NavyPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("UPI", "Bank Transfer", "Cash", "Cheque").forEach { pType ->
                        FilterChip(
                            selected = selectedPaymentType == pType,
                            onClick = { selectedPaymentType = pType },
                            label = { Text(pType, fontSize = 11.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                OutlinedTextField(
                    value = txnInput,
                    onValueChange = { txnInput = it },
                    label = { Text(if (isHindi) "रसीद / Txn ID *" else "Receipt / Txn ID *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                OutlinedTextField(
                    value = remarksInput,
                    onValueChange = { remarksInput = it },
                    label = { Text(if (isHindi) "टिप्पणी / Notes" else "Remarks / Notes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                val context = androidx.compose.ui.platform.LocalContext.current

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = sendWhatsAppReceipt,
                        onCheckedChange = { sendWhatsAppReceipt = it }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isHindi) "📲 सदस्य को व्हाट्सएप पर रसीद भेजें" else "📲 Send WhatsApp Receipt to Member",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF166534)
                    )
                }
            }
        },
        confirmButton = {
            val context = androidx.compose.ui.platform.LocalContext.current
            Button(
                onClick = {
                    val months = selectedMonths.toList().sorted()
                    val amt = amountInput.toDoubleOrNull()
                    if (selectedMemberId.isBlank()) {
                        errorMessage = if (isHindi) "कृपया सदस्य चुनें" else "Please select a member"
                    } else if (months.isEmpty()) {
                        errorMessage = if (isHindi) "कम से कम एक महीना चुनें" else "Please select at least one month"
                    } else if (amt == null || amt <= 0) {
                        errorMessage = if (isHindi) "अमान्य राशि" else "Invalid amount"
                    } else if (monthDates.values.any { it.isBlank() }) {
                        errorMessage = if (isHindi) "सभी चुने गए महीनों के लिए भुगतान तिथि दर्ज करें" else "Please enter payment date for all selected months"
                    } else {
                        val finalTxn = txnInput.ifBlank { "TXN${System.currentTimeMillis() % 1000000}" }
                        
                        var currentPaidCount = memberInstallments.count { it.status == "Paid" }
                        var currentTotalPaid = memberInstallments.filter { it.status == "Paid" }.sumOf { it.amount.toInt() }
                        
                        months.forEach { monthNum ->
                            val pDate = monthDates[monthNum] ?: todayFormatted
                            onConfirmPayment(
                                selectedMemberId,
                                selectedPlanId,
                                monthNum,
                                amt,
                                pDate,
                                finalTxn,
                                selectedPaymentType,
                                remarksInput.ifBlank { null }
                            )

                            if (selectedMember != null && sendWhatsAppReceipt) {
                                val tempInst = InstallmentEntity(
                                    installmentId = 0L,
                                    planId = selectedPlanId,
                                    memberId = selectedMemberId,
                                    monthNumber = monthNum,
                                    amount = amt,
                                    dueDate = "10th of Month",
                                    paymentDate = pDate,
                                    status = "Paid",
                                    transactionNumber = finalTxn,
                                    remarks = "$selectedPaymentType ${remarksInput.ifBlank { "" }}"
                                )
                                currentPaidCount += 1
                                currentTotalPaid += amt.toInt()
                                val remaining = 12000 - currentTotalPaid

                                com.example.util.WhatsAppHelper.sendPaymentReceipt(
                                    context = context,
                                    member = selectedMember,
                                    installment = tempInst,
                                    totalPaidMonths = currentPaidCount,
                                    totalPaidAmount = currentTotalPaid,
                                    remainingAmount = remaining.coerceAtLeast(0),
                                    isHindi = isHindi
                                )
                            }
                        }
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid),
                modifier = Modifier.testTag("confirm_record_payment_button")
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isHindi) "भुगतान दर्ज करें एवं शीट सिंक करें" else "Record Payment & Sync")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isHindi) "रद्द करें" else "Cancel")
            }
        }
    )
}
