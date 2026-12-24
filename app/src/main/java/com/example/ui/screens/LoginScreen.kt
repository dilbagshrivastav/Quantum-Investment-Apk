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
    onLoginWithFirebaseEmail: (String, String, Boolean) -> Unit,
    onLoginWithGoogleCredentialManager: (Context) -> Unit,
    onLoginAdmin: (String, String) -> Unit,
    sheetUrl: String,
    onUpdateSheetUrl: (String) -> Unit,
    onClearError: () -> Unit,
    currentDesign: String = "Bento Grid",
    onSelectDesign: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var memberIdInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isAdminMode by remember { mutableStateOf(false) }
    var adminUsernameInput by remember { mutableStateOf("") }
    var adminPasswordInput by remember { mutableStateOf("") }
    var adminPasswordVisible by remember { mutableStateOf(false) }
    var showSheetUrlDialog by remember { mutableStateOf(false) }
    var sheetUrlInput by remember { mutableStateOf("") }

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

        LoginThemeGallery(currentDesign, onSelectDesign, isHindi)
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

                OutlinedTextField(
                    value = memberIdInput,
                    onValueChange = { memberIdInput = it; onClearError() },
                    label = { Text(if (isHindi) "सदस्य ID / मोबाइल / नाम (एडमिन के लिए खाली छोड़ें)" else "Member ID / Mobile / Name (leave blank for Admin)") },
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

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        if (memberIdInput.isBlank()) onLoginAdmin("", passwordInput)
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
            }
        }

        TextButton(
            onClick = {
                sheetUrlInput = sheetUrl
                showSheetUrlDialog = true
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (sheetUrl.isBlank()) {
                    if (isHindi) "Google Sheet URL सेट करें" else "Configure Google Sheet URL"
                } else {
                    if (isHindi) "Google Sheet URL बदलें" else "Change Google Sheet URL"
                }
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
    }



    if (showSheetUrlDialog) {
        AlertDialog(
            onDismissRequest = { showSheetUrlDialog = false },
            title = { Text(if (isHindi) "Google Sheet कनेक्शन" else "Google Sheet Connection") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (isHindi) "Apps Script Web App URL डालें। URL /exec पर समाप्त होना चाहिए।" else "Enter the Apps Script Web App URL. It must end with /exec.")
                    OutlinedTextField(
                        value = sheetUrlInput,
                        onValueChange = { sheetUrlInput = it },
                        label = { Text("Web App URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateSheetUrl(sheetUrlInput.trim())
                    showSheetUrlDialog = false
                }) { Text(if (isHindi) "सेव करें" else "Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSheetUrlDialog = false }) { Text(if (isHindi) "रद्द करें" else "Cancel") }
            }
        )
    }
}

@Composable
private fun LoginThemeGallery(currentDesign:String,onSelectDesign:(String)->Unit,isHindi:Boolean) {
    val choices=listOf(Triple("Glassmorphism","✧",Color(0xFF287BEE)),Triple("Liquid Clay","💧",Color(0xFF12AFC1)),Triple("Neumorphism","◉",Color(0xFF8794AD)),Triple("Claymorphism","▣",Color(0xFFE58A48)),Triple("Maximalism","✹",Color(0xFFB12BDB)),Triple("Bento Grid","▦",Color(0xFF326CE5)),Triple("Spatial UI","◇",Color(0xFF159A87)))
    Card(Modifier.fillMaxWidth().padding(horizontal=16.dp),shape=RoundedCornerShape(24.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),elevation=CardDefaults.cardElevation(5.dp)) {
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Icon(Icons.Default.Palette,null,tint=MaterialTheme.colorScheme.primary); Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(if(isHindi)"पूरी ऐप की थीम चुनें" else "Choose your app-wide theme",fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.titleMedium)
                    Text(if(isHindi)"लॉगिन से पहले भी थीम बदलें" else "Change the look before signing in",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Default.AutoAwesome,null,tint=Color(0xFFE3A52C))
            }
            choices.chunked(2).forEach { row->Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                row.forEach{(name,emoji,accent)->
                    val selected=currentDesign==name
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(15.dp)).background(Brush.linearGradient(listOf(accent.copy(alpha=.24f),accent.copy(alpha=.07f)))).border(if(selected)2.dp else 1.dp,if(selected)accent else accent.copy(alpha=.4f),RoundedCornerShape(15.dp)).clickable{onSelectDesign(name)}.padding(10.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                        Text(emoji,fontSize=22.sp); Text(name,style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.Bold,textAlign=TextAlign.Center)
                        if(selected) Text(if(isHindi)"✓ चुनी गई" else "✓ Selected",color=accent,fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.labelSmall)
                    }
                }
                if(row.size==1) Spacer(Modifier.weight(1f))
            }}
        }
    }
}

