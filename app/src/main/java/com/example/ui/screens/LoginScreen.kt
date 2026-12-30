package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldLight
import com.example.ui.theme.NavyPrimary
import androidx.compose.ui.text.input.VisualTransformation

import android.content.Context
import androidx.compose.ui.platform.LocalContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    language: String,
    loginError: String?,
    onToggleLanguage: () -> Unit,
    onLoginUser: (String, String) -> Unit,
    onSubmitRegistration: (String, String, String, (Boolean, String) -> Unit) -> Unit,
    onLoginWithFirebaseEmail: (String, String, Boolean) -> Unit,
    onLoginWithGoogleCredentialManager: (Context) -> Unit,
    onLoginAdmin: (String, String) -> Unit,
    onClearError: () -> Unit,
    currentDesign: String = "Premium Corporate",
    savedAdminUsername: String = "",
    onSelectDesign: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var memberIdInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isAdminMode by remember { mutableStateOf(false) }
    var showRegistration by remember { mutableStateOf(false) }
    var registrationName by remember { mutableStateOf(\"\") }
    var registrationMobile by remember { mutableStateOf(\"\") }
    var registrationMessage by remember { mutableStateOf(\"\") }
    var registrationLoading by remember { mutableStateOf(false) }
    val invitationToken = remember { (context as? android.app.Activity)?.intent?.data?.getQueryParameter(\"invite\").orEmpty() }
    var adminUsernameInput by remember(savedAdminUsername) { mutableStateOf(savedAdminUsername) }
    var adminPasswordInput by remember { mutableStateOf("") }
    var adminPasswordVisible by remember { mutableStateOf(false) }

    val isHindi = language == "hi"

    // Dynamically select the header image based on the current month for events/festivals
    val today = java.time.LocalDate.now()
    val currentMonth = today.monthValue
    val currentDay = today.dayOfMonth
    val headerImageRes = when {
        currentMonth == 12 && currentDay in 20..26 -> R.drawable.login_header_christmas
        (currentMonth == 12 && currentDay >= 27) || (currentMonth == 1 && currentDay <= 3) -> R.drawable.login_header_newyear
        currentMonth == 1 && currentDay in 10..14 -> R.drawable.login_header_lohri
        currentMonth == 3 -> R.drawable.login_header_holi_1787113523933
        currentMonth == 8 -> R.drawable.login_header_august_1787113539085
        currentMonth == 10 || currentMonth == 11 -> R.drawable.login_header_diwali_1787113507193
        else -> R.drawable.login_header_illustration_1787108000020
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        // Hero Top Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
        ) {
            Image(
                painter = painterResource(id = headerImageRes),
                contentDescription = "Header Background",
                modifier = Modifier.fillMaxSize(),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop
            )
            // Overlay to ensure text readability
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.4f))
            )
            
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 36.dp, bottom = 28.dp, start = 20.dp, end = 20.dp)
            ) {
                // Language Toggle Top-Right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(GoldAccent),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "QI",
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontSize = 22.sp
                        )
                    }

                    OutlinedButton(
                        onClick = onToggleLanguage,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldLight),
                        border = ButtonDefaults.outlinedButtonBorder.copy(
                            brush = androidx.compose.ui.graphics.SolidColor(GoldAccent)
                        ),
                        modifier = Modifier.testTag("login_lang_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = "Language",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isHindi) "English" else "हिंदी", fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "QUANTUM INVESTMENT",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    letterSpacing = 1.5.sp
                )

                Text(
                    text = if (isHindi) "24-महीने ₹500 प्लान रिकॉर्ड प्रबंधन" else "24-Month ₹500 Plan Member Portal",
                    style = MaterialTheme.typography.bodyMedium,
                    color = GoldLight,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Spacer(Modifier.height(12.dp))

        // Main Login Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp)
            ) {
                // Title
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountCircle,
                        contentDescription = null,
                        tint = NavyPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = if (isHindi) "खाता लॉगिन (Member Sign In)" else "Sign In to Account",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (loginError != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = loginError,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                if (isAdminMode) {
                    OutlinedTextField(
                        value = adminUsernameInput,
                        onValueChange = { adminUsernameInput = it; onClearError() },
                        label = { Text(if (isHindi) "एडमिन यूजरनेम *" else "Admin Username *") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = NavyPrimary) },
                        modifier = Modifier.fillMaxWidth().testTag("admin_username_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = adminPasswordInput,
                        onValueChange = { adminPasswordInput = it; onClearError() },
                        label = { Text(if (isHindi) "एडमिन पासवर्ड *" else "Admin Password *") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = NavyPrimary) },
                        trailingIcon = {
                            IconButton(onClick = { adminPasswordVisible = !adminPasswordVisible }) {
                                Icon(
                                    imageVector = if (adminPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = if (adminPasswordVisible) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (adminPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth().testTag("admin_password_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                } else {
                    OutlinedTextField(
                        value = memberIdInput,
                        onValueChange = { memberIdInput = it; onClearError() },
                        label = { Text(if (isHindi) "सदस्य ID / मोबाइल / नाम" else "Member ID / Mobile / Name") },
                        leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null, tint = NavyPrimary) },
                        modifier = Modifier.fillMaxWidth().testTag("member_id_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it; onClearError() },
                        label = { Text(if (isHindi) "पासवर्ड / PIN *" else "Password / PIN *") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = NavyPrimary) },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth().testTag("member_pin_input"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        if (isAdminMode) onLoginAdmin(adminUsernameInput.trim(), adminPasswordInput)
                        else onLoginUser(memberIdInput, passwordInput)
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("login_submit_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Login, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isHindi) "लॉगिन करें" else "Sign In", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                if (!isAdminMode) {
                    TextButton(
                        onClick = {
                            registrationMessage = if (invitationToken.isBlank()) {
                                if (isHindi) "यह सुविधा केवल आमंत्रण लिंक से उपलब्ध है। Main Admin से invitation link लें।"
                                else "Registration is invitation-only. Please open your personal invitation link from the Main Admin."
                            } else ""
                            showRegistration = true
                        },
                        modifier = Modifier.fillMaxWidth().testTag("new_registration_button")
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isHindi) "नया रजिस्ट्रेशन" else "New Registration")
                    }
                }
                TextButton(
                    onClick = {
                        isAdminMode = !isAdminMode
                        onClearError()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (isAdminMode) {
                            if (isHindi) "सदस्य लॉगिन पर वापस जाएं" else "Switch to Member Login"
                        } else {
                            if (isHindi) "एडमिन लॉगिन" else "Admin Login"
                        }
                    )
                }
            }
        }

        if (showRegistration) {
            AlertDialog(
                onDismissRequest = { if (!registrationLoading) showRegistration = false },
                title = { Text(if (isHindi) "नया सदस्य रजिस्ट्रेशन" else "New Member Registration") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(if (isHindi) "केवल नाम और मोबाइल नंबर भरें। OTP की जरूरत नहीं है। आवेदन Main Admin की मंजूरी के बाद सक्रिय होगा।" else "Enter only your name and mobile number. No OTP is required. Your account becomes active after Main Admin approval.")
                        OutlinedTextField(
                            value = registrationName,
                            onValueChange = { registrationName = it },
                            label = { Text(if (isHindi) "पूरा नाम" else "Full name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = registrationMobile,
                            onValueChange = { registrationMobile = it.filter { ch -> ch.isDigit() || ch == '+' }.take(16) },
                            label = { Text(if (isHindi) "मोबाइल नंबर" else "Mobile number") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (registrationMessage.isNotBlank()) {
                            Text(registrationMessage, color = if (registrationMessage.startsWith("Request submitted") || registrationMessage.startsWith("आवेदन")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !registrationLoading && invitationToken.isNotBlank() && registrationName.trim().length >= 2 && registrationMobile.filter(Char::isDigit).length in 10..15,
                        onClick = {
                            registrationLoading = true
                            registrationMessage = ""
                            onSubmitRegistration(registrationName, registrationMobile, invitationToken) { ok, message ->
                                registrationLoading = false
                                registrationMessage = if (ok) (if (isHindi) "आवेदन जमा हो गया। " else "Request submitted. ") + message else message
                            }
                        }
                    ) { Text(if (registrationLoading) "Please wait…" else if (isHindi) "आवेदन भेजें" else "Submit request") }
                },
                dismissButton = {
                    TextButton(onClick = { showRegistration = false }, enabled = !registrationLoading) {
                        Text(if (isHindi) "बंद करें" else "Close")
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
