package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.InstallmentEntity
import com.example.data.db.MemberEntity
import com.example.ui.components.QuantumHeader
import com.example.ui.screens.*
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.QuantumTheme
import com.example.ui.viewmodel.QuantumViewModel

private data class AdminMoreItem(
    val tab: Int,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

private fun adminMoreItems(isHindi: Boolean) = listOf(
    AdminMoreItem(3, if (isHindi) "रिपेमेंट" else "Repayments", Icons.Default.PriceCheck, "admin_nav_repayments"),
    AdminMoreItem(4, if (isHindi) "SIP व एसेट" else "SIP & Assets", Icons.Default.TrendingUp, "admin_nav_sip_assets"),
    AdminMoreItem(5, if (isHindi) "रिपोर्ट्स" else "Reports", Icons.Default.Summarize, "admin_nav_reports"),
    AdminMoreItem(6, if (isHindi) "ऑडिट लॉग" else "Audit Logs", Icons.Default.AdminPanelSettings, "admin_nav_audit"),
    AdminMoreItem(7, if (isHindi) "सिंक" else "Sync", Icons.Default.CloudSync, "admin_nav_sync"),
    AdminMoreItem(8, if (isHindi) "₹500 प्लान कमीशन" else "₹500 Plan Commission", Icons.Default.AccountTree, "admin_nav_commission"),
    AdminMoreItem(10, if (isHindi) "ट्रेडिंग" else "Trading", Icons.Default.ShowChart, "admin_nav_trading"),
    AdminMoreItem(11, if (isHindi) "हेल्थ रिपोर्ट" else "Health Reports", Icons.Default.Favorite, "admin_nav_health"),
    AdminMoreItem(12, if (isHindi) "रजिस्ट्रेशन" else "Registrations", Icons.Default.PersonAdd, "admin_nav_registrations")
)

class MainActivity : ComponentActivity() {

    private val viewModel: QuantumViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val appTheme by viewModel.appTheme.collectAsStateWithLifecycle()
            val appDesign by viewModel.appDesign.collectAsStateWithLifecycle()
            val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()

            QuantumTheme(appTheme = appTheme, darkTheme = isDarkMode, designStyle = appDesign) {
                QuantumMainApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuantumMainApp(viewModel: QuantumViewModel) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val isAdminLoggedIn by viewModel.isAdminLoggedIn.collectAsStateWithLifecycle()
    val loginError by viewModel.loginError.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val appTheme by viewModel.appTheme.collectAsStateWithLifecycle()
    val appDesign by viewModel.appDesign.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val thisMonthWinner by viewModel.thisMonthWinner.collectAsStateWithLifecycle()
    val allWinners by viewModel.allWinners.collectAsStateWithLifecycle()
    val allAnnouncements by viewModel.announcements.collectAsStateWithLifecycle()
    val activeAnnouncement by viewModel.activeAnnouncement.collectAsStateWithLifecycle()
    val showLoginAnnouncementDialog by viewModel.showLoginAnnouncementDialog.collectAsStateWithLifecycle()
    val adminUsername by viewModel.adminUsername.collectAsStateWithLifecycle()
    val adminPassword by viewModel.adminPassword.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val syncMessage by viewModel.syncMessage.collectAsStateWithLifecycle()
    val allRepayments by viewModel.allRepayments.collectAsStateWithLifecycle()
    val allMembers by viewModel.allMembers.collectAsStateWithLifecycle()
    val allPlans by viewModel.allPlans.collectAsStateWithLifecycle()
    val allInstallments by viewModel.allInstallments.collectAsStateWithLifecycle()
    val schemes by viewModel.schemes.collectAsStateWithLifecycle()
    val tradingTrades by viewModel.tradingTrades.collectAsStateWithLifecycle()
    val tradingCommissions by viewModel.tradingCommissions.collectAsStateWithLifecycle()
    val memberDownlineMembers by viewModel.memberDownlineMembers.collectAsStateWithLifecycle()
    val schemeCommissions by viewModel.schemeCommissions.collectAsStateWithLifecycle()
    val pendingRegistrations by viewModel.pendingRegistrations.collectAsStateWithLifecycle()
    val isHindi = language == "hi"

    // Dialog States
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var memberForNewPlan by remember { mutableStateOf<MemberEntity?>(null) }
    var selectedInstallmentForDetail by remember { mutableStateOf<InstallmentEntity?>(null) }
    var selectedMemberDetail by remember { mutableStateOf<MemberEntity?>(null) }
    var showPlanHistoryScreen by remember { mutableStateOf(false) }
    var showUserPortfolioScreen by remember { mutableStateOf(false) }
    var showAdminSipScreen by remember { mutableStateOf(false) }
    var showAdminAssetScreen by remember { mutableStateOf(false) }
    var showAdminMoreSheet by remember { mutableStateOf(false) }

    // User Panel Navigation Tab (0 = Dashboard, 1 = My Team, 2 = Profile)
    var userTab by remember { mutableIntStateOf(0) }

    // Admin tabs 0-2 are pinned; tabs 3-9 are available from More.
    var adminTab by remember { mutableIntStateOf(0) }

    LaunchedEffect(adminTab, isAdminLoggedIn) { if (isAdminLoggedIn && adminTab == 12) viewModel.loadPendingRegistrations() }

    fun navigateToAdminTab(tab: Int) {
        adminTab = tab
        showAdminSipScreen = false
        showAdminAssetScreen = false
        showAdminMoreSheet = false
        selectedMemberDetail = null
        selectedInstallmentForDetail = null
    }

    if (currentUser == null) {
        // Show Login Screen
        LoginScreen(
            language = language,
            loginError = loginError,
            onToggleLanguage = { viewModel.toggleLanguage() },
            onLoginUser = { id, pin -> viewModel.loginUser(id, pin) },
            onSubmitRegistration = { name, mobile, invite, callback -> viewModel.submitRegistration(name, mobile, invite, callback) },
            onLoginWithFirebaseEmail = { email, pass, isSignUp -> viewModel.loginWithFirebaseEmail(email, pass, isSignUp) },
            onLoginWithGoogleCredentialManager = { context -> viewModel.loginWithGoogleCredentialManager(context) },
            onLoginAdmin = { user, pass -> viewModel.loginAdmin(user, pass) },
            onClearError = { viewModel.clearLoginError() },
            currentDesign = appDesign,
            savedAdminUsername = adminUsername,
            onSelectDesign = { design -> viewModel.setAppDesign(design) }
        )
    } else {
        Scaffold(
            topBar = {
                QuantumHeader(
                    title = "Quantum Investment",
                    subtitle = if (isAdminLoggedIn) "ADMIN CONTROL PANEL" else "${currentUser?.name?.takeIf { it.isNotBlank() } ?: "Member"}  •  ${currentUser?.memberId.orEmpty()}",
                    language = language,
                    currentTheme = appTheme,
                    isDarkMode = isDarkMode,
                    onToggleLanguage = { viewModel.toggleLanguage() },
                    onSelectTheme = { theme -> viewModel.setAppTheme(theme) },
                    onToggleDarkMode = { viewModel.toggleDarkMode() },
                    onLogout = { viewModel.logout() }
                )
            },
            bottomBar = {
                if (isAdminLoggedIn) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    ) {
                        NavigationBarItem(
                            selected = adminTab == 0,
                            onClick = { navigateToAdminTab(0) },
                            icon = { Icon(Icons.Default.Dashboard, contentDescription = null) },
                            label = { Text(if (isHindi) "डैशबोर्ड" else "Overview", fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.secondary,
                                indicatorColor = MaterialTheme.colorScheme.secondary,
                                unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.LightGray
                            ),
                            modifier = Modifier.testTag("admin_nav_dashboard")
                        )

                        NavigationBarItem(
                            selected = adminTab == 1,
                            onClick = { navigateToAdminTab(1) },
                            icon = { Icon(Icons.Default.People, contentDescription = null) },
                            label = { Text(if (isHindi) "सदस्य" else "Members", fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.secondary,
                                indicatorColor = MaterialTheme.colorScheme.secondary,
                                unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.LightGray
                            ),
                            modifier = Modifier.testTag("admin_nav_members")
                        )

                        NavigationBarItem(
                            selected = adminTab == 2,
                            onClick = { navigateToAdminTab(2) },
                            icon = { Icon(Icons.Default.Payments, contentDescription = null) },
                            label = { Text(if (isHindi) "भुगतान" else "Payments", fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.secondary,
                                indicatorColor = MaterialTheme.colorScheme.secondary,
                                unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.LightGray
                            ),
                            modifier = Modifier.testTag("admin_nav_payments")
                        )

                        NavigationBarItem(
                            selected = adminTab >= 3,
                            onClick = { showAdminMoreSheet = true },
                            icon = { Icon(Icons.Default.MoreHoriz, contentDescription = null) },
                            label = { Text(if (isHindi) "और" else "More", fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.secondary,
                                indicatorColor = MaterialTheme.colorScheme.secondary,
                                unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.LightGray
                            ),
                            modifier = Modifier.testTag("admin_nav_more")
                        )
                    }

                    if (showAdminMoreSheet) {
                        ModalBottomSheet(
                            onDismissRequest = { showAdminMoreSheet = false },
                            modifier = Modifier.testTag("admin_more_sheet")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .padding(bottom = 24.dp)
                            ) {
                                Text(
                                    text = if (isHindi) "अन्य विकल्प" else "More options",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
                                )
                                adminMoreItems(isHindi).forEach { item ->
                                    NavigationDrawerItem(
                                        label = { Text(item.label) },
                                        selected = adminTab == item.tab,
                                        onClick = { navigateToAdminTab(item.tab) },
                                        icon = { Icon(item.icon, contentDescription = null) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag(item.testTag),
                                        shape = MaterialTheme.shapes.medium
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // User Bottom Navigation Bar
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    ) {
                        NavigationBarItem(
                            selected = userTab == 0 && !showPlanHistoryScreen && !showUserPortfolioScreen,
                            onClick = {
                                userTab = 0
                                showPlanHistoryScreen = false
                                showUserPortfolioScreen = false
                            },
                            icon = { Icon(Icons.Default.Home, contentDescription = null) },
                            label = { Text(if (isHindi) "मुख्य पृष्ठ" else "Dashboard", fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.secondary,
                                indicatorColor = MaterialTheme.colorScheme.secondary,
                                unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.LightGray
                            ),
                            modifier = Modifier.testTag("user_nav_dashboard")
                        )

                        NavigationBarItem(
                            selected = userTab == 1 && !showPlanHistoryScreen && !showUserPortfolioScreen,
                            onClick = {
                                userTab = 1
                                showPlanHistoryScreen = false
                                showUserPortfolioScreen = false
                            },
                            icon = { Icon(Icons.Default.TrendingUp, contentDescription = null) },
                            label = { Text(if (isHindi) "SIP वेल्थ" else "SIP & Wealth", fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.secondary,
                                indicatorColor = MaterialTheme.colorScheme.secondary,
                                unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.LightGray
                            ),
                            modifier = Modifier.testTag("user_nav_sip")
                        )

                        NavigationBarItem(
                            selected = userTab == 2 && !showPlanHistoryScreen && !showUserPortfolioScreen,
                            onClick = {
                                userTab = 2
                                showPlanHistoryScreen = false
                                showUserPortfolioScreen = false
                            },
                            icon = { Icon(Icons.Default.Group, contentDescription = null) },
                            label = { Text(if (isHindi) "मेरी टीम" else "My Team", fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.secondary,
                                indicatorColor = MaterialTheme.colorScheme.secondary,
                                unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.LightGray
                            ),
                            modifier = Modifier.testTag("user_nav_team")
                        )

                        NavigationBarItem(
                            selected = userTab == 4 && !showPlanHistoryScreen && !showUserPortfolioScreen,
                            onClick = {
                                userTab = 4
                                showPlanHistoryScreen = false
                                showUserPortfolioScreen = false
                            },
                            icon = { Icon(Icons.Default.Calculate, contentDescription = null) },
                            label = { Text(if (isHindi) "कैलकुलेटर" else "Calculators", fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.secondary,
                                indicatorColor = MaterialTheme.colorScheme.secondary,
                                unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.LightGray
                            ),
                            modifier = Modifier.testTag("user_nav_calculators")
                        )

                        NavigationBarItem(
                            selected = userTab == 5 && !showPlanHistoryScreen && !showUserPortfolioScreen,
                            onClick = {
                                userTab = 5
                                showPlanHistoryScreen = false
                                showUserPortfolioScreen = false
                            },
                            icon = { Icon(Icons.Default.ShowChart, contentDescription = null) },
                            label = { Text(if (isHindi) "ट्रेडिंग" else "Trading", fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.secondary,
                                indicatorColor = MaterialTheme.colorScheme.secondary,
                                unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.LightGray
                            ),
                            modifier = Modifier.testTag("user_nav_trading")
                        )

                        NavigationBarItem(
                            selected = userTab == 6 && !showPlanHistoryScreen && !showUserPortfolioScreen,
                            onClick = {
                                userTab = 6
                                showPlanHistoryScreen = false
                                showUserPortfolioScreen = false
                            },
                            icon = { Icon(Icons.Default.Favorite, contentDescription = null) },
                            label = { Text(if (isHindi) "हेल्थ" else "Health", fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.secondary,
                                indicatorColor = MaterialTheme.colorScheme.secondary,
                                unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.LightGray
                            ),
                            modifier = Modifier.testTag("user_nav_health")
                        )

                        NavigationBarItem(
                            selected = userTab == 7 && !showPlanHistoryScreen && !showUserPortfolioScreen,
                            onClick = {
                                userTab = 7
                                showPlanHistoryScreen = false
                                showUserPortfolioScreen = false
                            },
                            icon = { Icon(Icons.Default.EventNote, contentDescription = null) },
                            label = { Text(if (isHindi) "प्लानर" else "Planner", fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.secondary,
                                indicatorColor = MaterialTheme.colorScheme.secondary,
                                unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.LightGray
                            ),
                            modifier = Modifier.testTag("user_nav_planner")
                        )

                        NavigationBarItem(
                            selected = userTab == 3 && !showPlanHistoryScreen && !showUserPortfolioScreen,
                            onClick = {
                                userTab = 3
                                showPlanHistoryScreen = false
                                showUserPortfolioScreen = false
                            },
                            icon = { Icon(Icons.Default.Person, contentDescription = null) },
                            label = { Text(if (isHindi) "प्रोफ़ाइल" else "My Profile", fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.secondary,
                                indicatorColor = MaterialTheme.colorScheme.secondary,
                                unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.LightGray
                            ),
                            modifier = Modifier.testTag("user_nav_profile")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isAdminLoggedIn) {
                    // Admin Panel Tab Screens
                    val filteredMembers by viewModel.filteredMembers.collectAsStateWithLifecycle()
                    val allAuditLogs by viewModel.allAuditLogs.collectAsStateWithLifecycle()
                    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
                    val statusFilter by viewModel.statusFilter.collectAsStateWithLifecycle()
                    val sheetConfig by viewModel.googleSheetConfig.collectAsStateWithLifecycle()

                    if (showAdminAssetScreen) {
                        AdminAssetManagementScreen(
                            viewModel = viewModel,
                            onBack = { showAdminAssetScreen = false }
                        )
                    } else if (showAdminSipScreen) {
                        AdminAddSipScreen(
                            viewModel = viewModel,
                            onBack = { showAdminSipScreen = false }
                        )
                    } else if (selectedMemberDetail != null) {
                        val currentSelectedId = selectedMemberDetail!!.memberId
                        val selectedM = allMembers.find { it.memberId == currentSelectedId } ?: selectedMemberDetail!!
                        MemberDetailScreen(
                            member = selectedM,
                            plans = allPlans.filter { it.memberId == selectedM.memberId },
                            installments = allInstallments.filter { it.memberId == selectedM.memberId },
                            repayments = allRepayments.filter { it.memberId == selectedM.memberId },
                            language = language,
                            onBackClick = { selectedMemberDetail = null },
                            onSelectInstallment = { inst -> selectedInstallmentForDetail = inst },
                            onActivateNewPlan = { m -> memberForNewPlan = m },
                            onUpdateStatus = { newStatus ->
                                viewModel.updateMemberStatus(selectedM.memberId, newStatus)
                            },
                            onEditMember = { m, name, mobile, sponsorId, joiningDate, status, pin, photoUri ->
                                viewModel.updateMemberProfile(
                                    memberId = m.memberId,
                                    newName = name,
                                    newMobile = mobile,
                                    newSponsorId = sponsorId,
                                    newJoiningDate = joiningDate,
                                    newStatus = status,
                                    newPin = pin,
                                    newPhotoUri = photoUri
                                )
                            },
                            onDeleteMember = { m ->
                                viewModel.deleteMember(m.memberId) { success, _ ->
                                    if (success) {
                                        selectedMemberDetail = null
                                    }
                                }
                            },
                            onDeletePlan = { plan ->
                                viewModel.deletePlan(plan.planId)
                            },
                            onUpdatePhoto = { m, photoUri ->
                                viewModel.updateMemberPhoto(m.memberId, photoUri)
                            }
                        )
                    } else {
                        when (adminTab) {
                            0 -> AdminDashboardScreen(
                                onNavigateToBulkSip = { showAdminSipScreen = true },
                                onNavigateToAssets = { showAdminAssetScreen = true },
                                allMembers = allMembers,
                                allPlans = allPlans,
                                allInstallments = allInstallments,
                                allRepayments = allRepayments,
                                thisMonthWinner = thisMonthWinner,
                                allWinners = allWinners,
                                allAnnouncements = allAnnouncements,
                                activeAnnouncement = activeAnnouncement,
                                language = language,
                                isSyncing = isSyncing,
                                syncMessage = syncMessage,
                                onFetchGoogleSheets = { viewModel.syncAllTwoWay() },
                                onAddMemberClick = { showAddMemberDialog = true },
                                onRecordPaymentClick = { adminTab = 2 },
                                onNavigateToRepayments = { adminTab = 3 },
                                onNavigateToReports = { adminTab = 5 },
                                onNavigateToAuditLogs = { adminTab = 6 },
                                onNavigateToMembers = { adminTab = 1 },
                                onSelectInstallment = { inst -> selectedInstallmentForDetail = inst },
                                onDeclareWinner = { mId, name, month, prize, rem ->
                                    viewModel.declareWinner(mId, name, month, prize, rem)
                                },
                                onUpdateWinnerEntry = { origMonth, updated, isCurrent ->
                                    viewModel.updateWinnerEntry(origMonth, updated, isCurrent)
                                },
                                onDeleteWinnerEntry = { month ->
                                    viewModel.deleteWinnerEntry(month)
                                },
                                onSetActiveWinner = { winner ->
                                    viewModel.setActiveWinner(winner)
                                },
                                onSaveNewAnnouncement = { title, message, category, mustAck, author ->
                                    viewModel.saveNewAnnouncement(title, message, category, mustAck, author)
                                },
                                onUpdateAnnouncement = { ann ->
                                    viewModel.updateAnnouncement(ann)
                                },
                                onDeleteAnnouncement = { id ->
                                    viewModel.deleteAnnouncement(id)
                                },
                                onSetActiveAnnouncement = { ann ->
                                    viewModel.setActiveAnnouncement(ann)
                                }
                            )

                            1 -> AdminMembersScreen(
                                members = filteredMembers,
                                plans = allPlans,
                                installments = allInstallments,
                                repayments = allRepayments,
                                searchQuery = searchQuery,
                                statusFilter = statusFilter,
                                syncMessage = syncMessage,
                                language = language,
                                onSearchChange = { viewModel.setSearchQuery(it) },
                                onFilterChange = { viewModel.setStatusFilter(it) },
                                onAddMemberClick = { showAddMemberDialog = true },
                                onSelectMember = { member ->
                                    selectedMemberDetail = member
                                },
                                onActivateNewPlan = { member ->
                                    memberForNewPlan = member
                                },
                                onRecordPayment = { member ->
                                    adminTab = 2
                                },
                                onDeleteMember = { member ->
                                    viewModel.deleteMember(member.memberId)
                                },
                                onUpdateMemberStatus = { member, newStatus ->
                                    viewModel.updateMemberStatus(member.memberId, newStatus)
                                },
                                onUpdatePaidCommission = { memberId, paidAmount ->
                                    viewModel.updateMemberPaidCommission(memberId, paidAmount)
                                },
                                onClearSyncMessage = { viewModel.clearSyncMessage() }
                            )

                            2 -> AdminPaymentScreen(
                                members = allMembers,
                                plans = allPlans,
                                installments = allInstallments,
                                language = language,
                                onUpdateInstallment = { inst ->
                                    viewModel.updateInstallmentStatus(
                                        inst,
                                        inst.status,
                                        inst.paymentDate,
                                        inst.transactionNumber,
                                        inst.remarks
                                    )
                                },
                                onRecordNewPayment = { mId, pId, mNum, amt, pDate, txn, pType, rem ->
                                    val matchingInst = allInstallments.find {
                                        it.memberId == mId && it.planId == pId && it.monthNumber == mNum
                                    }
                                    if (matchingInst != null) {
                                        viewModel.updateInstallmentStatus(
                                            matchingInst,
                                            "Paid",
                                            pDate,
                                            txn,
                                            rem ?: "Type: $pType"
                                        )
                                    }
                                }
                            )

                            3 -> AdminRepaymentScreen(
                                members = allMembers,
                                plans = allPlans,
                                installments = allInstallments,
                                repayments = allRepayments,
                                language = language,
                                onRecordRepayment = { memberId, planId, amount, payType, txn, remarks ->
                                    viewModel.recordRepayment(memberId, planId, amount, payType, txn, remarks)
                                },
                                onReverseRepayment = { rep ->
                                    viewModel.reverseRepayment(rep)
                                }
                            )

                            4 -> AdminAddSipScreen(
                                viewModel = viewModel,
                                onBack = { adminTab = 0 }
                            )

                            5 -> AdminReportsScreen(
                                members = allMembers,
                                plans = allPlans,
                                installments = allInstallments,
                                repayments = allRepayments,
                                language = language
                            )

                            6 -> AdminAuditLogsScreen(
                                auditLogs = allAuditLogs,
                                language = language
                            )

                            7 -> AdminGoogleSheetSyncScreen(
                                config = sheetConfig,
                                isSyncing = isSyncing,
                                syncMessage = syncMessage,
                                language = language,
                                currentAdminUsername = adminUsername,
                                currentAdminPassword = adminPassword,
                                appsScriptCode = viewModel.getAppsScriptCode(),
                                onTriggerSync = { viewModel.triggerGoogleSheetsSync() },
                                onFetchFromSheet = { viewModel.syncFromGoogleSheet() },
                                onTwoWaySync = { viewModel.syncAllTwoWay() },
                                onInitializeSheets = { viewModel.initializeAllSheetsInGoogleSheet() },
                                onClearMessage = { viewModel.clearSyncMessage() },
                                onUpdateAdminCredentials = { newUser, newPass, callback ->
                                    viewModel.updateAdminCredentials(newUser, newPass, callback)
                                }
                            )

                            8 -> AdminSchemeCommissionScreen(
                                members = allMembers,
                                entries = schemeCommissions,
                                language = language,
                                onRecordEarned = { memberId, amount, date, remarks ->
                                    viewModel.recordSchemeCommission(memberId, amount, date, remarks)
                                },
                                onPayCommission = { memberId, amount, date, method, txn, remarks ->
                                    viewModel.paySchemeCommission(memberId, amount, date, method, txn, remarks)
                                }
                            )

                            9 -> AdminSchemeCatalogScreen(
                                schemes = schemes,
                                language = language,
                                onSave = { scheme -> viewModel.saveScheme(scheme) }
                            )

                            10 -> AdminTradingScreen(
                                members = allMembers,
                                trades = tradingTrades,
                                commissions = tradingCommissions,
                                language = language,
                                onSaveTrade = { clientId, clientName, memberId, referralId, gross, charges, date, remarks, callback ->
                                    viewModel.saveTradingTrade(clientId, clientName, memberId, referralId, gross, charges, date, remarks, callback)
                                },
                                onPayCommission = { commissionId, amount, method, reference, date, callback ->
                                    viewModel.payTradingCommission(commissionId, amount, method, reference, date, callback)
                                }
                            )
                            11 -> AdminHealthScreen(
                                viewModel = viewModel,
                                members = allMembers,
                                language = language
                            )
                            12 -> AdminRegistrationScreen(
                                requests = pendingRegistrations,
                                onRefresh = { viewModel.loadPendingRegistrations() },
                                onCreateInvitation = { callback -> viewModel.createRegistrationInvite(callback) },
                                onApprove = { id, callback -> viewModel.approveRegistration(id, callback) },
                                onReject = { id, callback -> viewModel.rejectRegistration(id, onResult = callback) }
                            )
                        }
                    }
                } else {
                    // User Panel Tab Screens
                    val user = currentUser ?: return@Box
                    val activePlan by viewModel.currentUserActivePlan.collectAsStateWithLifecycle()
                    val allUserPlans by viewModel.currentUserPlans.collectAsStateWithLifecycle()
                    val installments by viewModel.currentPlanInstallments.collectAsStateWithLifecycle()
                    val teamMembers by viewModel.userTeamMembers.collectAsStateWithLifecycle()

                    if (showPlanHistoryScreen) {
                        UserPlanHistoryScreen(
                            user = user,
                            plans = allUserPlans,
                            language = language,
                            onBack = { showPlanHistoryScreen = false },
                            onSelectPlan = { planId -> viewModel.setSelectedPlan(planId) }
                        )
                    } else if (showUserPortfolioScreen) {
                        UserPortfolioScreen(
                            viewModel = viewModel,
                            memberId = user.memberId,
                            onBack = { showUserPortfolioScreen = false }
                        )
                    } else {
                        when (userTab) {
                            0 -> UserDashboardScreen(
                                user = user,
                                activePlan = activePlan,
                                allUserPlans = allUserPlans,
                                installments = installments,
                                repayments = allRepayments,
                                allMembers = memberDownlineMembers + user,
                                tradingCommissions = tradingCommissions,
                                schemeCommissions = schemeCommissions,
                                thisMonthWinner = thisMonthWinner,
                                allWinners = allWinners,
                                language = language,
                                isSyncing = isSyncing,
                                syncMessage = syncMessage,
                                onRefreshSheetData = { viewModel.syncFromGoogleSheet() },
                                onSelectPlan = { planId -> viewModel.setSelectedPlan(planId) },
                                onMonthClick = { inst -> selectedInstallmentForDetail = inst },
                                onViewPlanHistory = { showPlanHistoryScreen = true },
                                onNavigateToPortfolio = { userTab = 1 }
                            )

                            1 -> UserPortfolioScreen(
                                viewModel = viewModel,
                                memberId = user.memberId,
                                onBack = null
                            )

                            2 -> UserMyTeamScreen(
                                user = user,
                                teamMembers = memberDownlineMembers,
                                allMembers = memberDownlineMembers + user,
                                allInstallments = allInstallments,
                                allPlans = allPlans,
                                tradingCommissions = tradingCommissions,
                                language = language
                            )

                            4 -> CalculatorsScreen(language = language)

                            6 -> HealthLifestyleScreen(
                                viewModel = viewModel,
                                memberId = user.memberId,
                                language = language
                            )

                            7 -> LifePlanner2027Screen(
                                memberId = user.memberId,
                                language = language,
                                onLoadData = { callback -> viewModel.loadLifePlannerData(user.memberId, callback) },
                                onSaveData = { json -> viewModel.saveLifePlannerData(user.memberId, json) }
                            )

                            5 -> MemberTradingStatementScreen(
                                member = user,
                                trades = tradingTrades.filter { it.memberId.equals(user.memberId, true) || it.clientId.equals(user.memberId, true) },
                                commissions = tradingCommissions.filter {
                                    it.referrerMemberId.trim().lowercase()
                                        .replace(Regex("[\\s\\u00A0-]+"), "").removePrefix("qi") ==
                                        user.memberId.trim().lowercase()
                                            .replace(Regex("[\\s\\u00A0-]+"), "").removePrefix("qi")
                                },
                                language = language
                            )

                            3 -> UserProfileScreen(
                                user = user,
                                language = language,
                                currentTheme = appTheme,
                                currentDesign = appDesign,
                                onSelectDesign = { design -> viewModel.setAppDesign(design) },
                                isDarkMode = isDarkMode,
                                onToggleLanguage = { viewModel.toggleLanguage() },
                                onSelectTheme = { theme -> viewModel.setAppTheme(theme) },
                                onToggleDarkMode = { viewModel.toggleDarkMode() },
                                onUpdatePassword = { memberId, oldPin, newPin, confirmPin, callback ->
                                    viewModel.updateMemberPassword(memberId, oldPin, newPin, confirmPin, callback)
                                },
                                onUpdatePhoto = { memberId, photoUri, callback ->
                                    viewModel.updateMemberPhoto(memberId, photoUri, callback)
                                },
                                onUpdateProfile = { memberId, newName, newMobile, newSponsorId, callback ->
                                    viewModel.updateMemberProfile(
                                        memberId = memberId,
                                        newName = newName,
                                        newMobile = newMobile,
                                        newSponsorId = newSponsorId,
                                        onResult = callback
                                    )
                                },
                                onLogout = { viewModel.logout() }
                            )
                        }
                    }
                }
            }
        }

        // Global Dialog Overlays
        if (showAddMemberDialog) {
            NewMemberDialog(
                language = language,
                onDismiss = { showAddMemberDialog = false },
                onConfirm = { name, mobile, sponsorId, pin, customId, onResult ->
                    viewModel.registerMember(name, mobile, sponsorId, pin, customId) { res ->
                        res.onSuccess { newMemberId ->
                            viewModel.setSearchQuery("")
                            viewModel.setStatusFilter("All")
                        }
                        onResult(res)
                    }
                }
            )
        }

        memberForNewPlan?.let { member ->
            NewPlanDialog(
                member = member,
                nextPlanNumber = (viewModel.allPlans.value.filter { it.memberId == member.memberId }.maxOfOrNull { it.planNumber } ?: 0) + 1,
                language = language,
                schemes = schemes,
                onDismiss = { memberForNewPlan = null },
                onConfirm = { startDate, amount, duration ->
                    viewModel.activateNewPlan(member.memberId, startDate, amount, duration) {}
                }
            )
        }

        selectedInstallmentForDetail?.let { inst ->
            val member = allMembers.find { it.memberId == inst.memberId }
            val memberInstallments = allInstallments.filter { it.planId == inst.planId }
            val paidCount = memberInstallments.count { it.status == "Paid" }
            val paidAmount = memberInstallments.filter { it.status == "Paid" }.sumOf { it.amount.toInt() }
            val remaining = (12000 - paidAmount).coerceAtLeast(0)

            PaymentDetailDialog(
                installment = inst,
                member = member,
                totalPaidMonths = paidCount,
                totalPaidAmount = paidAmount,
                remainingAmount = remaining,
                isAdmin = isAdminLoggedIn,
                language = language,
                onDismiss = { selectedInstallmentForDetail = null },
                onUpdateStatus = { updatedInst, newStatus, date, txn, remarks ->
                    viewModel.updateInstallmentStatus(updatedInst, newStatus, date, txn, remarks)
                }
            )
        }

        // Login Announcement Modal (User reads it then proceeds to dashboard)
        if (showLoginAnnouncementDialog && activeAnnouncement != null) {
            com.example.ui.components.LoginAnnouncementDialog(
                announcement = activeAnnouncement!!,
                language = language,
                onProceed = {
                    viewModel.dismissLoginAnnouncement()
                }
            )
        }
    }
}
