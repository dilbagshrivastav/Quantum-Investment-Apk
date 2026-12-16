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
    onDismiss: () -> Unit,
    onConfirm: (startDate: String) -> Unit
) {
    val isHindi = language == "hi"
    val today = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
    var startDateInput by remember { mutableStateOf(today) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isHindi) "नया प्लान सक्रिय करें (Activate New Plan)" else "Activate New Plan #${nextPlanNumber}",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = NavyPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Member: ${member.name} (${member.memberId})",
                    fontWeight = FontWeight.Bold,
                    color = NavyPrimary
                )

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Plan #${nextPlanNumber} Overview:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("• Monthly Installment: ₹500")
                        Text("• Duration: 24 Months")
                        Text("• Total Planned Amount: ₹12,000")
                    }
                }

                OutlinedTextField(
                    value = startDateInput,
                    onValueChange = { startDateInput = it },
                    label = { Text(if (isHindi) "प्रारंभ तिथि (Start Date DD-MM-YYYY)" else "Plan Start Date (DD-MM-YYYY)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_plan_start_date"),
                    shape = RoundedCornerShape(8.dp)
                )

                Text(
                    text = if (isHindi) "पुराने प्लान्स सुरक्षित रहेंगे और डिलीट नहीं होंगे।" else "Previous plans will be preserved safely in Plan History.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(startDateInput)
                    onDismiss()
                },
                modifier = Modifier.testTag("confirm_activate_plan_button")
            ) {
                Text(if (isHindi) "नया प्लान सक्रिय करें" else "Activate Plan #$nextPlanNumber")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isHindi) "रद्द करें" else "Cancel")
            }
        }
    )
}
