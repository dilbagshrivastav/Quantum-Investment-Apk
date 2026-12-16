package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.AssetEntity
import com.example.data.db.MemberEntity
import com.example.data.db.SipTransactionEntity
import com.example.ui.theme.*
import com.example.ui.viewmodel.QuantumViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminAddSipScreen(
    viewModel: QuantumViewModel,
    onBack: () -> Unit
) {
    val language by viewModel.language.collectAsState()
    val isHindi = language == "hi"

    val members by viewModel.allMembers.collectAsState()
    val assets by viewModel.allAssets.collectAsState()
    val allTransactions by viewModel.allSipTransactions.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Add/Sell SIP, 1 = 1-Member Bulk SIP, 2 = Member Records, 3 = Dividend, 4 = Asset Management
    var showLivePriceInfoDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("🏛️", fontSize = 20.sp)
                        Column {
                            Text(
                                text = if (isHindi) "SIP एवं एसेट वेल्थ हब" else "SIP & Wealth Hub (Admin)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = Color.White
                            )
                            Text(
                                text = if (isHindi) "SIP, डिविडेंड व लाइव एसेट्स प्रबंधन" else "Manage SIPs, Dividends & Asset Allocations",
                                fontSize = 11.sp,
                                color = GoldLight
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = { showLivePriceInfoDialog = true }) {
                        Icon(Icons.Default.Info, contentDescription = "Live Price Info", tint = GoldLight)
                    }
                    IconButton(onClick = { viewModel.refreshLiveMarketRates() }) {
                        Icon(Icons.Default.Sync, contentDescription = "Refresh Live NAV", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NavyPrimary,
                    titleContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Navigation Tabs (SIP Buy/Sell vs Single Member Bulk SIP vs Member Records vs Dividend vs Assets)
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = NavyLight,
                contentColor = GoldAccent,
                edgePadding = 8.dp
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(if (isHindi) "📈 नई SIP / Sell" else "📈 New SIP / Sell", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(if (isHindi) "🚀 1-सदस्य बल्क SIP" else "🚀 1-Member Bulk SIP", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text(if (isHindi) "📋 सदस्य SIP रिकॉर्ड्स" else "📋 Member Records", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text(if (isHindi) "💰 डिविडेंड जोड़ें" else "💰 Add Dividend", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    text = { Text(if (isHindi) "🏛️ एसेट्स व लाइव रेट" else "🏛️ Assets & Rates", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                )
            }

            when (selectedTab) {
                0 -> AddSipForm(
                    members = members.filter { !it.isAdmin },
                    assets = assets,
                    allTransactions = allTransactions,
                    isHindi = isHindi,
                    onSave = { mId, assetId, amt, units, date, remarks, type ->
                        val txn = SipTransactionEntity(
                            transactionId = "SIP_${System.currentTimeMillis() % 10000000}",
                            memberId = mId,
                            assetId = assetId,
                            type = type,
                            amount = amt,
                            units = units,
                            date = date,
                            remarks = remarks
                        )
                        viewModel.addSipTransactions(listOf(txn))
                    }
                )
                1 -> SingleMemberBulkSipForm(
                    members = members.filter { !it.isAdmin },
                    assets = assets,
                    isHindi = isHindi,
                    onSaveBulk = { list ->
                        viewModel.addSipTransactions(list)
                    }
                )
                2 -> MemberSipRecordsTab(
                    viewModel = viewModel,
                    members = members.filter { !it.isAdmin },
                    assets = assets,
                    isHindi = isHindi
                )
                3 -> AddDividendForm(
                    members = members.filter { !it.isAdmin },
                    assets = assets,
                    isHindi = isHindi,
                    onDisburseCashDividend = { mId, amt, remarks, txnRef ->
                        val targetPlanId = viewModel.allPlans.value.find { it.memberId == mId }?.planId ?: 1L
                        viewModel.recordRepayment(
                            memberId = mId,
                            planId = targetPlanId,
                            amount = amt,
                            paymentType = "Bank/Dividend",
                            txnNumber = txnRef,
                            remarks = remarks
                        )
                        viewModel.addAuditLog("Disbursed Cash Dividend ₹$amt to member $mId", "Financial")
                    },
                    onAddReinvestDividend = { mId, assetId, amt, units, remarks ->
                        val dateStr = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
                        val txn = SipTransactionEntity(
                            transactionId = "DIV_${System.currentTimeMillis() % 10000000}",
                            memberId = mId,
                            assetId = assetId,
                            type = "DIVIDEND_REINVEST",
                            amount = amt,
                            units = units,
                            date = dateStr,
                            remarks = remarks
                        )
                        viewModel.addSipTransactions(listOf(txn))
                        viewModel.addAuditLog("Reinvested Dividend ₹$amt ($units units) for member $mId in $assetId", "Financial")
                    }
                )
                4 -> AssetManagementTab(
                    viewModel = viewModel,
                    isHindi = isHindi,
                    onOpenInfo = { showLivePriceInfoDialog = true }
                )
            }
        }
    }

    if (showLivePriceInfoDialog) {
        LivePriceExplainerDialog(
            isHindi = isHindi,
            onDismiss = { showLivePriceInfoDialog = false }
        )
    }
}

@Composable
fun AddSipForm(
    members: List<MemberEntity>,
    assets: List<AssetEntity>,
    allTransactions: List<SipTransactionEntity> = emptyList(),
    isHindi: Boolean,
    onSave: (memberId: String, assetId: String, amount: Double, units: Double, date: String, remarks: String, type: String) -> Unit
) {
    var memberSearchQuery by remember { mutableStateOf("") }
    var selectedMemberId by remember { mutableStateOf(members.firstOrNull()?.memberId ?: "") }
    var selectedAssetId by remember { mutableStateOf(assets.firstOrNull()?.assetId ?: "") }
    var amountText by remember { mutableStateOf("500") }
    var unitsText by remember { mutableStateOf("") }
    var txnType by remember { mutableStateOf("BUY") } // BUY or SELL
    var dateText by remember { mutableStateOf(SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())) }
    var remarksText by remember { mutableStateOf("Monthly Committee SIP Allocation") }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Auto-update selections if lists become available asynchronously
    LaunchedEffect(members) {
        if ((selectedMemberId.isBlank() || members.none { it.memberId == selectedMemberId }) && members.isNotEmpty()) {
            selectedMemberId = members.first().memberId
        }
    }

    LaunchedEffect(assets) {
        if ((selectedAssetId.isBlank() || assets.none { it.assetId == selectedAssetId }) && assets.isNotEmpty()) {
            selectedAssetId = assets.first().assetId
        }
    }

    val filteredMembers = remember(members, memberSearchQuery) {
        if (memberSearchQuery.isBlank()) members.take(6)
        else members.filter {
            it.name.contains(memberSearchQuery, ignoreCase = true) ||
                    it.memberId.contains(memberSearchQuery, ignoreCase = true)
        }.take(8)
    }

    val selectedAsset = assets.find { it.assetId == selectedAssetId }
    val selectedMember = members.find { it.memberId == selectedMemberId }

    // Member's existing holdings for SELL calculation
    val memberAssetTxns = remember(allTransactions, selectedMemberId, selectedAssetId) {
        allTransactions.filter {
            (it.memberId.equals(selectedMemberId, ignoreCase = true) || it.memberId.replace("QI", "").equals(selectedMemberId.replace("QI", ""), ignoreCase = true)) &&
                    it.assetId == selectedAssetId
        }
    }
    val memberAvailableUnits = remember(memberAssetTxns) {
        memberAssetTxns.fold(0.0) { acc, txn ->
            if (txn.type == "BUY" || txn.type == "DIVIDEND_REINVEST") acc + txn.units
            else acc - txn.units
        }.coerceAtLeast(0.0)
    }
    val memberHoldingValue = remember(memberAvailableUnits, selectedAsset?.livePrice) {
        memberAvailableUnits * (selectedAsset?.livePrice ?: 0.0)
    }

    // Auto calculate units when amount changes and asset has price in BUY mode
    LaunchedEffect(amountText, selectedAssetId, selectedAsset?.livePrice, txnType) {
        if (txnType == "BUY") {
            val amt = amountText.toDoubleOrNull() ?: 0.0
            val price = selectedAsset?.livePrice ?: 0.0
            if (price > 0.0 && amt > 0.0) {
                unitsText = String.format(Locale.US, "%.4f", amt / price)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Mode Selector: BUY vs SELL
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = {
                    txnType = "BUY"
                    remarksText = "Monthly Committee SIP Allocation"
                    amountText = "500"
                    val p = selectedAsset?.livePrice ?: 0.0
                    if (p > 0) unitsText = String.format(Locale.US, "%.4f", 500.0 / p)
                },
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (txnType == "BUY") EmeraldPaid else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (txnType == "BUY") Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                Icon(Icons.Default.TrendingUp, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isHindi) "📈 SIP खरीदें (BUY)" else "📈 Buy SIP", fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = {
                    txnType = "SELL"
                    remarksText = "SIP Units Redemption / Sale"
                    if (memberAvailableUnits > 0) {
                        unitsText = String.format(Locale.US, "%.4f", memberAvailableUnits)
                        val p = selectedAsset?.livePrice ?: 0.0
                        amountText = String.format(Locale.US, "%.2f", memberAvailableUnits * p)
                    } else {
                        unitsText = "0"
                        amountText = "0"
                    }
                },
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (txnType == "SELL") Color(0xFFD32F2F) else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (txnType == "SELL") Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                Icon(Icons.Default.TrendingDown, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isHindi) "📉 SIP बेचें (SELL)" else "📉 Sell / Redeem", fontWeight = FontWeight.Bold)
            }
        }

        if (successMessage != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = EmeraldPaid.copy(alpha = 0.15f)),
                border = BorderStroke(1.dp, EmeraldPaid),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldPaid)
                    Text(successMessage!!, color = EmeraldPaid, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }

        if (errorMessage != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Text(errorMessage!!, color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 13.sp)
                }
            }
        }

        // 1. Select Member
        Text(
            text = if (isHindi) "1. सदस्य चुनें (Select Member) *" else "1. Select Member *",
            fontWeight = FontWeight.Bold,
            color = NavyPrimary,
            fontSize = 13.sp
        )

        OutlinedTextField(
            value = memberSearchQuery,
            onValueChange = { memberSearchQuery = it },
            placeholder = { Text(if (isHindi) "सदस्य का नाम या ID खोजें..." else "Search member name or ID...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        )

        if (filteredMembers.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                filteredMembers.forEach { m ->
                    val isSel = selectedMemberId == m.memberId
                    FilterChip(
                        selected = isSel,
                        onClick = {
                            selectedMemberId = m.memberId
                            successMessage = null
                            errorMessage = null
                        },
                        label = { Text("${m.name} (${m.memberId})", fontSize = 11.sp) }
                    )
                }
            }
        }

        // Selected Member Banner Card
        if (selectedMember != null) {
            Surface(
                color = NavyPrimary.copy(alpha = 0.08f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, NavyPrimary.copy(alpha = 0.2f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("👤", fontSize = 16.sp)
                        Column {
                            Text(selectedMember.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NavyPrimary)
                            Text("ID: ${selectedMember.memberId} • Mobile: ${selectedMember.mobile}", fontSize = 11.sp, color = Color.Gray)
                        }
                    }
                    Surface(
                        color = EmeraldPaid.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (isHindi) "चयनित" else "Selected",
                            color = EmeraldPaid,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        HorizontalDivider()

        // 2. Select Asset
        Text(
            text = if (isHindi) "2. एसेट चुनें (Select Asset / Fund) *" else "2. Select Asset / Fund *",
            fontWeight = FontWeight.Bold,
            color = NavyPrimary,
            fontSize = 13.sp
        )

        if (assets.isEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isHindi) "कोई एसेट मौजूद नहीं है। कृपया 'एसेट्स व लाइव रेट' टैब से एसेट जोड़ें।" else "No assets found. Please add an asset from the Assets tab.",
                    color = Color.Red,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(10.dp)
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                assets.forEach { ast ->
                    val isSel = selectedAssetId == ast.assetId
                    FilterChip(
                        selected = isSel,
                        onClick = {
                            selectedAssetId = ast.assetId
                            val amt = amountText.toDoubleOrNull() ?: 0.0
                            if (ast.livePrice > 0.0 && amt > 0.0) {
                                unitsText = String.format(Locale.US, "%.4f", amt / ast.livePrice)
                            }
                        },
                        label = {
                            Column {
                                Text(ast.assetName, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text("₹${ast.livePrice}", fontSize = 10.sp, color = EmeraldPaid)
                            }
                        }
                    )
                }
            }
        }

        // Selected Asset Live Rate Highlight
        if (selectedAsset != null) {
            Surface(
                color = EmeraldPaid.copy(alpha = 0.08f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, EmeraldPaid.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${selectedAsset.assetName} (${selectedAsset.category})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = NavyPrimary
                        )
                        Text(
                            text = "Formula: ${selectedAsset.googleFinanceFormula.ifBlank { selectedAsset.tickerSymbol }}",
                            fontSize = 10.sp,
                            color = Color.Gray
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "₹${selectedAsset.livePrice}",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = EmeraldPaid
                        )
                        Text(
                            text = if (isHindi) "लाइव NAV / यूनिट" else "Live NAV",
                            fontSize = 10.sp,
                            color = Color.Gray
                        )
                    }
                }
            }
        }

        // SELL Mode Holdings Summary & Quick % Chips
        if (txnType == "SELL") {
            Surface(
                color = Color(0xFFD32F2F).copy(alpha = 0.08f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, Color(0xFFD32F2F).copy(alpha = 0.3f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isHindi) "📉 विक्रय / रिडीम हेतु उपलब्ध बैलेंस:" else "Available Balance to Sell:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color(0xFFD32F2F)
                        )
                        Text(
                            text = String.format(Locale.US, "%.4f Units", memberAvailableUnits),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            color = Color(0xFFD32F2F)
                        )
                    }
                    Text(
                        text = if (isHindi) "वर्तमान कुल मूल्य: ₹${String.format(Locale.US, "%.2f", memberHoldingValue)}" else "Current Value: ₹${String.format(Locale.US, "%.2f", memberHoldingValue)}",
                        fontSize = 11.sp,
                        color = Color.DarkGray
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(25, 50, 75, 100).forEach { pct ->
                            SuggestionChip(
                                onClick = {
                                    val u = (memberAvailableUnits * pct) / 100.0
                                    unitsText = String.format(Locale.US, "%.4f", u)
                                    val pr = selectedAsset?.livePrice ?: 0.0
                                    amountText = String.format(Locale.US, "%.2f", u * pr)
                                },
                                label = { Text(if (pct == 100) "100% (सभी)" else "$pct%", fontSize = 10.sp) }
                            )
                        }
                    }
                }
            }
        }

        // Preset Amounts for BUY
        if (txnType == "BUY") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("500", "1000", "2000", "5000").forEach { pAmt ->
                    SuggestionChip(
                        onClick = {
                            amountText = pAmt
                            val price = selectedAsset?.livePrice ?: 0.0
                            if (price > 0.0) {
                                unitsText = String.format(Locale.US, "%.4f", (pAmt.toDoubleOrNull() ?: 0.0) / price)
                            }
                        },
                        label = { Text("₹$pAmt", fontSize = 11.sp) }
                    )
                }
            }
        }

        OutlinedTextField(
            value = amountText,
            onValueChange = {
                amountText = it
                val amt = it.toDoubleOrNull() ?: 0.0
                val price = selectedAsset?.livePrice ?: 0.0
                if (price > 0.0 && amt > 0.0) {
                    unitsText = String.format(Locale.US, "%.4f", amt / price)
                }
            },
            label = { Text(if (txnType == "SELL") (if (isHindi) "रिडीम / बिक्री राशि (₹) *" else "Redemption Amount (₹) *") else (if (isHindi) "SIP निवेश राशि (Amount ₹) *" else "SIP Investment Amount (₹) *")) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        )

        OutlinedTextField(
            value = unitsText,
            onValueChange = {
                unitsText = it
                val u = it.toDoubleOrNull() ?: 0.0
                val price = selectedAsset?.livePrice ?: 0.0
                if (price > 0.0 && u > 0.0) {
                    amountText = String.format(Locale.US, "%.2f", u * price)
                }
            },
            label = { Text(if (isHindi) "इकाइयां (Units / Qty) *" else "Units / Quantity *") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        )

        OutlinedTextField(
            value = dateText,
            onValueChange = { dateText = it },
            label = { Text(if (isHindi) "तारीख (DD-MM-YYYY) *" else "Date (DD-MM-YYYY) *") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        )

        OutlinedTextField(
            value = remarksText,
            onValueChange = { remarksText = it },
            label = { Text(if (isHindi) "विवरण (Remarks / Note)" else "Remarks / Note") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        )

        Button(
            onClick = {
                val amt = amountText.toDoubleOrNull() ?: 0.0
                val unt = unitsText.toDoubleOrNull() ?: 0.0

                if (selectedMemberId.isBlank()) {
                    errorMessage = if (isHindi) "कृपया सदस्य चुनें!" else "Please select a member!"
                    return@Button
                }

                val finalAssetId = if (selectedAssetId.isNotBlank()) selectedAssetId else assets.firstOrNull()?.assetId ?: "AST_GOLD"
                if (amt <= 0.0 && unt <= 0.0) {
                    errorMessage = if (isHindi) "कृपया वैध राशि या यूनिट्स दर्ज करें!" else "Please enter a valid amount or units!"
                    return@Button
                }

                if (txnType == "SELL" && unt > (memberAvailableUnits + 0.0001)) {
                    errorMessage = if (isHindi) "❌ सदस्य के पास केवल ${String.format(Locale.US, "%.4f", memberAvailableUnits)} यूनिट्स उपलब्ध हैं!" else "❌ Insufficient units! Available: ${String.format(Locale.US, "%.4f", memberAvailableUnits)}"
                    return@Button
                }

                val price = selectedAsset?.livePrice ?: 7250.0
                val finalUnits = if (unt > 0) unt else (amt / price)
                val finalAmt = if (amt > 0) amt else (finalUnits * price)

                errorMessage = null
                onSave(selectedMemberId, finalAssetId, finalAmt, finalUnits, dateText, remarksText, txnType)
                if (txnType == "SELL") {
                    successMessage = if (isHindi) "✅ सदस्य $selectedMemberId के लिए ${String.format(Locale.US, "%.4f", finalUnits)} यूनिट्स (₹${String.format(Locale.US, "%.2f", finalAmt)}) की SIP बिक्री दर्ज हुई!" else "✅ SIP Sale of ${String.format(Locale.US, "%.4f", finalUnits)} units recorded successfully!"
                } else {
                    successMessage = if (isHindi) "✅ सदस्य $selectedMemberId के लिए ₹$finalAmt की SIP सफलतापूर्वक दर्ज की गई व क्लाउड सिंक शुरू हुआ!" else "✅ SIP of ₹$finalAmt recorded successfully for member $selectedMemberId and synced!"
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("submit_sip_entry_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = if (txnType == "SELL") Color(0xFFD32F2F) else EmeraldPaid)
        ) {
            Icon(if (txnType == "SELL") Icons.Default.TrendingDown else Icons.Default.TrendingUp, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (txnType == "SELL") (if (isHindi) "📉 SIP बिक्री दर्ज करें (Sell Units & Sync)" else "Sell SIP Units & Sync")
                       else (if (isHindi) "SIP एंट्री सेव करें व सिंक करें (Save & Sync)" else "Save SIP Entry & Sync"),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun SingleMemberBulkSipForm(
    members: List<MemberEntity>,
    assets: List<AssetEntity>,
    isHindi: Boolean,
    onSaveBulk: (List<SipTransactionEntity>) -> Unit
) {
    var memberSearchQuery by remember { mutableStateOf("") }
    var selectedMemberId by remember { mutableStateOf(members.firstOrNull()?.memberId ?: "") }
    var selectedAssetId by remember { mutableStateOf(assets.firstOrNull()?.assetId ?: "") }
    var remarksText by remember { mutableStateOf("Advance Monthly SIP Schedule") }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    
    LaunchedEffect(members) {
        if ((selectedMemberId.isBlank() || members.none { it.memberId == selectedMemberId }) && members.isNotEmpty()) {
            selectedMemberId = members.first().memberId
        }
    }
    LaunchedEffect(assets) {
        if ((selectedAssetId.isBlank() || assets.none { it.assetId == selectedAssetId }) && assets.isNotEmpty()) {
            selectedAssetId = assets.first().assetId
        }
    }

    val filteredMembers = remember(members, memberSearchQuery) {
        if (memberSearchQuery.isBlank()) members.take(6)
        else members.filter {
            it.name.contains(memberSearchQuery, ignoreCase = true) ||
                    it.memberId.contains(memberSearchQuery, ignoreCase = true)
        }.take(8)
    }

    val selectedAsset = assets.find { it.assetId == selectedAssetId }
    val selectedMember = members.find { it.memberId == selectedMemberId }
    
    data class BulkSipRowState(
        val id: String = java.util.UUID.randomUUID().toString(),
        val date: String,
        val amount: String,
        val price: String,
        val units: String
    )
    
    val todayStr = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
    var dynamicRows by remember { 
        mutableStateOf(
            listOf(BulkSipRowState(date = todayStr, amount = "500", price = "", units = ""))
        ) 
    }
    
    // Update default price when asset changes, but only if price is empty
    LaunchedEffect(selectedAsset) {
        if (selectedAsset != null) {
            val pStr = selectedAsset.livePrice.toString()
            dynamicRows = dynamicRows.map {
                if (it.price.isBlank()) {
                    val amt = it.amount.toDoubleOrNull() ?: 0.0
                    val u = if (selectedAsset.livePrice > 0) String.format(Locale.US, "%.4f", amt / selectedAsset.livePrice) else ""
                    it.copy(price = pStr, units = u)
                } else it
            }
        }
    }

    val totalInvestment = dynamicRows.sumOf { it.amount.toDoubleOrNull() ?: 0.0 }
    val totalUnits = dynamicRows.sumOf { it.units.toDoubleOrNull() ?: 0.0 }
    val monthsCount = dynamicRows.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            color = NavyPrimary.copy(alpha = 0.08f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, NavyPrimary.copy(alpha = 0.2f))
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("🚀", fontSize = 24.sp)
                Column {
                    Text(
                        text = if (isHindi) "डायनैमिक बल्क SIP (अनलिमिटेड किश्तें)" else "Dynamic Bulk SIP (Unlimited Entries)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = NavyPrimary
                    )
                    Text(
                        text = if (isHindi) "एक ही सदस्य के लिए अलग-अलग तारीख, राशि और भाव पर अनलिमिटेड किश्तें जोड़ें।"
                               else "Add unlimited installments for a member with varying dates, amounts, and prices.",
                        fontSize = 11.sp,
                        color = Color.DarkGray
                    )
                }
            }
        }

        if (successMessage != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = EmeraldPaid.copy(alpha = 0.15f)),
                border = BorderStroke(1.dp, EmeraldPaid),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldPaid)
                    Text(successMessage!!, color = EmeraldPaid, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }

        if (errorMessage != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Text(errorMessage!!, color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 13.sp)
                }
            }
        }

        // 1. Select Member
        Text(
            text = if (isHindi) "1. सदस्य चुनें (Select Member) *" else "1. Select Member *",
            fontWeight = FontWeight.Bold,
            color = NavyPrimary,
            fontSize = 13.sp
        )

        OutlinedTextField(
            value = memberSearchQuery,
            onValueChange = { memberSearchQuery = it },
            placeholder = { Text(if (isHindi) "सदस्य का नाम या ID खोजें..." else "Search member name or ID...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        )

        if (filteredMembers.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                filteredMembers.forEach { m ->
                    val isSel = selectedMemberId == m.memberId
                    FilterChip(
                        selected = isSel,
                        onClick = {
                            selectedMemberId = m.memberId
                            successMessage = null
                            errorMessage = null
                        },
                        label = { Text("${m.name} (${m.memberId})", fontSize = 11.sp) }
                    )
                }
            }
        }

        if (selectedMember != null) {
            Surface(
                color = NavyPrimary.copy(alpha = 0.08f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, NavyPrimary.copy(alpha = 0.2f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("👤", fontSize = 16.sp)
                        Column {
                            Text(selectedMember.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NavyPrimary)
                            Text("ID: ${selectedMember.memberId} • Mobile: ${selectedMember.mobile}", fontSize = 11.sp, color = Color.Gray)
                        }
                    }
                    Surface(
                        color = EmeraldPaid.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (isHindi) "चयनित" else "Selected",
                            color = EmeraldPaid,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        HorizontalDivider()

        // 2. Select Asset
        Text(
            text = if (isHindi) "2. एसेट चुनें (Select Asset) *" else "2. Select Asset *",
            fontWeight = FontWeight.Bold,
            color = NavyPrimary,
            fontSize = 13.sp
        )

        if (assets.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                assets.forEach { ast ->
                    val isSel = selectedAssetId == ast.assetId
                    FilterChip(
                        selected = isSel,
                        onClick = { selectedAssetId = ast.assetId },
                        label = {
                            Column {
                                Text(ast.assetName, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text("₹${ast.livePrice}", fontSize = 10.sp, color = EmeraldPaid)
                            }
                        }
                    )
                }
            }
        }

        HorizontalDivider()

        // 3. Dynamic SIP Rows
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isHindi) "3. किश्तें (SIP Installments) *" else "3. SIP Installments *",
                fontWeight = FontWeight.Bold,
                color = NavyPrimary,
                fontSize = 13.sp
            )
            TextButton(onClick = {
                // Auto-increment month for the new row based on the last row
                val lastDate = dynamicRows.lastOrNull()?.date ?: todayStr
                val sdf = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
                val nextDateStr = try {
                    val d = sdf.parse(lastDate)
                    val cal = Calendar.getInstance().apply { time = d ?: Date() }
                    cal.add(Calendar.MONTH, 1)
                    sdf.format(cal.time)
                } catch (e: Exception) { todayStr }
                
                dynamicRows = dynamicRows + BulkSipRowState(
                    date = nextDateStr,
                    amount = dynamicRows.lastOrNull()?.amount ?: "500",
                    price = selectedAsset?.livePrice?.toString() ?: "",
                    units = ""
                )
            }) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isHindi) "नई लाइन जोड़ें" else "Add Row", fontWeight = FontWeight.Bold)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            dynamicRows.forEachIndexed { index, row ->
                Card(
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(text = "Entry #${index + 1}", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = NavyPrimary)
                            if (dynamicRows.size > 1) {
                                IconButton(
                                    onClick = { dynamicRows = dynamicRows.filter { it.id != row.id } },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Remove", tint = Color.Red, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Date
                            OutlinedTextField(
                                value = row.date,
                                onValueChange = { newD -> dynamicRows = dynamicRows.map { if (it.id == row.id) it.copy(date = newD) else it } },
                                label = { Text("Date", fontSize = 10.sp) },
                                modifier = Modifier.weight(1.2f),
                                singleLine = true,
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp)
                            )
                            // Amount
                            OutlinedTextField(
                                value = row.amount,
                                onValueChange = { newAmt ->
                                    val amt = newAmt.toDoubleOrNull() ?: 0.0
                                    val p = row.price.toDoubleOrNull() ?: 0.0
                                    val u = if (p > 0) String.format(Locale.US, "%.4f", amt / p) else row.units
                                    dynamicRows = dynamicRows.map { if (it.id == row.id) it.copy(amount = newAmt, units = u) else it }
                                },
                                label = { Text("Amt(₹)", fontSize = 10.sp) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Price
                            OutlinedTextField(
                                value = row.price,
                                onValueChange = { newPrice ->
                                    val amt = row.amount.toDoubleOrNull() ?: 0.0
                                    val p = newPrice.toDoubleOrNull() ?: 0.0
                                    val u = if (p > 0) String.format(Locale.US, "%.4f", amt / p) else row.units
                                    dynamicRows = dynamicRows.map { if (it.id == row.id) it.copy(price = newPrice, units = u) else it }
                                },
                                label = { Text("Price", fontSize = 10.sp) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp)
                            )
                            // Units
                            OutlinedTextField(
                                value = row.units,
                                onValueChange = { newU -> dynamicRows = dynamicRows.map { if (it.id == row.id) it.copy(units = newU) else it } },
                                label = { Text("Units", fontSize = 10.sp) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = EmeraldPaid, fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }

        // 4. Remarks
        OutlinedTextField(
            value = remarksText,
            onValueChange = { remarksText = it },
            label = { Text(if (isHindi) "विवरण (Remarks)" else "Remarks") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        )

        // Calculation Summary Card
        Card(
            colors = CardDefaults.cardColors(containerColor = GoldLight.copy(alpha = 0.2f)),
            border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (isHindi) "📊 बल्क SIP सारांश (Bulk Summary):" else "📊 Bulk SIP Summary:",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = NavyPrimary
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (isHindi) "कुल किस्तें (Entries):" else "Total Entries:", fontSize = 12.sp, color = Color.DarkGray)
                    Text("$monthsCount", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = NavyPrimary)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (isHindi) "कुल निवेश राशि:" else "Total Investment:", fontSize = 12.sp, color = Color.DarkGray)
                    Text("₹${String.format(Locale.US, "%.2f", totalInvestment)}", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = NavyPrimary)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (isHindi) "अनुमानित कुल यूनिट्स:" else "Total Units:", fontSize = 12.sp, color = Color.DarkGray)
                    Text(String.format(Locale.US, "%.4f Units", totalUnits), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = EmeraldPaid)
                }
            }
        }

        Button(
            onClick = {
                if (selectedMemberId.isBlank()) {
                    errorMessage = if (isHindi) "कृपया सदस्य चुनें!" else "Please select a member!"
                    return@Button
                }
                if (selectedAssetId.isBlank()) {
                    errorMessage = if (isHindi) "कृपया एसेट चुनें!" else "Please select an asset!"
                    return@Button
                }
                if (dynamicRows.isEmpty()) {
                    errorMessage = if (isHindi) "कम से कम 1 किश्त (Entry) जोड़ें!" else "Please add at least 1 entry!"
                    return@Button
                }
                
                val invalidRow = dynamicRows.find { it.amount.toDoubleOrNull() == null || it.price.toDoubleOrNull() == null || it.units.toDoubleOrNull() == null }
                if (invalidRow != null) {
                    errorMessage = if (isHindi) "कृपया सभी राशियों, भाव और यूनिट्स को सही-सही भरें!" else "Please enter valid numeric values for all fields!"
                    return@Button
                }

                errorMessage = null
                
                val list = dynamicRows.mapIndexed { index, row ->
                    SipTransactionEntity(
                        transactionId = "SIP_${System.currentTimeMillis() % 1000000}_R${index + 1}",
                        memberId = selectedMemberId,
                        assetId = selectedAssetId,
                        type = "BUY",
                        amount = row.amount.toDoubleOrNull() ?: 0.0,
                        units = row.units.toDoubleOrNull() ?: 0.0,
                        date = row.date,
                        remarks = "$remarksText (Entry ${index + 1})"
                    )
                }
                
                onSaveBulk(list)
                
                val astName = selectedAsset?.assetName ?: selectedAssetId
                successMessage = if (isHindi) 
                    "✅ सेव हो गया: [$astName] - कुल $monthsCount किश्तें | कुल निवेश: ₹${String.format(Locale.US, "%.2f", totalInvestment)} | कुल यूनिट्स: ${String.format(Locale.US, "%.4f", totalUnits)}" 
                else 
                    "✅ Saved: [$astName] - $monthsCount Entries | Total Inv: ₹${String.format(Locale.US, "%.2f", totalInvestment)} | Total Units: ${String.format(Locale.US, "%.4f", totalUnits)}"
                
                // Clear rows for next entry
                dynamicRows = listOf(BulkSipRowState(date = todayStr, amount = "500", price = selectedAsset?.livePrice?.toString() ?: "", units = ""))
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("submit_bulk_sip_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid)
        ) {
            Icon(Icons.Default.RocketLaunch, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isHindi) "🚀 सेव करें व सिंक करें ($monthsCount किश्तें)" else "🚀 Save & Sync ($monthsCount Entries)",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun MemberSipRecordsTab(
    viewModel: QuantumViewModel,
    members: List<MemberEntity>,
    assets: List<AssetEntity>,
    isHindi: Boolean
) {
    val allTransactions by viewModel.allSipTransactions.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val syncMessage by viewModel.syncMessage.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var selectedAssetFilter by remember { mutableStateOf<String?>(null) }
    var editingTxn by remember { mutableStateOf<SipTransactionEntity?>(null) }
    var deletingTxn by remember { mutableStateOf<SipTransactionEntity?>(null) }

    val filteredTxns = remember(allTransactions, searchQuery, selectedAssetFilter) {
        allTransactions.filter { txn ->
            val matchQuery = searchQuery.isBlank() ||
                    txn.memberId.contains(searchQuery, ignoreCase = true) ||
                    txn.remarks?.contains(searchQuery, ignoreCase = true) == true ||
                    txn.assetId.contains(searchQuery, ignoreCase = true) ||
                    members.find { it.memberId == txn.memberId }?.name?.contains(searchQuery, ignoreCase = true) == true

            val matchAsset = selectedAssetFilter == null || txn.assetId == selectedAssetFilter
            matchQuery && matchAsset
        }
    }

    val totalInvested = remember(allTransactions) { allTransactions.sumOf { it.amount } }
    val totalUnits = remember(allTransactions) { allTransactions.sumOf { it.units } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Summary & Sync Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = NavyPrimary),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (isHindi) "कुल SIP निवेश रिकॉर्ड्स" else "Total Member SIP Records",
                            color = GoldLight,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "₹${String.format(Locale.US, "%,.2f", totalInvested)}",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${allTransactions.size} ${if (isHindi) "लेनदेन" else "transactions"} • ${String.format(Locale.US, "%.4f", totalUnits)} ${if (isHindi) "यूनिट्स" else "units"}",
                            color = Color.LightGray,
                            fontSize = 11.sp
                        )
                    }

                    FilledTonalButton(
                        onClick = { viewModel.syncAllTwoWay() },
                        enabled = !isSyncing,
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = EmeraldPaid, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isHindi) "गूगल शीट सिंक" else "Sheet Sync", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (!syncMessage.isNullOrBlank()) {
                    Text(
                        text = syncMessage!!,
                        color = GoldLight,
                        fontSize = 11.sp,
                        maxLines = 2
                    )
                }
            }
        }

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(if (isHindi) "सदस्य ID, नाम या विवरण से खोजें..." else "Search member ID, name or remarks...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        )

        // Asset filter chips
        if (assets.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedAssetFilter == null,
                    onClick = { selectedAssetFilter = null },
                    label = { Text(if (isHindi) "सभी" else "All", fontSize = 11.sp) }
                )
                assets.forEach { ast ->
                    FilterChip(
                        selected = selectedAssetFilter == ast.assetId,
                        onClick = { selectedAssetFilter = if (selectedAssetFilter == ast.assetId) null else ast.assetId },
                        label = { Text(ast.assetName, fontSize = 11.sp) }
                    )
                }
            }
        }

        // Records List
        if (filteredTxns.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("📋", fontSize = 28.sp)
                    Text(
                        text = if (isHindi) "कोई SIP रिकॉर्ड नहीं मिला।" else "No SIP records found.",
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary,
                        fontSize = 14.sp
                    )
                    Text(
                        text = if (isHindi) "'नई SIP एंट्री' टैब से सदस्यों के लिए SIP दर्ज करें।" else "Use 'New SIP' tab to add member SIP entries.",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredTxns, key = { it.transactionId }) { txn ->
                    val member = members.find { it.memberId == txn.memberId }
                    val asset = assets.find { it.assetId == txn.assetId }
                    val isGold = txn.assetId.contains("GOLD", true)
                    val isSilver = txn.assetId.contains("SILVER", true)

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        color = if (isGold) GoldAccent.copy(alpha = 0.2f) else if (isSilver) Color(0xFFE0E0E0) else EmeraldPaid.copy(alpha = 0.15f),
                                        shape = CircleShape,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(if (isGold) "👑" else if (isSilver) "🪙" else "📊", fontSize = 16.sp)
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = member?.name ?: txn.memberId,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = NavyPrimary
                                        )
                                        Text(
                                            text = "ID: ${txn.memberId} • ${asset?.assetName ?: txn.assetId}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "₹${String.format(Locale.US, "%,.2f", txn.amount)}",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp,
                                        color = EmeraldPaid
                                    )
                                    Text(
                                        text = "${String.format(Locale.US, "%.4f", txn.units)} Units",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NavyLight
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "📅 ${txn.date} • ${txn.type}${if (!txn.remarks.isNullOrBlank()) " • ${txn.remarks}" else ""}",
                                    fontSize = 10.sp,
                                    color = Color.Gray,
                                    modifier = Modifier.weight(1f)
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(
                                        onClick = { editingTxn = txn },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit", tint = NavyPrimary, modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = { deletingTxn = txn },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF5252), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Edit Transaction Dialog
    if (editingTxn != null) {
        EditSipTransactionDialog(
            transaction = editingTxn!!,
            assets = assets,
            isHindi = isHindi,
            onDismiss = { editingTxn = null },
            onSave = { updated ->
                viewModel.updateSipTransaction(updated)
                editingTxn = null
            }
        )
    }

    // Delete Confirmation Dialog
    if (deletingTxn != null) {
        AlertDialog(
            onDismissRequest = { deletingTxn = null },
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = Color(0xFFFF5252), modifier = Modifier.size(36.dp)) },
            title = { Text(if (isHindi) "SIP रिकॉर्ड हटाएं?" else "Delete SIP Record?") },
            text = {
                Text(
                    if (isHindi) "क्या आप वाकई सदस्य '${deletingTxn!!.memberId}' के ₹${deletingTxn!!.amount} के इस SIP लेनदेन को हटाना चाहते हैं?"
                    else "Are you sure you want to delete this SIP record of ₹${deletingTxn!!.amount} for member '${deletingTxn!!.memberId}'?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteSipTransaction(deletingTxn!!.transactionId)
                        deletingTxn = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5252))
                ) {
                    Text(if (isHindi) "हटाएं" else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingTxn = null }) {
                    Text(if (isHindi) "रद्द करें" else "Cancel")
                }
            }
        )
    }
}

@Composable
fun EditSipTransactionDialog(
    transaction: SipTransactionEntity,
    assets: List<AssetEntity>,
    isHindi: Boolean,
    onDismiss: () -> Unit,
    onSave: (SipTransactionEntity) -> Unit
) {
    var amountText by remember { mutableStateOf(transaction.amount.toString()) }
    var unitsText by remember { mutableStateOf(transaction.units.toString()) }
    var selectedAssetId by remember { mutableStateOf(transaction.assetId) }
    var dateText by remember { mutableStateOf(transaction.date) }
    var remarksText by remember { mutableStateOf(transaction.remarks ?: "") }

    val selectedAsset = assets.find { it.assetId == selectedAssetId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("✏️", fontSize = 20.sp)
                Text(if (isHindi) "SIP रिकॉर्ड एडिट करें" else "Edit SIP Record", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Member ID: ${transaction.memberId}", fontWeight = FontWeight.Bold, color = NavyPrimary)

                // Asset Selector
                Text(if (isHindi) "एसेट चुनें:" else "Select Asset:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    assets.forEach { ast ->
                        FilterChip(
                            selected = selectedAssetId == ast.assetId,
                            onClick = {
                                selectedAssetId = ast.assetId
                                val amt = amountText.toDoubleOrNull() ?: 0.0
                                if (ast.livePrice > 0.0 && amt > 0.0) {
                                    unitsText = String.format(Locale.US, "%.4f", amt / ast.livePrice)
                                }
                            },
                            label = { Text(ast.assetName.split(" ").first(), fontSize = 10.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        val amt = it.toDoubleOrNull() ?: 0.0
                        val price = selectedAsset?.livePrice ?: 0.0
                        if (price > 0.0 && amt > 0.0) {
                            unitsText = String.format(Locale.US, "%.4f", amt / price)
                        }
                    },
                    label = { Text(if (isHindi) "राशि (Amount ₹)" else "Amount (₹)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                OutlinedTextField(
                    value = unitsText,
                    onValueChange = { unitsText = it },
                    label = { Text(if (isHindi) "इकाइयां (Units)" else "Units") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text(if (isHindi) "तारीख (DD-MM-YYYY)" else "Date") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                OutlinedTextField(
                    value = remarksText,
                    onValueChange = { remarksText = it },
                    label = { Text(if (isHindi) "विवरण (Remarks)" else "Remarks") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: transaction.amount
                    val unt = unitsText.toDoubleOrNull() ?: transaction.units
                    onSave(
                        transaction.copy(
                            assetId = selectedAssetId,
                            amount = amt,
                            units = unt,
                            date = dateText,
                            remarks = remarksText
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid)
            ) {
                Text(if (isHindi) "सेव करें" else "Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isHindi) "रद्द करें" else "Cancel")
            }
        }
    )
}

@Composable
fun AddDividendForm(
    members: List<MemberEntity>,
    assets: List<AssetEntity>,
    isHindi: Boolean,
    onDisburseCashDividend: (memberId: String, amount: Double, remarks: String, txnRef: String) -> Unit,
    onAddReinvestDividend: (memberId: String, assetId: String, amount: Double, units: Double, remarks: String) -> Unit
) {
    var dividendMode by remember { mutableIntStateOf(0) } // 0 = Cash/Direct Payout, 1 = Reinvest Units
    var memberSearchQuery by remember { mutableStateOf("") }
    var selectedMemberId by remember { mutableStateOf(members.firstOrNull()?.memberId ?: "QI1001") }
    var selectedAssetId by remember { mutableStateOf(assets.firstOrNull()?.assetId ?: "") }
    var dividendAmountText by remember { mutableStateOf("150") }
    var unitsText by remember { mutableStateOf("") }
    var remarksText by remember { mutableStateOf("Quarterly Profit Dividend Distribution") }
    var txnRef by remember { mutableStateOf("DIV_${System.currentTimeMillis() % 100000}") }
    var successMessage by remember { mutableStateOf<String?>(null) }

    val filteredMembers = remember(members, memberSearchQuery) {
        if (memberSearchQuery.isBlank()) members.take(4)
        else members.filter {
            it.name.contains(memberSearchQuery, ignoreCase = true) ||
                    it.memberId.contains(memberSearchQuery, ignoreCase = true)
        }.take(4)
    }

    val selectedAsset = assets.find { it.assetId == selectedAssetId }

    LaunchedEffect(dividendAmountText, selectedAssetId, dividendMode) {
        if (dividendMode == 1) {
            val amt = dividendAmountText.toDoubleOrNull() ?: 0.0
            val price = selectedAsset?.livePrice ?: 0.0
            if (price > 0.0 && amt > 0.0) {
                unitsText = String.format(Locale.US, "%.4f", amt / price)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (successMessage != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = GoldAccent.copy(alpha = 0.2f)),
                border = BorderStroke(1.dp, GoldAccent),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = Color(0xFFD4AF37))
                    Text(successMessage!!, color = NavyPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }

        // Dividend Payout Mode Switcher
        Text(
            text = if (isHindi) "डिविडेंड का प्रकार (Dividend Distribution Mode)" else "Dividend Distribution Mode",
            fontWeight = FontWeight.Bold,
            color = NavyPrimary,
            fontSize = 13.sp
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = dividendMode == 0,
                onClick = { dividendMode = 0 },
                label = { Text(if (isHindi) "💵 कैश / बैंक पेआउट" else "💵 Cash / Bank Payout", fontSize = 11.sp) },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = dividendMode == 1,
                onClick = { dividendMode = 1 },
                label = { Text(if (isHindi) "🪙 एसेट में री-इन्वेस्ट" else "🪙 Reinvest in Asset", fontSize = 11.sp) },
                modifier = Modifier.weight(1f)
            )
        }

        HorizontalDivider()

        // 1. Select Member
        Text(
            text = if (isHindi) "सदस्य चुनें (Select Member) *" else "Select Member *",
            fontWeight = FontWeight.Bold,
            color = NavyPrimary,
            fontSize = 13.sp
        )

        OutlinedTextField(
            value = memberSearchQuery,
            onValueChange = { memberSearchQuery = it },
            placeholder = { Text(if (isHindi) "नाम या ID खोजें..." else "Search name or ID...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            filteredMembers.forEach { m ->
                val isSel = selectedMemberId == m.memberId
                FilterChip(
                    selected = isSel,
                    onClick = { selectedMemberId = m.memberId },
                    label = { Text("${m.name.take(10)} (${m.memberId})", fontSize = 11.sp) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (dividendMode == 1) {
            HorizontalDivider()
            Text(
                text = if (isHindi) "री-इन्वेस्ट एसेट चुनें (Select Reinvest Asset) *" else "Select Reinvest Asset *",
                fontWeight = FontWeight.Bold,
                color = NavyPrimary,
                fontSize = 13.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                assets.forEach { ast ->
                    val isSel = selectedAssetId == ast.assetId
                    FilterChip(
                        selected = isSel,
                        onClick = { selectedAssetId = ast.assetId },
                        label = { Text("${ast.assetName} (₹${ast.livePrice})", fontSize = 11.sp) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        OutlinedTextField(
            value = dividendAmountText,
            onValueChange = { dividendAmountText = it },
            label = { Text(if (isHindi) "डिविडेंड राशि (Dividend Amount ₹) *" else "Dividend Amount (₹) *") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        )

        if (dividendMode == 1) {
            OutlinedTextField(
                value = unitsText,
                onValueChange = { unitsText = it },
                label = { Text(if (isHindi) "क्रेडिट की जाने वाली यूनिट्स (Units) *" else "Credit Units (Calculated) *") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            )
        } else {
            OutlinedTextField(
                value = txnRef,
                onValueChange = { txnRef = it },
                label = { Text(if (isHindi) "ट्रांजैक्शन / रसीद ID *" else "Transaction / Reference ID *") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            )
        }

        OutlinedTextField(
            value = remarksText,
            onValueChange = { remarksText = it },
            label = { Text(if (isHindi) "डिविडेंड विवरण / महीना (Remarks)" else "Dividend Remarks / Month Note") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        )

        Button(
            onClick = {
                val amt = dividendAmountText.toDoubleOrNull() ?: 0.0
                if (selectedMemberId.isBlank() || amt <= 0.0) return@Button

                if (dividendMode == 0) {
                    onDisburseCashDividend(selectedMemberId, amt, "Dividend: $remarksText", txnRef)
                    successMessage = if (isHindi) "✅ ₹$amt का कैश डिविडेंड सदस्य $selectedMemberId को ट्रांसफर दर्ज किया गया!" else "✅ Cash dividend of ₹$amt recorded for member $selectedMemberId!"
                } else {
                    val unt = unitsText.toDoubleOrNull() ?: 0.0
                    onAddReinvestDividend(selectedMemberId, selectedAssetId, amt, unt, "Dividend Reinvest: $remarksText")
                    successMessage = if (isHindi) "✅ ₹$amt ($unt यूनिट्स) का डिविडेंड री-इन्वेस्ट सदस्य $selectedMemberId के पोर्टफोलियो में जुड़ा!" else "✅ Dividend of ₹$amt ($unt units) reinvested into portfolio for member $selectedMemberId!"
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("submit_dividend_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = Color.Black)
        ) {
            Icon(Icons.Default.CardGiftcard, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isHindi) "डिविडेंड क्रेडिट करें (Credit Dividend)" else "Credit Dividend Payout",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

fun generateGoogleFinanceFormula(name: String, category: String, customTicker: String = ""): Pair<String, String> {
    val cleanTicker = customTicker.trim()
    if (cleanTicker.isNotBlank()) {
        val sym = if (cleanTicker.contains(":")) cleanTicker else "NSE:$cleanTicker"
        return Pair("=GOOGLEFINANCE(\"$sym\")", sym)
    }

    val lowerName = name.trim().lowercase(Locale.ROOT)
    val lowerCat = category.trim().lowercase(Locale.ROOT)

    val (ticker, formula) = when {
        lowerName.contains("gold") || lowerCat.contains("gold") || lowerName.contains("24k") ->
            "NSE:GOLDBEES" to "=GOOGLEFINANCE(\"NSE:GOLDBEES\")"
        lowerName.contains("silver") || lowerCat.contains("silver") || lowerName.contains("999") ->
            "NSE:SILVERBEES" to "=GOOGLEFINANCE(\"NSE:SILVERBEES\")"
        lowerName.contains("bank nifty") || lowerName.contains("nifty bank") ->
            "INDEXNSE:NIFTY_BANK" to "=GOOGLEFINANCE(\"INDEXNSE:NIFTY_BANK\")"
        lowerName.contains("nifty") || lowerCat.contains("index") ->
            "INDEXNSE:NIFTY_50" to "=GOOGLEFINANCE(\"INDEXNSE:NIFTY_50\")"
        lowerName.contains("sensex") ->
            "INDEXBOM:SENSEX" to "=GOOGLEFINANCE(\"INDEXBOM:SENSEX\")"
        lowerName.contains("reliance") ->
            "NSE:RELIANCE" to "=GOOGLEFINANCE(\"NSE:RELIANCE\")"
        lowerName.contains("tcs") || lowerName.contains("tata consultancy") ->
            "NSE:TCS" to "=GOOGLEFINANCE(\"NSE:TCS\")"
        lowerName.contains("hdfc") ->
            "NSE:HDFCBANK" to "=GOOGLEFINANCE(\"NSE:HDFCBANK\")"
        lowerName.contains("infosys") || lowerName.contains("infy") ->
            "NSE:INFY" to "=GOOGLEFINANCE(\"NSE:INFY\")"
        lowerName.contains("tata motors") ->
            "NSE:TATAMOTORS" to "=GOOGLEFINANCE(\"NSE:TATAMOTORS\")"
        lowerName.contains("itc") ->
            "NSE:ITC" to "=GOOGLEFINANCE(\"NSE:ITC\")"
        lowerName.contains("bitcoin") || lowerName.contains("btc") ->
            "CURRENCY:BTCINR" to "=GOOGLEFINANCE(\"CURRENCY:BTCINR\")"
        lowerName.contains("eth") || lowerName.contains("ethereum") ->
            "CURRENCY:ETHINR" to "=GOOGLEFINANCE(\"CURRENCY:ETHINR\")"
        lowerName.contains("apple") || lowerName.contains("aapl") ->
            "NASDAQ:AAPL" to "=GOOGLEFINANCE(\"NASDAQ:AAPL\")"
        lowerName.contains("google") || lowerName.contains("googl") || lowerName.contains("alphabet") ->
            "NASDAQ:GOOGL" to "=GOOGLEFINANCE(\"NASDAQ:GOOGL\")"
        lowerName.contains("microsoft") || lowerName.contains("msft") ->
            "NASDAQ:MSFT" to "=GOOGLEFINANCE(\"NASDAQ:MSFT\")"
        lowerName.contains("growth") || lowerName.contains("equity") || lowerName.contains("mutual") ->
            "NSE:NIFTYBEES" to "=GOOGLEFINANCE(\"NSE:NIFTYBEES\")"
        else -> {
            val sanitized = name.replace(Regex("[^a-zA-Z0-9]"), "").uppercase(Locale.ROOT)
            if (sanitized.isNotBlank()) {
                "NSE:$sanitized" to "=GOOGLEFINANCE(\"NSE:$sanitized\")"
            } else {
                "NSE:GOLDBEES" to "=GOOGLEFINANCE(\"NSE:GOLDBEES\")"
            }
        }
    }
    return Pair(formula, ticker)
}

@Composable
fun AssetManagementTab(
    viewModel: QuantumViewModel,
    isHindi: Boolean,
    onOpenInfo: () -> Unit
) {
    val assets by viewModel.allAssets.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var assetToEdit by remember { mutableStateOf<AssetEntity?>(null) }
    var assetToDelete by remember { mutableStateOf<AssetEntity?>(null) }
    var quickPriceAsset by remember { mutableStateOf<AssetEntity?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Action Card: Live Rates & Auto Refresh
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = NavyPrimary)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("⚡", fontSize = 16.sp)
                        Text(
                            text = if (isHindi) "लाइव मार्केट भाव (Live NAVs)" else "Live Market Prices",
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontSize = 14.sp
                        )
                    }
                    Text(
                        text = if (isHindi) "GOOGLEFINANCE ऑटो-लिंक्ड • सिंक या एडिट दबाएं" else "Auto GOOGLEFINANCE Linked • Refresh anytime",
                        fontSize = 11.sp,
                        color = Color.LightGray
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = onOpenInfo,
                        colors = IconButtonDefaults.iconButtonColors(contentColor = GoldLight)
                    ) {
                        Icon(Icons.Default.HelpOutline, contentDescription = "Help")
                    }

                    FilledTonalButton(
                        onClick = { viewModel.refreshLiveMarketRates() },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = EmeraldPaid,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isHindi) "रिफ्रेश" else "Sync", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Header with Add Asset Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${if (isHindi) "कुल सक्रिय एसेट्स" else "Active Assets"} (${assets.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = NavyPrimary
            )

            Button(
                onClick = { showAddDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = Color.Black),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isHindi) "+ नया एसेट जोड़ें" else "+ Add Asset", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (assets.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("🏛️", fontSize = 32.sp)
                    Text(
                        text = if (isHindi) "कोई एसेट उपलब्ध नहीं है।" else "No assets found.",
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary,
                        fontSize = 14.sp
                    )
                    Text(
                        text = if (isHindi) "नया एसेट जोड़ने के लिए ऊपर दिए गए '+ नया एसेट जोड़ें' बटन पर क्लिक करें।"
                               else "Click '+ Add Asset' above to add Gold, Silver or Index Funds.",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(assets) { asset ->
                    val isGold = asset.category.contains("Gold", true) || asset.assetName.contains("Gold", true)
                    val isSilver = asset.category.contains("Silver", true) || asset.assetName.contains("Silver", true)

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        border = BorderStroke(1.dp, if (isGold) GoldAccent.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            // Row 1: Icon, Name, Category & Price
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        color = if (isGold) GoldAccent.copy(alpha = 0.2f)
                                                else if (isSilver) Color(0xFFE0E0E0)
                                                else EmeraldPaid.copy(alpha = 0.15f),
                                        shape = CircleShape,
                                        modifier = Modifier.size(42.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = if (isGold) "👑" else if (isSilver) "🪙" else "📊",
                                                fontSize = 20.sp
                                            )
                                        }
                                    }

                                    Column {
                                        Text(
                                            text = asset.assetName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = NavyPrimary
                                        )
                                        Text(
                                            text = "${asset.category} • ${if (isHindi) "अपडेट" else "Updated"}: ${asset.lastUpdated}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "₹${String.format(Locale.US, "%,.2f", asset.livePrice)}",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 16.sp,
                                        color = EmeraldPaid
                                    )
                                    Text(
                                        text = if (isHindi) "लाइव यूनिट दर" else "Live NAV / Unit",
                                        fontSize = 10.sp,
                                        color = Color.Gray
                                    )
                                }
                            }

                            // Row 1.5: Auto GOOGLEFINANCE formula badge
                            val formula = if (asset.googleFinanceFormula.isNotBlank()) asset.googleFinanceFormula
                                          else generateGoogleFinanceFormula(asset.assetName, asset.category, asset.tickerSymbol).first
                            Surface(
                                color = EmeraldPaid.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(0.5.dp, EmeraldPaid.copy(alpha = 0.3f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("⚡", fontSize = 11.sp)
                                    Text(
                                        text = formula,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF1B5E20)
                                    )
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                            // Row 2: Action Buttons (Edit, Quick Rate Update, Delete)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    // Quick Price Update Chip
                                    AssistChip(
                                        onClick = { quickPriceAsset = asset },
                                        label = { Text(if (isHindi) "⚡ दर बदलें" else "⚡ Quick Price", fontSize = 11.sp) },
                                        leadingIcon = {
                                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp), tint = NavyPrimary)
                                        }
                                    )

                                    // Full Edit Button
                                    OutlinedButton(
                                        onClick = { assetToEdit = asset },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.height(32.dp)
                                    ) {
                                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (isHindi) "एडिट" else "Edit", fontSize = 11.sp)
                                    }
                                }

                                // Delete Asset Button
                                IconButton(
                                    onClick = { assetToDelete = asset },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete Asset",
                                        tint = Color(0xFFFF5252),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 1. Add Asset Dialog
    if (showAddDialog) {
        AddAssetDialog(
            isHindi = isHindi,
            onDismiss = { showAddDialog = false },
            onSave = { id, name, category, price, formula, ticker ->
                val newAsset = AssetEntity(
                    assetId = id,
                    assetName = name,
                    category = category,
                    livePrice = price,
                    lastUpdated = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date()),
                    googleFinanceFormula = formula,
                    tickerSymbol = ticker
                )
                viewModel.addAsset(newAsset)
                showAddDialog = false
            }
        )
    }

    // 2. Edit Asset Dialog
    if (assetToEdit != null) {
        EditAssetDialog(
            asset = assetToEdit!!,
            isHindi = isHindi,
            onDismiss = { assetToEdit = null },
            onSave = { updatedAsset ->
                viewModel.updateAsset(updatedAsset)
                assetToEdit = null
            }
        )
    }

    // 3. Quick Price Update Dialog
    if (quickPriceAsset != null) {
        QuickPriceDialog(
            asset = quickPriceAsset!!,
            isHindi = isHindi,
            onDismiss = { quickPriceAsset = null },
            onSave = { newPrice ->
                val today = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
                viewModel.updateAsset(quickPriceAsset!!.copy(livePrice = newPrice, lastUpdated = today))
                quickPriceAsset = null
            }
        )
    }

    // 4. Delete Confirmation Dialog
    if (assetToDelete != null) {
        AlertDialog(
            onDismissRequest = { assetToDelete = null },
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = Color(0xFFFF5252), modifier = Modifier.size(36.dp)) },
            title = { Text(if (isHindi) "एसेट हटाएं (Delete Asset)?" else "Delete Asset?") },
            text = {
                Text(
                    text = if (isHindi) "क्या आप वाकई '${assetToDelete!!.assetName}' एसेट को हटाना चाहते हैं? यह सभी पोर्टफोलियो लिंक्स से हट जाएगा।"
                           else "Are you sure you want to delete '${assetToDelete!!.assetName}'? This will remove it from the asset catalog."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteAsset(assetToDelete!!.assetId, assetToDelete!!.assetName)
                        assetToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5252))
                ) {
                    Text(if (isHindi) "हाँ, हटाएं" else "Yes, Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { assetToDelete = null }) {
                    Text(if (isHindi) "रद्द करें" else "Cancel")
                }
            }
        )
    }
}

@Composable
fun AddAssetDialog(
    isHindi: Boolean,
    onDismiss: () -> Unit,
    onSave: (assetId: String, name: String, category: String, price: Double, formula: String, ticker: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var customAssetId by remember { mutableStateOf("") }
    var isManualAssetId by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf("Gold") }
    var priceText by remember { mutableStateOf("7250") }
    var customTicker by remember { mutableStateOf("") }
    var customFormula by remember { mutableStateOf("") }
    var isManualFormula by remember { mutableStateOf(false) }

    // Auto-generate Asset ID from name if not manually edited
    val autoAssetId = remember(name) {
        val sanitized = name.trim().uppercase().replace(Regex("[^A-Z0-9_]"), "_").trim('_')
        if (sanitized.isNotBlank()) "AST_${sanitized.take(24)}" else "AST_ASSET"
    }
    val effectiveAssetId = if (isManualAssetId && customAssetId.isNotBlank()) customAssetId else autoAssetId

    val presetTemplates = listOf(
        Triple("Digital Gold 24K", "Gold", "NSE:GOLDBEES"),
        Triple("Digital Silver 999", "Silver", "NSE:SILVERBEES"),
        Triple("Nifty 50 Index Fund", "Index Fund", "INDEXNSE:NIFTY_50"),
        Triple("BSE Sensex 30", "Index Fund", "INDEXBOM:SENSEX"),
        Triple("Reliance Industries", "Stock", "NSE:RELIANCE"),
        Triple("TCS (Tata Consultancy)", "Stock", "NSE:TCS"),
        Triple("Bitcoin Digital Asset", "Crypto", "CURRENCY:BTCINR")
    )

    // Auto-compute formula and ticker if not overridden manually
    val (autoFormula, autoTicker) = remember(name, category, customTicker) {
        generateGoogleFinanceFormula(name, category, customTicker)
    }

    val displayFormula = if (isManualFormula && customFormula.isNotBlank()) customFormula else autoFormula
    val displayTicker = if (customTicker.isNotBlank()) customTicker else autoTicker

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("✨", fontSize = 20.sp)
                Text(if (isHindi) "नया एसेट जोड़ें (Auto GOOGLEFINANCE)" else "Add Asset (Auto GOOGLEFINANCE)", fontWeight = FontWeight.Bold)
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
                    text = if (isHindi) "लोकप्रिय एसेट प्रीसेट चुनें (Quick Presets):" else "Quick Asset Presets:",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NavyPrimary
                )

                // Quick preset chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presetTemplates.forEach { (pName, pCat, pTick) ->
                        FilterChip(
                            selected = name == pName,
                            onClick = {
                                name = pName
                                isManualAssetId = false
                                category = pCat
                                customTicker = pTick
                                isManualFormula = false
                                if (pName.contains("Gold")) priceText = "7250"
                                else if (pName.contains("Silver")) priceText = "88.5"
                                else if (pName.contains("Nifty")) priceText = "248.0"
                                else if (pName.contains("Sensex")) priceText = "81500"
                                else if (pName.contains("Reliance")) priceText = "2950"
                                else if (pName.contains("TCS")) priceText = "4200"
                                else if (pName.contains("Bitcoin")) priceText = "5250000"
                            },
                            label = { Text(pName.split(" ").take(2).joinToString(" "), fontSize = 10.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { 
                        name = it
                        isManualAssetId = false
                        isManualFormula = false
                    },
                    label = { Text(if (isHindi) "एसेट का नाम *" else "Asset Name *") },
                    placeholder = { Text("e.g. Sovereign 24K Gold, Tata Motors") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )

                // Asset ID field (Auto derived from name, editable)
                OutlinedTextField(
                    value = effectiveAssetId,
                    onValueChange = {
                        customAssetId = it
                        isManualAssetId = true
                    },
                    label = { Text(if (isHindi) "एसेट ID (नाम से स्वचालित) *" else "Asset ID (Derived from Name) *") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    supportingText = {
                        Text(
                            text = if (isHindi) "यह ID गूगल शीट और डेटाबेस में नाम के अनुसार सुरक्षित रहेगी।" else "This ID links to Google Sheet and database based on asset name.",
                            fontSize = 10.sp,
                            color = Color.Gray
                        )
                    }
                )

                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text(if (isHindi) "श्रेणी (Category)" else "Category") },
                    placeholder = { Text("Gold, Silver, Index Fund, Stock") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )

                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text(if (isHindi) "शुरुआती लाइव दर (Initial NAV ₹) *" else "Initial Live NAV (₹) *") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )

                // Auto GOOGLEFINANCE Box
                Surface(
                    color = EmeraldPaid.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, EmeraldPaid.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("⚡", fontSize = 13.sp)
                            Text(
                                text = if (isHindi) "ऑटो GOOGLEFINANCE फॉर्मूला:" else "Auto GOOGLEFINANCE Formula:",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = Color(0xFF1B5E20)
                            )
                        }
                        Text(
                            text = displayFormula,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = NavyPrimary
                        )
                        Text(
                            text = if (isHindi) "Google Sheets में यह फॉर्मूला स्वतः लागू होगा और मार्केट रेट लाइव सिंक रहेगा।"
                                   else "This formula auto-syncs live market NAV from Google Finance into your sheet.",
                            fontSize = 10.sp,
                            color = Color.DarkGray
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val p = priceText.toDoubleOrNull() ?: 0.0
                    val finalId = if (effectiveAssetId.isNotBlank()) effectiveAssetId else ("AST_" + name.trim().uppercase().replace(Regex("[^A-Z0-9_]"), "_").take(24))
                    if (name.isNotBlank() && p > 0.0) {
                        onSave(finalId, name, category, p, displayFormula, displayTicker)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid)
            ) {
                Text(if (isHindi) "एसेट जोड़ें" else "Add Asset")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isHindi) "रद्द करें" else "Cancel")
            }
        }
    )
}

@Composable
fun EditAssetDialog(
    asset: AssetEntity,
    isHindi: Boolean,
    onDismiss: () -> Unit,
    onSave: (AssetEntity) -> Unit
) {
    var name by remember { mutableStateOf(asset.assetName) }
    var category by remember { mutableStateOf(asset.category) }
    var priceText by remember { mutableStateOf(asset.livePrice.toString()) }
    var ticker by remember { mutableStateOf(asset.tickerSymbol) }
    var formula by remember { 
        mutableStateOf(
            if (asset.googleFinanceFormula.isNotBlank()) asset.googleFinanceFormula
            else generateGoogleFinanceFormula(asset.assetName, asset.category, asset.tickerSymbol).first
        ) 
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("✏️", fontSize = 20.sp)
                Text(if (isHindi) "एसेट व GOOGLEFINANCE एडिट" else "Edit Asset & Formula", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (isHindi) "एसेट का नाम" else "Asset Name") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )

                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text(if (isHindi) "श्रेणी (Category)" else "Category") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )

                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text(if (isHindi) "लाइव यूनिट दर (Live NAV ₹)" else "Live NAV Rate (₹)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )

                OutlinedTextField(
                    value = formula,
                    onValueChange = { formula = it },
                    label = { Text(if (isHindi) "GOOGLEFINANCE फॉर्मूला" else "GOOGLEFINANCE Formula") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = {
                            val auto = generateGoogleFinanceFormula(name, category, ticker)
                            formula = auto.first
                            ticker = auto.second
                        }
                    ) {
                        Text(if (isHindi) "🔄 ऑटो-जनरेट फॉर्मूला" else "🔄 Auto-Generate Formula", fontSize = 11.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val p = priceText.toDoubleOrNull() ?: asset.livePrice
                    val today = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
                    onSave(
                        asset.copy(
                            assetName = name.ifBlank { asset.assetName },
                            category = category.ifBlank { asset.category },
                            livePrice = p,
                            lastUpdated = today,
                            googleFinanceFormula = formula.ifBlank { asset.googleFinanceFormula },
                            tickerSymbol = ticker.ifBlank { asset.tickerSymbol }
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) {
                Text(if (isHindi) "अपडेट करें" else "Update Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isHindi) "रद्द करें" else "Cancel")
            }
        }
    )
}

@Composable
fun QuickPriceDialog(
    asset: AssetEntity,
    isHindi: Boolean,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    var priceText by remember { mutableStateOf(asset.livePrice.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("⚡", fontSize = 20.sp)
                Text(if (isHindi) "लाइव दर अपडेट करें" else "Update Live Rate", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${asset.assetName} (${asset.category})",
                    fontWeight = FontWeight.Bold,
                    color = NavyPrimary,
                    fontSize = 14.sp
                )
                Text(
                    text = if (isHindi) "यह नया भाव तुरंत सभी सदस्यों के SIP पोर्टफोलियो में लाइव लागू हो जाएगा।"
                           else "This updated price will reflect instantly across all member SIP portfolios.",
                    fontSize = 12.sp,
                    color = Color.Gray
                )

                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text(if (isHindi) "नया लाइव भाव (₹)" else "New Live Price (₹)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val curr = asset.livePrice
                    listOf(curr * 0.99, curr * 1.01, curr * 1.02).forEach { p ->
                        SuggestionChip(
                            onClick = { priceText = String.format(Locale.US, "%.2f", p) },
                            label = { Text("₹${String.format(Locale.US, "%.1f", p)}", fontSize = 10.sp) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val p = priceText.toDoubleOrNull()
                    if (p != null && p > 0.0) {
                        onSave(p)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid)
            ) {
                Text(if (isHindi) "लागू करें (Save Live Rate)" else "Apply Live Rate")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isHindi) "रद्द करें" else "Cancel")
            }
        }
    )
}

@Composable
fun LivePriceExplainerDialog(
    isHindi: Boolean,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.ShowChart, contentDescription = null, tint = EmeraldPaid, modifier = Modifier.size(36.dp)) },
        title = {
            Text(
                text = if (isHindi) "लाइव प्राइस कैसे काम करता है?" else "How Live Prices Work",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = EmeraldPaid.copy(alpha = 0.1f)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isHindi) "1. ⚡ एडमिन 1-क्लिक लाइव अपडेट" else "1. Direct Admin Live Rate Edit",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = NavyPrimary
                        )
                        Text(
                            text = if (isHindi) "एडमिन किसी भी समय किसी भी एसेट के कार्ड पर 'दर बदलें' या 'एडिट' दबाकर नया भाव (जैसे Gold ₹7,450/gm) डाल सकता है। यह तुरंत सभी मेंबर्स के फोन में लाइव अपडेट हो जाता है।"
                                   else "Admin can directly edit or update the live price on any asset card at any time. All members' portfolios recalculate instantly.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = GoldAccent.copy(alpha = 0.15f)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isHindi) "2. 🔄 ऑटो मार्केट रिफ्रेश (Auto NAV Sync)" else "2. Auto Market NAV Sync",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = NavyPrimary
                        )
                        Text(
                            text = if (isHindi) "ऊपर दिए गए 'रिफ्रेश' बटन से सभी एसेट्स के रेट्स रियल-टाइम मार्केट मूवमेंट के अनुसार स्वतः अपडेट हो जाते हैं।"
                                   else "Clicking the top Sync/Refresh button updates current standard NAVs automatically.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isHindi) "3. 📊 Google Sheets लाइव फॉर्मूला सिंक" else "3. Google Finance Sheet Link",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = NavyPrimary
                        )
                        Text(
                            text = if (isHindi) "अपनी Google Sheet में =GOOGLEFINANCE('GOLD') या कमोडिटी फॉर्मूला लगाकर भी सिंक किया जा सकता है। टू-वे सिंक से शीट का लाइव भाव स्वतः ऐप में आ जाता है।"
                                   else "Link your Google Sheet with standard financial formulas. Two-way sync pulls current prices straight into the app.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) {
                Text(if (isHindi) "समझ गया (Understood)" else "Got it")
            }
        }
    )
}
