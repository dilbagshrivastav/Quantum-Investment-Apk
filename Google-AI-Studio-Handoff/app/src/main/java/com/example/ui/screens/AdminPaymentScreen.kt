package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.InstallmentEntity
import com.example.data.db.MemberEntity
import com.example.data.db.PlanEntity
import com.example.ui.components.StatusBadge
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.AmberPending
import androidx.compose.ui.graphics.Color
import java.time.LocalDate
import java.time.format.DateTimeFormatter

val RoseLate = Color(0xFFE57373)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPaymentScreen(
    members: List<MemberEntity>,
    plans: List<PlanEntity>,
    installments: List<InstallmentEntity>,
    language: String = "en",
    onUpdateInstallment: (InstallmentEntity) -> Unit,
    onRecordNewPayment: ((memberId: String, planId: Long, monthNumber: Int, amount: Double, paymentDate: String, txnNumber: String, paymentType: String, remarks: String?) -> Unit)? = null
) {
    val isHindi = language == "hi"

    var selectedMemberId by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedInstallmentForEdit by remember { mutableStateOf<InstallmentEntity?>(null) }
    var showRecordPaymentModal by remember { mutableStateOf(false) }

    val nonAdminMembers = members.filter { !it.isAdmin }
    val filteredMembers = nonAdminMembers.filter { m ->
        searchQuery.isBlank() ||
                m.name.contains(searchQuery, ignoreCase = true) ||
                m.memberId.contains(searchQuery, ignoreCase = true)
    }

    val selectedMember = nonAdminMembers.find { it.memberId == selectedMemberId }
    val memberPlans = plans.filter { it.memberId == selectedMemberId }
    var selectedPlanId by remember(selectedMemberId, memberPlans) { mutableStateOf(memberPlans.firstOrNull()?.planId) }
    val selectedPlan = memberPlans.find { it.planId == selectedPlanId }
    val planInstallments = installments.filter { it.planId == selectedPlanId }

    val todayStr = remember { LocalDate.now().format(DateTimeFormatter.ofPattern("dd MMM yyyy")) }
    val monthStr = remember { LocalDate.now().format(DateTimeFormatter.ofPattern("MMM yyyy")) }

    val todayCollection = installments.filter { it.status == "Paid" && it.paymentDate == todayStr }.sumOf { it.amount.toInt() }
    val monthCollection = installments.filter { it.status == "Paid" && it.paymentDate?.contains(monthStr) == true }.sumOf { it.amount.toInt() }
    val totalCollection = installments.filter { it.status == "Paid" }.sumOf { it.amount.toInt() }
    val pendingCount = installments.count { it.status == "Pending" }
    
    val lateCount = installments.count { it.status == "Late" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isHindi) "एडमिन - भुगतान प्रबंधन" else "Payment Management",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = NavyPrimary
                )
                Text(
                    text = if (isHindi) "सदस्यों के भुगतान रिकॉर्ड दर्ज एवं सिंक करें" else "Record & manage member payments",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = { showRecordPaymentModal = true },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("record_payment_top_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isHindi) "भुगतान जोड़ें" else "Record Payment",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Dashboard Summary Stats
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = EmeraldPaid.copy(alpha = 0.1f))) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(if (isHindi) "आज की कुल आय" else "Today's Collection", fontSize = 11.sp, color = EmeraldPaid)
                            Text("₹$todayCollection", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = EmeraldPaid)
                        }
                    }
                    Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = EmeraldPaid.copy(alpha = 0.1f))) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(if (isHindi) "इस महीने की आय" else "Month Collection", fontSize = 11.sp, color = EmeraldPaid)
                            Text("₹$monthCollection", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = EmeraldPaid)
                        }
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = NavyPrimary.copy(alpha = 0.1f))) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(if (isHindi) "कुल आय (Total)" else "Total Collection", fontSize = 11.sp, color = NavyPrimary)
                            Text("₹$totalCollection", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = NavyPrimary)
                        }
                    }
                    Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = AmberPending.copy(alpha = 0.1f))) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(if (isHindi) "लंबित किश्तें" else "Pending Installments", fontSize = 11.sp, color = AmberPending)
                            Text("$pendingCount", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = AmberPending)
                        }
                    }
                    Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = RoseLate.copy(alpha = 0.1f))) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(if (isHindi) "देर से भुगतान" else "Late Payments", fontSize = 11.sp, color = RoseLate)
                            Text("$lateCount", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = RoseLate)
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                Divider()
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Step 1: Member Selector Search Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = if (isHindi) "1. किश्त दर्ज करने के लिए सदस्य चुनें:" else "1. Select Member to Record Payment:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(if (isHindi) "सदस्य नाम या ID दर्ज करें..." else "Type Member Name or ID...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("payment_member_search"),
                            shape = RoundedCornerShape(8.dp)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            filteredMembers.take(4).forEach { m ->
                                val isSelected = selectedMemberId == m.memberId
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedMemberId = m.memberId
                                        selectedPlanId = plans.firstOrNull { it.memberId == m.memberId }?.planId
                                    },
                                    label = { Text("${m.name} (${m.memberId})", fontSize = 12.sp) },
                                    modifier = Modifier.testTag("select_member_chip_${m.memberId}")
                                )
                            }
                        }
                    }
                }
            }

            if (selectedMember != null) {
                // Step 2: Plan Selector
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = if (isHindi) "2. सदस्य का प्लान चुनें:" else "2. Select Member Plan:",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            if (memberPlans.isEmpty()) {
                                Text(if (isHindi) "इस सदस्य का कोई प्लान सक्रिय नहीं है।" else "No active plan for this member.")
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    memberPlans.forEach { p ->
                                        FilterChip(
                                            selected = selectedPlanId == p.planId,
                                            onClick = { selectedPlanId = p.planId },
                                            label = { Text("Plan #${p.planNumber} (${p.status})") },
                                            modifier = Modifier.testTag("select_plan_chip_${p.planNumber}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Step 3: Installments 24 Months Breakdown
                if (selectedPlan != null) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isHindi) "Plan #${selectedPlan.planNumber} के 24 महीनों के रिकॉर्ड्स:" else "Plan #${selectedPlan.planNumber} Installments:",
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary
                            )

                            Text(
                                text = "Member: ${selectedMember.memberId}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    items(planInstallments) { inst ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedInstallmentForEdit = inst }
                                .testTag("admin_installment_row_${inst.monthNumber}"),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(18.dp))
                                    Column {
                                        Text(
                                            text = "Month ${inst.monthNumber} (₹${inst.amount.toInt()})",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = "Due: ${inst.dueDate} ${if (inst.paymentDate != null) "| Paid: " + inst.paymentDate else ""}",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (!inst.transactionNumber.isNullOrBlank()) {
                                            Text(
                                                text = "Txn ID: ${inst.transactionNumber}",
                                                fontSize = 11.sp,
                                                color = NavyPrimary
                                            )
                                        }
                                    }
                                }

                                StatusBadge(status = inst.status)
                            }
                        }
                    }
                }
            } else {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Text(
                            text = if (isHindi) "कृपया ऊपर दिए गए विकल्प से किसी सदस्य को चुनें।" else "Please select a member above to manage payment records.",
                            modifier = Modifier.padding(20.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }

        selectedInstallmentForEdit?.let { inst ->
            val instMember = members.find { it.memberId == inst.memberId } ?: selectedMember
            val paidCount = planInstallments.count { it.status == "Paid" }
            val paidTotal = planInstallments.filter { it.status == "Paid" }.sumOf { it.amount.toInt() }
            val remaining = (12000 - paidTotal).coerceAtLeast(0)

            PaymentDetailDialog(
                installment = inst,
                member = instMember,
                totalPaidMonths = paidCount,
                totalPaidAmount = paidTotal,
                remainingAmount = remaining,
                isAdmin = true,
                language = language,
                onDismiss = { selectedInstallmentForEdit = null },
                onUpdateStatus = { updatedInst, newStatus, date, txn, remarks ->
                    onUpdateInstallment(
                        updatedInst.copy(
                            status = newStatus,
                            paymentDate = if (newStatus == "Paid") date else null,
                            transactionNumber = if (newStatus == "Paid") txn else null,
                            remarks = remarks
                        )
                    )
                }
            )
        }

        if (showRecordPaymentModal) {
            RecordPaymentDialog(
                members = members,
                plans = plans,
                installments = installments,
                preselectedMember = selectedMember,
                language = language,
                onDismiss = { showRecordPaymentModal = false },
                onConfirmPayment = { memberId, planId, monthNumber, amount, paymentDate, txnNumber, paymentType, remarks ->
                    if (onRecordNewPayment != null) {
                        onRecordNewPayment(memberId, planId, monthNumber, amount, paymentDate, txnNumber, paymentType, remarks)
                    } else {
                        val instToUpdate = installments.find { it.memberId == memberId && it.monthNumber == monthNumber }
                        if (instToUpdate != null) {
                            onUpdateInstallment(
                                instToUpdate.copy(
                                    status = "Paid",
                                    amount = amount,
                                    paymentDate = paymentDate,
                                    transactionNumber = txnNumber,
                                    remarks = remarks
                                )
                            )
                        }
                    }
                }
            )
        }
    }
}
