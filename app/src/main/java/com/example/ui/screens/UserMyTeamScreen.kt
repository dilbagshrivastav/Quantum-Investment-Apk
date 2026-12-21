package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.InstallmentEntity
import com.example.data.db.MemberEntity
import com.example.data.db.PlanEntity
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserMyTeamScreen(
    user: MemberEntity,
    teamMembers: List<MemberEntity>,
    allMembers: List<MemberEntity> = emptyList(),
    allInstallments: List<InstallmentEntity> = emptyList(),
    allPlans: List<PlanEntity> = emptyList(),
    tradingCommissions: List<com.example.ui.viewmodel.TradingCommissionModel> = emptyList(),
    language: String = "en"
) {
    val context = LocalContext.current
    val isHindi = language == "hi"

    // Multi-Level Downline & Commission Calculation via shared ReferralCalculator
    val hierarchy = remember(allMembers, teamMembers, user) {
        val memberPool = if (allMembers.isNotEmpty()) allMembers else teamMembers
        com.example.ui.utils.ReferralCalculator.calculateHierarchy(user, memberPool)
    }

    val level1Members = hierarchy.level1
    val level2Members = hierarchy.level2
    val level3Members = hierarchy.level3

    val total3LevelMembersCount = hierarchy.totalMembersCount
    // Commission totals are calculated from this member's authenticated Google Sheet ledger rows.
    val memberCommissionRows = remember(tradingCommissions, user.memberId) {
        tradingCommissions.filter { it.referrerMemberId.equals(user.memberId, ignoreCase = true) }
    }
    val totalEarnedCommission = memberCommissionRows.sumOf { it.commissionAmount }
    val paidComm = memberCommissionRows.sumOf { it.paidAmount }
    val pendingComm = memberCommissionRows.sumOf { it.balanceAmount }.takeIf { it > 0.0 }
        ?: (totalEarnedCommission - paidComm).coerceAtLeast(0.0)
    val l1Commission = memberCommissionRows.filter { it.level == 1 }.sumOf { it.commissionAmount }
    val l2Commission = memberCommissionRows.filter { it.level == 2 }.sumOf { it.commissionAmount }
    val l3Commission = memberCommissionRows.filter { it.level == 3 }.sumOf { it.commissionAmount }

    val allDownlineMembersWithLevel = remember(level1Members, level2Members, level3Members) {
        level1Members.map { Triple(it, "L1 (Direct)", 50) } +
        level2Members.map { Triple(it, "L2 (Level 2)", 30) } +
        level3Members.map { Triple(it, "L3 (Level 3)", 20) }
    }

    // Search and filters for downline list
    var searchQuery by remember { mutableStateOf("") }
    var selectedLevelFilter by remember { mutableStateOf("All") } // "All", "L1", "L2", "L3"

    // Detailed Passbook Dialog State for a specific downline member
    var selectedMemberForPassbook by remember { mutableStateOf<MemberEntity?>(null) }

    // Calculate aggregated team installment stats
    val allDownlineMemberIds = remember(allDownlineMembersWithLevel) {
        allDownlineMembersWithLevel.map { it.first.memberId }.toSet()
    }
    val teamInstallments = remember(allInstallments, allDownlineMemberIds) {
        allInstallments.filter { it.memberId in allDownlineMemberIds }
    }
    val totalTeamMonthsPaid = remember(teamInstallments) {
        teamInstallments.count { it.status == "Paid" }
    }
    val totalTeamAmountPaid = teamInstallments.filter { it.status.equals("Paid", true) }.sumOf { it.amount }
    val totalTeamPotentialAmount = allDownlineMemberIds.size * 12000
    val totalTeamAmountDue = (totalTeamPotentialAmount - totalTeamAmountPaid).coerceAtLeast(0)

    val filteredDisplayMembers = remember(
        allDownlineMembersWithLevel,
        searchQuery,
        selectedLevelFilter,
        allInstallments
    ) {
        allDownlineMembersWithLevel.filter { (member, levelTag, _) ->
            val matchesLevel = when (selectedLevelFilter) {
                "L1" -> levelTag.startsWith("L1")
                "L2" -> levelTag.startsWith("L2")
                "L3" -> levelTag.startsWith("L3")
                else -> true
            }

            val matchesSearch = searchQuery.isBlank() ||
                    member.name.contains(searchQuery, ignoreCase = true) ||
                    member.memberId.contains(searchQuery, ignoreCase = true) ||
                    member.mobile.contains(searchQuery, ignoreCase = true)

            matchesLevel && matchesSearch
        }
    }

    val displaySponsorId = remember(user.memberId) {
        val id = user.memberId.trim()
        if (id.startsWith("QI", ignoreCase = true)) id.uppercase() else "QI$id"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp)
    ) {
        // 🌟 1. REFERRAL CODE & SPONSOR ID CARD (SHARE & COPY)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("my_team_sponsor_code_card"),
                colors = CardDefaults.cardColors(containerColor = NavyPrimary),
                shape = RoundedCornerShape(18.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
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
                        Column {
                            Text(
                                text = if (isHindi) "👥 मेरा रेफरल कोड / स्पॉन्सर ID" else "👥 My Referral / Sponsor ID",
                                fontSize = 12.sp,
                                color = GoldLight,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = displaySponsorId,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }

                        Surface(
                            color = GoldAccent,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (isHindi) "3-लेवल कमीशन" else "3-Level MLM",
                                color = Color.Black,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = if (isHindi)
                            "अपने नेटवर्क से होने वाले ट्रेडिंग रेफरल पूल में हिस्सा पाएं: L1 50%, L2 30%, L3 20%। Paid और Balance Sheet रिकॉर्ड से दिखेंगे।"
                        else
                            "Earn from the trading referral pool: L1 50%, L2 30%, L3 20%. Paid and balance totals are read from the Sheet ledger.",
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.85f),
                        lineHeight = 15.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText("Sponsor ID", user.memberId)
                                clipboard.setPrimaryClip(clip)
                                Toast.makeText(context, if (isHindi) "रेफरल ID कॉपी हो गई: ${user.memberId}" else "Referral ID copied: ${user.memberId}", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = Color.Black),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).testTag("copy_sponsor_id_btn")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isHindi) "ID कॉपी करें" else "Copy Code",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val sendIntent = Intent().apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Join Qurratulain Committee Scheme using my Sponsor ID: ${user.memberId}\nEarn monthly returns & lucky draw prizes!"
                                    )
                                    type = "text/plain"
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Referral ID"))
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).testTag("share_sponsor_id_btn")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isHindi) "शेयर करें" else "Share ID",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        // 💰 2. PROMINENT 3-LEVEL REFERRAL COMMISSION SCHEME CARD (₹50, ₹30, ₹20)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("commission_plan_overview_card"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.5.dp, GoldAccent.copy(alpha = 0.6f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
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
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                color = GoldAccent.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(
                                    Icons.Default.Payments,
                                    contentDescription = null,
                                    tint = NavyPrimary,
                                    modifier = Modifier.padding(6.dp).size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = if (isHindi) "💰 3-स्तरीय रेफरल कमीशन प्लान" else "💰 3-Level Referral Commission",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = NavyPrimary
                                )
                                Text(
                                    text = if (isHindi) "कुल डाउनलाइन: $total3LevelMembersCount सदस्य" else "Total Downline: $total3LevelMembersCount Members",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            color = EmeraldPaid,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.End,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = if (isHindi) "कुल अर्जित" else "Total Earned",
                                    fontSize = 9.sp,
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "₹$totalEarnedCommission",
                                    fontSize = 16.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }

                    // Commission Rate Breakdown: L1 (₹50), L2 (₹30), L3 (₹20)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CommissionRateCard(
                            title = if (isHindi) "सीधी (L1)" else "Direct (L1)",
                            rate = "₹50",
                            count = level1Members.size,
                            totalAmt = l1Commission,
                            color = EmeraldPaid,
                            modifier = Modifier.weight(1f)
                        )

                        CommissionRateCard(
                            title = if (isHindi) "2रा स्तर (L2)" else "Level 2 (L2)",
                            rate = "₹30",
                            count = level2Members.size,
                            totalAmt = l2Commission,
                            color = NavyPrimary,
                            modifier = Modifier.weight(1f)
                        )

                        CommissionRateCard(
                            title = if (isHindi) "3रा स्तर (L3)" else "Level 3 (L3)",
                            rate = "₹20",
                            count = level3Members.size,
                            totalAmt = l3Commission,
                            color = GoldAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Payout status (Paid vs Pending)
                    Surface(
                        color = GoldAccent.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldPaid, modifier = Modifier.size(16.dp))
                                Text(
                                    text = if (isHindi) "भुगतान प्राप्त (Paid): ₹$paidComm" else "Paid Commission: ₹$paidComm",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldPaid
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.HourglassEmpty, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                Text(
                                    text = if (isHindi) "शेष बकाया (Pending): ₹$pendingComm" else "Pending Payout: ₹$pendingComm",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }

        // 📊 3. TEAM INSTALLMENT OVERVIEW CARD (TOTAL COLLECTED / REMAINING)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NavyPrimary.copy(alpha = 0.2f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.PieChart, contentDescription = null, tint = NavyPrimary)
                            Text(
                                text = if (isHindi) "टीम किस्त सारांश (Team Installment Summary)" else "Team Installment Summary",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = NavyPrimary
                            )
                        }
                        Surface(
                            color = EmeraldPaid.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "$totalTeamMonthsPaid Months Paid",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldPaid,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TeamStatCard(
                            title = if (isHindi) "कुल डाउनलाइन" else "Total Members",
                            value = "$total3LevelMembersCount",
                            subtitle = "${level1Members.size} Direct",
                            color = NavyPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TeamStatCard(
                            title = if (isHindi) "कुल जमा राशि" else "Total Paid",
                            value = "₹$totalTeamAmountPaid",
                            subtitle = "$totalTeamMonthsPaid x ₹500",
                            color = EmeraldPaid,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    TeamStatCard(
                        title = if (isHindi) "कुल बकाया राशि" else "Total Due",
                        value = "₹$totalTeamAmountDue",
                        subtitle = "Remaining",
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.fillMaxWidth(),
                        horizontal = true
                    )
                }
            }
        }

        // 🔍 4. SEARCH & LEVEL FILTER CHIPS
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("downline_search_input"),
                    placeholder = { Text(if (isHindi) "डाउनलाइन सदस्य खोजें (नाम, ID, मोबाइल)..." else "Search downline (Name, ID, Mobile)...", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedLevelFilter == "All",
                            onClick = { selectedLevelFilter = "All" },
                            label = { Text(if (isHindi) "सभी (${allDownlineMembersWithLevel.size})" else "All (${allDownlineMembersWithLevel.size})", fontSize = 11.sp) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedLevelFilter == "L1",
                            onClick = { selectedLevelFilter = "L1" },
                            label = { Text(if (isHindi) "L1 सीधी (₹50) - ${level1Members.size}" else "L1 Direct (₹50) - ${level1Members.size}", fontSize = 11.sp) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedLevelFilter == "L2",
                            onClick = { selectedLevelFilter = "L2" },
                            label = { Text(if (isHindi) "L2 2रा स्तर (₹30) - ${level2Members.size}" else "L2 (₹30) - ${level2Members.size}", fontSize = 11.sp) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedLevelFilter == "L3",
                            onClick = { selectedLevelFilter = "L3" },
                            label = { Text(if (isHindi) "L3 3रा स्तर (₹20) - ${level3Members.size}" else "L3 (₹20) - ${level3Members.size}", fontSize = 11.sp) }
                        )
                    }
                }
            }
        }

        // Section Title
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isHindi) "डाउनलाइन टीम सदस्य व किस्त स्थिति (${filteredDisplayMembers.size}):" else "Downline Team Members & Installments (${filteredDisplayMembers.size}):",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = NavyPrimary
                )
            }
        }

        // 👥 5. DOWNLINE MEMBER CARDS (WITH COMMISSION + INSTALLMENT PROGRESS + PASSBOOK)
        if (filteredDisplayMembers.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = NavyPrimary.copy(alpha = 0.1f),
                            shape = CircleShape,
                            modifier = Modifier.size(54.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.GroupAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                    tint = NavyPrimary
                                )
                            }
                        }

                        Text(
                            text = if (isHindi) "आपकी टीम में अभी कोई सदस्य नहीं जुड़े हैं" else "No Team Members Joined Yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )

                        Text(
                            text = if (isHindi) 
                                "नए सदस्यों को अपने रेफरल कोड (${user.memberId}) से जोड़ें और 3 स्तरों तक कमीशन कमाएं:\n• लेवल 1 (सीधे सदस्य): ₹50 प्रति सदस्य\n• लेवल 2 (उनकी टीम): ₹30 प्रति सदस्य\n• लेवल 3 (उनकी टीम): ₹20 प्रति सदस्य" 
                            else 
                                "Invite members using your Referral Code (${user.memberId}) to earn 3-Level recurring commissions:\n• Level 1 (Direct): ₹50 / member\n• Level 2 (2nd Gen): ₹30 / member\n• Level 3 (3rd Gen): ₹20 / member",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            lineHeight = 18.sp
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Button(
                            onClick = {
                                val shareText = if (isHindi)
                                    "नमस्ते! क्वांटम इन्वेस्टमेंट 24-महीने ₹500 स्कीम से जुड़ें और हर महीने लकी ड्रा इनाम व मासिक रिटर्न पाएं।\n\nजुड़ते समय मेरा स्पॉन्सर / रेफरल कोड दर्ज करें:\n👉 रेफरल ID: ${user.memberId}\n👉 सदस्य नाम: ${user.name}"
                                else
                                    "Hello! Join Quantum Investment 24-Month ₹500 Scheme to win monthly lucky draw prizes and stable returns.\n\nUse my Referral / Sponsor Code when joining:\n👉 Sponsor ID: ${user.memberId}\n👉 Member Name: ${user.name}"

                                val sendIntent = Intent().apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                    type = "text/plain"
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Referral Invite"))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isHindi) "व्हाट्सएप पर रेफरल लिंक शेयर करें" else "Share Referral Invite on WhatsApp",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        } else {
            items(filteredDisplayMembers) { (member, levelTag, commPerMember) ->
                val memberInst = remember(allInstallments, member.memberId) {
                    allInstallments.filter { it.memberId == member.memberId }.sortedBy { it.monthNumber }
                }
                val paidCount = memberInst.count { it.status == "Paid" }
                val paidAmount = paidCount * 500
                val remainingCount = (24 - paidCount).coerceAtLeast(0)
                val remainingAmount = remainingCount * 500
                val latestPaid = memberInst.filter { it.status == "Paid" }.maxByOrNull { it.monthNumber }

                DownlineMemberFullCard(
                    member = member,
                    levelTag = levelTag,
                    commPerMember = commPerMember,
                    paidCount = paidCount,
                    paidAmount = paidAmount,
                    remainingCount = remainingCount,
                    remainingAmount = remainingAmount,
                    latestPaid = latestPaid,
                    installments = memberInst,
                    isHindi = isHindi,
                    onViewPassbook = { selectedMemberForPassbook = member }
                )
            }
        }
    }

    // 📄 FULL 24-MONTH PASSBOOK DIALOG FOR SELECTED DOWNLINE MEMBER
    selectedMemberForPassbook?.let { member ->
        val memberInst = remember(allInstallments, member.memberId) {
            allInstallments.filter { it.memberId == member.memberId }.sortedBy { it.monthNumber }
        }
        val paidCount = memberInst.count { it.status == "Paid" }
        val paidAmt = paidCount * 500
        val remainingAmt = (24 - paidCount).coerceAtLeast(0) * 500

        AlertDialog(
            onDismissRequest = { selectedMemberForPassbook = null },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (isHindi) "📖 सदस्य किस्त पासबुक" else "📖 Member Installment Ledger",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                        Text(
                            text = "${member.name} (${member.memberId})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusBadge(status = member.status)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Summary Banner in Modal
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = NavyLight),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if (isHindi) "जमा महीने" else "Months Paid", fontSize = 10.sp, color = Color.LightGray)
                                Text("$paidCount / 24", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if (isHindi) "कुल जमा" else "Total Paid", fontSize = 10.sp, color = Color.LightGray)
                                Text("₹$paidAmt", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = EmeraldPaid)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if (isHindi) "शेष बकाया" else "Due Amount", fontSize = 10.sp, color = Color.LightGray)
                                Text("₹$remainingAmt", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = GoldLight)
                            }
                        }
                    }

                    // 24-Month Installment Rows
                    Text(
                        text = if (isHindi) "सभी 24 महीनों की किस्तों की स्थिति:" else "All 24 Monthly Installments Status:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )

                    for (m in 1..24) {
                        val inst = memberInst.find { it.monthNumber == m }
                        val isPaid = inst?.status == "Paid"

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isPaid) EmeraldPaid.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            ),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(0.5.dp, if (isPaid) EmeraldPaid.copy(alpha = 0.4f) else Color.LightGray.copy(alpha = 0.3f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        color = if (isPaid) EmeraldPaid else Color.Gray,
                                        shape = CircleShape,
                                        modifier = Modifier.size(20.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "$m",
                                                color = Color.White,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    Column {
                                        Text(
                                            text = "Month $m (₹500)",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isPaid) EmeraldPaid else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (isPaid && !inst?.paymentDate.isNullOrBlank()) {
                                            Text(
                                                text = "Paid on: ${inst?.paymentDate} ${inst?.transactionNumber?.let { "• Txn: $it" } ?: ""}",
                                                fontSize = 9.sp,
                                                color = Color.Gray
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    color = if (isPaid) EmeraldPaid.copy(alpha = 0.2f) else MaterialTheme.colorScheme.error.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = if (isPaid) (if (isHindi) "जमा ✅" else "Paid ✅") else (if (isHindi) "बाकी ⏳" else "Pending ⏳"),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isPaid) EmeraldPaid else MaterialTheme.colorScheme.error,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { selectedMemberForPassbook = null },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(if (isHindi) "बंद करें" else "Close")
                }
            }
        )
    }
}

@Composable
private fun DownlineMemberFullCard(
    member: MemberEntity,
    levelTag: String,
    commPerMember: Int,
    paidCount: Int,
    paidAmount: Int,
    remainingCount: Int,
    remainingAmount: Int,
    latestPaid: InstallmentEntity?,
    installments: List<InstallmentEntity>,
    isHindi: Boolean,
    onViewPassbook: () -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("downline_card_${member.memberId}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (paidCount > 0) EmeraldPaid.copy(alpha = 0.3f) else Color.LightGray.copy(alpha = 0.4f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header Row: Name, Level Badge, Commission Badge, Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = NavyPrimary.copy(alpha = 0.1f),
                        shape = CircleShape,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = member.name.take(1).uppercase(),
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary,
                                fontSize = 15.sp
                            )
                        }
                    }

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = member.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary
                            )
                            Surface(
                                color = GoldAccent.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = levelTag,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = GoldAccent,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "ID: ${member.memberId} • Mobile: ${member.mobile}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusBadge(status = member.status)
                    Surface(
                        color = EmeraldPaid.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "Comm: +₹$commPerMember",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldPaid,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Installment Progress Section
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (isHindi) "जमा किस्तें: " else "Paid Installments: ",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$paidCount / 24 ${if (isHindi) "महीने" else "Months"}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (paidCount > 0) EmeraldPaid else MaterialTheme.colorScheme.error
                            )
                        }

                        Text(
                            text = "₹$paidAmount / ₹12,000",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = EmeraldPaid
                        )
                    }

                    // Progress Bar
                    val progress = (paidCount / 24f).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = EmeraldPaid,
                        trackColor = Color.LightGray.copy(alpha = 0.4f)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (latestPaid != null) {
                                if (isHindi) "अंतिम जमा: Month ${latestPaid.monthNumber} (${latestPaid.paymentDate ?: "Paid"})"
                                else "Last: Month ${latestPaid.monthNumber} (${latestPaid.paymentDate ?: "Paid"})"
                            } else {
                                if (isHindi) "कोई किस्त जमा नहीं" else "No payment recorded yet"
                            },
                            fontSize = 10.sp,
                            color = Color.Gray
                        )

                        Text(
                            text = if (isHindi) "बकाया: ₹$remainingAmount ($remainingCount महीने)" else "Due: ₹$remainingAmount ($remainingCount mos)",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (remainingAmount > 0) MaterialTheme.colorScheme.error else EmeraldPaid
                        )
                    }
                }
            }

            // 24 Months Quick Dot / Number Grid Preview + Passbook Button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded }
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isHindi) {
                        if (isExpanded) "🔼 24 महीने का ग्रिड छुपाएं" else "🔽 24 महीने का ग्रिड देखें (1-24 Months Grid)"
                    } else {
                        if (isExpanded) "🔼 Hide 24-Month Grid" else "🔽 View 24-Month Grid (1-24 Months)"
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyPrimary
                )

                TextButton(
                    onClick = onViewPassbook,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(13.dp), tint = GoldAccent)
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(if (isHindi) "पासबुक देखें" else "Passbook", fontSize = 11.sp, color = GoldAccent, fontWeight = FontWeight.Bold)
                }
            }

            // Expandable 24-Month Visual Boxes
            if (isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isHindi) "महीना-वार स्थिति (हरे = जमा, धूसर = बाकी):" else "Month-by-Month Status (Green = Paid, Gray = Due):",
                        fontSize = 10.sp,
                        color = Color.Gray
                    )

                    // 4 rows of 6 months
                    for (row in 0 until 4) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (col in 1..6) {
                                val monthNum = row * 6 + col
                                val isPaid = installments.any { it.monthNumber == monthNum && it.status == "Paid" }

                                Surface(
                                    color = if (isPaid) EmeraldPaid else Color.LightGray.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(26.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "M$monthNum" + if (isPaid) "✓" else "",
                                            fontSize = 9.sp,
                                            fontWeight = if (isPaid) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isPaid) Color.White else Color.DarkGray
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

@Composable
private fun TeamStatCard(
    title: String,
    value: String,
    subtitle: String,
    color: Color,
    modifier: Modifier = Modifier,
    horizontal: Boolean = false
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.08f)),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.5.dp, color.copy(alpha = 0.3f))
    ) {
        if (horizontal) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = color)
                    Text(subtitle, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(value, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = color)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = color)
                Text(value, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = color)
                Text(subtitle, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CommissionRateCard(
    title: String,
    rate: String,
    count: Int,
    totalAmt: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
            Text(rate, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = color)
            Spacer(modifier = Modifier.height(2.dp))
            Text("$count Members", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Surface(
                color = color.copy(alpha = 0.15f),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.padding(top = 2.dp)
            ) {
                Text(
                    text = "Total: ₹$totalAmt",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = color,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
    }
}
