package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.db.InstallmentEntity
import com.example.data.db.MemberEntity
import com.example.data.db.PlanEntity
import com.example.data.db.RepaymentEntity
import com.example.ui.components.ProgressBarWithPercentage
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import com.example.ui.viewmodel.WinnerModel
import com.example.util.ReminderNotificationHelper

@Composable
fun UserDashboardScreen(
    onNavigateToPortfolio: () -> Unit = {},
    user: MemberEntity,
    activePlan: PlanEntity?,
    allUserPlans: List<PlanEntity>,
    installments: List<InstallmentEntity>,
    repayments: List<RepaymentEntity> = emptyList(),
    allMembers: List<MemberEntity> = emptyList(),
    thisMonthWinner: WinnerModel? = null,
    allWinners: List<WinnerModel> = emptyList(),
    language: String,
    isSyncing: Boolean = false,
    syncMessage: String? = null,
    onRefreshSheetData: (() -> Unit)? = null,
    onSelectPlan: (Long) -> Unit,
    onMonthClick: (InstallmentEntity) -> Unit,
    onViewPlanHistory: () -> Unit
) {
    val isHindi = language == "hi"

    var paymentSearchQuery by remember { mutableStateOf("") }
    var selectedStatusFilter by remember { mutableStateOf("All") }
    var showWinnersListDialog by remember { mutableStateOf(false) }

    val userInstallments = remember(installments, user.memberId, activePlan) {
        installments.filter { it.memberId.equals(user.memberId, ignoreCase = true) && (activePlan == null || it.planId == activePlan.planId) }
    }

    val filteredInstallments = remember(userInstallments, paymentSearchQuery, selectedStatusFilter) {
        userInstallments.filter { inst ->
            val matchesFilter = when (selectedStatusFilter) {
                "Paid" -> inst.status == "Paid"
                "Pending" -> inst.status == "Pending" || inst.status == "Unpaid"
                else -> true
            }
            val matchesQuery = paymentSearchQuery.isBlank() ||
                    "Month ${inst.monthNumber}".contains(paymentSearchQuery, ignoreCase = true) ||
                    (inst.paymentDate?.contains(paymentSearchQuery, ignoreCase = true) == true) ||
                    (inst.transactionNumber?.contains(paymentSearchQuery, ignoreCase = true) == true) ||
                    (inst.remarks?.contains(paymentSearchQuery, ignoreCase = true) == true)

            matchesFilter && matchesQuery
        }
    }

    val cleanDisplayName = remember(user.name, user.memberId) {
        val n = user.name.trim()
        val mId = user.memberId.trim()
        if (n.isBlank() || n.equals(mId, ignoreCase = true) || n.startsWith("Member", ignoreCase = true) || n.matches(Regex("\\d+"))) {
            (if (isHindi) "सदस्य" else "Member")
        } else {
            n
        }
    }

    val displayMemberId = remember(user.memberId) {
        val id = user.memberId.trim()
        if (id.startsWith("QI", ignoreCase = true)) id.uppercase() else "QI$id"
    }

    val today = java.time.LocalDate.now()
    val eventBanner = when {
        today.monthValue == 12 && today.dayOfMonth in 20..26 -> R.drawable.login_header_christmas
        (today.monthValue == 12 && today.dayOfMonth >= 27) || (today.monthValue == 1 && today.dayOfMonth <= 3) -> R.drawable.login_header_newyear
        today.monthValue == 1 && today.dayOfMonth in 10..14 -> R.drawable.login_header_lohri
        today.monthValue == 3 -> R.drawable.login_header_holi_1787113523933
        today.monthValue == 8 -> R.drawable.login_header_august_1787113539085
        today.monthValue == 10 || today.monthValue == 11 -> R.drawable.login_header_diwali_1787113507193
        else -> R.drawable.login_header_illustration_1787108000020
    }

    val paidInstallments = userInstallments.filter { it.status.equals("Paid", ignoreCase = true) }
    val paidCount = paidInstallments.size
    val totalPaidAmount = paidInstallments.sumOf { it.amount }
    val planMonthlyAmount = activePlan?.monthlyAmount ?: userInstallments.firstOrNull()?.amount ?: 0.0
    val planDurationMonths = activePlan?.durationMonths ?: userInstallments.maxOfOrNull { it.monthNumber } ?: 0
    val remainingMonths = (planDurationMonths - paidCount).coerceAtLeast(0)
    val remainingAmount = (remainingMonths * planMonthlyAmount).toInt()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // Seasonal festival banner changes automatically by calendar date.
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Image(
                painter = painterResource(id = eventBanner),
                contentDescription = if (isHindi) "त्योहार विशेष बैनर" else "Seasonal festival banner",
                modifier = Modifier.fillMaxWidth().height(142.dp),
                contentScale = ContentScale.Crop
            )
        }

        // 1. Welcome Header Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = NavyPrimary),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondary),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!user.photoUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = user.photoUri,
                                    contentDescription = "Profile Photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = cleanDisplayName.take(1).uppercase(),
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    fontSize = 20.sp
                                )
                            }
                        }

                        Column {
                            Text(
                                text = if (isHindi) "स्वागत है (WELCOME)," else "WELCOME,",
                                style = MaterialTheme.typography.labelLarge,
                                color = GoldLight,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = cleanDisplayName.uppercase(),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }

                    Surface(
                        color = GoldAccent.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GoldAccent)
                    ) {
                        Text(
                            text = "ID: $displayMemberId",
                            color = GoldLight,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            fontSize = 13.sp
                        )
                    }
                }

                if (allUserPlans.size > 1) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (isHindi) "अपने प्लान चुनें (Switch Plan):" else "Select Active Plan:",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.LightGray
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        allUserPlans.forEach { p ->
                            val isSelected = activePlan?.planId == p.planId
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectPlan(p.planId) },
                                label = { Text("Plan #${p.planNumber} (${p.status})") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoldAccent,
                                    selectedLabelColor = Color.White,
                                    containerColor = NavyLight,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }
        }

        val context = LocalContext.current
        val dueInfo = remember { ReminderNotificationHelper.getDueStatus() }
        
        // Find if this month's installment is pending
        val hasPendingInstallment = remember(userInstallments) {
            userInstallments.any { it.status == "Pending" || it.status == "Unpaid" } || (userInstallments.isEmpty() && activePlan != null)
        }
        val firstPendingInstallment = remember(userInstallments) {
            userInstallments.firstOrNull { it.status == "Pending" || it.status == "Unpaid" }
        }

        // Trigger phone local alert if pending
        LaunchedEffect(user.memberId, hasPendingInstallment) {
            if (hasPendingInstallment) {
                ReminderNotificationHelper.showLocalInstallmentAlert(
                    context = context,
                    memberName = cleanDisplayName,
                    isOverdue = dueInfo.isOverdue,
                    daysLeft = dueInfo.daysLeft,
                    isHindi = isHindi
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Google Sheet Live Sync Action Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("user_google_sheet_sync_card"),
            colors = CardDefaults.cardColors(containerColor = NavyLight),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(NavyLight, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = GoldAccent,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.CloudSync,
                                contentDescription = "Sync",
                                tint = GoldAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = if (isHindi) "गूगल शीट लाइव डेटा सिंक" else "Google Sheet Live Sync",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = if (isSyncing) {
                                if (isHindi) "शीट से डेटा आ रहा है..." else "Fetching data from sheet..."
                            } else if (!syncMessage.isNullOrBlank()) {
                                syncMessage.take(45)
                            } else {
                                if (isHindi) "क्लिक करके डेटा तुरंत अपडेट करें" else "Tap to sync latest sheet data"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.LightGray,
                            maxLines = 1
                        )
                    }
                }

                Button(
                    onClick = { onRefreshSheetData?.invoke() },
                    enabled = !isSyncing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldAccent,
                        contentColor = NavyPrimary,
                        disabledContainerColor = NavyLight
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("user_refresh_sheet_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Sync",
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isHindi) "सिंक करें" else "Sync",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 1.5. ₹500 MONTHLY INSTALLMENT DUE ON 5TH REMINDER BANNER
        if (hasPendingInstallment) {
            val bannerColor = if (dueInfo.isOverdue) Color(0xFFB71C1C) else if (dueInfo.isDueToday) Color(0xFFD84315) else GoldAccent
            val bannerTextColor = if (dueInfo.isOverdue || dueInfo.isDueToday) Color.White else NavyPrimary
            val bannerIcon = if (dueInfo.isOverdue) "🚨" else if (dueInfo.isDueToday) "⚠️" else "🔔"

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("installment_due_reminder_banner"),
                colors = CardDefaults.cardColors(containerColor = bannerColor),
                shape = RoundedCornerShape(18.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(bannerIcon, fontSize = 22.sp)
                            Column {
                                Text(
                                    text = if (isHindi) {
                                        if (dueInfo.isOverdue) "मासिक किश्त ओवरड्यू (5 तारीख बीत चुकी है)"
                                        else if (dueInfo.isDueToday) "आज अंतिम दिन है: 5 तारीख किश्त देय"
                                        else "मासिक किश्त देय (5 तारीख तक)"
                                    } else {
                                        if (dueInfo.isOverdue) "Installment Overdue (5th Passed)"
                                        else if (dueInfo.isDueToday) "Due Today (5th of Month - Last Day)"
                                        else "Monthly Installment Due by 5th"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = bannerTextColor
                                )
                                Text(
                                    text = if (isHindi) "${dueInfo.monthNameHi} माह की ₹500 किश्त" else "₹500 Installment for ${dueInfo.monthName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = bannerTextColor.copy(alpha = 0.9f)
                                )
                            }
                        }

                        Surface(
                            color = if (dueInfo.isOverdue || dueInfo.isDueToday) Color.White.copy(alpha = 0.25f) else NavyPrimary.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "₹500",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                color = bannerTextColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = if (isHindi) {
                            if (dueInfo.isOverdue) "कृपया असुविधा से बचने के लिए अपनी ₹500 की किश्त तुरंत जमा करें।"
                            else if (dueInfo.isDueToday) "आज 5 तारीख है! कृपया आज ही ₹500 की किश्त जमा करके अपनी सदस्यता जारी रखें।"
                            else "हर महीने की 5 तारीख तक ₹500 किश्त जमा करना अनिवार्य है (केवल ${dueInfo.daysLeft} दिन शेष)।"
                        } else {
                            if (dueInfo.isOverdue) "Please clear your ₹500 payment promptly to avoid disruptions."
                            else if (dueInfo.isDueToday) "Today is the 5th! Please complete your ₹500 installment payment today."
                            else "₹500 installment must be paid by the 5th of every month (${dueInfo.daysLeft} days remaining)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = bannerTextColor.copy(alpha = 0.95f)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (firstPendingInstallment != null) {
                            Button(
                                onClick = { onMonthClick(firstPendingInstallment) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (dueInfo.isOverdue || dueInfo.isDueToday) Color.White else NavyPrimary,
                                    contentColor = if (dueInfo.isOverdue || dueInfo.isDueToday) Color(0xFFB71C1C) else Color.White
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1.2f)
                            ) {
                                Icon(Icons.Default.Payment, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isHindi) "अभी भुगतान करें (UPI/QR)" else "Pay Now (UPI)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                ReminderNotificationHelper.openWhatsAppReminder(
                                    context = context,
                                    mobileNumber = user.mobile,
                                    memberName = cleanDisplayName,
                                    monthName = if (isHindi) dueInfo.monthNameHi else dueInfo.monthName,
                                    isOverdue = dueInfo.isOverdue,
                                    isHindi = isHindi
                                )
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = bannerTextColor
                            ),
                            border = BorderStroke(1.dp, bannerTextColor),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(0.9f)
                        ) {
                            Text("💬", fontSize = 13.sp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isHindi) "WhatsApp रसीद" else "WhatsApp",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        } else {
            // PAID SUCCESS BADGE BANNER
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("installment_paid_success_banner"),
                colors = CardDefaults.cardColors(containerColor = EmeraldPaid.copy(alpha = 0.12f)),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, EmeraldPaid.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("✅", fontSize = 20.sp)
                    Column {
                        Text(
                            text = if (isHindi) "इस माह की किश्त चुकता है" else "This Month's Installment is Paid",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1B5E20)
                        )
                        Text(
                            text = if (isHindi) "अगली ₹500 किश्त अगले महीने की 5 तारीख तक देय होगी।" else "Next ₹500 installment will be due on the 5th of next month.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }

        // 2. THIS MONTH WINNER CARD
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("this_month_winner_card")
                .clickable { showWinnersListDialog = true },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.5.dp, GoldAccent),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = GoldAccent,
                            shape = CircleShape,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("🏆", fontSize = 20.sp)
                            }
                        }
                        Column {
                            Text(
                                text = if (isHindi) "इस महीने का विजेता 👑" else "THIS MONTH WINNER 👑",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = GoldAccent
                            )
                            Text(
                                text = thisMonthWinner?.monthName ?: (if (isHindi) "अगस्त 2026 लकी ड्रॉ" else "August 2026 Lucky Draw"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        color = GoldAccent.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, GoldAccent)
                    ) {
                        Text(
                            text = "🎉 WINNER",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = GoldAccent
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = GoldAccent.copy(alpha = 0.3f))
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = (thisMonthWinner?.name ?: "Ramesh Kumar").uppercase(),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Member ID: ${thisMonthWinner?.memberId ?: "QI1005"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (isHindi) "पुरस्कार राशि" else "Prize Amount",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = thisMonthWinner?.prizeAmount ?: "₹12,000",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = EmeraldPaid
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stars,
                            contentDescription = null,
                            tint = GoldAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = thisMonthWinner?.remarks ?: (if (isHindi) "कमेटी लकी ड्रॉ विजेता" else "Committee Lucky Draw Winner"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Text(
                        text = if (isHindi) "सभी विजेता देखें >" else "View All >",
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 3. Google Sheet Refresh Banner Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, NavyPrimary.copy(alpha = 0.2f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudSync,
                        contentDescription = "Google Sheets Sync",
                        tint = NavyPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                    Column {
                        Text(
                            text = if (isHindi) "गूगल शीट लाइव भुगतान रिकॉर्ड्स" else "Google Sheet Payment Records",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = NavyPrimary
                        )
                        Text(
                            text = if (isSyncing) (if (isHindi) "शीट से डेटा अपडेट हो रहा है..." else "Fetching updates from Google Sheet...")
                            else if (!syncMessage.isNullOrBlank()) syncMessage
                            else (if (isHindi) "आपकी ID '${user.memberId}' से सिंक किया गया" else "Synced for Unique ID: ${user.memberId}"),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (onRefreshSheetData != null) {
                    Button(
                        onClick = onRefreshSheetData,
                        enabled = !isSyncing,
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("refresh_sheet_data_button")
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            if (isHindi) "रिफ्रेश" else "Sync",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 4. Quick SIP Portfolio Navigation Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onNavigateToPortfolio() },
            colors = CardDefaults.cardColors(containerColor = EmeraldPaid.copy(alpha = 0.08f)),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, EmeraldPaid.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = EmeraldPaid,
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.TrendingUp, contentDescription = null, tint = Color.White)
                        }
                    }
                    Column {
                        Text(
                            text = if (isHindi) "📈 मेरा SIP व एसेट पोर्टफोलियो" else "📈 My SIP & Asset Portfolio",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                        Text(
                            text = if (isHindi) "सोना, चांदी, शेयर व फंड्स का लाइव मूल्य देखें" else "Track Gold, Silver, Stocks & SIP Holdings",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = EmeraldPaid)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (activePlan == null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Text(
                    text = if (isHindi) "कोई सक्रिय प्लान उपलब्ध नहीं है।" else "No active plan found for this account.",
                    modifier = Modifier.padding(20.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            // 5. Current Plan Overview Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isHindi) "वर्तमान प्लान (Current Plan #${activePlan.planNumber})" else "Current Plan #${activePlan.planNumber}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )

                        StatusBadge(status = activePlan.status)
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Progress Bar + Percentage + Text Blocks
                    ProgressBarWithPercentage(
                        paidMonths = paidCount,
                        totalMonths = 24,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    val companyBonus = (paidCount / 24.0) * 1000.0
                    Surface(
                        color = GoldAccent.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isHindi) "कंपनी बोनस (Company Bonus)" else "Earned Company Bonus",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = NavyPrimary
                                )
                            }
                            Text(
                                text = "₹${companyBonus.toInt()} / ₹1,000",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = GoldAccent
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    Spacer(modifier = Modifier.height(16.dp))

                    // Metrics Grid
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricItem(
                                label = if (isHindi) "मासिक किश्त" else "Monthly Installment",
                                value = "₹${activePlan.monthlyAmount.toInt()}"
                            )
                            MetricItem(
                                label = if (isHindi) "कुल भुगतान राशि" else "Total Paid Amount",
                                value = "₹$totalPaidAmount",
                                valueColor = EmeraldPaid
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricItem(
                                label = if (isHindi) "भुगतान महीने" else "Paid Months",
                                value = "$paidCount / 24"
                            )
                            MetricItem(
                                label = if (isHindi) "शेष महीने" else "Remaining Months",
                                value = "$remainingMonths (₹$remainingAmount)",
                                valueColor = AmberPending
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricItem(
                                label = if (isHindi) "प्रारंभ तिथि" else "Plan Start Date",
                                value = activePlan.startDate
                            )
                            MetricItem(
                                label = if (isHindi) "अपेक्षित पूर्णता" else "Expected Completion",
                                value = activePlan.expectedCompletionDate
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedButton(
                        onClick = onViewPlanHistory,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("plan_history_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.History, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (isHindi) "सभी प्लान इतिहास देखें (Plan History)" else "View All Plans History",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // 6. 3-LEVEL REFERRAL COMMISSION VISUAL SUMMARY CARD (₹50, ₹30, ₹20)
        val level1Members = remember(allMembers, user.memberId) {
            allMembers.filter { it.sponsorId == user.memberId && !it.isAdmin }
        }
        val level1Ids = remember(level1Members) { level1Members.map { it.memberId }.toSet() }

        val level2Members = remember(allMembers, level1Ids) {
            if (level1Ids.isEmpty()) emptyList()
            else allMembers.filter { it.sponsorId in level1Ids && !it.isAdmin }
        }
        val level2Ids = remember(level2Members) { level2Members.map { it.memberId }.toSet() }

        val level3Members = remember(allMembers, level2Ids) {
            if (level2Ids.isEmpty()) emptyList()
            else allMembers.filter { it.sponsorId in level2Ids && !it.isAdmin }
        }

        val l1Commission = level1Members.size * 50
        val l2Commission = level2Members.size * 30
        val l3Commission = level3Members.size * 20
        val totalCommission = l1Commission + l2Commission + l3Commission
        val totalTeamMembers = level1Members.size + level2Members.size + level3Members.size
        val paidCommission = user.paidCommission.toInt()
        val pendingCommission = maxOf(0, totalCommission - paidCommission)

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("referral_commission_summary_card"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier.padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = GoldAccent.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                Icons.Default.Payments,
                                contentDescription = null,
                                tint = NavyPrimary,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = if (isHindi) "💰 3-स्तरीय रेफरल कमीशन" else "💰 3-Level Referral Commission",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary
                            )
                            Text(
                                text = if (isHindi) "कुल नेटवर्क: $totalTeamMembers सदस्य" else "Total Network: $totalTeamMembers Members",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        color = EmeraldPaid,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (isHindi) "कुल अर्जित कमीशन" else "Total Earned",
                                fontSize = 9.sp,
                                color = Color.White.copy(alpha = 0.85f),
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "₹$totalCommission",
                                fontSize = 16.sp,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    color = GoldAccent.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (isHindi) "भुगतान प्राप्त (Paid):" else "Paid Commission:",
                                fontSize = 11.sp,
                                color = EmeraldPaid,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "₹$paidCommission",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldPaid
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (isHindi) "शेष पेआउट बकाया (Pending):" else "Pending Payout:",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "₹$pendingCommission",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CommissionTierTile(
                        levelLabel = if (isHindi) "सीधी Downline" else "Direct (L1)",
                        rateText = "₹50",
                        memberCount = level1Members.size,
                        earnedAmount = l1Commission,
                        badgeColor = EmeraldPaid,
                        modifier = Modifier.weight(1f)
                    )
                    CommissionTierTile(
                        levelLabel = if (isHindi) "2रा स्तर" else "Level 2 (L2)",
                        rateText = "₹30",
                        memberCount = level2Members.size,
                        earnedAmount = l2Commission,
                        badgeColor = NavyPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    CommissionTierTile(
                        levelLabel = if (isHindi) "3रा स्तर" else "Level 3 (L3)",
                        rateText = "₹20",
                        memberCount = level3Members.size,
                        earnedAmount = l3Commission,
                        badgeColor = GoldAccent,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isHindi) "💡 कमीशन नियम: L1 डायरेक्ट सदस्य से ₹50 | L2 से ₹30 | L3 से ₹20 प्राप्त होता है।"
                        else "💡 Commission Rule: Direct L1 = ₹50/member | L2 = ₹30/member | L3 = ₹20/member",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // 7. MEMBER REPAYMENTS & REFUNDS SECTION (Disbursed Payouts & Lucky Draws)
        val userRepayments = remember(repayments, user.memberId) {
            repayments.filter { it.memberId == user.memberId && it.status == "Completed" }
        }

        if (userRepayments.isNotEmpty()) {
            Spacer(modifier = Modifier.height(20.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = GoldAccent.copy(alpha = 0.12f)),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = NavyPrimary)
                            Text(
                                text = if (isHindi) "प्राप्त परिपक्वता, लकी ड्रा व रिफंड राशि" else "My Payouts, Lucky Draw & Refunds",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary
                            )
                        }

                        Surface(
                            color = EmeraldPaid,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "Total: ₹${userRepayments.sumOf { it.amount }.toInt()}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    userRepayments.forEach { rep ->
                        val isLucky = rep.remarks?.contains("Lucky", ignoreCase = true) == true || rep.remarks?.contains("Draw", ignoreCase = true) == true
                        val isRefund = rep.remarks?.contains("Refund", ignoreCase = true) == true || rep.remarks?.contains("Exit", ignoreCase = true) == true
                        val isMaturity13k = rep.amount == 13000.0 || rep.remarks?.contains("Maturity", ignoreCase = true) == true

                        val title = when {
                            isLucky -> if (isHindi) "🎰 लकी ड्रा विजेता पेआउट" else "🎰 Lucky Draw Winner Payout"
                            isRefund -> if (isHindi) "🔄 बीच में जमा राशि रिफंड" else "🔄 Mid-Term Exit Refund"
                            isMaturity13k -> if (isHindi) "🎓 ₹13,000 परिपक्वता राशि" else "🎓 ₹13,000 Maturity Payout"
                            else -> if (isHindi) "पेआउट भुगतान" else "Disbursed Payout"
                        }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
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
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NavyPrimary)
                                    Text("Ref: ${rep.transactionNumber} | Date: ${rep.repaymentDate}", fontSize = 11.sp, color = Color.Gray)
                                    if (!rep.remarks.isNullOrBlank()) {
                                        Text("Note: ${rep.remarks}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }

                                Text("₹${rep.amount.toInt()}", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = EmeraldPaid)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // 8. MEMBER PAYMENT HISTORY SECTION (FILTERED BY MEMBER ID FROM GOOGLE SHEET)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (isHindi) "आपकी व्यक्तिगत भुगतान हिस्ट्री (Payment History)" else "My Payment History (Google Sheet)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                        Text(
                            text = if (isHindi) "ID: ${user.memberId} के आधार पर गूगल शीट से फ़िल्टर किया गया" else "Filtered by Unique Member ID: ${user.memberId}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        color = EmeraldPaid.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "$paidCount/${planDurationMonths.coerceAtLeast(paidCount)} Paid",
                            color = EmeraldPaid,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Search & Filter Row
                OutlinedTextField(
                    value = paymentSearchQuery,
                    onValueChange = { paymentSearchQuery = it },
                    placeholder = { Text(if (isHindi) "महीना, तिथि या Txn ID खोजें..." else "Search month, date, or Txn ID...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (paymentSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { paymentSearchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("user_payment_search_input"),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("All", "Paid", "Pending").forEach { st ->
                        val count = when (st) {
                            "Paid" -> userInstallments.count { it.status == "Paid" }
                            "Pending" -> userInstallments.count { it.status == "Pending" || it.status == "Unpaid" }
                            else -> userInstallments.size
                        }
                        FilterChip(
                            selected = selectedStatusFilter == st,
                            onClick = { selectedStatusFilter = st },
                            label = { Text("$st ($count)", fontSize = 12.sp) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("filter_chip_$st")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                HorizontalDivider()

                Spacer(modifier = Modifier.height(12.dp))

                if (filteredInstallments.isEmpty()) {
                    Text(
                        text = if (isHindi) "कोई भुगतान रिकॉर्ड नहीं मिला।" else "No payment records match your search.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        filteredInstallments.forEach { inst ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onMonthClick(inst) }
                                    .testTag("user_payment_row_${inst.monthNumber}"),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (inst.status == "Paid") EmeraldPaid.copy(alpha = 0.06f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (inst.status == "Paid") EmeraldPaid.copy(alpha = 0.3f) else Color.Transparent
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "Month ${inst.monthNumber}",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = NavyPrimary
                                            )
                                            Text(
                                                text = "₹${inst.amount.toInt()}",
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 13.sp,
                                                color = if (inst.status == "Paid") EmeraldPaid else NavyPrimary
                                            )
                                        }

                                        Text(
                                            text = if (inst.status == "Paid") "Paid Date: ${inst.paymentDate ?: "Synced"}" else "Due Date: ${inst.dueDate}",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        if (!inst.transactionNumber.isNullOrBlank()) {
                                            Text(
                                                text = "Txn ID: ${inst.transactionNumber}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = NavyPrimary
                                            )
                                        }

                                        if (!inst.remarks.isNullOrBlank()) {
                                            Text(
                                                text = "Note: ${inst.remarks}",
                                                fontSize = 11.sp,
                                                color = Color.Gray
                                            )
                                        }
                                    }

                                    StatusBadge(status = inst.status)
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // 9. 24 Months Quick Tile Grid Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isHindi) "24-महीने किश्त ग्रीड (Visual Tracker)" else "24-Month Visual Tracker Grid",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = NavyPrimary
            )

            Text(
                text = if (isHindi) "क्लिक करके विवरण देखें" else "Tap month for details",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 24 Months Grid
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            userInstallments.chunked(3).forEach { rowInstallments ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowInstallments.forEach { inst ->
                        MonthTile(
                            installment = inst,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onMonthClick(inst) }
                        )
                    }
                    // Fill row if incomplete
                    repeat(3 - rowInstallments.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(30.dp))

        if (showWinnersListDialog) {
            AlertDialog(
                onDismissRequest = { showWinnersListDialog = false },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("🏆", fontSize = 22.sp)
                        Text(
                            text = if (isHindi) "विजेताओं की सूची (Lucky Draw Winners)" else "Past Lucky Draw Winners",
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
                        val winnersToShow = if (allWinners.isNotEmpty()) allWinners else listOfNotNull(thisMonthWinner)

                        if (winnersToShow.isEmpty()) {
                            Text(
                                text = if (isHindi) "अभी तक कोई विजेता घोषित नहीं किया गया है।" else "No winners recorded yet.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else {
                            winnersToShow.forEach { win ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.4f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = win.name,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            Text(
                                                text = "ID: ${win.memberId} • ${win.monthName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "Date: ${win.dateAnnounced}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.Gray
                                            )
                                        }

                                        Surface(
                                            color = GoldAccent,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = win.prizeAmount,
                                                color = Color.Black,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 13.sp,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showWinnersListDialog = false }) {
                        Text(if (isHindi) "बंद करें" else "Close", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    }
}

@Composable
private fun MetricItem(
    label: String,
    value: String,
    valueColor: Color = NavyPrimary
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}

@Composable
private fun MonthTile(
    installment: InstallmentEntity,
    modifier: Modifier = Modifier
) {
    val (bgColor, borderColor, textColor, icon) = when (installment.status) {
        "Paid" -> Quad(EmeraldPaid.copy(alpha = 0.12f), EmeraldPaid, EmeraldPaid, "✅")
        "Pending" -> Quad(AmberPending.copy(alpha = 0.12f), AmberPending, AmberPending, "⏳")
        else -> Quad(RedUnpaid.copy(alpha = 0.12f), RedUnpaid, RedUnpaid, "❌")
    }

    Surface(
        modifier = modifier.testTag("month_tile_${installment.monthNumber}"),
        color = bgColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Month ${installment.monthNumber}",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = NavyPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = icon, fontSize = 16.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "₹${installment.amount.toInt()}",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = textColor
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun CommissionTierTile(
    levelLabel: String,
    rateText: String,
    memberCount: Int,
    earnedAmount: Int,
    badgeColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = badgeColor.copy(alpha = 0.08f)),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(levelLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
            Text(rateText, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = badgeColor)
            Text("$memberCount ${if (memberCount == 1) "Member" else "Members"}", fontSize = 10.sp, color = Color.Gray)

            Surface(
                color = badgeColor,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Text(
                    text = "₹$earnedAmount",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}
