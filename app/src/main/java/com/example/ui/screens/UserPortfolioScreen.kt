package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.AssetEntity
import com.example.data.db.SipTransactionEntity
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldLight
import com.example.ui.theme.NavyLight
import com.example.ui.theme.NavyPrimary
import com.example.ui.viewmodel.QuantumViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.pow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserPortfolioScreen(
    viewModel: QuantumViewModel,
    memberId: String,
    onBack: (() -> Unit)? = null
) {
    val assets by viewModel.allAssets.collectAsState()
    val allTxns by viewModel.repository.getSipTransactionsForMember(memberId).collectAsState(initial = emptyList())
    val language by viewModel.language.collectAsState()
    val isHindi = language == "hi"

    var selectedFilter by remember { mutableStateOf("ALL") } // ALL, BUY, DIVIDEND
    var showCalculator by remember { mutableStateOf(false) }

    // Portfolio Calculations
    val totalInvested = allTxns.filter { it.type == "BUY" }.sumOf { it.amount }
    val totalDividendAmount = allTxns.filter { it.type.contains("DIVIDEND", true) }.sumOf { it.amount }

    // Calculate total units per asset
    val assetHoldings = mutableMapOf<String, Double>()
    val assetInvestedMap = mutableMapOf<String, Double>()

    allTxns.forEach { txn ->
        val currentUnits = assetHoldings.getOrDefault(txn.assetId, 0.0)
        if (txn.type == "BUY" || txn.type == "DIVIDEND_REINVEST") {
            assetHoldings[txn.assetId] = currentUnits + txn.units
            if (txn.type == "BUY") {
                assetInvestedMap[txn.assetId] = assetInvestedMap.getOrDefault(txn.assetId, 0.0) + txn.amount
            }
        } else {
            assetHoldings[txn.assetId] = (currentUnits - txn.units).coerceAtLeast(0.0)
        }
    }

    var currentValue = 0.0
    assetHoldings.forEach { (assetId, units) ->
        val asset = assets.find { it.assetId == assetId }
        if (asset != null) {
            currentValue += units * asset.livePrice
        }
    }

    val pnl = currentValue - totalInvested
    val pnlPercentage = if (totalInvested > 0) (pnl / totalInvested) * 100 else 0.0

    // Group statement activity by month and sort newest month first.
    val monthlyTransactionGroups = remember(allTxns, selectedFilter) {
        val selected = allTxns.filter { txn ->
            when (selectedFilter) {
                "BUY" -> txn.type == "BUY"
                "DIVIDEND" -> txn.type.contains("DIVIDEND", true)
                else -> true
            }
        }
        selected.sortedByDescending { transactionDateMillis(it.date) }
            .groupBy { transactionMonthLabel(it.date) }
            .toList()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("🏛️", fontSize = 20.sp)
                        Column {
                            Text(
                                text = if (isHindi) "वेल्थ व SIP पोर्टफोलियो" else "Wealth & SIP Portfolio",
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = 18.sp
                            )
                            Text(
                                text = if (isHindi) "सुरक्षित संपत्ति और डिजिटल निवेश" else "Secured Assets & Growth Tracking",
                                fontSize = 11.sp,
                                color = GoldLight
                            )
                        }
                    }
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.syncFromGoogleSheet() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NavyPrimary)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("user_sip_wealth_screen"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Live Market NAV Ticker Bar
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(
                                shape = CircleShape,
                                color = EmeraldPaid,
                                modifier = Modifier.size(8.dp)
                            ) {}
                            Text(
                                text = if (isHindi) "लाइव मार्केट भाव (Live NAVs)" else "LIVE MARKET ASSETS",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = if (isHindi) "24K शुद्धता मानक" else "Standard Verified",
                            fontSize = 10.sp,
                            color = Color.Gray
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        assets.forEach { asset ->
                            val icon = when {
                                asset.category.contains("Gold", true) -> "👑"
                                asset.category.contains("Silver", true) -> "🪙"
                                asset.category.contains("Index", true) -> "📊"
                                else -> "📈"
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                shadowElevation = 1.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(icon, fontSize = 16.sp)
                                    Column {
                                        Text(
                                            text = asset.assetName,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = NavyPrimary
                                        )
                                        Text(
                                            text = "₹${String.format(Locale.US, "%,.2f", asset.livePrice)}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = EmeraldPaid
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Grand Wealth Portfolio Valuation Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        NavyPrimary,
                                        Color(0xFF0F2B48),
                                        NavyLight
                                    )
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            // Top Row: Label & Wealth Shield Icon
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        shape = CircleShape,
                                        color = GoldAccent.copy(alpha = 0.2f),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("💎", fontSize = 18.sp)
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = if (isHindi) "कुल पोर्टफोलियो संपत्ति" else "NET WEALTH PORTFOLIO",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = GoldLight,
                                            letterSpacing = 1.sp
                                        )
                                        Text(
                                            text = if (isHindi) "सुरक्षित एसेट बैकिंग" else "Secured Wealth Accumulation",
                                            fontSize = 10.sp,
                                            color = Color.LightGray
                                        )
                                    }
                                }

                                Surface(
                                    color = if (pnl >= 0) EmeraldPaid.copy(alpha = 0.25f) else Color(0xFFFF5252).copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (pnl >= 0) Icons.Default.TrendingUp else Icons.Default.TrendingDown,
                                            contentDescription = null,
                                            tint = if (pnl >= 0) EmeraldPaid else Color(0xFFFF5252),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "${if (pnl >= 0) "+" else ""}${String.format(Locale.US, "%.2f", pnlPercentage)}%",
                                            color = if (pnl >= 0) EmeraldPaid else Color(0xFFFF5252),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }

                            // Big Valuation Text
                            Column {
                                Text(
                                    text = if (isHindi) "वर्तमान शुद्ध मूल्य (Current Value)" else "Current Valuation",
                                    fontSize = 12.sp,
                                    color = Color.LightGray
                                )
                                Text(
                                    text = "₹${String.format(Locale.US, "%,.2f", currentValue)}",
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }

                            Divider(color = Color.White.copy(alpha = 0.15f))

                            // Bottom Sub-metrics: Invested vs Total Returns
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("💰", fontSize = 12.sp)
                                        Text(
                                            text = if (isHindi) "कुल मूल निवेश" else "Total Invested",
                                            fontSize = 11.sp,
                                            color = Color.LightGray
                                        )
                                    }
                                    Text(
                                        text = "₹${String.format(Locale.US, "%,.2f", totalInvested)}",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("🚀", fontSize = 12.sp)
                                        Text(
                                            text = if (isHindi) "कुल लाभ (P&L Returns)" else "Total Returns (P&L)",
                                            fontSize = 11.sp,
                                            color = Color.LightGray
                                        )
                                    }
                                    val sign = if (pnl >= 0) "+" else ""
                                    Text(
                                        text = "$sign₹${String.format(Locale.US, "%,.2f", pnl)}",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (pnl >= 0) EmeraldPaid else Color(0xFFFF5252)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Wealth Highlights Grid (4 Key Metric Pills)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Dividend Earned Pill
                    Card(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = GoldAccent.copy(alpha = 0.1f)),
                        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.3f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("👑", fontSize = 18.sp)
                            Text(
                                text = if (isHindi) "डिविडेंड / लाभ शेयर" else "Total Dividends",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "₹${String.format(Locale.US, "%,.2f", totalDividendAmount)}",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFD4AF37)
                            )
                        }
                    }

                    // Active Assets Count Pill
                    Card(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = EmeraldPaid.copy(alpha = 0.08f)),
                        border = BorderStroke(1.dp, EmeraldPaid.copy(alpha = 0.3f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("📊", fontSize = 18.sp)
                            Text(
                                text = if (isHindi) "सक्रिय एसेट श्रेणियां" else "Asset Classes",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${assets.count { assetHoldings.getOrDefault(it.assetId, 0.0) > 0 }} ${if (isHindi) "फंड/कमोडिटी" else "Assets"}",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldPaid
                            )
                        }
                    }
                }
            }

            // 4. Ultra-Corporate Interactive Dashboard Charts
            val heldAssets = assets.filter { assetHoldings.getOrDefault(it.assetId, 0.0) > 0 }

            if (heldAssets.isNotEmpty() && currentValue > 0) {
                item {
                    // Donut Chart Card (Asset Allocation)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("🥧", fontSize = 16.sp)
                                    Text(
                                        text = if (isHindi) "एसेट आवंटन (Asset Allocation)" else "Asset Allocation Breakdown",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = NavyPrimary
                                    )
                                }
                            }

                            val chartData = heldAssets.associate { asset ->
                                val assetVal = assetHoldings.getOrDefault(asset.assetId, 0.0) * asset.livePrice
                                asset.assetName to assetVal
                            }
                            val colors = listOf(Color(0xFFD4AF37), Color(0xFF10B981), Color(0xFF3B82F6), Color(0xFF8B5CF6))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                com.example.ui.components.CorporateDonutChart(
                                    data = chartData,
                                    colors = colors,
                                    modifier = Modifier.size(120.dp),
                                    centerText = "100%"
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    heldAssets.forEachIndexed { index, asset ->
                                        val units = assetHoldings.getOrDefault(asset.assetId, 0.0)
                                        val assetVal = units * asset.livePrice
                                        val weight = (assetVal / currentValue) * 100

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.getOrElse(index % colors.size) { Color.Gray })
                                            )
                                            Column {
                                                Text(
                                                    text = asset.assetName,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = NavyPrimary
                                                )
                                                Text(
                                                    text = "${String.format(Locale.US, "%.1f", weight)}%",
                                                    fontSize = 10.sp,
                                                    color = Color.Gray
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                
                item {
                    // Bar Chart Card (Invested vs Current)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("📊", fontSize = 16.sp)
                                    Text(
                                        text = if (isHindi) "निवेश बनाम वर्तमान मूल्य" else "Invested vs Current Value",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = NavyPrimary
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Box(modifier = Modifier.size(8.dp).background(Color(0xFF94A3B8), CircleShape))
                                        Text("Invested", fontSize = 9.sp, color = Color.Gray)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Box(modifier = Modifier.size(8.dp).background(EmeraldPaid, CircleShape))
                                        Text("Current", fontSize = 9.sp, color = Color.Gray)
                                    }
                                }
                            }

                            val barData = heldAssets.associate { asset ->
                                val invested = assetInvestedMap.getOrDefault(asset.assetId, 0.0)
                                val current = assetHoldings.getOrDefault(asset.assetId, 0.0) * asset.livePrice
                                asset.assetName.take(8) + ".." to Pair(invested, current)
                            }

                            com.example.ui.components.CorporateBarChart(
                                data = barData,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                                    .padding(vertical = 8.dp)
                            )
                            
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                barData.keys.forEach { label ->
                                    Text(
                                        text = label,
                                        fontSize = 9.sp,
                                        color = Color.Gray,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
                
                item {
                    // Trend Line Chart Card (Portfolio Growth)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("📈", fontSize = 16.sp)
                                    Text(
                                        text = if (isHindi) "पोर्टफोलियो वृद्धि (Portfolio Growth)" else "Portfolio Growth Trend",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = NavyPrimary
                                    )
                                }
                            }
                            
                            // Generate cumulative investment data over time
                            val sortedTxns = allTxns.filter { it.type == "BUY" }.sortedBy { it.date }
                            val dataPoints = mutableListOf<Double>()
                            var runningTotal = 0.0
                            if (sortedTxns.isNotEmpty()) {
                                sortedTxns.forEach { txn ->
                                    runningTotal += txn.amount
                                    dataPoints.add(runningTotal)
                                }
                                // Add current value as final point
                                dataPoints.add(currentValue)
                            } else {
                                dataPoints.addAll(listOf(0.0, 10.0, 30.0, 60.0, 100.0)) // Placeholder if no txns
                            }

                            com.example.ui.components.CorporateLineChart(
                                dataPoints = dataPoints,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp)
                                    .padding(vertical = 8.dp)
                            )
                        }
                    }
                }
            }
            // 5. My Wealth Holdings Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("💼", fontSize = 16.sp)
                        Text(
                            text = if (isHindi) "आपकी एसेट होल्डिंग्स (My Holdings)" else "My Asset Holdings",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                    }
                    Text(
                        text = "${heldAssets.size} ${if (isHindi) "शामिल" else "Active"}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (heldAssets.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(24.dp)
                                .fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = GoldAccent.copy(alpha = 0.15f),
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("🏛️", fontSize = 28.sp)
                                }
                            }
                            Text(
                                text = if (isHindi) "अभी कोई SIP या एसेट आवंटित नहीं है" else "No SIP Holdings Allocated Yet",
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary,
                                fontSize = 15.sp
                            )
                            Text(
                                text = if (isHindi) "एडमिन द्वारा कमिटी फंड या SIP यूनिट्स आवंटित करने के बाद आपका सोना, चांदी व फंड्स यहाँ लाइव दिखेंगे।"
                                       else "Your digital gold, silver and funds will appear here as soon as SIP units or dividends are allocated.",
                                fontSize = 12.sp,
                                color = Color.Gray,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(heldAssets) { asset ->
                    val units = assetHoldings.getOrDefault(asset.assetId, 0.0)
                    val invested = assetInvestedMap.getOrDefault(asset.assetId, 0.0)
                    val assetVal = units * asset.livePrice
                    val assetPnl = assetVal - invested
                    val assetPnlPct = if (invested > 0) (assetPnl / invested) * 100 else 0.0

                    val isGold = asset.category.contains("Gold", true)
                    val isSilver = asset.category.contains("Silver", true)

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, if (isGold) GoldAccent.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Top Row: Asset Icon, Name & Live Rate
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
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = if (isGold) "👑" else if (isSilver) "🪙" else "📈",
                                                fontSize = 22.sp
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
                                            text = "${asset.category} • ${if (isHindi) "लाइव दर" else "Live NAV"}: ₹${asset.livePrice}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (assetPnl >= 0) EmeraldPaid.copy(alpha = 0.12f) else Color(0xFFFF5252).copy(alpha = 0.12f)
                                ) {
                                    Text(
                                        text = "${if (assetPnl >= 0) "+" else ""}${String.format(Locale.US, "%.1f", assetPnlPct)}%",
                                        color = if (assetPnl >= 0) EmeraldPaid else Color(0xFFFF5252),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                            // Grid of Units, Invested, Current Value
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = if (isHindi) "होल्डिंग यूनिट्स (Units)" else "Holding Units",
                                        fontSize = 11.sp,
                                        color = Color.Gray
                                    )
                                    Text(
                                        text = "${String.format(Locale.US, "%.4f", units)} ${if (isGold || isSilver) "Grams" else "Units"}",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NavyPrimary
                                    )
                                }

                                Column {
                                    Text(
                                        text = if (isHindi) "लागत निवेश" else "Invested Amount",
                                        fontSize = 11.sp,
                                        color = Color.Gray
                                    )
                                    Text(
                                        text = "₹${String.format(Locale.US, "%,.2f", invested)}",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = if (isHindi) "वर्तमान मूल्य" else "Market Value",
                                        fontSize = 11.sp,
                                        color = Color.Gray
                                    )
                                    Text(
                                        text = "₹${String.format(Locale.US, "%,.2f", assetVal)}",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = EmeraldPaid
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. Interactive SIP Wealth Calculator (Collapsible)
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showCalculator = !showCalculator },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("🧮", fontSize = 20.sp)
                                Column {
                                    Text(
                                        text = if (isHindi) "SIP वेल्थ ग्रोथ कैलकुलेटर" else "SIP Wealth Compounding Calculator",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = NavyPrimary
                                    )
                                    Text(
                                        text = if (isHindi) "कंपाउंडिंग से 1, 3 व 5 वर्ष में संभावित कोष देखें" else "Project your future wealth with compounding",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (showCalculator) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = NavyPrimary
                            )
                        }

                        AnimatedVisibility(visible = showCalculator) {
                            SipProjectionWidget(isHindi = isHindi)
                        }
                    }
                }
            }

            // 7. SIP Passbook & Transaction Ledger
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("📜", fontSize = 16.sp)
                            Text(
                                text = if (isHindi) "SIP पासबुक व लेन-देन विवरण" else "SIP Passbook & Statement",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary
                            )
                        }
                    }

                    // Filter Chips: All, SIP Buy, Dividend
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedFilter == "ALL",
                            onClick = { selectedFilter = "ALL" },
                            label = { Text(if (isHindi) "सभी विवरण" else "All Txns", fontSize = 12.sp) }
                        )
                        FilterChip(
                            selected = selectedFilter == "BUY",
                            onClick = { selectedFilter = "BUY" },
                            label = { Text(if (isHindi) "📈 SIP आवंटन" else "📈 SIP Buys", fontSize = 12.sp) }
                        )
                        FilterChip(
                            selected = selectedFilter == "DIVIDEND",
                            onClick = { selectedFilter = "DIVIDEND" },
                            label = { Text(if (isHindi) "💰 डिविडेंड" else "💰 Dividends", fontSize = 12.sp) }
                        )
                    }
                }
            }

            val filteredTxns = allTxns.filter { txn ->
                when (selectedFilter) {
                    "BUY" -> txn.type == "BUY"
                    "DIVIDEND" -> txn.type.contains("DIVIDEND", true)
                    else -> true
                }
            }

            if (filteredTxns.isEmpty()) {
                item {
                    Text(
                        text = if (isHindi) "इस श्रेणी में कोई लेन-देन नहीं मिला।" else "No transactions found in this category.",
                        fontSize = 12.sp,
                        color = Color.Gray,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            } else {
                monthlyTransactionGroups.forEach { (monthLabel, monthTransactions) ->
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = NavyPrimary)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(monthLabel, color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text(
                                        text = if (isHindi) "${monthTransactions.size} लेन-देन" else "${monthTransactions.size} transactions",
                                        color = Color.White.copy(alpha = 0.78f),
                                        fontSize = 11.sp
                                    )
                                }
                                Text(
                                    text = "₹${String.format(Locale.US, "%,.2f", monthTransactions.sumOf { it.amount })}",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }
                    items(monthTransactions) { txn ->
                    val asset = assets.find { it.assetId == txn.assetId }
                    val isDividend = txn.type.contains("DIVIDEND", true)

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDividend) GoldAccent.copy(alpha = 0.08f)
                                             else MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isDividend) GoldAccent.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isDividend) GoldAccent.copy(alpha = 0.2f) else EmeraldPaid.copy(alpha = 0.15f),
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (isDividend) "👑" else "📈",
                                            fontSize = 18.sp
                                        )
                                    }
                                }

                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            color = if (isDividend) GoldAccent else EmeraldPaid,
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = if (isDividend) "DIVIDEND" else "SIP ALLOCATED",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDividend) Color.Black else Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Text(
                                            text = asset?.assetName ?: txn.assetId,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = NavyPrimary
                                        )
                                    }

                                    if (!txn.remarks.isNullOrBlank()) {
                                        Text(
                                            text = txn.remarks!!,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }

                                    Text(
                                        text = "📅 ${txn.date} • ${String.format(Locale.US, "%.4f", txn.units)} Units",
                                        fontSize = 11.sp,
                                        color = Color.Gray
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "₹${String.format(Locale.US, "%,.2f", txn.amount)}",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    color = if (isDividend) Color(0xFFD4AF37) else EmeraldPaid
                                )
                                Text(
                                    text = if (isDividend) "क्रेडिट लाभ" else "सफल जमा",
                                    fontSize = 10.sp,
                                    color = Color.Gray
                                )
                            }
                        }
                    }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}


private fun transactionDateMillis(rawDate: String): Long {
    val patterns = listOf("dd-MM-yyyy", "yyyy-MM-dd", "dd/MM/yyyy", "MM/dd/yyyy")
    for (pattern in patterns) {
        try {
            val parser = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
            val parsed = parser.parse(rawDate.trim())
            if (parsed != null) return parsed.time
        } catch (_: Exception) {
            // Try the next supported date format.
        }
    }
    return 0L
}

private fun transactionMonthLabel(rawDate: String): String {
    val millis = transactionDateMillis(rawDate)
    return if (millis > 0L) {
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(millis))
    } else {
        if (rawDate.isBlank()) "Date not available" else rawDate
    }
}

@Composable
fun SipProjectionWidget(isHindi: Boolean) {
    var monthlySip by remember { mutableDoubleStateOf(1000.0) }
    var expectedReturnRate by remember { mutableDoubleStateOf(14.0) } // 14% p.a.

    // Compounding Future Value: FV = P * [((1 + r)^n - 1) / r] * (1 + r)
    fun calculateCorpus(years: Int): Double {
        val i = (expectedReturnRate / 100.0) / 12.0
        val n = years * 12
        if (i == 0.0) return monthlySip * n
        return monthlySip * (((1 + i).pow(n) - 1) / i) * (1 + i)
    }

    val corpus1Yr = calculateCorpus(1)
    val corpus3Yr = calculateCorpus(3)
    val corpus5Yr = calculateCorpus(5)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (isHindi) "मासिक SIP राशि चुनें:" else "Select Monthly SIP Amount:",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = NavyPrimary
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(500.0, 1000.0, 2000.0, 5000.0).forEach { amt ->
                FilterChip(
                    selected = monthlySip == amt,
                    onClick = { monthlySip = amt },
                    label = { Text("₹${amt.toInt()}", fontSize = 11.sp) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1 Year
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("1 ${if (isHindi) "वर्ष" else "Year"}", fontSize = 10.sp, color = Color.Gray)
                    Text("₹${String.format(Locale.US, "%,.0f", corpus1Yr)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                    Text("₹${(monthlySip * 12).toInt()} Inv", fontSize = 9.sp, color = Color.Gray)
                }
            }

            // 3 Years
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("3 ${if (isHindi) "वर्ष" else "Years"}", fontSize = 10.sp, color = Color.Gray)
                    Text("₹${String.format(Locale.US, "%,.0f", corpus3Yr)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = EmeraldPaid)
                    Text("₹${(monthlySip * 36).toInt()} Inv", fontSize = 9.sp, color = Color.Gray)
                }
            }

            // 5 Years
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                color = GoldAccent.copy(alpha = 0.15f),
                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("5 ${if (isHindi) "वर्ष (Gold)" else "Years 🚀"}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFD4AF37))
                    Text("₹${String.format(Locale.US, "%,.0f", corpus5Yr)}", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFD4AF37))
                    Text("₹${(monthlySip * 60).toInt()} Inv", fontSize = 9.sp, color = Color.Gray)
                }
            }
        }
    }
}
