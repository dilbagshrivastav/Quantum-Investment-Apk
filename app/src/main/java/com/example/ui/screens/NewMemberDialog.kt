package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.NavyPrimary

@Composable
fun NewMemberDialog(
    language: String = "en",
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        mobile: String,
        sponsorId: String?,
        pin: String,
        customMemberId: String?,
        onResult: (Result<String>) -> Unit
    ) -> Unit
) {
    val isHindi = language == "hi"

    var name by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var customId by remember { mutableStateOf("") }
    var sponsorId by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("1234") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        title = {
            Text(
                text = if (isHindi) "➕ नया सदस्य जोड़ें (Add Member)" else "➕ Register New Member",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = NavyPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (errorMessage != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage ?: "",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    SuggestionChip(
                        onClick = {
                            val sampleNames = listOf("Aarav Sharma", "Priya Patel", "Vikram Singh", "Ananya Verma", "Rahul Gupta")
                            val randomIdx = (0..4).random()
                            name = sampleNames[randomIdx]
                            mobile = "98765${(10000..99999).random()}"
                            sponsorId = "QI1001"
                            pin = "1234"
                            customId = ""
                            errorMessage = null
                        },
                        label = { Text(if (isHindi) "⚡ ऑटो-फ़िल सैंपल (Sample)" else "⚡ Auto-Fill Sample Data", fontSize = 11.sp) },
                        modifier = Modifier.testTag("auto_fill_sample_member_chip")
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMessage = null },
                    label = { Text(if (isHindi) "सदस्य का नाम (Member Name) *" else "Member Name *") },
                    singleLine = true,
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_member_name_input"),
                    shape = RoundedCornerShape(8.dp)
                )

                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it; errorMessage = null },
                    label = { Text(if (isHindi) "मोबाइल नंबर (Mobile Number) *" else "Mobile Number *") },
                    singleLine = true,
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_member_mobile_input"),
                    shape = RoundedCornerShape(8.dp)
                )

                OutlinedTextField(
                    value = customId,
                    onValueChange = { customId = it; errorMessage = null },
                    label = { Text(if (isHindi) "Member ID (खाली छोड़ें - ऑटो-जेनरेट ID)" else "Member ID (Leave blank for Auto e.g. QI1007)") },
                    singleLine = true,
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_member_id_input"),
                    shape = RoundedCornerShape(8.dp)
                )

                OutlinedTextField(
                    value = sponsorId,
                    onValueChange = { sponsorId = it; errorMessage = null },
                    label = { Text(if (isHindi) "रेफरल/स्पॉन्सर ID (Sponsor ID)" else "Referral / Sponsor Member ID") },
                    singleLine = true,
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_member_sponsor_input"),
                    shape = RoundedCornerShape(8.dp)
                )

                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it; errorMessage = null },
                    label = { Text(if (isHindi) "लॉगिन PIN/Password *" else "Login Password / PIN *") },
                    singleLine = true,
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_member_pin_input"),
                    shape = RoundedCornerShape(8.dp)
                )

                Text(
                    text = if (isHindi) "✨ रजिस्ट्रेशन के बाद स्वचालित रूप से ₹500 × 24 महीने का प्लान #1 सक्रिय हो जाएगा।" else "✨ Registration will automatically initialize Plan #1 (₹500 × 24 Months).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank() || mobile.isBlank() || pin.isBlank()) {
                        errorMessage = if (isHindi) "कृपया नाम, मोबाइल नंबर और PIN भरें।" else "Please enter Name, Mobile, and Password/PIN"
                    } else {
                        isLoading = true
                        errorMessage = null
                        onConfirm(
                            name,
                            mobile,
                            sponsorId.ifBlank { null },
                            pin,
                            customId.ifBlank { null }
                        ) { result ->
                            isLoading = false
                            result.onSuccess {
                                onDismiss()
                            }.onFailure { err ->
                                errorMessage = err.localizedMessage ?: "Failed to register member"
                            }
                        }
                    }
                },
                enabled = !isLoading,
                modifier = Modifier.testTag("confirm_add_member_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(if (isHindi) "रजिस्टर करें" else "Register Member")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isLoading
            ) {
                Text(if (isHindi) "रद्द करें" else "Cancel")
            }
        }
    )
}
