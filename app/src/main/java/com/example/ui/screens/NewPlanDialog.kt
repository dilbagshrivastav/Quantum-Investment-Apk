package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.MemberEntity
import com.example.ui.theme.NavyPrimary
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun NewPlanDialog(
    member: MemberEntity,
    nextPlanNumber: Int,
    language: String = "en",
    schemes: List<com.example.ui.viewmodel.SchemeModel> = emptyList(),
    onDismiss: () -> Unit,
    onConfirm: (startDate: String, monthlyAmount: Double, durationMonths: Int) -> Unit
) {
    val isHindi = language == "hi"
    val today = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
    val activeSchemes = schemes.filter { it.status.equals("Active", true) }
    var selectedScheme by remember(schemes) { mutableStateOf(activeSchemes.firstOrNull()) }
    var menuExpanded by remember { mutableStateOf(false) }
    var startDateInput by remember { mutableStateOf(today) }
    var amountInput by remember(selectedScheme) { mutableStateOf(selectedScheme?.monthlyAmount?.toLong()?.toString() ?: "500") }
    var durationInput by remember(selectedScheme) { mutableStateOf(selectedScheme?.durationMonths?.toString() ?: "24") }
    val amount = amountInput.toDoubleOrNull() ?: 0.0
    val duration = durationInput.toIntOrNull() ?: 0
    val valid = amount > 0 && duration in 1..600 && startDateInput.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isHindi) "नया प्लान सक्रिय करें" else "Activate New Plan #$nextPlanNumber",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = NavyPrimary
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("Member: ${member.name} (${member.memberId})", fontWeight = FontWeight.Bold, color = NavyPrimary)
                if (activeSchemes.isNotEmpty()) {
                    Box {
                        OutlinedButton(onClick = { menuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(selectedScheme?.name ?: if (isHindi) "स्कीम चुनें" else "Choose a scheme")
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            activeSchemes.forEach { scheme ->
                                DropdownMenuItem(
                                    text = { Text("${scheme.name} — ₹${scheme.monthlyAmount.toLong()} / ${scheme.durationMonths} months") },
                                    onClick = {
                                        selectedScheme = scheme
                                        amountInput = scheme.monthlyAmount.toLong().toString()
                                        durationInput = scheme.durationMonths.toString()
                                        menuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        if (isHindi) "पहले Admin → स्कीम / प्लान में स्कीम बनाएं, या नीचे राशि और अवधि भरें।"
                        else "No active catalogue scheme yet. You can enter a custom amount and duration below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text(if (isHindi) "मासिक किस्त (₹)" else "Monthly installment (₹)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = durationInput,
                    onValueChange = { durationInput = it.filter(Char::isDigit) },
                    label = { Text(if (isHindi) "अवधि (महीने)" else "Duration (months)") },
                    singleLine = true
                )
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(if (isHindi) "कुल जमा राशि" else "Total planned contribution", fontWeight = FontWeight.SemiBold)
                        Text("₹${(amount * duration).toLong()}", style = MaterialTheme.typography.titleLarge, color = NavyPrimary)
                    }
                }
                OutlinedTextField(
                    value = startDateInput,
                    onValueChange = { startDateInput = it },
                    label = { Text(if (isHindi) "प्रारंभ तिथि (DD-MM-YYYY)" else "Plan start date (DD-MM-YYYY)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_plan_start_date")
                )
                Text(
                    if (isHindi) "पुराने प्लान सुरक्षित रहेंगे। नया प्लान अलग रिकॉर्ड बनेगा।"
                    else "Previous plans are preserved. This creates a separate plan record.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                enabled = valid,
                onClick = { onConfirm(startDateInput, amount, duration); onDismiss() },
                modifier = Modifier.testTag("confirm_activate_plan_button")
            ) { Text(if (isHindi) "नया प्लान सक्रिय करें" else "Activate Plan #$nextPlanNumber") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (isHindi) "रद्द करें" else "Cancel") } }
    )
}
