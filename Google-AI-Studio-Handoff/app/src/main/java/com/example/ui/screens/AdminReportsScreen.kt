package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.InstallmentEntity
import com.example.data.db.MemberEntity
import com.example.data.db.PlanEntity
import com.example.data.db.RepaymentEntity
import com.example.ui.theme.*

/**
 * AdminReportsScreen: Financial & Operational Reports generator.
 * Supports 7 core report types and CSV/Text Export.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminReportsScreen(
    members: List<MemberEntity>,
    plans: List<PlanEntity>,
    installments: List<InstallmentEntity>,
    repayments: List<RepaymentEntity>,
    language: String = "en"
) {
    val isHindi = language == "hi"
    val context = LocalContext.current

    // Report Types:
    // 1. Daily Collection Report
    // 2. Monthly Collection Report
    // 3. Repayment Report
    // 4. Active/Inactive Member Report
    // 5. Completed Plan Report
    // 6. Pending Payment Report
    // 7. Outstanding Liability Report
    var selectedReportType by remember { mutableStateOf("Daily Collection") }
    var searchQuery by remember { mutableStateOf("") }

    val reportTypes = listOf(
        "Daily Collection",
        "Monthly Collection",
        "Repayment Report",
        "Member Status",
        "Completed Plans",
        "Pending Payments",
        "Liability Report"
    )

    val memberMap = remember(members) { members.associateBy { it.memberId } }

    // Generate report table content dynamically based on selected report type
    val rawReportData = remember(selectedReportType, members, plans, installments, repayments) {
        when (selectedReportType) {
            "Daily Collection" -> {
                val paidInsts = installments.filter { it.status == "Paid" }
                paidInsts.map { inst ->
                    val member = memberMap[inst.memberId]
                    listOf(
                        inst.paymentDate ?: "N/A",
                        inst.memberId,
                        member?.name ?: "Unknown",
                        "Month #${inst.monthNumber}",
                        "₹${inst.amount.toInt()}",
                        inst.transactionNumber ?: "N/A"
                    )
                }
            }
            "Monthly Collection" -> {
                val paidInsts = installments.filter { it.status == "Paid" }
                val groupedByMonth = paidInsts.groupBy { it.paymentDate?.take(7) ?: "Unknown" }
                groupedByMonth.map { (month, instList) ->
                    listOf(
                        month,
                        "${instList.size} Installments",
                        "₹${instList.sumOf { it.amount }.toInt()}",
                        "Received & Verified"
                    )
                }
            }
            "Repayment Report" -> {
                repayments.map { rep ->
                    val member = memberMap[rep.memberId]
                    listOf(
                        rep.repaymentDate,
                        rep.memberId,
                        member?.name ?: "Unknown",
                        "₹${rep.amount.toInt()}",
                        rep.paymentType,
                        rep.transactionNumber,
                        rep.status
                    )
                }
            }
            "Member Status" -> {
                members.filter { !it.isAdmin }.map { m ->
                    val mPlans = plans.filter { it.memberId == m.memberId }
                    val activeCount = mPlans.count { it.status == "Active" }
                    listOf(
                        m.memberId,
                        m.name,
                        m.mobile,
                        m.joiningDate,
                        m.status,
                        "$activeCount Running Plan(s)"
                    )
                }
            }
            "Completed Plans" -> {
                plans.filter { it.status == "Completed" }.map { p ->
                    val member = memberMap[p.memberId]
                    val isRepaid = repayments.any { it.planId == p.planId && it.status == "Completed" }
                    listOf(
                        "Plan #${p.planId}",
                        p.memberId,
                        member?.name ?: "Unknown",
                        "24/24 Paid",
                        "₹${(p.monthlyAmount * p.durationMonths).toInt()}",
                        if (isRepaid) "Repayment Done" else "Repayment Pending"
                    )
                }
            }
            "Pending Payments" -> {
                installments.filter { it.status == "Pending" }.map { inst ->
                    val member = memberMap[inst.memberId]
                    listOf(
                        inst.dueDate,
                        inst.memberId,
                        member?.name ?: "Unknown",
                        "Month #${inst.monthNumber}",
                        "₹${inst.amount.toInt()}",
                        "Overdue / Pending"
                    )
                }
            }
            "Liability Report" -> {
                plans.map { p ->
                    val member = memberMap[p.memberId]
                    val pInsts = installments.filter { it.planId == p.planId }
                    val paidAmt = pInsts.filter { it.status == "Paid" }.sumOf { it.amount }.toInt()
                    val totalTarget = (p.monthlyAmount * p.durationMonths).toInt()
                    val isRepaid = repayments.any { it.planId == p.planId && it.status == "Completed" }
                    listOf(
                        "Plan #${p.planId}",
                        p.memberId,
                        member?.name ?: "Unknown",
                        "Collected: ₹$paidAmt",
                        "Maturity Target: ₹$totalTarget",
                        if (isRepaid) "Cleared" else "Outstanding"
                    )
                }
            }
            else -> emptyList()
        }
    }

    val reportData = remember(rawReportData, searchQuery) {
        if (searchQuery.isBlank()) rawReportData
        else rawReportData.filter { row ->
            row.any { col -> col.contains(searchQuery, ignoreCase = true) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (isHindi) "वित्तीय रिपोर्ट" else "Financial Reports",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = NavyPrimary
                )
                Text(
                    text = if (isHindi) "Quantum Investment रिपोर्ट जनरेटर एवं निर्यात" else "Quantum Investment audit & statement reports",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val csvString = buildString {
                            reportData.forEach { row ->
                                append(row.joinToString(","))
                                append("\n")
                            }
                        }
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Report Excel CSV", csvString))
                        Toast.makeText(context, "Excel (CSV) copied to clipboard!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("export_excel_btn")
                ) {
                    Text(if (isHindi) "Excel (CSV)" else "Export Excel", fontSize = 11.sp, color = NavyPrimary, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        val txtString = buildString {
                            append("--- $selectedReportType Report ---\n\n")
                            reportData.forEach { row ->
                                append(row.joinToString(" | "))
                                append("\n")
                            }
                        }
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Report PDF", txtString))
                        Toast.makeText(context, "PDF (Text) copied to clipboard!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("export_pdf_btn")
                ) {
                    Text(if (isHindi) "PDF (Text)" else "Export PDF", fontSize = 11.sp, color = Color.White)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Report Category Selector Chips
        ScrollableTabRow(
            selectedTabIndex = reportTypes.indexOf(selectedReportType).coerceAtLeast(0),
            edgePadding = 0.dp,
            containerColor = Color.Transparent,
            divider = {}
        ) {
            reportTypes.forEach { type ->
                Tab(
                    selected = selectedReportType == type,
                    onClick = { selectedReportType = type },
                    text = {
                        Text(
                            text = type,
                            fontWeight = if (selectedReportType == type) FontWeight.Bold else FontWeight.Normal,
                            color = if (selectedReportType == type) NavyPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Search Bar for Report Rows
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(if (isHindi) "रिपोर्ट में खोजें (नाम, Member ID, दिनांक, राशि)..." else "Search report (Name, ID, Date, Amount)...", fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = NavyPrimary) },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear", tint = Color.Gray)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("report_search_input")
        )

        Spacer(modifier = Modifier.height(12.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = NavyPrimary),
            shape = RoundedCornerShape(14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = selectedReportType.uppercase(),
                        fontWeight = FontWeight.ExtraBold,
                        color = GoldLight,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "Total Entries: ${reportData.size}",
                        color = Color.White,
                        fontSize = 12.sp
                    )
                }

                Icon(Icons.Default.Summarize, contentDescription = null, tint = GoldAccent)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Table / Data List
        if (reportData.isEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (isHindi) "इस रिपोर्ट के लिए कोई डेटा उपलब्ध नहीं है।" else "No data available for this report.",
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
                items(reportData) { row ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = row.firstOrNull() ?: "",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = NavyPrimary
                                )
                                Text(
                                    text = row.getOrNull(row.size - 2) ?: "",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    color = EmeraldPaid
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = row.drop(1).dropLast(1).joinToString(" • "),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Status / Remarks: ${row.lastOrNull() ?: ""}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NavyLight
                            )
                        }
                    }
                }
            }
        }
    }
}
