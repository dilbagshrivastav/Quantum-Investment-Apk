package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.GoogleSheetConfigEntity
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyPrimary

@Composable
fun AdminGoogleSheetSyncScreen(
    config: GoogleSheetConfigEntity?,
    isSyncing: Boolean,
    syncMessage: String?,
    language: String = "en",
    currentAdminUsername: String = "admin",
    currentAdminPassword: String = "admin123",
    appsScriptCode: String = "",
    onUpdateUrl: (String) -> Unit,
    onTriggerSync: () -> Unit,
    onFetchFromSheet: () -> Unit,
    onTwoWaySync: (() -> Unit)? = null,
    onInitializeSheets: (() -> Unit)? = null,
    onPurgeDemoData: (() -> Unit)? = null,
    onClearMessage: () -> Unit,
    onUpdateAdminCredentials: ((String, String, (Boolean, String) -> Unit) -> Unit)? = null
) {
    val context = LocalContext.current
    val isHindi = language == "hi"

    var newAdminUsername by remember(currentAdminUsername) { mutableStateOf(currentAdminUsername) }
    var newAdminPassword by remember(currentAdminPassword) { mutableStateOf(currentAdminPassword) }
    var adminCredsResultMsg by remember { mutableStateOf<String?>(null) }
    var isCredsSuccess by remember { mutableStateOf(false) }
    var showPurgeConfirmDialog by remember { mutableStateOf(false) }
    var showScriptCodeDialog by remember { mutableStateOf(false) }

    if (showPurgeConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showPurgeConfirmDialog = false },
            icon = { Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = Color.Red, modifier = Modifier.size(36.dp)) },
            title = {
                Text(
                    text = if (isHindi) "सभी डेमो मेंबर्स हटाएं? (Purge Demo Data)" else "Purge All Demo Data?",
                    fontWeight = FontWeight.Bold,
                    color = Color.Red
                )
            },
            text = {
                Text(
                    text = if (isHindi)
                        "क्या आप वाकई सभी डेमो मेंबर्स (QI1002, QI1003, QI1004, QI1005, QI1006 आदि) और उनके प्लान/SIP रिकॉर्ड हटाना चाहते हैं? इससे कमीशन व आंकड़े केवल वास्तविक मेंबर्स के अनुसार सटीक हो जाएंगे।"
                    else
                        "Are you sure you want to permanently remove all demo member records (QI1002 - QI1006) and their plans/SIP allocations? This cleans up commission calculations for real members only.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPurgeConfirmDialog = false
                        onPurgeDemoData?.invoke()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                ) {
                    Text(if (isHindi) "हाँ, डेमो डेटा हटाएं" else "Yes, Purge Demo Data", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showPurgeConfirmDialog = false }) {
                    Text(if (isHindi) "रद्द करें" else "Cancel")
                }
            }
        )
    }

    if (showScriptCodeDialog) {
        AlertDialog(
            onDismissRequest = { showScriptCodeDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Code, contentDescription = null, tint = GoldAccent)
                    Text(if (isHindi) "गूगल ऐप्स स्क्रिप्ट कोड" else "Google Apps Script Code", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth().heightIn(max = 350.dp).verticalScroll(rememberScrollState())) {
                    Text(
                        text = if (isHindi)
                            "यह कोड अपनी गूगल शीट के 'Extensions > Apps Script' में पेस्ट करें और नया डिप्लॉयमेंट (New Deployment) बनाएं:"
                        else
                            "Paste this code into Google Sheet 'Extensions > Apps Script' and create a New Web App Deployment:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = appsScriptCode.ifBlank { "// Apps Script code for Assets and SIP sync" },
                            color = Color(0xFFD4D4D4),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = ClipData.newPlainText("AppsScriptCode", appsScriptCode)
                        clipboard.setPrimaryClip(clip)
                        Toast.makeText(context, if (isHindi) "स्क्रिप्ट कोड कॉपी हो गया!" else "Script code copied to clipboard!", Toast.LENGTH_SHORT).show()
                        showScriptCodeDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isHindi) "कोड कॉपी करें" else "Copy Code")
                }
            },
            dismissButton = {
                TextButton(onClick = { showScriptCodeDialog = false }) {
                    Text(if (isHindi) "बंद करें" else "Close")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // Header
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = NavyPrimary),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = GoldAccent)
                    Text(
                        text = if (isHindi) "एडमिन सुरक्षा व गूगल शीट सिंक" else "ADMIN SECURITY & SHEET SYNC",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (isHindi) "एडमिन लॉगिन पासवर्ड बदलें एवं गूगल शीट से सीधा 2-वे डेटा सिंक करें।" else "Change admin credentials and manage real-time 2-way Google Sheet synchronization.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.LightGray
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Change Admin Credentials Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = null,
                        tint = GoldAccent
                    )
                    Text(
                        text = if (isHindi) "🔑 एडमिन यूजरनेम व पासवर्ड बदलें" else "🔑 Change Admin Credentials",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                HorizontalDivider()

                Text(
                    text = if (isHindi) 
                        "एडमिन पोर्टल लॉगिन के लिए नया यूजरनेम और पासवर्ड सेट करें:" 
                    else 
                        "Set a new admin username and password for Admin Panel access:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = newAdminUsername,
                    onValueChange = { newAdminUsername = it },
                    label = { Text(if (isHindi) "नया एडमिन यूजरनेम (New Admin Username) *" else "New Admin Username *") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )

                OutlinedTextField(
                    value = newAdminPassword,
                    onValueChange = { newAdminPassword = it },
                    label = { Text(if (isHindi) "नया एडमिन पासवर्ड (New Admin Password) *" else "New Admin Password *") },
                    leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )

                if (adminCredsResultMsg != null) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isCredsSuccess) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = adminCredsResultMsg ?: "",
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isCredsSuccess) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }

                Button(
                    onClick = {
                        onUpdateAdminCredentials?.invoke(newAdminUsername, newAdminPassword) { success, msg ->
                            isCredsSuccess = success
                            adminCredsResultMsg = msg
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("update_admin_creds_btn"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = Color.Black)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isHindi) "एडमिन क्रेडेंशियल्स अपडेट करें" else "Update Admin Credentials",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Google Sheet Web App URL Configuration Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Link,
                        contentDescription = null,
                        tint = EmeraldPaid
                    )
                    Text(
                        text = if (isHindi) "🔗 गूगल ऐप्स स्क्रिप्ट वेब ऐप URL" else "🔗 Google Apps Script Web App URL",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                HorizontalDivider()

                var inputUrl by remember(config?.webAppUrl) { mutableStateOf(config?.webAppUrl ?: "") }

                Text(
                    text = if (isHindi)
                        "गूगल शीट से लाइव डेटा लाने और 2-वे सिंक करने के लिए वेब ऐप URL दर्ज करें (URL https://script.google.com/macros/s/.../exec से शुरू होना चाहिए):"
                    else
                        "Enter your Google Apps Script Web App URL ending with /exec to fetch and sync live data:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = inputUrl,
                    onValueChange = { inputUrl = it },
                    label = { Text(if (isHindi) "वेब ऐप URL (Web App URL)" else "Web App URL") },
                    placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                    leadingIcon = { Icon(Icons.Default.CloudQueue, contentDescription = null) },
                    trailingIcon = {
                        if (inputUrl.isNotBlank()) {
                            IconButton(onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = clipboard.primaryClip
                                if (clip != null && clip.itemCount > 0) {
                                    val pasteText = clip.getItemAt(0).text?.toString() ?: ""
                                    if (pasteText.isNotBlank()) inputUrl = pasteText.trim()
                                }
                            }) {
                                Icon(Icons.Default.ContentPaste, contentDescription = "Paste", tint = EmeraldPaid)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("sheet_url_input"),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (inputUrl.isNotBlank()) {
                                onUpdateUrl(inputUrl.trim())
                                Toast.makeText(context, if (isHindi) "URL सुरक्षित हो गया!" else "URL saved successfully!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("save_sheet_url_btn"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isHindi) "URL सेव करें" else "Save URL", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { showScriptCodeDialog = true },
                        modifier = Modifier.weight(1f).testTag("view_script_code_btn"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isHindi) "स्क्रिप्ट कोड" else "View Script", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Google Sheet 2-Way Sync Management Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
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
                        Icon(
                            imageVector = Icons.Default.CloudSync,
                            contentDescription = null,
                            tint = EmeraldPaid
                        )
                        Text(
                            text = if (isHindi) "🔄 गूगल शीट डेटा सिंक व इंपोर्ट" else "🔄 Google Sheet Data Sync & Import",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Surface(
                        color = if (!config?.webAppUrl.isNullOrBlank()) EmeraldPaid.copy(alpha = 0.15f) else Color.Gray.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(if (!config?.webAppUrl.isNullOrBlank()) EmeraldPaid else Color.Gray, shape = RoundedCornerShape(4.dp))
                            )
                            Text(
                                text = if (!config?.webAppUrl.isNullOrBlank()) (if (isHindi) "कनेक्टेड" else "Connected") else (if (isHindi) "URL आवश्यक" else "URL Required"),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (!config?.webAppUrl.isNullOrBlank()) EmeraldPaid else Color.Gray
                            )
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isHindi) "अंतिम सिंक समय:" else "Last Synced:",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = config?.lastSyncedAt ?: "Never",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (syncMessage != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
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
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onClearMessage,
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Close",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Visual 7 Tabs Status Overview
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, tint = EmeraldPaid, modifier = Modifier.size(20.dp))
                            Text(
                                text = if (isHindi) "गूगल स्प्रेडशीट के 7 मुख्य टैब्स (7 Core Tabs):" else "Google Spreadsheet 7 Core Tabs:",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = Color(0xFFD9EAD3),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("🟢 Members", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF274E13), modifier = Modifier.padding(4.dp))
                            }
                            Surface(
                                color = Color(0xFFCFE2F3),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("🔵 Plans", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0B5394), modifier = Modifier.padding(4.dp))
                            }
                            Surface(
                                color = Color(0xFFFFF2CC),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("🟡 Payments", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF7F6000), modifier = Modifier.padding(4.dp))
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = Color(0xFFF4CCCC),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("🔴 Winners", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF783F04), modifier = Modifier.padding(4.dp))
                            }
                            Surface(
                                color = Color(0xFFEAD1DC),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("🟣 Notices", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4C1130), modifier = Modifier.padding(4.dp))
                            }
                            Surface(
                                color = Color(0xFFD0E0E3),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("🔷 Assets", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF134F5C), modifier = Modifier.padding(4.dp))
                            }
                        }

                        Surface(
                            color = Color(0xFFFCE5CD),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "🟠 SIP_Transactions (सभी सदस्यों के एसआईपी खरीद/निवेश रिकॉर्ड)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF783F04),
                                modifier = Modifier.padding(4.dp)
                            )
                        }
                    }
                }

                // 📥 MAIN BUTTON: Pull / Fetch from Google Sheet
                Button(
                    onClick = onFetchFromSheet,
                    enabled = !isSyncing,
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary, contentColor = GoldAccent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("fetch_from_sheet_btn")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = GoldAccent, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(24.dp), tint = GoldAccent)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isHindi) "📥 गूगल शीट से डेटा लाएं (Fetch from Sheet)" else "📥 Fetch Data from Google Sheet",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = GoldAccent
                    )
                }

                // Complete 2-Way Sync (Pull sheet edits, then Push local updates)
                if (onTwoWaySync != null) {
                    Button(
                        onClick = onTwoWaySync,
                        enabled = !isSyncing,
                        colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = NavyPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("trigger_twoway_sync_btn")
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = NavyPrimary, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.SyncAlt, contentDescription = null, modifier = Modifier.size(22.dp), tint = NavyPrimary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isHindi) "⚡ संपूर्ण 2-वे सिंक (2-Way Full Sync)" else "⚡ Full 2-Way Sync (Pull & Push)",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = NavyPrimary
                        )
                    }
                }

                // Push to Sheet Button
                Button(
                    onClick = onTriggerSync,
                    enabled = !isSyncing,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("trigger_sync_now_btn")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isHindi) "🚀 ऐप से शीट में डेटा भेजें (Push to Sheet)" else "🚀 Push App Data to Sheet",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }

                // Initialize / Reset Sheets Button
                if (onInitializeSheets != null) {
                    OutlinedButton(
                        onClick = onInitializeSheets,
                        enabled = !isSyncing,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("init_all_sheets_btn")
                    ) {
                        Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isHindi) "🛠️ शीट में 7 टैब्स बनाएं / सत्यापित करें" else "🛠️ Create / Verify All 7 Tabs in Sheet",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Data Cleanup Card (Purge Demo Data)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CleaningServices,
                        contentDescription = null,
                        tint = Color.Red
                    )
                    Text(
                        text = if (isHindi) "🧹 डेटा सफाई (Clean Demo Records)" else "🧹 Clean Demo Records",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.Red
                    )
                }

                Text(
                    text = if (isHindi)
                        "यदि डेटाबेस में कोई पुराने डेमो सदस्य (QI1002 - QI1006) मौजूद हैं, तो उन्हें 1-क्लिक में हटाकर केवल असली सदस्यों का डेटा रखें ताकि कमीशन व टीम ट्री सही रहे:"
                    else
                        "Purge all legacy demo member records (QI1002 - QI1006) permanently to ensure clean commissions and genuine team hierarchies:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = { showPurgeConfirmDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red.copy(alpha = 0.9f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isHindi) "🗑️ सभी डेमो डेटा हमेशा के लिए हटाएं" else "🗑️ Purge All Demo Members & Records",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(30.dp))
    }
}
