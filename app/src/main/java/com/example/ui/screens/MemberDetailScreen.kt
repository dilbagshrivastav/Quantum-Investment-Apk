package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.db.InstallmentEntity
import com.example.data.db.MemberEntity
import com.example.data.db.PlanEntity
import com.example.data.db.RepaymentEntity
import com.example.ui.components.ProgressBarWithPercentage
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import java.io.File
import java.io.FileOutputStream

/**
 * MemberDetailScreen Composable
 * Displays individual member profile with full administrative capabilities:
 * - Edit Member details (Name, Mobile, Sponsor, Joining Date, PIN, Status)
 * - Upload / change profile photo
 * - Delete Member with full cascading safety & confirmation
 * - Delete Plan with confirmation
 * - 24-month investment progress and installment records
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberDetailScreen(
    member: MemberEntity,
    plans: List<PlanEntity>,
    installments: List<InstallmentEntity>,
    repayments: List<RepaymentEntity> = emptyList(),
    language: String = "en",
    onBackClick: () -> Unit,
    onSelectInstallment: ((InstallmentEntity) -> Unit)? = null,
    onActivateNewPlan: ((MemberEntity) -> Unit)? = null,
    onUpdateStatus: ((String) -> Unit)? = null,
    onEditMember: ((MemberEntity, String, String, String?, String, String, String, String?) -> Unit)? = null,
    onDeleteMember: ((MemberEntity) -> Unit)? = null,
    onDeletePlan: ((PlanEntity) -> Unit)? = null,
    onUpdatePhoto: ((MemberEntity, String?) -> Unit)? = null
) {
    val isHindi = language == "hi"
    val context = LocalContext.current

    // Dialog States
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showDeleteMemberDialog by remember { mutableStateOf(false) }
    var showDeletePlanDialog by remember { mutableStateOf<PlanEntity?>(null) }
    var showMemberStatusMenu by remember { mutableStateOf(false) }

    // Image Picker Launcher for Member Photo
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                val internalFile = File(context.filesDir, "profile_${member.memberId}_${System.currentTimeMillis()}.jpg")
                val outputStream = FileOutputStream(internalFile)
                inputStream?.use { input ->
                    outputStream.use { output ->
                        input.copyTo(output)
                    }
                }
                val persistentUri = Uri.fromFile(internalFile).toString()
                onUpdatePhoto?.invoke(member, persistentUri)
            } catch (e: Exception) {
                onUpdatePhoto?.invoke(member, uri.toString())
            }
        }
    }

    // Default to the first active plan or most recent plan
    var selectedPlanId by remember(plans) {
        mutableStateOf(plans.firstOrNull { it.status == "Active" }?.planId ?: plans.firstOrNull()?.planId ?: 0L)
    }

    val currentPlan = remember(plans, selectedPlanId) {
        plans.firstOrNull { it.planId == selectedPlanId } ?: plans.firstOrNull()
    }

    // Filter installments matching selected plan
    val planInstallments = remember(installments, selectedPlanId) {
        if (selectedPlanId != 0L) {
            installments.filter { it.planId == selectedPlanId }
        } else {
            installments.filter { it.memberId == member.memberId }
        }
    }

    val paidCount = planInstallments.count { it.status == "Paid" }
    val totalPaidAmount = paidCount * 500
    val totalGoalAmount = 24 * 500
    val remainingAmount = totalGoalAmount - totalPaidAmount

    var statusFilter by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }

    val filteredInstallments = remember(planInstallments, statusFilter, searchQuery) {
        planInstallments.filter { inst ->
            val matchesFilter = when (statusFilter) {
                "Paid" -> inst.status == "Paid"
                "Pending" -> inst.status == "Pending"
                else -> true
            }

            val matchesSearch = searchQuery.isBlank() ||
                    "Month ${inst.monthNumber}".contains(searchQuery, ignoreCase = true) ||
                    (inst.transactionNumber?.contains(searchQuery, ignoreCase = true) ?: false) ||
                    (inst.paymentDate?.contains(searchQuery, ignoreCase = true) ?: false) ||
                    inst.dueDate.contains(searchQuery, ignoreCase = true) ||
                    (inst.remarks?.contains(searchQuery, ignoreCase = true) ?: false)

            matchesFilter && matchesSearch
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        // Top Navigation & Member Profile Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = NavyPrimary),
            shape = RoundedCornerShape(18.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Bar with Back, Title, and Status Dropdown
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("member_detail_back_btn")
                    ) {
                        Icon(
                            Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }

                    Text(
                        text = if (isHindi) "सदस्य प्रोफ़ाइल और विवरण" else "Member Profile & Details",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = GoldLight
                    )

                    Box {
                        Surface(
                            onClick = { showMemberStatusMenu = true },
                            shape = RoundedCornerShape(20.dp),
                            color = Color.White.copy(alpha = 0.15f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                StatusBadge(status = member.status)
                                Spacer(modifier = Modifier.width(2.dp))
                                Icon(
                                    Icons.Default.ArrowDropDown,
                                    contentDescription = "Edit Status",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showMemberStatusMenu,
                            onDismissRequest = { showMemberStatusMenu = false }
                        ) {
                            Text(
                                text = if (isHindi) "सदस्य स्थिति बदलें" else "Change Member Status",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                            HorizontalDivider()

                            DropdownMenuItem(
                                text = { Text("🟢 Active (सक्रिय)", fontWeight = if (member.status == "Active") FontWeight.Bold else FontWeight.Normal) },
                                onClick = {
                                    showMemberStatusMenu = false
                                    onUpdateStatus?.invoke("Active")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("🔴 Inactive (निष्क्रिय)", fontWeight = if (member.status == "Inactive") FontWeight.Bold else FontWeight.Normal) },
                                onClick = {
                                    showMemberStatusMenu = false
                                    onUpdateStatus?.invoke("Inactive")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("🎓 Completed (पूर्ण)", fontWeight = if (member.status == "Completed") FontWeight.Bold else FontWeight.Normal) },
                                onClick = {
                                    showMemberStatusMenu = false
                                    onUpdateStatus?.invoke("Completed")
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Profile Image & Info Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Avatar with Photo Upload Camera Overlay
                    Box(
                        contentAlignment = Alignment.BottomEnd,
                        modifier = Modifier.clickable { imagePickerLauncher.launch("image/*") }
                    ) {
                        if (!member.photoUri.isNullOrBlank()) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(member.photoUri)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Member Photo",
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, GoldAccent, CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Surface(
                                modifier = Modifier.size(68.dp),
                                shape = CircleShape,
                                color = GoldAccent.copy(alpha = 0.25f),
                                border = androidx.compose.foundation.BorderStroke(2.dp, GoldAccent)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = member.name.take(2).uppercase(),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = GoldLight
                                    )
                                }
                            }
                        }

                        // Small camera badge
                        Surface(
                            shape = CircleShape,
                            color = GoldAccent,
                            modifier = Modifier
                                .size(24.dp)
                                .offset(x = 2.dp, y = 2.dp),
                            shadowElevation = 2.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.CameraAlt,
                                    contentDescription = "Upload Photo",
                                    tint = NavyPrimary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }

                    // Member Details Column
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = member.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "Member ID: ${member.memberId}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = GoldAccent
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Mobile: ${member.mobile}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.LightGray
                        )
                        Text(
                            text = "Joining Date: ${member.joiningDate}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = GoldLight
                        )
                        if (!member.sponsorId.isNullOrBlank()) {
                            Text(
                                text = "Sponsor ID: ${member.sponsorId}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.LightGray
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Action Buttons Row: Edit Details / Photo Upload / Delete Member / Add Plan
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = { showEditProfileDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldAccent),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).testTag("edit_member_profile_btn")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(13.dp), tint = NavyPrimary)
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(if (isHindi) "एडिट डेट/डिटेल्स" else "Edit Info", fontSize = 11.sp, color = NavyPrimary, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { imagePickerLauncher.launch("image/*") },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(0.9f)
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(if (isHindi) "फ़ोटो" else "Photo", fontSize = 11.sp)
                    }

                    if (onActivateNewPlan != null) {
                        Button(
                            onClick = { onActivateNewPlan(member) },
                            colors = ButtonDefaults.buttonColors(containerColor = NavyLight),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(0.9f).testTag("member_detail_add_plan_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(if (isHindi) "+ प्लान" else "+ Plan", fontSize = 11.sp)
                        }
                    }

                    if (onDeleteMember != null) {
                        IconButton(
                            onClick = { showDeleteMemberDialog = true },
                            modifier = Modifier
                                .size(34.dp)
                                .background(Color.Red.copy(alpha = 0.25f), shape = RoundedCornerShape(8.dp))
                                .testTag("delete_member_btn_${member.memberId}")
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = "Delete Member", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Plan selection tabs if member has plans
                if (plans.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (isHindi) "निवेश प्लांस:" else "Investment Plans:",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.LightGray
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        plans.forEach { plan ->
                            val isSelected = plan.planId == selectedPlanId
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedPlanId = plan.planId },
                                label = { Text("Plan #${plan.planNumber} (${plan.status})", fontSize = 11.sp) },
                                trailingIcon = if (onDeletePlan != null) {
                                    {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Delete Plan",
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clickable { showDeletePlanDialog = plan },
                                            tint = if (isSelected) NavyPrimary else Color.Red.copy(alpha = 0.8f)
                                        )
                                    }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoldAccent,
                                    selectedLabelColor = NavyPrimary,
                                    containerColor = NavyLight,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 24-Month Investment Progress Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("investment_progress_card"),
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
                    Text(
                        text = if (isHindi) "24-महीने का निवेश प्रगति" else "24-Month Investment Progress",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )

                    if (currentPlan != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = GoldAccent.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "Plan #${currentPlan.planNumber}",
                                    color = NavyPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }

                            if (onDeletePlan != null) {
                                IconButton(
                                    onClick = { showDeletePlanDialog = currentPlan },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "Delete Current Plan",
                                        tint = Color.Red,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Progress Bar with Percentage
                ProgressBarWithPercentage(
                    paidMonths = paidCount,
                    totalMonths = 24,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Financial Breakdown Metrics
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = SlateSurface)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (isHindi) "कुल लक्ष्य" else "Target Goal",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "₹$totalGoalAmount",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = NavyPrimary
                            )
                        }
                    }

                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = EmeraldPaid.copy(alpha = 0.1f))
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (isHindi) "कुल जमा" else "Paid Total",
                                fontSize = 11.sp,
                                color = EmeraldPaid
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "₹$totalPaidAmount",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = EmeraldPaid
                            )
                        }
                    }

                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = AmberPending.copy(alpha = 0.1f))
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (isHindi) "शेष राशि" else "Pending",
                                fontSize = 11.sp,
                                color = AmberPending
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "₹$remainingAmount",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = AmberPending
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Payment History Header & Filter Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isHindi) "भुगतान इतिहास (24 महीने)" else "Payment History (${filteredInstallments.size}/24)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = NavyPrimary
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Search Input & Filter Chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(if (isHindi) "महीना या Txn खोजें..." else "Search Month / Txn...", fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("member_payment_search_input"),
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NavyPrimary,
                    unfocusedBorderColor = Color.LightGray
                )
            )

            listOf("All", "Paid", "Pending").forEach { filterOpt ->
                FilterChip(
                    selected = statusFilter == filterOpt,
                    onClick = { statusFilter = filterOpt },
                    label = {
                        Text(
                            when (filterOpt) {
                                "Paid" -> "Paid ($paidCount)"
                                "Pending" -> "Pending (${24 - paidCount})"
                                else -> "All"
                            },
                            fontSize = 11.sp
                        )
                    },
                    modifier = Modifier.testTag("filter_chip_$filterOpt"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NavyPrimary,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Combined History List
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("member_payment_history_list"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            if (filteredInstallments.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Text(
                            text = if (isHindi) "कोई किश्त रिकॉर्ड नहीं मिला।" else "No payment records found matching criteria.",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(
                    items = filteredInstallments,
                    key = { "inst_${it.installmentId}" }
                ) { inst ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectInstallment?.invoke(inst) }
                            .testTag("installment_item_${inst.monthNumber}"),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(12.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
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
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(
                                            if (inst.status == "Paid") EmeraldPaid.copy(alpha = 0.15f) else AmberPending.copy(alpha = 0.15f),
                                            shape = RoundedCornerShape(8.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "#${inst.monthNumber}",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.sp,
                                        color = if (inst.status == "Paid") EmeraldPaid else AmberPending
                                    )
                                }

                                Column {
                                    Text(
                                        text = "Month ${inst.monthNumber} (${if (inst.status == "Paid") "Paid" else "Due: ${inst.dueDate}"})",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = NavyPrimary
                                    )
                                    if (inst.status == "Paid") {
                                        Text(
                                            text = "Paid Date: ${inst.paymentDate ?: "N/A"}" +
                                                    if (!inst.transactionNumber.isNullOrBlank()) " | Txn: ${inst.transactionNumber}" else "",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        Text(
                                            text = "Due Amount: ₹${inst.amount.toInt()}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "₹${inst.amount.toInt()}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = if (inst.status == "Paid") EmeraldPaid else AmberPending
                                )

                                StatusBadge(status = inst.status)
                            }
                        }
                    }
                }
            }

            // Repayment History Section
            if (repayments.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = if (isHindi) "परिपक्वता भुगतान (Repayments)" else "Repayment Payout History",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                items(repayments, key = { "rep_${it.repaymentId}" }) { rep ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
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
                                Text(
                                    text = "Plan ID: ${rep.planId}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = NavyPrimary
                                )
                                StatusBadge(status = rep.status)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Date: ${rep.repaymentDate}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("Txn: ${rep.transactionNumber}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("Type: ${rep.paymentType}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = "₹${rep.amount.toInt()}",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    color = EmeraldPaid
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // ==========================================
    // 1. EDIT MEMBER PROFILE & JOINING DATE DIALOG
    // ==========================================
    if (showEditProfileDialog && onEditMember != null) {
        var editName by remember { mutableStateOf(member.name) }
        var editMobile by remember { mutableStateOf(member.mobile) }
        var editSponsorId by remember { mutableStateOf(member.sponsorId ?: "") }
        var editJoiningDate by remember { mutableStateOf(member.joiningDate) }
        var editStatus by remember { mutableStateOf(member.status) }
        var editPin by remember { mutableStateOf(member.passwordPin) }
        var editPinError by remember { mutableStateOf(false) }
        var editPhotoUri by remember { mutableStateOf(member.photoUri ?: "") }

        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.EditCalendar, contentDescription = null, tint = NavyPrimary)
                    Text(
                        text = if (isHindi) "सदस्य व जॉइनिंग डेट एडिट करें" else "Edit Member & Joining Date",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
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
                    Text(
                        text = "Member ID: ${member.memberId}",
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary,
                        fontSize = 13.sp
                    )

                    // Joining Date (CRITICAL USER REQUEST)
                    OutlinedTextField(
                        value = editJoiningDate,
                        onValueChange = { editJoiningDate = it },
                        label = { Text(if (isHindi) "📅 जॉइनिंग दिनांक (Joining Date) *" else "📅 Joining Date *") },
                        placeholder = { Text("DD-MM-YYYY (e.g. 15-08-2026)") },
                        leadingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = null, tint = GoldAccent) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )

                    // Name
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text(if (isHindi) "नाम (Name) *" else "Full Name *") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )

                    // Mobile
                    OutlinedTextField(
                        value = editMobile,
                        onValueChange = { editMobile = it },
                        label = { Text(if (isHindi) "मोबाइल नंबर (Mobile) *" else "Mobile Number *") },
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )

                    // Sponsor ID
                    OutlinedTextField(
                        value = editSponsorId,
                        onValueChange = { editSponsorId = it },
                        label = { Text(if (isHindi) "स्पॉन्सर / रेफरल ID (Sponsor ID)" else "Sponsor / Referral ID") },
                        leadingIcon = { Icon(Icons.Default.AccountTree, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )

                    // Password / PIN
                    OutlinedTextField(
                        value = editPin,
                        onValueChange = { editPin = it; editPinError = false },
                        label = { Text(if (isHindi) "पासवर्ड / PIN" else "Password / PIN") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        shape = RoundedCornerShape(10.dp)
                    )
                    Text(
                        if (isHindi) "PIN खाली छोड़ने पर मौजूदा PIN बना रहेगा। नया PIN कम से कम 4 अक्षर का रखें।" else "Leave blank to keep the existing PIN. A new PIN must be at least 4 characters.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (editPinError) {
                        Text(if (isHindi) "नया PIN कम से कम 4 अक्षर का होना चाहिए।" else "A new PIN must be at least 4 characters.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    // Status Dropdown
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (isHindi) "स्थिति (Status):" else "Status:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Active", "Inactive", "Completed").forEach { st ->
                                FilterChip(
                                    selected = editStatus == st,
                                    onClick = { editStatus = st },
                                    label = { Text(st, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editPin.isNotBlank() && editPin.trim().length < 4) {
                            editPinError = true
                            return@Button
                        }
                        onEditMember(
                            member,
                            editName.trim(),
                            editMobile.trim(),
                            editSponsorId.trim().ifBlank { null },
                            editJoiningDate.trim(),
                            editStatus,
                            editPin.trim(),
                            editPhotoUri.trim().ifBlank { null }
                        )
                        showEditProfileDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                ) {
                    Text(if (isHindi) "सेव करें" else "Save Changes")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) {
                    Text(if (isHindi) "रद्द करें" else "Cancel")
                }
            }
        )
    }

    // ==========================================
    // 2. DELETE MEMBER CONFIRMATION DIALOG
    // ==========================================
    if (showDeleteMemberDialog && onDeleteMember != null) {
        AlertDialog(
            onDismissRequest = { showDeleteMemberDialog = false },
            icon = {
                Icon(Icons.Default.Warning, contentDescription = null, tint = Color.Red, modifier = Modifier.size(36.dp))
            },
            title = {
                Text(
                    text = if (isHindi) "सदस्य हटाएं? (Delete Member)" else "Delete Member?",
                    fontWeight = FontWeight.Bold,
                    color = Color.Red
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isHindi)
                            "क्या आप वाकई सदस्य '${member.name}' (${member.memberId}) को हटाना चाहते हैं?\n\n⚠️ इस सदस्य के सभी 24 महीने के प्लान और भुगतान रिकॉर्ड भी हमेशा के लिए हटा दिए जाएंगे।"
                        else
                            "Are you sure you want to permanently delete member '${member.name}' (${member.memberId})?\n\n⚠️ All associated investment plans and installment history will also be permanently removed.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteMemberDialog = false
                        onDeleteMember(member)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                ) {
                    Text(if (isHindi) "हाँ, हटाएं (Delete)" else "Yes, Delete", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeleteMemberDialog = false }) {
                    Text(if (isHindi) "रद्द करें" else "Cancel")
                }
            }
        )
    }

    // ==========================================
    // 3. DELETE PLAN CONFIRMATION DIALOG
    // ==========================================
    if (showDeletePlanDialog != null && onDeletePlan != null) {
        val planToDelete = showDeletePlanDialog!!
        AlertDialog(
            onDismissRequest = { showDeletePlanDialog = null },
            icon = {
                Icon(Icons.Default.DeleteForever, contentDescription = null, tint = Color.Red, modifier = Modifier.size(36.dp))
            },
            title = {
                Text(
                    text = if (isHindi) "प्लान हटाएं? (Delete Plan #${planToDelete.planNumber})" else "Delete Plan #${planToDelete.planNumber}?",
                    fontWeight = FontWeight.Bold,
                    color = Color.Red
                )
            },
            text = {
                Text(
                    text = if (isHindi)
                        "क्या आप वाकई Plan #${planToDelete.planNumber} (ID: ${planToDelete.planId}) को हटाना चाहते हैं? इसके सभी संबंधित किश्त रिकॉर्ड भी हटा दिए जाएंगे।"
                    else
                        "Are you sure you want to delete Plan #${planToDelete.planNumber} (ID: ${planToDelete.planId})? All associated installments for this plan will be removed.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toDel = planToDelete
                        showDeletePlanDialog = null
                        onDeletePlan(toDel)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                ) {
                    Text(if (isHindi) "हाँ, हटाएं" else "Yes, Delete Plan", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeletePlanDialog = null }) {
                    Text(if (isHindi) "रद्द करें" else "Cancel")
                }
            }
        )
    }
}
