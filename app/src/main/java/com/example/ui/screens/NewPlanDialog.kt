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
    var startDateInput by remember { mutableStateOf(today) }
    var amountInput by remember { mutableStateOf("500") }
    var durationInput by remember { mutableStateOf("24") }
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
                Text(
                    if (isHindi) "नया प्लान Admin द्वारा राशि और अवधि भरकर बनाया जाएगा।"
                    else "Admin enters the amount and duration for each new plan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
