package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.db.InstallmentEntity
import com.example.data.db.MemberEntity
import com.example.data.db.PlanEntity
import com.example.data.db.RepaymentEntity
import com.example.ui.components.StatusBadge
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldLight
import com.example.ui.theme.NavyPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminMembersScreen(
    members: List<MemberEntity>,
    plans: List<PlanEntity> = emptyList(),
    installments: List<InstallmentEntity> = emptyList(),
    repayments: List<RepaymentEntity> = emptyList(),
    searchQuery: String,
    statusFilter: String,
    syncMessage: String? = null,
    language: String = "en",
    onSearchChange: (String) -> Unit,
    onFilterChange: (String) -> Unit,
    onAddMemberClick: () -> Unit,
    onSelectMember: (MemberEntity) -> Unit,
    onActivateNewPlan: (MemberEntity) -> Unit,
    onRecordPayment: ((MemberEntity) -> Unit)? = null,
    onUpdateMemberStatus: ((MemberEntity, String) -> Unit)? = null,
    onUpdatePaidCommission: ((String, Double) -> Unit)? = null,
    onDeleteMember: ((MemberEntity) -> Unit)? = null,
    onClearSyncMessage: () -> Unit = {}
) {
    val isHindi = language == "hi"

    var selectedMemberForPayout by remember { mutableStateOf<Pair<MemberEntity, Int>?>(null) }
    var memberToDelete by remember { mutableStateOf<MemberEntity?>(null) }

    if (selectedMemberForPayout != null && onUpdatePaidCommission != null) {
        val (m, earned) = selectedMemberForPayout!!
        PayCommissionDialog(
            member = m,
            earnedCommission = earned,
            language = language,
            onDismiss = { selectedMemberForPayout = null },
            onConfirmPay = { memberId, paidAmount ->
                onUpdatePaidCommission(memberId, paidAmount)
                selectedMemberForPayout = null
            }
        )
    }

    if (memberToDelete != null && onDeleteMember != null) {
        val m = memberToDelete!!
        AlertDialog(
            onDismissRequest = { memberToDelete = null },
            icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = Color.Red, modifier = Modifier.size(36.dp)) },
            title = {
                Text(
                    text = if (isHindi) "सदस्य हटाएं? (Delete Member)" else "Delete Member?",
                    fontWeight = FontWeight.Bold,
                    color = Color.Red
                )
            },
            text = {
                Text(
                    text = if (isHindi)
                        "क्या आप वाकई '${m.name}' (${m.memberId}) को हटाना चाहते हैं? इसके सभी प्लान व किश्त रिकॉर्ड हमेशा के लिए हटा दिए जाएंगे।"
                    else
                        "Are you sure you want to permanently delete '${m.name}' (${m.memberId})? All associated plans and payments will be deleted.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toDel = m
                        memberToDelete = null
                        onDeleteMember(toDel)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                ) {
                    Text(if (isHindi) "हाँ, हटाएं" else "Yes, Delete", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { memberToDelete = null }) {
                    Text(if (isHindi) "रद्द करें" else "Cancel")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        if (!syncMessage.isNullOrBlank()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = syncMessage,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onClearSyncMessage,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Search Input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text(if (isHindi) "सदस्य नाम, Member ID, मोबाइल या रेफरल ID से खोजें..." else "Search Name, Member ID, Mobile, Sponsor...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear")
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_search_input"),
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Filter Chips Row
        ScrollableTabRow(
            selectedTabIndex = listOf("All", "Active", "Inactive", "Completed").indexOf(statusFilter).coerceAtLeast(0),
            edgePadding = 0.dp,
            containerColor = Color.Transparent,
            divider = {}
        ) {
            listOf("All", "Active", "Inactive", "Completed").forEach { filterOpt ->
                Tab(
                    selected = statusFilter == filterOpt,
                    onClick = { onFilterChange(filterOpt) },
                    text = {
                        Text(
                            text = if (filterOpt == "All") (if (isHindi) "सभी" else "All (${members.size})") else filterOpt,
                            fontWeight = if (statusFilter == filterOpt) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 12.sp,
                            color = if (statusFilter == filterOpt) NavyPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Header Row + Add Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isHindi) "सदस्य रिकॉर्ड्स (${members.size})" else "Member Profiles (${members.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = NavyPrimary
            )

            Button(
                onClick = onAddMemberClick,
                colors = ButtonDefaults.buttonColors(containerColor = GoldAccent),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("add_member_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isHindi) "नया सदस्य" else "Add Member", fontSize = 12.sp, color = NavyPrimary, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (members.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Text(
                    text = if (isHindi) "कोई सदस्य नहीं मिला।" else "No matching members found.",
                    modifier = Modifier.padding(20.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(members) { m ->
                    val memberPlans = plans.filter { it.memberId == m.memberId }
                    val memberInsts = installments.filter { it.memberId == m.memberId }
                    val memberReps = repayments.filter { it.memberId == m.memberId }

                    val activePlan = memberPlans.firstOrNull { it.status == "Active" } ?: memberPlans.lastOrNull()

                    val paidInstsCount = memberInsts.count { it.status == "Paid" }
                    val totalPaidAmount = paidInstsCount * 500
                    val remainingInstsCount = (24 - paidInstsCount).coerceAtLeast(0)

                    val isRepaid = memberReps.any { it.status == "Completed" }

                    // Calculate earned commission for m
                    val l1 = members.filter { !it.isAdmin && it.sponsorId == m.memberId }
                    val l1Ids = l1.map { it.memberId }.toSet()
                    val l2 = if (l1Ids.isEmpty()) emptyList() else members.filter { !it.isAdmin && it.sponsorId in l1Ids }
                    val l2Ids = l2.map { it.memberId }.toSet()
                    val l3 = if (l2Ids.isEmpty()) emptyList() else members.filter { !it.isAdmin && it.sponsorId in l2Ids }
                    val earnedCommission = (l1.size * 50) + (l2.size * 30) + (l3.size * 20)

                    AdminMemberCard(
                        member = m,
                        plan = activePlan,
                        totalPaid = totalPaidAmount,
                        paidCount = paidInstsCount,
                        remainingCount = remainingInstsCount,
                        repaymentStatus = if (isRepaid) "Completed" else if (paidInstsCount >= 24) "Pending" else "N/A",
                        earnedCommission = earnedCommission,
                        isHindi = isHindi,
                        onCardClick = { onSelectMember(m) },
                        onNewPlanClick = { onActivateNewPlan(m) },
                        onRecordPaymentClick = { if (onRecordPayment != null) onRecordPayment(m) },
                        onPayCommissionClick = { selectedMemberForPayout = m to earnedCommission },
                        onDeleteMemberClick = { memberToDelete = m },
                        onUpdateStatus = { newStatus ->
                            if (onUpdateMemberStatus != null) {
                                onUpdateMemberStatus(m, newStatus)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminMemberCard(
    member: MemberEntity,
    plan: PlanEntity?,
    totalPaid: Int,
    paidCount: Int,
    remainingCount: Int,
    repaymentStatus: String,
    earnedCommission: Int = 0,
    isHindi: Boolean,
    onCardClick: () -> Unit,
    onNewPlanClick: () -> Unit,
    onRecordPaymentClick: () -> Unit,
    onPayCommissionClick: (() -> Unit)? = null,
    onDeleteMemberClick: (() -> Unit)? = null,
    onUpdateStatus: ((String) -> Unit)? = null
) {
    var showStatusMenu by remember { mutableStateOf(false) }
    val paidComm = member.paidCommission.toInt()
    val pendingComm = maxOf(0, earnedCommission - paidComm)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCardClick() }
            .testTag("admin_member_card_${member.memberId}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Profile Photo / Initials Avatar
                    if (!member.photoUri.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(member.photoUri)
                                .crossfade(true)
                                .build(),
                            contentDescription = "Member Photo",
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, GoldAccent, CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Surface(
                            modifier = Modifier.size(42.dp),
                            shape = CircleShape,
                            color = NavyPrimary.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, NavyPrimary.copy(alpha = 0.3f))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = member.name.take(2).uppercase(),
                                    fontWeight = FontWeight.Bold,
                                    color = NavyPrimary,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }

                    Column {
                        Text(
                            text = member.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                        Text(
                            text = "ID: ${member.memberId} • Mobile: ${member.mobile}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Interactive Status Badge with Dropdown & Delete Action
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box {
                        Surface(
                            onClick = { showStatusMenu = true },
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                            modifier = Modifier.testTag("change_status_badge_${member.memberId}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                StatusBadge(status = member.status)
                                Spacer(modifier = Modifier.width(2.dp))
                                Icon(
                                    Icons.Default.ArrowDropDown,
                                    contentDescription = "Change Status",
                                    modifier = Modifier.size(18.dp),
                                    tint = NavyPrimary
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showStatusMenu,
                            onDismissRequest = { showStatusMenu = false }
                        ) {
                            Text(
                                text = if (isHindi) "स्थिति बदलें (Set Status)" else "Set Member Status",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                            HorizontalDivider()

                            DropdownMenuItem(
                                text = { Text("🟢 Active (सक्रिय)", fontWeight = if (member.status == "Active") FontWeight.Bold else FontWeight.Normal) },
                                onClick = {
                                    showStatusMenu = false
                                    onUpdateStatus?.invoke("Active")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("🔴 Inactive (निष्क्रिय)", fontWeight = if (member.status == "Inactive") FontWeight.Bold else FontWeight.Normal) },
                                onClick = {
                                    showStatusMenu = false
                                    onUpdateStatus?.invoke("Inactive")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("🎓 Completed (पूर्ण)", fontWeight = if (member.status == "Completed") FontWeight.Bold else FontWeight.Normal) },
                                onClick = {
                                    showStatusMenu = false
                                    onUpdateStatus?.invoke("Completed")
                                }
                            )
                        }
                    }

                    if (onDeleteMemberClick != null) {
                        IconButton(
                            onClick = onDeleteMemberClick,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Delete Member",
                                tint = Color.Red.copy(alpha = 0.8f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = Color.LightGray.copy(alpha = 0.4f))
            Spacer(modifier = Modifier.height(10.dp))

            // Grid Metrics for Plan & Installments
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Reg Date: ${member.joiningDate}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Plan Start: ${plan?.startDate ?: "N/A"}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Installment: ₹500/Mo", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = NavyPrimary)
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text("Total Paid: ₹$totalPaid", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = EmeraldPaid)
                    Text("Installments Paid: $paidCount / 24", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    Text("Remaining: $remainingCount", fontSize = 11.sp, color = Color.Gray)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Plan Status: ${plan?.status ?: "Active"}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyPrimary
                )

                Text(
                    text = "Repayment: $repaymentStatus",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (repaymentStatus == "Completed") EmeraldPaid else NavyPrimary
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Commission Summary Row
            Surface(
                color = GoldAccent.copy(alpha = 0.1f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Comm: Earned ₹$earnedCommission | Paid ₹$paidComm | Pending ₹$pendingComm",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )

                    if (onPayCommissionClick != null) {
                        TextButton(
                            onClick = onPayCommissionClick,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) {
                            Text(if (isHindi) "पे कमीशन" else "Pay Comm", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = GoldAccent)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val context = LocalContext.current
            val dueInfo = remember { com.example.util.ReminderNotificationHelper.getDueStatus() }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onCardClick,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    modifier = Modifier.weight(0.9f)
                ) {
                    Text(if (isHindi) "प्रोफाइल" else "Profile", fontSize = 11.sp)
                }

                Button(
                    onClick = onRecordPaymentClick,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f).testTag("record_payment_btn_${member.memberId}")
                ) {
                    Icon(Icons.Default.AddCard, contentDescription = null, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(if (isHindi) "+ भुगतान" else "+ Payment", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                // WhatsApp 1-Click Reminder Button
                Button(
                    onClick = {
                        com.example.util.ReminderNotificationHelper.openWhatsAppReminder(
                            context = context,
                            mobileNumber = member.mobile,
                            memberName = member.name,
                            monthName = if (isHindi) dueInfo.monthNameHi else dueInfo.monthName,
                            isOverdue = dueInfo.isOverdue,
                            isHindi = isHindi
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    modifier = Modifier.weight(0.95f).testTag("whatsapp_remind_btn_${member.memberId}")
                ) {
                    Text("💬", fontSize = 12.sp)
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = if (isHindi) "याद दिलाएं" else "Remind",
                        fontSize = 11.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = onNewPlanClick,
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    modifier = Modifier.weight(0.85f).testTag("activate_new_plan_btn_${member.memberId}")
                ) {
                    Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(if (isHindi) "+ प्लान" else "+ Plan", fontSize = 11.sp)
                }
            }
        }
    }
}
