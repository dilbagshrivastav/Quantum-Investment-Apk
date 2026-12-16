package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.example.data.db.RepaymentEntity
import com.example.ui.components.StatCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*

/**
 * AdminRepaymentScreen: Manage member plan repayments (maturity payouts).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminRepaymentScreen(
    members: List<MemberEntity>,
    plans: List<PlanEntity>,
    installments: List<InstallmentEntity>,
    repayments: List<RepaymentEntity>,
    language: String = "en",
    onRecordRepayment: (memberId: String, planId: Long, amount: Double, paymentType: String, txnNumber: String, remarks: String?) -> Unit,
    onReverseRepayment: (RepaymentEntity) -> Unit
) {
    val isHindi = language == "hi"

    var showRecordDialog by remember { mutableStateOf(false) }
    var selectedMemberForPayout by remember { mutableStateOf<MemberEntity?>(null) }
    var selectedPlanForPayout by remember { mutableStateOf<PlanEntity?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val memberMap = remember(members) { members.associateBy { it.memberId } }

    // Repayments Metrics
    val completedRepayments = repayments.filter { it.status == "Completed" }
    val totalRepaymentCompleted = completedRepayments.sumOf { it.amount }.toInt()

    // Members with completed 24-month plans
    val completedPlans = plans.filter { plan ->
        val planInsts = installments.filter { it.planId == plan.planId }
        planInsts.size >= 24 && planInsts.all { it.status == "Paid" }
    }

    // Pending repayments: Completed plans minus those that already have completed repayments
    val repaidPlanIds = completedRepayments.map { it.planId }.toSet()
    val pendingRepaymentPlans = completedPlans.filter { it.planId !in repaidPlanIds }

    val totalRepaymentPendingAmount = pendingRepaymentPlans.sumOf { it.monthlyAmount * it.durationMonths }.toInt()

    // Category metrics
    val maturityRepayments = completedRepayments.filter { it.remarks?.contains("Maturity", ignoreCase = true) == true || it.amount == 13000.0 }
    val luckyDrawRepayments = completedRepayments.filter { it.remarks?.contains("Lucky", ignoreCase = true) == true || it.remarks?.contains("Draw", ignoreCase = true) == true }
    val dividendRepayments = completedRepayments.filter { it.remarks?.contains("Dividend", ignoreCase = true) == true || it.paymentType.contains("Dividend", ignoreCase = true) }
    val refundRepayments = completedRepayments.filter { it.remarks?.contains("Refund", ignoreCase = true) == true || it.remarks?.contains("Exit", ignoreCase = true) == true }

    var categoryFilter by remember { mutableStateOf("All") }

    // Filtered repayments
    val filteredRepayments = remember(repayments, searchQuery, memberMap, categoryFilter) {
        repayments.filter { rep ->
            val member = memberMap[rep.memberId]
            val memberName = member?.name ?: ""
            val matchesSearch = searchQuery.isBlank() ||
                    rep.memberId.contains(searchQuery, ignoreCase = true) ||
                    memberName.contains(searchQuery, ignoreCase = true) ||
                    rep.transactionNumber.contains(searchQuery, ignoreCase = true) ||
                    (rep.remarks?.contains(searchQuery, ignoreCase = true) == true)

            val matchesCategory = when (categoryFilter) {
                "Maturity" -> rep.remarks?.contains("Maturity", ignoreCase = true) == true || rep.amount == 13000.0
                "LuckyDraw" -> rep.remarks?.contains("Lucky", ignoreCase = true) == true || rep.remarks?.contains("Draw", ignoreCase = true) == true
                "Dividend" -> rep.remarks?.contains("Dividend", ignoreCase = true) == true || rep.paymentType.contains("Dividend", ignoreCase = true)
                "Refund" -> rep.remarks?.contains("Refund", ignoreCase = true) == true || rep.remarks?.contains("Exit", ignoreCase = true) == true
                else -> true
            }

            matchesSearch && matchesCategory
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (isHindi) "रिपेमेंट एवं पेआउट प्रबंधन" else "Repayment & Payout Management",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = NavyPrimary
                )
                Text(
                    text = if (isHindi) "13,000 परिपक्वता, लकी ड्रा एवं जमा रिफंड पेआउट्स" else "13,000 Maturity, Lucky Draw & Mid-Term Refund Payouts",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = { showRecordDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = GoldAccent),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("record_repayment_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isHindi) "नया पेआउट" else "+ Record Payout", fontSize = 12.sp, color = NavyPrimary, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Summary Cards Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatCard(
                title = if (isHindi) "कुल रिपेमेंट" else "Total Disbursed",
                value = "₹$totalRepaymentCompleted",
                icon = Icons.Default.CheckCircle,
                color = EmeraldPaid,
                modifier = Modifier.weight(1f)
            )
            StatCard(
                title = if (isHindi) "13k परिपक्वता" else "Maturity (₹13k)",
                value = "₹${maturityRepayments.sumOf { it.amount }.toInt()}",
                icon = Icons.Default.CardMembership,
                color = NavyPrimary,
                modifier = Modifier.weight(1f)
            )
            StatCard(
                title = if (isHindi) "लकी ड्रा पेआउट" else "Lucky Draw",
                value = "₹${luckyDrawRepayments.sumOf { it.amount }.toInt()}",
                icon = Icons.Default.Casino,
                color = GoldAccent,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Category Filter Chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "All" to (if (isHindi) "सभी" else "All"),
                "Maturity" to (if (isHindi) "13k परिपक्वता" else "Maturity ₹13k"),
                "LuckyDraw" to (if (isHindi) "लकी ड्रा" else "Lucky Draw"),
                "Dividend" to (if (isHindi) "डिविडेंड" else "Dividend"),
                "Refund" to (if (isHindi) "जमा रिफंड" else "Mid-Term Refund")
            ).forEach { (catKey, catLabel) ->
                FilterChip(
                    selected = categoryFilter == catKey,
                    onClick = { categoryFilter = catKey },
                    label = { Text(catLabel, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Pending Payout Alert Banner if any
        if (pendingRepaymentPlans.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = AmberPending.copy(alpha = 0.15f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = AmberPending)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isHindi) "⚠️ ${pendingRepaymentPlans.size} सदस्यों का रिपेमेंट ड्यू है!" else "⚠️ ${pendingRepaymentPlans.size} Member(s) Due for Maturity Repayment!",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = NavyPrimary
                        )
                        Text(
                            text = if (isHindi) "इन सदस्यों के 24 महीने का प्लान पूरा हो चुका है।" else "Plans have completed 24 paid installments. Ready for payout disbursement.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(if (isHindi) "Member ID, नाम या Transaction Ref से खोजें..." else "Search Member ID, Name, Ref No...", fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = if (isHindi) "रिपेमेंट हिस्ट्री / ट्रांजैक्शंस (${filteredRepayments.size})" else "Repayment History (${filteredRepayments.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = NavyPrimary
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (filteredRepayments.isEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Box(modifier = Modifier.padding(20.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (isHindi) "कोई रिपेमेंट रिकॉर्ड नहीं मिला।" else "No repayment records found.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filteredRepayments) { rep ->
                    val member = memberMap[rep.memberId]
                    val memberName = member?.name ?: "Member"

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.PriceCheck,
                                        contentDescription = null,
                                        tint = EmeraldPaid,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "$memberName (${rep.memberId})",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = NavyPrimary
                                            )

                                            // Category badge
                                            val isLucky = rep.remarks?.contains("Lucky", ignoreCase = true) == true || rep.remarks?.contains("Draw", ignoreCase = true) == true
                                            val isRefund = rep.remarks?.contains("Refund", ignoreCase = true) == true || rep.remarks?.contains("Exit", ignoreCase = true) == true
                                            val isMaturity13k = rep.amount == 13000.0 || rep.remarks?.contains("Maturity", ignoreCase = true) == true

                                            val (badgeText, badgeColor) = when {
                                                isLucky -> "🎰 Lucky Draw" to GoldAccent
                                                isRefund -> "🔄 Mid-Term Refund" to AmberPending
                                                isMaturity13k -> "🎓 Maturity ₹13k" to EmeraldPaid
                                                else -> "Payout" to NavyPrimary
                                            }

                                            Surface(
                                                color = badgeColor.copy(alpha = 0.15f),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = badgeText,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = badgeColor,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }

                                        Text(
                                            text = "Plan ID: ${rep.planId} | Mode: ${rep.paymentType}",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                StatusBadge(status = rep.status)
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Divider(color = Color.LightGray.copy(alpha = 0.4f))
                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Date: ${rep.repaymentDate}",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Ref No: ${rep.transactionNumber}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NavyPrimary
                                    )
                                    if (!rep.remarks.isNullOrBlank()) {
                                        Text(
                                            text = "Remarks: ${rep.remarks}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "₹${rep.amount.toInt()}",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 16.sp,
                                        color = EmeraldPaid
                                    )

                                    if (rep.status == "Completed") {
                                        TextButton(
                                            onClick = { onReverseRepayment(rep) },
                                            contentPadding = PaddingValues(0.dp)
                                        ) {
                                            Text(
                                                text = if (isHindi) "रिवर्स / संशोधन" else "Reverse / Correct",
                                                fontSize = 11.sp,
                                                color = Color.Red
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal Dialog to Record Repayment Payout
    if (showRecordDialog) {
        val nonAdminMembers = remember(members) { members.filter { !it.isAdmin } }
        var selectedMemberId by remember { mutableStateOf(nonAdminMembers.firstOrNull()?.memberId ?: "") }
        var memberSearchQuery by remember { mutableStateOf("") }
        var payoutType by remember { mutableStateOf("Maturity13k") } // "Maturity13k", "LuckyDraw", "MidTermRefund"
        var amountText by remember { mutableStateOf("13000") }
        var paymentType by remember { mutableStateOf("Bank Transfer") }
        val autoRef = remember { "PAY_${System.currentTimeMillis() % 1000000}" }
        var txnNumber by remember { mutableStateOf(autoRef) }
        var remarks by remember { mutableStateOf("24-Month Plan Maturity Payout (₹13,000)") }
        var errorMessage by remember { mutableStateOf<String?>(null) }

        val selectedMemberPaidInsts = remember(selectedMemberId, installments) {
            installments.filter { it.memberId == selectedMemberId && it.status == "Paid" }
        }
        val totalCollectedSoFar = selectedMemberPaidInsts.sumOf { it.amount }.toInt()
        val paidMonthsCount = selectedMemberPaidInsts.size

        val filteredDialogMembers = remember(nonAdminMembers, memberSearchQuery) {
            if (memberSearchQuery.isBlank()) nonAdminMembers.take(4)
            else nonAdminMembers.filter {
                it.name.contains(memberSearchQuery, ignoreCase = true) ||
                        it.memberId.contains(memberSearchQuery, ignoreCase = true) ||
                        it.mobile.contains(memberSearchQuery)
            }.take(4)
        }

        AlertDialog(
            onDismissRequest = { showRecordDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Payments, contentDescription = null, tint = NavyPrimary)
                    Text(
                        text = if (isHindi) "पेआउट / रिपेमेंट रिकॉर्ड करें" else "Record Payout / Repayment",
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary,
                        fontSize = 18.sp
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (errorMessage != null) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                        ) {
                            Text(
                                errorMessage!!,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }

                    // 1. Member Selector
                    Text(
                        text = if (isHindi) "1. सदस्य चुनें (Select Member) *" else "1. Select Member *",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )

                    OutlinedTextField(
                        value = memberSearchQuery,
                        onValueChange = { memberSearchQuery = it },
                        placeholder = { Text(if (isHindi) "नाम या ID खोजें..." else "Search member name or ID...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    )

                    Column {
                        filteredDialogMembers.forEach { m ->
                            val isSel = selectedMemberId == m.memberId
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp)
                                    .clickable {
                                        selectedMemberId = m.memberId
                                        val p = plans.find { it.memberId == m.memberId }
                                        selectedPlanForPayout = p
                                        if (payoutType == "MidTermRefund") {
                                            val mPaid = installments.filter { it.memberId == m.memberId && it.status == "Paid" }
                                            val mSum = mPaid.sumOf { it.amount }.toInt()
                                            amountText = mSum.toString()
                                            remarks = "Mid-Term Exit Refund (${mPaid.size} Months Paid = ₹$mSum)"
                                        }
                                    },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSel) GoldAccent.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("${m.name} (${m.memberId})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        val mPaidCount = installments.count { it.memberId == m.memberId && it.status == "Paid" }
                                        Text("Paid: $mPaidCount Months (₹${mPaidCount * 500})", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (isSel) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldPaid, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider()

                    // 2. Payout Type Selection
                    Text(
                        text = if (isHindi) "2. पेआउट का प्रकार (Payout Option) *" else "2. Select Payout Option *",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        // Option 1: 13,000 Maturity
                        FilterChip(
                            selected = payoutType == "Maturity13k",
                            onClick = {
                                payoutType = "Maturity13k"
                                amountText = "13000"
                                remarks = "24-Month Plan Maturity Payout (₹13,000)"
                            },
                            label = { Text(if (isHindi) "🎓 13,000 परिपक्वता राशि (24 Month Maturity ₹13k)" else "🎓 13,000 Maturity Amount (Full 24 Mo)", fontSize = 12.sp) },
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Option 2: Lucky Draw Winner
                        FilterChip(
                            selected = payoutType == "LuckyDraw",
                            onClick = {
                                payoutType = "LuckyDraw"
                                amountText = "13000"
                                remarks = "Lucky Draw Winner Payout Settlement"
                            },
                            label = { Text(if (isHindi) "🎰 लकी ड्रा विजेता राशि (Lucky Draw Winner)" else "🎰 Lucky Draw Winner Payout", fontSize = 12.sp) },
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Option 3: Mid-Term Collected Refund
                        FilterChip(
                            selected = payoutType == "MidTermRefund",
                            onClick = {
                                payoutType = "MidTermRefund"
                                amountText = totalCollectedSoFar.toString()
                                remarks = "Mid-Term Exit Refund ($paidMonthsCount Months Paid = ₹$totalCollectedSoFar)"
                            },
                            label = { Text(if (isHindi) "🔄 बीच में जमा रिफंड (Mid-Term Exit Refund: ₹$totalCollectedSoFar)" else "🔄 Mid-Term Exit Refund (Paid: ₹$totalCollectedSoFar)", fontSize = 12.sp) },
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Option 4: Dividend / Profit Share
                        FilterChip(
                            selected = payoutType == "Dividend",
                            onClick = {
                                payoutType = "Dividend"
                                amountText = "500"
                                remarks = "Monthly Asset SIP Dividend / Profit Share Payout"
                            },
                            label = { Text(if (isHindi) "💰 मासिक डिविडेंड / लाभ शेयर (Monthly Dividend / Profit Share)" else "💰 Monthly Dividend / Profit Share", fontSize = 12.sp) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Quick Amount Preset Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SuggestionChip(
                            onClick = {
                                amountText = "13000"
                            },
                            label = { Text("₹13,000", fontSize = 11.sp) }
                        )
                        SuggestionChip(
                            onClick = {
                                amountText = totalCollectedSoFar.toString()
                            },
                            label = { Text("₹$totalCollectedSoFar (Refund)", fontSize = 11.sp) }
                        )
                        SuggestionChip(
                            onClick = {
                                amountText = "12000"
                            },
                            label = { Text("₹12,000", fontSize = 11.sp) }
                        )
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text(if (isHindi) "पेआउट राशि (Payout Amount ₹) *" else "Payout Amount (₹) *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    )

                    OutlinedTextField(
                        value = paymentType,
                        onValueChange = { paymentType = it },
                        label = { Text(if (isHindi) "भुगतान माध्यम (Mode)" else "Payment Mode (Bank/UPI/Cash)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    )

                    OutlinedTextField(
                        value = txnNumber,
                        onValueChange = { txnNumber = it },
                        label = { Text(if (isHindi) "रसीद / Transaction Ref ID *" else "Transaction / Reference ID *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    )

                    OutlinedTextField(
                        value = remarks,
                        onValueChange = { remarks = it },
                        label = { Text(if (isHindi) "विवरण / Remarks" else "Remarks / Notes") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (selectedMemberId.isBlank()) {
                            errorMessage = "Please select a member."
                            return@Button
                        }
                        if (txnNumber.isBlank()) {
                            errorMessage = "Transaction reference ID required."
                            return@Button
                        }
                        val amt = amountText.toDoubleOrNull() ?: 13000.0
                        val targetPlanId = selectedPlanForPayout?.planId ?: plans.find { it.memberId == selectedMemberId }?.planId ?: 1L

                        onRecordRepayment(selectedMemberId, targetPlanId, amt, paymentType, txnNumber, remarks)
                        showRecordDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid),
                    modifier = Modifier.testTag("confirm_payout_button")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isHindi) "पेआउट दर्ज करें" else "Save Payout")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRecordDialog = false }) {
                    Text(if (isHindi) "रद्द करें" else "Cancel")
                }
            }
        )
    }
}
