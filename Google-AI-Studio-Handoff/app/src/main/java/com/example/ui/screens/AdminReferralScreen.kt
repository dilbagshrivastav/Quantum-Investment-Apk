package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.data.db.MemberEntity
import com.example.ui.components.StatusBadge
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminReferralScreen(
    members: List<MemberEntity>,
    language: String = "en",
    onUpdatePaidCommission: (memberId: String, paidAmount: Double) -> Unit = { _, _ -> }
) {
    val isHindi = language == "hi"
    val nonAdminMembers = members.filter { !it.isAdmin }

    var selectedMemberForPayout by remember { mutableStateOf<Pair<MemberEntity, Int>?>(null) }
    var selectedViewTab by remember { mutableIntStateOf(1) } // Default to Commission Payout Table for fast management
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("All") } // "All", "Pending", "Paid", "HasReferrals"

    // Helper function to calculate total 3-level commission earned by a member
    fun calculateMemberEarnedCommission(m: MemberEntity): Int {
        return com.example.ui.utils.ReferralCalculator.calculateEarnedCommission(m, nonAdminMembers)
    }

    // Filtered members based on search and status filter
    val filteredMembers = remember(nonAdminMembers, searchQuery, statusFilter) {
        nonAdminMembers.filter { member ->
            val matchesQuery = searchQuery.isBlank() ||
                    member.name.contains(searchQuery, ignoreCase = true) ||
                    member.memberId.contains(searchQuery, ignoreCase = true) ||
                    member.mobile.contains(searchQuery, ignoreCase = true) ||
                    (member.sponsorId?.contains(searchQuery, ignoreCase = true) == true)

            val earned = calculateMemberEarnedCommission(member)
            val paid = member.paidCommission.toInt()
            val pending = maxOf(0, earned - paid)

            val matchesFilter = when (statusFilter) {
                "Pending" -> pending > 0
                "Paid" -> earned > 0 && pending == 0
                "HasReferrals" -> earned > 0
                "NoCommission" -> earned == 0
                else -> true
            }

            matchesQuery && matchesFilter
        }
    }

    // Find root members for tree view
    val rootMembers = remember(nonAdminMembers, searchQuery) {
        if (searchQuery.isNotBlank()) {
            // When searching in tree view, show matching members as root entries
            nonAdminMembers.filter { member ->
                member.name.contains(searchQuery, ignoreCase = true) ||
                member.memberId.contains(searchQuery, ignoreCase = true) ||
                member.mobile.contains(searchQuery, ignoreCase = true) ||
                (member.sponsorId?.contains(searchQuery, ignoreCase = true) == true)
            }
        } else {
            nonAdminMembers.filter { m ->
                m.sponsorId == null || nonAdminMembers.none { parent -> com.example.ui.utils.ReferralCalculator.isSponsorMatch(m.sponsorId, parent) }
            }
        }
    }

    // Summary statistics
    val totalEarnedAll = remember(nonAdminMembers) { nonAdminMembers.sumOf { calculateMemberEarnedCommission(it) } }
    val totalPaidAll = remember(nonAdminMembers) { nonAdminMembers.sumOf { it.paidCommission.toInt() } }
    val totalPendingAll = maxOf(0, totalEarnedAll - totalPaidAll)

    if (selectedMemberForPayout != null) {
        val (member, earned) = selectedMemberForPayout!!
        PayCommissionDialog(
            member = member,
            earnedCommission = earned,
            language = language,
            onDismiss = { selectedMemberForPayout = null },
            onConfirmPay = { mId, amount ->
                onUpdatePaidCommission(mId, amount)
                selectedMemberForPayout = null
            }
        )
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.AccountTree, contentDescription = null, tint = NavyPrimary)
                Text(
                    text = if (isHindi) "रेफरल नेटवर्क और कमीशन" else "Referral Network & Commission",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = NavyPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = if (isHindi) "3-स्तरीय कमीशन दरें: L1 = ₹50, L2 = ₹30, L3 = ₹20" else "3-Level Scheme: Direct L1 = ₹50, L2 = ₹30, L3 = ₹20",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Total Commission Summary Banner
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = NavyPrimary),
            shape = RoundedCornerShape(14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (isHindi) "कुल अर्जित कमीशन" else "Total Earned", fontSize = 10.sp, color = Color.White.copy(alpha = 0.8f))
                    Text("₹$totalEarnedAll", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = GoldAccent)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (isHindi) "कुल भुगतान हुआ" else "Total Paid", fontSize = 10.sp, color = Color.White.copy(alpha = 0.8f))
                    Text("₹$totalPaidAll", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = EmeraldPaid)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (isHindi) "कुल शेष बकाया" else "Total Pending", fontSize = 10.sp, color = Color.White.copy(alpha = 0.8f))
                    Text("₹$totalPendingAll", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (totalPendingAll > 0) Color(0xFFFF8A80) else Color.White)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Search Bar (Name, Member ID, Mobile, Sponsor)
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(if (isHindi) "सदस्य खोजें (नाम, ID, मोबाइल, स्पॉन्सर)..." else "Search member (Name, ID, Mobile, Sponsor)...", fontSize = 13.sp) },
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
                .testTag("referral_commission_search_input")
        )

        Spacer(modifier = Modifier.height(8.dp))

        // View Tabs: Payout Table vs Tree View
        TabRow(
            selectedTabIndex = selectedViewTab,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Tab(
                selected = selectedViewTab == 1,
                onClick = { selectedViewTab = 1 },
                text = { Text(if (isHindi) "💳 कमीशन भुगतान (Payouts)" else "💳 Commission Payouts", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            )
            Tab(
                selected = selectedViewTab == 0,
                onClick = { selectedViewTab = 0 },
                text = { Text(if (isHindi) "🌳 नेटवर्क ट्री" else "🌳 Network Tree", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (selectedViewTab == 1) {
            // Filter Chips Row for Commission Payouts
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                item {
                    FilterChip(
                        selected = statusFilter == "All",
                        onClick = { statusFilter = "All" },
                        label = { Text(if (isHindi) "सभी (${nonAdminMembers.size})" else "All (${nonAdminMembers.size})", fontSize = 11.sp) }
                    )
                }
                item {
                    FilterChip(
                        selected = statusFilter == "Pending",
                        onClick = { statusFilter = "Pending" },
                        label = { Text(if (isHindi) "बकाया / पेंडिंग" else "Pending Payout", fontSize = 11.sp) }
                    )
                }
                item {
                    FilterChip(
                        selected = statusFilter == "Paid",
                        onClick = { statusFilter = "Paid" },
                        label = { Text(if (isHindi) "पूर्ण चुकता" else "Fully Paid", fontSize = 11.sp) }
                    )
                }
                item {
                    FilterChip(
                        selected = statusFilter == "HasReferrals",
                        onClick = { statusFilter = "HasReferrals" },
                        label = { Text(if (isHindi) "रेफरल वाले" else "With Referrals", fontSize = 11.sp) }
                    )
                }
            }
        }

        if (filteredMembers.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.SearchOff, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(36.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isHindi) "कोई सदस्य नहीं मिला। कृपया खोज शब्द बदलें।" else "No matching members found.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Gray
                    )
                }
            }
        } else if (selectedViewTab == 0) {
            // Tree View
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(rootMembers) { root ->
                    TreeNodeCard(
                        parent = root,
                        allMembers = nonAdminMembers,
                        isHindi = isHindi,
                        depth = 0,
                        onPayClick = { member, earned ->
                            selectedMemberForPayout = member to earned
                        }
                    )
                }
            }
        } else {
            // Commission Payout Table
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredMembers) { member ->
                    val earned = calculateMemberEarnedCommission(member)
                    val paid = member.paidCommission.toInt()
                    val pending = maxOf(0, earned - paid)

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = member.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = NavyPrimary
                                    )
                                    Text(
                                        text = "ID: ${member.memberId} | Mobile: ${member.mobile} | Sponsor: ${member.sponsorId ?: "Direct"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Surface(
                                    color = if (pending == 0 && earned > 0) EmeraldPaid.copy(alpha = 0.15f)
                                    else if (paid > 0) GoldAccent.copy(alpha = 0.15f)
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (pending == 0 && earned > 0) (if (isHindi) "पूर्ण चुकता" else "Fully Paid")
                                        else if (paid > 0) (if (isHindi) "आंशिक चुकता" else "Partially Paid")
                                        else (if (isHindi) "अनपेय / पेंडिंग" else "Unpaid"),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (pending == 0 && earned > 0) EmeraldPaid else if (paid > 0) GoldAccent else Color.Gray,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MetricColumn(label = if (isHindi) "अर्जित कमीशन" else "Earned", value = "₹$earned", color = NavyPrimary)
                                MetricColumn(label = if (isHindi) "भुगतान किया" else "Paid", value = "₹$paid", color = EmeraldPaid)
                                MetricColumn(label = if (isHindi) "शेष बकाया" else "Pending", value = "₹$pending", color = if (pending > 0) MaterialTheme.colorScheme.error else Color.Gray)

                                Button(
                                    onClick = { selectedMemberForPayout = member to earned },
                                    colors = ButtonDefaults.buttonColors(containerColor = GoldAccent),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.Black)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (isHindi) "भुगतान करें" else "Pay Payout", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.Black)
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
private fun MetricColumn(label: String, value: String, color: Color) {
    Column {
        Text(label, fontSize = 10.sp, color = Color.Gray)
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun TreeNodeCard(
    parent: MemberEntity,
    allMembers: List<MemberEntity>,
    isHindi: Boolean,
    depth: Int,
    onPayClick: (MemberEntity, Int) -> Unit
) {
    val hierarchy = remember(parent, allMembers) {
        com.example.ui.utils.ReferralCalculator.calculateHierarchy(parent, allMembers)
    }
    val children = hierarchy.level1
    val earned = hierarchy.earnedCommission
    val paid = hierarchy.paidCommission
    val pending = hierarchy.pendingCommission

    val levelTag = when (depth) {
        0 -> "ROOT"
        1 -> "L1 (₹50)"
        2 -> "L2 (₹30)"
        3 -> "L3 (₹20)"
        else -> "L$depth"
    }

    val badgeColor = when (depth) {
        0 -> NavyPrimary
        1 -> EmeraldPaid
        2 -> NavyPrimary
        3 -> GoldAccent
        else -> Color.Gray
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (depth * 10).coerceAtMost(30).dp),
        colors = CardDefaults.cardColors(
            containerColor = if (depth == 0) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant
        ),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = if (depth == 0) 2.dp else 0.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (depth > 0) "└─ " else "👤 ",
                        fontWeight = FontWeight.Bold,
                        color = GoldAccent
                    )
                    Text(
                        text = parent.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = NavyPrimary
                    )
                    Text(
                        text = "(${parent.memberId})",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = GoldAccent
                    )

                    Surface(
                        color = badgeColor.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = levelTag,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }

                StatusBadge(status = parent.status)
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Joined: ${parent.joiningDate} | Sponsor: ${parent.sponsorId ?: "Direct Root"} | Team Size: ${children.size}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Earned: ₹$earned | Paid: ₹$paid | Pending: ₹$pending",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (pending > 0) MaterialTheme.colorScheme.error else EmeraldPaid
                )

                TextButton(
                    onClick = { onPayClick(parent, earned) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isHindi) "कमीशन दें" else "Pay Commission", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (children.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))

                children.forEach { child ->
                    TreeNodeCard(
                        parent = child,
                        allMembers = allMembers,
                        isHindi = isHindi,
                        depth = depth + 1,
                        onPayClick = onPayClick
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }
    }
}
