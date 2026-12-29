package com.example.ui.screens

import android.net.Uri
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.db.MemberEntity
import com.example.ui.components.StatusBadge
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyPrimary
import java.io.ByteArrayOutputStream

@Composable
fun UserProfileScreen(
    user: MemberEntity,
    language: String,
    currentTheme: String = "Navy",
    currentDesign: String = "Bento Grid",
    onSelectDesign: (String) -> Unit = {},
    isDarkMode: Boolean = false,
    onToggleLanguage: () -> Unit,
    onSelectTheme: (String) -> Unit = {},
    onToggleDarkMode: () -> Unit = {},
    onUpdatePassword: ((String, String, String, String, (Boolean, String) -> Unit) -> Unit)? = null,
    onUpdatePhoto: ((String, String?, (Boolean, String) -> Unit) -> Unit)? = null,
    onUpdateProfile: ((String, String, String, String?, (Boolean, String) -> Unit) -> Unit)? = null,
    onLogout: () -> Unit
) {
    val isHindi = language == "hi"
    val context = LocalContext.current

    // Password State
    var currentPinInput by remember { mutableStateOf("") }
    var newPinInput by remember { mutableStateOf("") }
    var confirmPinInput by remember { mutableStateOf("") }
    var passwordResultMsg by remember { mutableStateOf<String?>(null) }
    var isPasswordSuccess by remember { mutableStateOf(false) }
    var isChangingPassword by remember { mutableStateOf(false) }

    // Photo State
    var photoResultMsg by remember { mutableStateOf<String?>(null) }
    var isPhotoSuccess by remember { mutableStateOf(false) }

    // Store a compact image payload in the Google Sheet so the photo is available on every phone.
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val encodedPhoto = encodeProfilePhoto(context, uri)
            if (encodedPhoto == null) {
                isPhotoSuccess = false
                photoResultMsg = if (isHindi) "फोटो छोटी करके सेव नहीं हो सकी। कृपया दूसरी फोटो चुनें।" else "The photo could not be compressed to a Sheet-safe size. Please choose another image."
            } else {
                onUpdatePhoto?.invoke(user.memberId, encodedPhoto) { success, msg ->
                    isPhotoSuccess = success
                    photoResultMsg = msg
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Profile Avatar & Header Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = NavyPrimary),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Profile Avatar with Camera Overlay
                Box(
                    contentAlignment = Alignment.BottomEnd,
                    modifier = Modifier.size(96.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .border(3.dp, GoldAccent, CircleShape)
                            .background(MaterialTheme.colorScheme.secondary),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!user.photoUri.isNullOrBlank()) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(user.photoUri)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Profile Picture",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = user.name.take(1).uppercase(),
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                fontSize = 38.sp
                            )
                        }
                    }

                    // Camera Icon Button Overlay
                    Surface(
                        shape = CircleShape,
                        color = GoldAccent,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .size(32.dp)
                            .clickable { imagePickerLauncher.launch("image/*") }
                            .testTag("upload_profile_pic_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = "Upload Profile Photo",
                                tint = Color.Black,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = user.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )

                Text(
                    text = if (user.isAdmin) "Role: System Admin Manager" else "Member ID: ${user.memberId}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = GoldAccent,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Upload / Remove Photo Action Buttons
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { imagePickerLauncher.launch("image/*") },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.2f),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isHindi) "फोटो अपलोड करें" else "Upload Photo",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (!user.photoUri.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = {
                                onUpdatePhoto?.invoke(user.memberId, null) { success, msg ->
                                    isPhotoSuccess = success
                                    photoResultMsg = msg
                                }
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            border = ButtonDefaults.outlinedButtonBorder.copy(
                                brush = androidx.compose.ui.graphics.SolidColor(Color.White.copy(alpha = 0.6f))
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isHindi) "हटाएं" else "Remove",
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                if (photoResultMsg != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = photoResultMsg ?: "",
                        color = if (isPhotoSuccess) EmeraldPaid else MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Change Password / PIN Card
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
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LockReset,
                            contentDescription = null,
                            tint = NavyPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = if (isHindi) "🔐 पासवर्ड / PIN बदलें" else "🔐 Change Password / PIN",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    TextButton(
                        onClick = { isChangingPassword = !isChangingPassword }
                    ) {
                        Text(
                            text = if (isChangingPassword) (if (isHindi) "बंद करें" else "Hide") else (if (isHindi) "बदलें" else "Change"),
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                    }
                }

                if (isChangingPassword) {
                    HorizontalDivider()

                    Text(
                        text = if (isHindi) 
                            "अपने खाते की सुरक्षा के लिए नया पासवर्ड या 4-अंकीय PIN सेट करें:" 
                        else 
                            "Set a new secure password or 4-digit PIN for your account:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Current PIN / Password
                    OutlinedTextField(
                        value = currentPinInput,
                        onValueChange = {
                            currentPinInput = it
                            passwordResultMsg = null
                        },
                        label = { Text(if (isHindi) "वर्तमान पासवर्ड / PIN (Current PIN) *" else "Current Password / PIN *") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("current_pin_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    // New PIN / Password
                    OutlinedTextField(
                        value = newPinInput,
                        onValueChange = {
                            newPinInput = it
                            passwordResultMsg = null
                        },
                        label = { Text(if (isHindi) "नया पासवर्ड / PIN (New PIN) *" else "New Password / PIN *") },
                        leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_pin_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    // Confirm New PIN / Password
                    OutlinedTextField(
                        value = confirmPinInput,
                        onValueChange = {
                            confirmPinInput = it
                            passwordResultMsg = null
                        },
                        label = { Text(if (isHindi) "नए पासवर्ड की पुष्टि करें (Confirm New PIN) *" else "Confirm New Password / PIN *") },
                        leadingIcon = { Icon(Icons.Default.CheckCircleOutline, contentDescription = null) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("confirm_pin_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    if (passwordResultMsg != null) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isPasswordSuccess) EmeraldPaid.copy(alpha = 0.15f) else MaterialTheme.colorScheme.errorContainer
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = passwordResultMsg ?: "",
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isPasswordSuccess) EmeraldPaid else MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }

                    Button(
                        onClick = {
                            onUpdatePassword?.invoke(
                                user.memberId,
                                currentPinInput,
                                newPinInput,
                                confirmPinInput
                            ) { success, msg ->
                                isPasswordSuccess = success
                                passwordResultMsg = msg
                                if (success) {
                                    currentPinInput = ""
                                    newPinInput = ""
                                    confirmPinInput = ""
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_new_password_btn"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isHindi) "पासवर्ड अपडेट करें (Save Password)" else "Update Password",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }

        // Profile Details Card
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
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isHindi) "सदस्य प्रोफ़ाइल जानकारी (Profile Details)" else "Member Profile Details",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                }

                HorizontalDivider()

                ProfileRow(
                    icon = Icons.Default.Person,
                    label = if (isHindi) "सदस्य नाम (Member Name):" else "Member Name:",
                    value = user.name
                )

                ProfileRow(
                    icon = Icons.Default.Badge,
                    label = if (isHindi) "परमानेंट ID (Member ID):" else "Permanent Member ID:",
                    value = user.memberId
                )

                ProfileRow(
                    icon = Icons.Default.Phone,
                    label = if (isHindi) "मोबाइल नंबर (Mobile Number):" else "Mobile Number:",
                    value = user.mobile
                )

                ProfileRow(
                    icon = Icons.Default.CalendarToday,
                    label = if (isHindi) "जुड़ने की तिथि (Joining Date):" else "Joining Date:",
                    value = user.joiningDate
                )

                ProfileRow(
                    icon = Icons.Default.Group,
                    label = if (isHindi) "रेफरल/स्पॉन्सर ID:" else "Sponsor / Referral ID:",
                    value = user.sponsorId ?: "Root Member (Direct)"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Verified, contentDescription = null, tint = NavyPrimary)
                        Text(
                            text = if (isHindi) "खाता स्थिति (Account Status):" else "Account Status:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    StatusBadge(status = user.status)
                }
            }
        }

        // App Theme & Color Customization Card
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
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (isHindi) "ऐप का रंग और थीम (App Colors & Theme)" else "App Colors & Theme",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                HorizontalDivider()

                // Theme Palette Selector Grid
                Text(
                    text = if (isHindi) "रंग थीम चुनें (Choose Color Theme):" else "Choose Theme Color Palette:",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeColorOptionChip(
                        themeKey = "Navy",
                        label = "Navy",
                        color = Color(0xFF0A192F),
                        isSelected = currentTheme == "Navy",
                        onClick = { onSelectTheme("Navy") },
                        modifier = Modifier.weight(1f)
                    )
                    ThemeColorOptionChip(
                        themeKey = "RoyalBlue",
                        label = "Royal Blue",
                        color = Color(0xFF1E3A8A),
                        isSelected = currentTheme == "RoyalBlue",
                        onClick = { onSelectTheme("RoyalBlue") },
                        modifier = Modifier.weight(1f)
                    )
                    ThemeColorOptionChip(
                        themeKey = "Emerald",
                        label = "Emerald",
                        color = Color(0xFF064E3B),
                        isSelected = currentTheme == "Emerald",
                        onClick = { onSelectTheme("Emerald") },
                        modifier = Modifier.weight(1f)
                    )
                    ThemeColorOptionChip(
                        themeKey = "Purple",
                        label = "Purple",
                        color = Color(0xFF4C1D95),
                        isSelected = currentTheme == "Purple",
                        onClick = { onSelectTheme("Purple") },
                        modifier = Modifier.weight(1f)
                    )
                    ThemeColorOptionChip(
                        themeKey = "Sunset",
                        label = "Sunset",
                        color = Color(0xFF78350F),
                        isSelected = currentTheme == "Sunset",
                        onClick = { onSelectTheme("Sunset") },
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = if (isHindi) "ऐप का डिज़ाइन चुनें" else "Choose App Design Style",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
                val designStyles = listOf(
                    "Glassmorphism", "Liquid Clay", "Neumorphism", "Claymorphism",
                    "Maximalism", "Bento Grid", "Spatial UI"
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    designStyles.chunked(2).forEach { styleRow ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            styleRow.forEach { style ->
                                FilterChip(
                                    selected = currentDesign == style,
                                    onClick = { onSelectDesign(style) },
                                    label = { Text(style, fontWeight = FontWeight.SemiBold) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (styleRow.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                // Dark Mode Switch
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
                            imageVector = if (isDarkMode) Icons.Default.DarkMode else Icons.Default.LightMode,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (isHindi) "डार्क मोड (Dark Theme)" else "Dark Theme Mode",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Switch(
                        checked = isDarkMode,
                        onCheckedChange = { onToggleDarkMode() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        }

        // Preference Actions
        OutlinedButton(
            onClick = onToggleLanguage,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Language, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isHindi) "भाषा बदलें (Switch to English)" else "Change Language to हिंदी",
                fontWeight = FontWeight.Bold
            )
        }

        Button(
            onClick = onLogout,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_logout_button"),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Logout, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isHindi) "लॉगआउट करें (Logout)" else "Logout",
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(30.dp))
    }
}

@Composable
private fun ProfileRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ThemeColorOptionChip(
    themeKey: String,
    label: String,
    color: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(10.dp),
        color = if (isSelected) color.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = androidx.compose.foundation.BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) color else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
        )
    ) {
        Column(
            modifier = Modifier.padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontSize = 9.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (isSelected) color else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}


private fun encodeProfilePhoto(context: android.content.Context, uri: Uri): String? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > 640) sampleSize *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val source = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        val scale = minOf(1f, 320f / maxOf(source.width, source.height))
        val bitmap = if (scale < 1f) {
            Bitmap.createScaledBitmap(source, (source.width * scale).toInt().coerceAtLeast(1), (source.height * scale).toInt().coerceAtLeast(1), true)
        } else source

        var result: String? = null
        for (quality in listOf(72, 64, 56, 48, 40)) {
            val output = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
            val encoded = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
            if (encoded.length <= 44_000) {
                result = "data:image/jpeg;base64," + encoded
                break
            }
        }
        if (bitmap !== source) bitmap.recycle()
        source.recycle()
        result
    } catch (_: Exception) {
        null
    }
}
