package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import com.example.ui.components.ManageAnnouncementsDialog
import com.example.ui.theme.*
import com.example.ui.viewmodel.WinnerModel
import com.example.ui.viewmodel.AnnouncementModel

/**
 * AdminDashboardScreen: Real-time 11 KPI Cards, Alerts, Quick Actions, and Payment Feeds.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    onNavigateToAssets: () -> Unit = {},
    onNavigateToBulkSip: () -> Unit = {},
    allMembers: List<MemberEntity> = emptyList(),
    allPlans: List<PlanEntity> = emptyList(),
    allInstallments: List<InstallmentEntity> = emptyList(),
    allRepayments: List<RepaymentEntity> = emptyList(),
    thisMonthWinner: WinnerModel? = null,
    allWinners: List<WinnerModel> = emptyList(),
    allAnnouncements: List<AnnouncementModel> = emptyList(),
    activeAnnouncement: AnnouncementModel? = null,
    language: String = "en",
    isSyncing: Boolean = false,
    syncMessage: String? = null,
    onFetchGoogleSheets: () -> Unit = {},
    onAddMemberClick: () -> Unit = {},
    onRecordPaymentClick: () -> Unit = {},
    onNavigateToRepayments: () -> Unit = {},
    onNavigateToReports: () -> Unit = {},
    onNavigateToAuditLogs: () -> Unit = {},
    onNavigateToMembers: () -> Unit = {},
    onSelectInstallment: ((InstallmentEntity) -> Unit)? = null,
    onDeclareWinner: ((String, String, String, String, String) -> Unit)? = null,
    onUpdateWinnerEntry: ((String, WinnerModel, Boolean) -> Unit)? = null,
    onDeleteWinnerEntry: ((String) -> Unit)? = null,
    onSetActiveWinner: ((WinnerModel) -> Unit)? = null,
    onSaveNewAnnouncement: ((String, String, String, Boolean, String) -> Unit)? = null,
    onUpdateAnnouncement: ((AnnouncementModel) -> Unit)? = null,
    onDeleteAnnouncement: ((String) -> Unit)? = null,
    onSetActiveAnnouncement: ((AnnouncementModel) -> Unit)? = null
) {
    val isHindi = language == "hi"

    var showDeclareWinnerDialog by remember { mutableStateOf(false) }
    var showManageWinnersDialog by remember { mutableStateOf(false) }
    var showManageAnnouncementsDialog by remember { mutableStateOf(false) }
    var editingWinnerEntry by remember { mutableStateOf<WinnerModel?>(null) }
    var isNewWinnerEntry by remember { mutableStateOf(false) }
    var selectedStatDetail by remember { mutableStateOf<String?>(null) }

    var winnerMemberIdInput by remember { mutableStateOf(thisMonthWinner?.memberId ?: "") }
    var winnerNameInput by remember { mutableStateOf(thisMonthWinner?.name ?: "") }
    var winnerMonthInput by remember { mutableStateOf(thisMonthWinner?.monthName ?: "Month 8 (August 2026)") }
    var winnerPrizeInput by remember { mutableStateOf(thisMonthWinner?.prizeAmount ?: "₹12,000") }
    var winnerRemarksInput by remember { mutableStateOf(thisMonthWinner?.remarks ?: "Committee Lucky Draw Winner") }

    LaunchedEffect(showDeclareWinnerDialog, thisMonthWinner) {
        if (showDeclareWinnerDialog) {
            winnerMemberIdInput = thisMonthWinner?.memberId ?: (allMembers.firstOrNull { !it.isAdmin }?.memberId ?: "QI1001")
            winnerNameInput = thisMonthWinner?.name ?: (allMembers.firstOrNull { !it.isAdmin }?.name ?: "Member")
            winnerMonthInput = thisMonthWinner?.monthName ?: "Month 8 (August 2026)"
            winnerPrizeInput = thisMonthWinner?.prizeAmount ?: "₹12,000"
            winnerRemarksInput = thisMonthWinner?.remarks ?: "Committee Lucky Draw Winner"
        }
    }

    // 1. Calculate Real-Time Dashboard Statistics
    val nonAdminMembers = allMembers.filter { !it.isAdmin }
    val totalMembers = nonAdminMembers.size

    // Active Members = Jinka plan abhi running hai
    val activeMembers = nonAdminMembers.count { m -> allPlans.any { it.memberId == m.memberId && it.status == "Active" } }

    // Completed Members = Jinka plan complete ho chuka hai
    val completedMembers = nonAdminMembers.count { m -> allPlans.any { it.memberId == m.memberId && it.status == "Completed" } && allPlans.none { it.memberId == m.memberId && it.status == "Active" } }

    // Inactive Members = members who are neither active nor completed
    val inactiveMembers = totalMembers - activeMembers - completedMembers

    val newMembersCount = nonAdminMembers.count { it.joiningDate.contains("2026") || it.joiningDate.contains("08-2026") }

    val runningPlans = allPlans.count { it.status == "Active" }
    val completedPlans = allPlans.count { it.status == "Completed" }

    // Total Collection = Verified payments ka total
    val paidInstallments = allInstallments.filter { it.status == "Paid" }
    val pendingInstallments = allInstallments.filter { it.status == "Pending" }
    val totalPaymentCollected = paidInstallments.sumOf { it.amount }.toInt()

    // Total Repayment = Completed repayments ka total
    val completedRepaymentsList = allRepayments.filter { it.status == "Completed" }
    val totalRepaymentDone = completedRepaymentsList.sumOf { it.amount }.toInt()

    // Pending Repayment = Members ko abhi diya jana baki amount
    val repaidPlanIds = completedRepaymentsList.map { it.planId }.toSet()
    val completedPlansNeedingPayout = allPlans.filter { p ->
        p.status == "Completed" && p.planId !in repaidPlanIds
    }
    // assuming maturity payout logic is roughly monthlyAmount * durationMonths or similar
    val totalRepaymentPending = completedPlansNeedingPayout.sumOf { it.monthlyAmount * it.durationMonths }.toInt()

    val currentAvailableBalance = totalPaymentCollected - totalRepaymentDone
    val totalOutstandingLiability = totalRepaymentPending + (runningPlans * 12000)

    // Alerts logic
    val overdueInstallments = pendingInstallments.take(5)

    var searchQuery by remember { mutableStateOf("") }
    var selectedStatusFilter by remember { mutableStateOf("All") }

    val memberMap = remember(allMembers) { allMembers.associateBy { it.memberId } }

    val filteredInstallments = remember(allInstallments, searchQuery, selectedStatusFilter, memberMap) {
        allInstallments.filter { inst ->
            val member = memberMap[inst.memberId]
            val memberName = member?.name ?: ""

            val matchesSearch = searchQuery.isBlank() ||
                    inst.memberId.contains(searchQuery, ignoreCase = true) ||
                    memberName.contains(searchQuery, ignoreCase = true) ||
                    (inst.transactionNumber?.contains(searchQuery, ignoreCase = true) ?: false)

            val matchesStatus = when (selectedStatusFilter) {
                "Paid" -> inst.status == "Paid"
                "Pending" -> inst.status == "Pending"
                else -> true
            }

            matchesSearch && matchesStatus
        }
    }

    if (selectedStatDetail != null) {
        val key = selectedStatDetail!!
        val detailRows = when (key) {
            "members_all" -> nonAdminMembers.map { "${it.name} • ${it.memberId} • ${it.mobile}" }
            "members_active" -> nonAdminMembers.filter { member -> allPlans.any { it.memberId == member.memberId && it.status == "Active" } }.map { "${it.name} • ${it.memberId}" }
            "members_inactive" -> nonAdminMembers.filter { member -> allPlans.none { it.memberId == member.memberId && it.status == "Active" } && allPlans.none { it.memberId == member.memberId && it.status == "Completed" } }.map { "${it.name} • ${it.memberId}" }
            "members_new" -> nonAdminMembers.filter { it.joiningDate.contains("2026") || it.joiningDate.contains("08-2026") }.map { "${it.name} • ${it.memberId} • ${it.joiningDate}" }
            "plans_running" -> allPlans.filter { it.status == "Active" }.map { plan -> "${memberMap[plan.memberId]?.name ?: plan.memberId} • Plan #${plan.planNumber} • ₹${plan.monthlyAmount}" }
            "plans_completed" -> allPlans.filter { it.status == "Completed" }.map { plan -> "${memberMap[plan.memberId]?.name ?: plan.memberId} • Plan #${plan.planNumber}" }
            "payments_paid" -> paidInstallments.map { payment -> "${memberMap[payment.memberId]?.name ?: payment.memberId} • Month ${payment.monthNumber} • ₹${payment.amount} • ${payment.paymentDate.orEmpty()}" }
            "repayments_done" -> completedRepaymentsList.map { payment -> "${memberMap[payment.memberId]?.name ?: payment.memberId} • ₹${payment.amount} • ${payment.repaymentDate}" }
            "repayments_pending" -> completedPlansNeedingPayout.map { plan -> "${memberMap[plan.memberId]?.name ?: plan.memberId} • Plan #${plan.planNumber} • ₹${plan.monthlyAmount * plan.durationMonths}" }
            "balance" -> listOf("Collection: ₹${totalPaymentCollected}", "Repayment paid: ₹${totalRepaymentDone}", "Available balance: ₹${currentAvailableBalance}")
            else -> listOf("Pending repayment: ₹${totalRepaymentPending}", "Running plan liability: ₹${runningPlans * 12000}", "Total liability: ₹${totalOutstandingLiability}")
        }
        AlertDialog(
            onDismissRequest = { selectedStatDetail = null },
            title = { Text(if (isHindi) "विवरण सूची" else "Detailed Records", fontWeight = FontWeight.Bold) },
            text = {
                if (detailRows.isEmpty()) Text(if (isHindi) "कोई रिकॉर्ड नहीं मिला।" else "No records found.")
                else LazyColumn(modifier = Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(detailRows) { row ->
                        Text(row, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedStatDetail = null }) { Text(if (isHindi) "बंद करें" else "Close") } }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Header
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = NavyPrimary),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "QUANTUM INVESTMENT",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = GoldLight,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = if (isHindi) "एसेट एवं फंड प्रबंधन • एडमिन कंट्रोल" else "Managing Your Asset • Admin Control Dashboard",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White
                            )
                        }

                        if (isSyncing) {
                            CircularProgressIndicator(
                                color = GoldAccent,
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onNavigateToBulkSip,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_sip_dividend_hub_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = GoldAccent),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.TrendingUp, contentDescription = null, modifier = Modifier.size(16.dp), tint = NavyPrimary)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isHindi) "📈 SIP / डिविडेंड हब" else "📈 SIP & Dividend",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary
                            )
                        }

                        Button(
                            onClick = onFetchGoogleSheets,
                            modifier = Modifier
                                .weight(0.9f)
                                .testTag("admin_fetch_sheet_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = NavyLight),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isHindi) "शीट सिंक" else "Sync Sheet", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = onAddMemberClick,
                            modifier = Modifier
                                .weight(0.9f)
                                .testTag("admin_add_member_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isHindi) "+ सदस्य" else "+ Member", fontSize = 11.sp)
                        }
                    }

                    if (!syncMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = syncMessage,
                            fontSize = 11.sp,
                            color = GoldLight,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // 📢 Admin Announcement Management Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_announcement_management_card"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, Color(0xFF0284C7)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = androidx.compose.foundation.shape.CircleShape,
                                color = Color(0xFF0284C7).copy(alpha = 0.15f),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Campaign,
                                        contentDescription = null,
                                        tint = Color(0xFF0284C7),
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }

                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = if (isHindi) "📢 घोषणा एवं सूचना प्रबंधन" else "📢 Announcement Board",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0284C7)
                                    )
                                    if (activeAnnouncement != null) {
                                        Surface(
                                            color = EmeraldPaid.copy(alpha = 0.15f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = if (isHindi) "लॉगिन पर सक्रिय" else "Active on Login",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = EmeraldPaid,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = activeAnnouncement?.title ?: if (isHindi) "कोई सक्रिय घोषणा नहीं" else "No active announcement",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                Text(
                                    text = if (activeAnnouncement != null) "दिनांक: ${activeAnnouncement.datePosted} • ${activeAnnouncement.author}" else "लॉगिन सूचना संदेश सेट करें",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showManageAnnouncementsDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_manage_announcements_btn")
                        ) {
                            Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isHindi) "📢 घोषणाएं बदलें / नई जोड़ें (Manage Announcements)" else "📢 Manage Announcements",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        // 🏆 Admin Winner Announcement Banner Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_declare_winner_card"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, GoldAccent),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("🏆", fontSize = 28.sp)
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = if (isHindi) "इस महीने का विजेता 👑" else "THIS MONTH WINNER 👑",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = GoldAccent
                                    )
                                    Surface(
                                        color = GoldAccent.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = if (isHindi) "कुल: ${allWinners.size} विजेता" else "Total: ${allWinners.size} Winners",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = GoldAccent,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${thisMonthWinner?.name ?: if (isHindi) "अभी विजेता घोषित नहीं" else "No winner declared yet"}${thisMonthWinner?.memberId?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Prize: ${thisMonthWinner?.prizeAmount ?: "—"} • ${thisMonthWinner?.monthName ?: "—"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showManageWinnersDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = NavyPrimary),
                            border = BorderStroke(1.dp, NavyPrimary.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).testTag("admin_manage_winners_btn")
                        ) {
                            Icon(Icons.Default.ListAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isHindi) "📋 पिछले सभी विजेता बदलें" else "📋 Manage All Winners",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }

                        Button(
                            onClick = { showDeclareWinnerDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = Color.Black),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(0.9f).testTag("admin_declare_winner_btn")
                        ) {
                            Icon(Icons.Default.EmojiEvents, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isHindi) "🏆 नया घोषित करें" else "🏆 Declare New",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        // Large colourful admin action tiles
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isHindi) "क्विक मैनेजमेंट" else "QUICK MANAGEMENT",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AdminActionTile(if (isHindi) "सदस्य" else "Members", Icons.Default.Groups, Color(0xFFEAF1FF), Color(0xFF2457C5), onNavigateToMembers, Modifier.weight(1f))
                    AdminActionTile(if (isHindi) "नया सदस्य" else "Add Member", Icons.Default.PersonAdd, Color(0xFFE9F8EF), Color(0xFF16834A), onAddMemberClick, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AdminActionTile(if (isHindi) "पेमेंट एंट्री" else "Payments", Icons.Default.Payments, Color(0xFFFFF2E5), Color(0xFFCB6A13), onRecordPaymentClick, Modifier.weight(1f))
                    AdminActionTile(if (isHindi) "एसेट्स" else "Assets", Icons.Default.AccountBalance, Color(0xFFEDEBFF), Color(0xFF6550B8), onNavigateToAssets, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AdminActionTile(if (isHindi) "SIP / डिविडेंड" else "SIP & Dividend", Icons.Default.TrendingUp, Color(0xFFE6F8F5), Color(0xFF087E72), onNavigateToBulkSip, Modifier.weight(1f))
                    AdminActionTile(if (isHindi) "पेआउट्स" else "Repayments", Icons.Default.PriceCheck, Color(0xFFFFEAF0), Color(0xFFB83259), onNavigateToRepayments, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AdminActionTile(if (isHindi) "रिपोर्ट्स" else "Reports", Icons.Default.Summarize, Color(0xFFEAF5FF), Color(0xFF1676AE), onNavigateToReports, Modifier.weight(1f))
                    AdminActionTile(if (isHindi) "ऑडिट लॉग" else "Audit Logs", Icons.Default.AdminPanelSettings, Color(0xFFF0EDF5), Color(0xFF69577D), onNavigateToAuditLogs, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AdminActionTile(if (isHindi) "विजेता रिकॉर्ड" else "Winners", Icons.Default.EmojiEvents, Color(0xFFFFF6D9), Color(0xFFB77A00), { showManageWinnersDialog = true }, Modifier.weight(1f))
                    AdminActionTile(if (isHindi) "घोषणाएँ" else "Announcements", Icons.Default.Campaign, Color(0xFFE6F7FF), Color(0xFF087BA5), { showManageAnnouncementsDialog = true }, Modifier.weight(1f))
                }
            }
        }

        // Section 1: 11 Real-Time Statistics Cards Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isHindi) "मुख्य सांख्यिकी (Real-Time Metrics)" else "Key Financial & Operational Metrics (11 Indicators)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = NavyPrimary
                )

                // Two-column cards keep labels readable on narrow screens.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatCard(
                        title = if (isHindi) "कुल सदस्य" else "Total Members",
                        value = "$totalMembers",
                        icon = Icons.Default.Groups,
                        color = NavyPrimary,
                        modifier = Modifier.weight(1f)
                        onClick = { {selectedStatDetail = "members_all"} }
                    )
                    StatCard(
                        title = if (isHindi) "सक्रिय सदस्य" else "Active Members",
                        value = "$activeMembers",
                        icon = Icons.Default.CheckCircle,
                        color = EmeraldPaid,
                        modifier = Modifier.weight(1f)
                        onClick = { {selectedStatDetail = "members_active"} }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatCard(
                        title = if (isHindi) "निष्क्रिय सदस्य" else "Inactive Members",
                        value = "$inactiveMembers",
                        icon = Icons.Default.Block,
                        color = Color.Gray,
                        modifier = Modifier.weight(1f)
                        onClick = { {selectedStatDetail = "members_inactive"} }
                    )
                    StatCard(
                        title = if (isHindi) "नए सदस्य" else "New Members",
                        value = "$newMembersCount",
                        icon = Icons.Default.PersonAdd,
                        color = NavyLight,
                        modifier = Modifier.weight(1f)
                        onClick = { {selectedStatDetail = "members_new"} }
                    )
                }

                // Row 2: Plans
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatCard(
                        title = if (isHindi) "रनिंग प्लांस" else "Running Plans",
                        value = "$runningPlans",
                        icon = Icons.Default.TrendingUp,
                        color = GoldAccent,
                        modifier = Modifier.weight(1f)
                        onClick = { {selectedStatDetail = "plans_running"} }
                    )
                    StatCard(
                        title = if (isHindi) "पूर्ण प्लांस" else "Completed Plans",
                        value = "$completedPlans",
                        icon = Icons.Default.Verified,
                        color = EmeraldPaid,
                        modifier = Modifier.weight(1f)
                        onClick = { {selectedStatDetail = "plans_completed"} }
                    )
                }

                // Row 3: Financial Collections & Repayments
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatCard(
                        title = if (isHindi) "कुल कलेक्शन" else "Total Payment Collected",
                        value = "₹$totalPaymentCollected",
                        icon = Icons.Default.AccountBalanceWallet,
                        color = EmeraldPaid,
                        modifier = Modifier.weight(1f)
                        onClick = { {selectedStatDetail = "payments_paid"} }
                    )
                    StatCard(
                        title = if (isHindi) "कुल रिपेमेंट पूर्ण" else "Total Repayment Done",
                        value = "₹$totalRepaymentDone",
                        icon = Icons.Default.MonetizationOn,
                        color = NavyPrimary,
                        modifier = Modifier.weight(1f)
                        onClick = { {selectedStatDetail = "repayments_done"} }
                    )
                }

                // Row 4: Pending Repayments and Available Balance
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatCard(
                        title = if (isHindi) "बकाया रिपेमेंट" else "Repayment Pending",
                        value = "₹$totalRepaymentPending",
                        icon = Icons.Default.HourglassTop,
                        color = AmberPending,
                        modifier = Modifier.weight(1f)
                        onClick = { {selectedStatDetail = "repayments_pending"} }
                    )
                    StatCard(
                        title = if (isHindi) "उपलब्ध बैलेंस" else "Available Balance",
                        value = "₹$currentAvailableBalance",
                        icon = Icons.Default.AccountBalance,
                        color = GoldAccent,
                        modifier = Modifier.weight(1f)
                        onClick = { {selectedStatDetail = "balance"} }
                    )
                }
                // Outstanding Liability
                StatCard(
                    title = if (isHindi) "कुल देनदारी" else "Outstanding Liability",
                    value = "₹$totalOutstandingLiability",
                    icon = Icons.Default.AssuredWorkload,
                    color = Color.Red,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Section 2: Important System Alerts
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                        onClick = { {selectedStatDetail = "liability"} }
                    ) {
                        OutlinedButton(
                            onClick = onNavigateToAssets,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.TrendingUp, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isHindi) "एसेट्स" else "Manage Assets", fontSize = 12.sp)
                        }
                        Button(
                            onClick = onNavigateToBulkSip,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isHindi) "बल्क SIP" else "Bulk SIP Entry", fontSize = 12.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = AmberPending)
                        Text(
                            text = if (isHindi) "महत्वपूर्ण अलर्ट्स" else "Important System Alerts",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = NavyPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (overdueInstallments.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("🔴", fontSize = 12.sp)
                            Text(
                                text = if (isHindi) "भुगतान बकाया: ${overdueInstallments.size} किश्तें लंबित हैं।" else "Payment Due: ${overdueInstallments.size} installments are pending collection.",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NavyPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    if (completedPlansNeedingPayout.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("🟡", fontSize = 12.sp)
                            Text(
                                text = if (isHindi) "रिपेमेंट ड्यू: ${completedPlansNeedingPayout.size} सदस्यों का प्लान परिपक्व हो चुका है।" else "Repayment Pending: ${completedPlansNeedingPayout.size} member plans matured and ready for payout.",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NavyPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    if (completedPlans > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("🟢", fontSize = 12.sp)
                            Text(
                                text = if (isHindi) "प्लांस पूर्ण: $completedPlans प्लांस सफलतापूर्वक पूरे हुए।" else "Plan Completed: $completedPlans plans completed full 24-month cycle.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    if (newMembersCount > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("🔵", fontSize = 12.sp)
                            Text(
                                text = if (isHindi) "नए सदस्य: $newMembersCount नए सदस्य दर्ज हुए।" else "New Members: $newMembersCount new registered members in this session.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Section 3: Recent Transactions & Search Feed
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isHindi) "हाल के भुगतान रिकॉर्ड्स (${filteredInstallments.size})" else "Recent Installment Transactions (${filteredInstallments.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = NavyPrimary
                )

                TextButton(onClick = onRecordPaymentClick) {
                    Text(if (isHindi) "+ भुगतान दर्ज करें" else "+ Manage", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_dashboard_search_input"),
                placeholder = { Text(if (isHindi) "Member ID, नाम या ट्रांजैक्शन से खोजें..." else "Search Member ID, Name, Txn...", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )
        }

        if (filteredInstallments.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Box(modifier = Modifier.padding(20.dp), contentAlignment = Alignment.Center) {
                        Text(if (isHindi) "कोई भुगतान नहीं मिला।" else "No installment transactions found.")
                    }
                }
            }
        } else {
            items(
                items = filteredInstallments.take(15),
                key = { it.installmentId }
            ) { inst ->
                val member = memberMap[inst.memberId]
                val memberName = member?.name ?: "Member"

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectInstallment?.invoke(inst) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {

                    Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {

                    Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Payments, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(20.dp))
                                Column {
                                    Text("$memberName (${inst.memberId})", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NavyPrimary)
                                    Text("Month #${inst.monthNumber} | Plan ID: ${inst.planId}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }

                            StatusBadge(status = inst.status)
                        }

                        Spacer(modifier = Modifier.height(6.dp))


                    Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (inst.status == "Paid") "Paid: ${inst.paymentDate ?: "N/A"}" else "Due: ${inst.dueDate}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Text(
                                text = "₹${inst.amount.toInt()}",
                                fontWeight = FontWeight.ExtraBold,
                                color = if (inst.status == "Paid") EmeraldPaid else AmberPending,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeclareWinnerDialog) {
        AlertDialog(
            onDismissRequest = { showDeclareWinnerDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("🏆", fontSize = 22.sp)
                    Text(
                        text = if (isHindi) "इस महीने का विजेता घोषित करें" else "Declare This Month Winner",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isHindi) "विजेता सदस्य का विवरण भरें:" else "Enter details of the winning member:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = winnerMemberIdInput,
                        onValueChange = { input ->
                            winnerMemberIdInput = input
                            val matching = allMembers.find { it.memberId.equals(input.trim(), ignoreCase = true) }
                            if (matching != null) {
                                winnerNameInput = matching.name
                            }
                        },
                        label = { Text(if (isHindi) "सदस्य ID (Member ID) *" else "Member ID *") },
                        leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )

                    OutlinedTextField(
                        value = winnerNameInput,
                        onValueChange = { winnerNameInput = it },
                        label = { Text(if (isHindi) "सदस्य का नाम (Member Name) *" else "Member Name *") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )

                    OutlinedTextField(
                        value = winnerMonthInput,
                        onValueChange = { winnerMonthInput = it },
                        label = { Text(if (isHindi) "महीना / ड्रॉ (Month Name) *" else "Month Name / Draw *") },
                        leadingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )

                    OutlinedTextField(
                        value = winnerPrizeInput,
                        onValueChange = { winnerPrizeInput = it },
                        label = { Text(if (isHindi) "पुरस्कार राशि (Prize Amount) *" else "Prize Amount *") },
                        leadingIcon = { Icon(Icons.Default.MilitaryTech, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )

                    OutlinedTextField(
                        value = winnerRemarksInput,
                        onValueChange = { winnerRemarksInput = it },
                        label = { Text(if (isHindi) "टिप्पणी / रिमार्क्स (Remarks)" else "Remarks") },
                        leadingIcon = { Icon(Icons.Default.Stars, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (winnerMemberIdInput.isNotBlank() && winnerNameInput.isNotBlank()) {
                            onDeclareWinner?.invoke(
                                winnerMemberIdInput.trim(),
                                winnerNameInput.trim(),
                                winnerMonthInput.trim(),
                                winnerPrizeInput.trim(),
                                winnerRemarksInput.trim()
                            )
                            showDeclareWinnerDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = Color.Black),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(if (isHindi) "घोषित करें" else "Declare Winner", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeclareWinnerDialog = false }) {
                    Text(if (isHindi) "रद्द करें" else "Cancel")
                }
            }
        )
    }

    // 📋 MANAGE ALL PAST WINNERS DIALOG
    if (showManageWinnersDialog) {
        AlertDialog(
            onDismissRequest = { showManageWinnersDialog = false },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("🏆", fontSize = 20.sp)
                        Text(
                            text = if (isHindi) "विजेता प्रबंधन (Manage Winners)" else "Manage All Winners",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Surface(
                        color = GoldAccent.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${allWinners.size} Records",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = GoldAccent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            editingWinnerEntry = WinnerModel(
                                memberId = allMembers.firstOrNull { !it.isAdmin }?.memberId ?: "QI1001",
                                name = allMembers.firstOrNull { !it.isAdmin }?.name ?: "Member",
                                monthName = "Month ${allWinners.size + 1}",
                                prizeAmount = "₹12,000",
                                dateAnnounced = java.text.SimpleDateFormat("dd-MM-yyyy", java.util.Locale.getDefault()).format(java.util.Date()),
                                remarks = "Committee Lucky Draw Winner"
                            )
                            isNewWinnerEntry = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isHindi) "+ नई विजेता एंट्री जोड़ें" else "+ Add New Winner Entry", fontSize = 12.sp)
                    }

                    if (allWinners.isEmpty()) {
                        Text(
                            text = if (isHindi) "कोई विजेता रिकॉर्ड नहीं मिला।" else "No winner records found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.Gray,
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        allWinners.forEach { winner ->
                            val isActive = thisMonthWinner?.monthName.equals(winner.monthName, ignoreCase = true)
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isActive) GoldAccent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                ),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (isActive) GoldAccent else Color.LightGray.copy(alpha = 0.4f))
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {

                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                if (isActive) {
                                                    Text("👑", fontSize = 14.sp)
                                                }
                                                Text(
                                                    text = winner.monthName,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    color = if (isActive) GoldAccent else NavyPrimary
                                                )
                                            }
                                            Text(
                                                text = "${winner.name} (${winner.memberId})",
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp
                                            )
                                        }

                                        Surface(
                                            color = EmeraldPaid.copy(alpha = 0.15f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = winner.prizeAmount,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = EmeraldPaid,
                                                fontSize = 12.sp,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = "Date: ${winner.dateAnnounced} • ${winner.remarks}",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )


                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (!isActive) {
                                            TextButton(
                                                onClick = { onSetActiveWinner?.invoke(winner) },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text("👑 " + if (isHindi) "मुख्य बनाएं" else "Make Active", fontSize = 11.sp, color = GoldAccent, fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        TextButton(
                                            onClick = {
                                                editingWinnerEntry = winner
                                                isNewWinnerEntry = false
                                            },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(13.dp), tint = NavyPrimary)
                                            Spacer(modifier = Modifier.width(2.dp))
                                            Text(if (isHindi) "बदलें" else "Edit", fontSize = 11.sp, color = NavyPrimary, fontWeight = FontWeight.Bold)
                                        }

                                        if (allWinners.size > 1) {
                                            TextButton(
                                                onClick = { onDeleteWinnerEntry?.invoke(winner.monthName) },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(13.dp), tint = Color.Red)
                                                Spacer(modifier = Modifier.width(2.dp))
                                                Text(if (isHindi) "हटाएं" else "Delete", fontSize = 11.sp, color = Color.Red)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showManageWinnersDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(if (isHindi) "पूर्ण" else "Done")
                }
            }
        )
    }

    // ✏️ EDIT / UPDATE PAST WINNER ENTRY DIALOG
    editingWinnerEntry?.let { entry ->
        var editMemberId by remember(entry) { mutableStateOf(entry.memberId) }
        var editName by remember(entry) { mutableStateOf(entry.name) }
        var editMonth by remember(entry) { mutableStateOf(entry.monthName) }
        var editPrize by remember(entry) { mutableStateOf(entry.prizeAmount) }
        var editDate by remember(entry) { mutableStateOf(entry.dateAnnounced) }
        var editRemarks by remember(entry) { mutableStateOf(entry.remarks) }
        var makeActive by remember(entry) { mutableStateOf(thisMonthWinner?.monthName.equals(entry.monthName, ignoreCase = true) || isNewWinnerEntry) }

        AlertDialog(
            onDismissRequest = { editingWinnerEntry = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("✏️", fontSize = 20.sp)
                    Text(
                        text = if (isNewWinnerEntry) {
                            if (isHindi) "नई विजेता एंट्री जोड़ें" else "Add New Winner Entry"
                        } else {
                            if (isHindi) "विजेता एंट्री संपादित करें" else "Edit Winner Entry"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = editMemberId,
                        onValueChange = { idInput ->
                            editMemberId = idInput
                            val matching = allMembers.find { it.memberId.equals(idInput.trim(), ignoreCase = true) }
                            if (matching != null) {
                                editName = matching.name
                            }
                        },
                        label = { Text(if (isHindi) "सदस्य ID (Member ID) *" else "Member ID *") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp)
                    )

                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text(if (isHindi) "सदस्य का नाम (Member Name) *" else "Member Name *") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp)
                    )

                    OutlinedTextField(
                        value = editMonth,
                        onValueChange = { editMonth = it },
                        label = { Text(if (isHindi) "महीना / ड्रॉ (Month Name) *" else "Month / Draw *") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp)
                    )

                    OutlinedTextField(
                        value = editPrize,
                        onValueChange = { editPrize = it },
                        label = { Text(if (isHindi) "पुरस्कार राशि (Prize Amount) *" else "Prize Amount *") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp)
                    )

                    OutlinedTextField(
                        value = editDate,
                        onValueChange = { editDate = it },
                        label = { Text(if (isHindi) "ड्रॉ तिथि (Date Announced)" else "Date Announced") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp)
                    )

                    OutlinedTextField(
                        value = editRemarks,
                        onValueChange = { editRemarks = it },
                        label = { Text(if (isHindi) "टिप्पणी / रिमार्क्स" else "Remarks") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp)
                    )


                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = makeActive,
                            onCheckedChange = { makeActive = it }
                        )
                        Text(
                            text = if (isHindi) "इस महीने का मुख्य विजेता बनाएं (Set Active)" else "Set as This Month Winner",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editMemberId.isNotBlank() && editName.isNotBlank() && editMonth.isNotBlank()) {
                            val updated = WinnerModel(
                                id = entry.id,
                                memberId = editMemberId.trim(),
                                name = editName.trim(),
                                monthName = editMonth.trim(),
                                prizeAmount = editPrize.trim(),
                                dateAnnounced = editDate.trim(),
                                remarks = editRemarks.trim()
                            )
                            if (isNewWinnerEntry) {
                                onDeclareWinner?.invoke(
                                    updated.memberId,
                                    updated.name,
                                    updated.monthName,
                                    updated.prizeAmount,
                                    updated.remarks
                                )
                            } else {
                                onUpdateWinnerEntry?.invoke(entry.monthName, updated, makeActive)
                            }
                            editingWinnerEntry = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = Color.Black),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(if (isHindi) "सुरक्षित करें" else "Save Changes", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingWinnerEntry = null }) {
                    Text(if (isHindi) "रद्द करें" else "Cancel")
                }
            }
        )
    }

    if (showManageAnnouncementsDialog) {
        ManageAnnouncementsDialog(
            announcements = allAnnouncements,
            activeAnnouncement = activeAnnouncement,
            language = language,
            onDismiss = { showManageAnnouncementsDialog = false },
            onSaveNew = { title, message, category, mustAck, author ->
                onSaveNewAnnouncement?.invoke(title, message, category, mustAck, author)
            },
            onUpdate = { ann ->
                onUpdateAnnouncement?.invoke(ann)
            },
            onDelete = { id ->
                onDeleteAnnouncement?.invoke(id)
            },
            onSetActive = { ann ->
                onSetActiveAnnouncement?.invoke(ann)
            }
        )
    }
}


@Composable
private fun AdminActionTile(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    backgroundColor: Color,
    iconColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.height(112.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(15.dp),
                color = Color.White.copy(alpha = 0.78f),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = title, tint = iconColor, modifier = Modifier.size(28.dp))
                }
            }
            Text(title, color = Color(0xFF172033), fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
        }
    }
}
