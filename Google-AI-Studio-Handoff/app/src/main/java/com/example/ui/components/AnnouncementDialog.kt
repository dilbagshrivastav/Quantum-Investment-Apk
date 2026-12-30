package com.example.ui.components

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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.AmberPending
import com.example.ui.viewmodel.AnnouncementModel
import com.example.util.WhatsAppHelper

/**
 * LoginAnnouncementDialog: Pops up right after user login.
 * The user can read the full notice and click "Read & Proceed" to enter the app.
 */
@Composable
fun LoginAnnouncementDialog(
    announcement: AnnouncementModel,
    language: String = "hi",
    onProceed: () -> Unit
) {
    val context = LocalContext.current
    val isHindi = language == "hi"

    Dialog(
        onDismissRequest = onProceed,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .padding(16.dp)
                .testTag("login_announcement_dialog"),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                // Header Gradient Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    NavyPrimary,
                                    Color(0xFF1E3A8A),
                                    Color(0xFF0F766E)
                                )
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.2f),
                            modifier = Modifier.size(54.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = when (announcement.category) {
                                        "LuckyDraw" -> Icons.Default.EmojiEvents
                                        "Payment" -> Icons.Default.Payment
                                        "Urgent" -> Icons.Default.Warning
                                        else -> Icons.Default.Campaign
                                    },
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = if (isHindi) "📢 महत्वपूर्ण घोषणा एवं सूचना" else "📢 Important Announcement",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = "कुर्रतुल ऐन कमेटी (Qurratulain Committee)",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Body Content with Scroll
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    // Category & Date Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = when (announcement.category) {
                                "LuckyDraw" -> Color(0xFFFEF3C7)
                                "Urgent" -> Color(0xFFFEE2E2)
                                "Payment" -> Color(0xFFDCFCE7)
                                else -> Color(0xFFE0F2FE)
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = when (announcement.category) {
                                    "LuckyDraw" -> "🎁 लकी ड्रॉ सूचना"
                                    "Urgent" -> "⚠️ अति आवश्यक"
                                    "Payment" -> "💳 भुगतान सूचना"
                                    else -> "📌 सामान्य सूचना"
                                },
                                color = when (announcement.category) {
                                    "LuckyDraw" -> Color(0xFF92400E)
                                    "Urgent" -> Color(0xFF991B1B)
                                    "Payment" -> Color(0xFF166534)
                                    else -> Color(0xFF075985)
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Text(
                            text = "📅 ${announcement.datePosted}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Title
                    Text(
                        text = announcement.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = NavyPrimary,
                        lineHeight = 22.sp
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Message Box
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp)
                        ) {
                            Text(
                                text = announcement.message,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "— ${announcement.author}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.End)
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // Action Buttons: WhatsApp Share & Proceed
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                WhatsAppHelper.sendAnnouncementToWhatsApp(
                                    context = context,
                                    phone = "",
                                    announcement = announcement,
                                    isHindi = isHindi
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = Color(0xFF25D366)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "WhatsApp",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Button(
                            onClick = onProceed,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.5f)
                                .testTag("acknowledge_announcement_button"),
                            contentPadding = PaddingValues(vertical = 12.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isHindi) "पढ़ लिया / आगे बढ़ें" else "Read & Proceed",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * ManageAnnouncementsDialog: Allows Admin to create, edit, delete and activate announcements.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageAnnouncementsDialog(
    announcements: List<AnnouncementModel>,
    activeAnnouncement: AnnouncementModel?,
    language: String = "hi",
    onDismiss: () -> Unit,
    onSaveNew: (title: String, message: String, category: String, mustAcknowledge: Boolean, author: String) -> Unit,
    onUpdate: (AnnouncementModel) -> Unit,
    onDelete: (String) -> Unit,
    onSetActive: (AnnouncementModel) -> Unit
) {
    val isHindi = language == "hi"

    var isAddingNew by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<AnnouncementModel?>(null) }

    var titleInput by remember { mutableStateOf("") }
    var messageInput by remember { mutableStateOf("") }
    var categoryInput by remember { mutableStateOf("Notice") }
    var mustAckInput by remember { mutableStateOf(true) }
    var authorInput by remember { mutableStateOf("Qurratulain Committee Management") }

    LaunchedEffect(editingItem) {
        if (editingItem != null) {
            titleInput = editingItem?.title ?: ""
            messageInput = editingItem?.message ?: ""
            categoryInput = editingItem?.category ?: "Notice"
            mustAckInput = editingItem?.mustAcknowledgeOnLogin ?: true
            authorInput = editingItem?.author ?: "Qurratulain Committee Management"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Campaign, contentDescription = null, tint = NavyPrimary)
                    Text(
                        text = if (isHindi) "📢 घोषणा एवं सूचना प्रबंधन" else "📢 Manage Announcements",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = NavyPrimary
                    )
                }

                if (!isAddingNew && editingItem == null) {
                    IconButton(onClick = {
                        isAddingNew = true
                        titleInput = ""
                        messageInput = ""
                        categoryInput = "Notice"
                        mustAckInput = true
                        authorInput = "Qurratulain Committee Management"
                    }) {
                        Icon(Icons.Default.AddCircle, contentDescription = "Add New", tint = EmeraldPaid)
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
            ) {
                if (isAddingNew || editingItem != null) {
                    // Create / Edit Form
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (editingItem != null) "✏️ घोषणा संपादित करें (Edit)" else "➕ नई घोषणा जोड़ें (New Announcement)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = NavyPrimary
                        )

                        OutlinedTextField(
                            value = titleInput,
                            onValueChange = { titleInput = it },
                            label = { Text(if (isHindi) "शीर्षक (Title) *" else "Title *") },
                            placeholder = { Text("उदा. अगस्त 2026 लकी ड्रॉ सूचना") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        )

                        // Category Chips
                        Text(
                            text = if (isHindi) "श्रेणी (Category):" else "Category:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Notice", "LuckyDraw", "Payment", "Urgent").forEach { cat ->
                                FilterChip(
                                    selected = categoryInput == cat,
                                    onClick = { categoryInput = cat },
                                    label = {
                                        Text(
                                            when (cat) {
                                                "Notice" -> "📌 सूचना"
                                                "LuckyDraw" -> "🎁 ड्रॉ"
                                                "Payment" -> "💳 भुगतान"
                                                else -> "⚠️ आवश्यक"
                                            },
                                            fontSize = 11.sp
                                        )
                                    }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = messageInput,
                            onValueChange = { messageInput = it },
                            label = { Text(if (isHindi) "विस्तृत संदेश / विवरण (Message Details) *" else "Message Content *") },
                            minLines = 4,
                            maxLines = 8,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        )

                        OutlinedTextField(
                            value = authorInput,
                            onValueChange = { authorInput = it },
                            label = { Text(if (isHindi) "जारीकर्ता (Author / Committee)" else "Author") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = mustAckInput,
                                onCheckedChange = { mustAckInput = it }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isHindi) "लॉगिन करते ही पॉपअप दिखाएं (Show on Login)" else "Show popup on user login",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    isAddingNew = false
                                    editingItem = null
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (isHindi) "रद्द करें" else "Cancel")
                            }

                            Button(
                                onClick = {
                                    if (titleInput.isNotBlank() && messageInput.isNotBlank()) {
                                        if (editingItem != null) {
                                            onUpdate(
                                                editingItem!!.copy(
                                                    title = titleInput.trim(),
                                                    message = messageInput.trim(),
                                                    category = categoryInput,
                                                    mustAcknowledgeOnLogin = mustAckInput,
                                                    author = authorInput.trim()
                                                )
                                            )
                                        } else {
                                            onSaveNew(
                                                titleInput.trim(),
                                                messageInput.trim(),
                                                categoryInput,
                                                mustAckInput,
                                                authorInput.trim()
                                            )
                                        }
                                        isAddingNew = false
                                        editingItem = null
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (isHindi) "सहेजें (Save)" else "Save")
                            }
                        }
                    }
                } else {
                    // List of existing announcements
                    if (announcements.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isHindi) "कोई घोषणा उपलब्ध नहीं है। ऊपर दिए + बटन से नई घोषणा जोड़ें।" else "No announcements found. Tap + to add.",
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(announcements, key = { it.id }) { ann ->
                                val isCurrentActive = activeAnnouncement?.id == ann.id || ann.isActive

                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isCurrentActive)
                                            NavyPrimary.copy(alpha = 0.08f)
                                        else
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                if (isCurrentActive) {
                                                    Surface(
                                                        color = EmeraldPaid,
                                                        shape = RoundedCornerShape(6.dp)
                                                    ) {
                                                        Text(
                                                            text = "सक्रिय (ACTIVE)",
                                                            color = Color.White,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = ann.datePosted,
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }

                                            Row {
                                                IconButton(
                                                    onClick = { editingItem = ann },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = NavyPrimary, modifier = Modifier.size(16.dp))
                                                }
                                                IconButton(
                                                    onClick = { onDelete(ann.id) },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(6.dp))

                                        Text(
                                            text = ann.title,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = NavyPrimary
                                        )

                                        Text(
                                            text = ann.message,
                                            fontSize = 12.sp,
                                            maxLines = 2,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        Spacer(modifier = Modifier.height(8.dp))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (ann.mustAcknowledgeOnLogin) "🔔 लॉगिन पर प्रदर्शित होगा" else "🔕 केवल सूचना मेनू में",
                                                fontSize = 11.sp,
                                                color = if (ann.mustAcknowledgeOnLogin) EmeraldPaid else MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = FontWeight.Medium
                                            )

                                            if (!isCurrentActive) {
                                                TextButton(
                                                    onClick = { onSetActive(ann) },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                                ) {
                                                    Text("सक्रिय करें (Set Active)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(if (isHindi) "पूर्ण (Done)" else "Close")
            }
        }
    )
}
