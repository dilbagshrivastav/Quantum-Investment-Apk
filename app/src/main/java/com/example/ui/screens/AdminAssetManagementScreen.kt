package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.AssetEntity
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyLight
import com.example.ui.theme.NavyPrimary
import com.example.ui.viewmodel.QuantumViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminAssetManagementScreen(
    viewModel: QuantumViewModel,
    onBack: () -> Unit
) {
    val assets by viewModel.allAssets.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val syncMessage by viewModel.syncMessage.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var assetToEdit by remember { mutableStateOf<AssetEntity?>(null) }
    var quickPriceAsset by remember { mutableStateOf<AssetEntity?>(null) }
    var assetToDelete by remember { mutableStateOf<AssetEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Manage Assets & Live NAV", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.refreshLiveMarketRates() }) {
                        Icon(Icons.Default.Sync, contentDescription = "Refresh Market Rates", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NavyPrimary,
                    titleContentColor = Color.White
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = EmeraldPaid,
                contentColor = Color.White,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("+ Add Asset", fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Top Sync status bar
            if (isSyncing || !syncMessage.isNullOrBlank()) {
                Surface(
                    color = if (syncMessage?.startsWith("✅") == true) Color(0xFFE8F5E9) else Color(0xFFE3F2FD),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        }
                        Text(
                            text = if (isSyncing) "Syncing with Google Sheets..." else (syncMessage ?: ""),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        text = "Active Investment Catalog (${assets.size} Assets)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = NavyPrimary
                    )
                }

                if (assets.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp).fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("No assets configured yet", fontWeight = FontWeight.Bold)
                                Button(
                                    onClick = {
                                        viewModel.refreshLiveMarketRates()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                                ) {
                                    Text("Load Default Assets (Gold, Silver, Nifty)")
                                }
                            }
                        }
                    }
                } else {
                    items(assets) { asset ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(2.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = asset.assetName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = NavyPrimary
                                        )
                                        Text(
                                            text = "Category: ${asset.category} • ID: ${asset.assetId}",
                                            fontSize = 11.sp,
                                            color = Color.Gray
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "₹${asset.livePrice}",
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 16.sp,
                                            color = EmeraldPaid
                                        )
                                        Text(
                                            text = "Updated: ${asset.lastUpdated}",
                                            fontSize = 10.sp,
                                            color = Color.Gray
                                        )
                                    }
                                }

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

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        AssistChip(
                                            onClick = { quickPriceAsset = asset },
                                            label = { Text("⚡ Quick Price", fontSize = 11.sp) },
                                            leadingIcon = {
                                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp), tint = NavyPrimary)
                                            }
                                        )

                                        OutlinedButton(
                                            onClick = { assetToEdit = asset },
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.height(32.dp)
                                        ) {
                                            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Edit", fontSize = 11.sp)
                                        }
                                    }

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
    }

    // 1. Add Asset Dialog
    if (showAddDialog) {
        AddAssetDialog(
            isHindi = false,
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
            isHindi = false,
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
            isHindi = false,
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
            title = { Text("Delete Asset?") },
            text = {
                Text("Are you sure you want to delete '${assetToDelete!!.assetName}'? This will remove it from the asset catalog.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteAsset(assetToDelete!!.assetId, assetToDelete!!.assetName)
                        assetToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5252))
                ) {
                    Text("Yes, Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { assetToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
