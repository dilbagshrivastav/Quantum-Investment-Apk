package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.MemberEntity
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PayCommissionDialog(
    member: MemberEntity,
    earnedCommission: Int,
    language: String = "en",
    onDismiss: () -> Unit,
    onConfirmPay: (memberId: String, paidAmount: Double) -> Unit
) {
    val isHindi = language == "hi"
    val pendingBalance = maxOf(0, earnedCommission - member.paidCommission.toInt())

    var paidAmountInput by remember { mutableStateOf(member.paidCommission.toInt().toString()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Payments, contentDescription = null, tint = NavyPrimary)
                Text(
                    text = if (isHindi) "रेफरल कमीशन भुगतान प्रबंधन" else "Manage Referral Commission Payout",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Member Info Header Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "${member.name} (${member.memberId})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                        Text(
                            text = "Mobile: ${member.mobile} | Joined: ${member.joiningDate}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Financial Overview Metrics Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Total Earned Card
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = GoldAccent.copy(alpha = 0.15f))
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                if (isHindi) "कुल अर्जित" else "Total Earned",
                                fontSize = 10.sp,
                                color = NavyPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "₹$earnedCommission",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary
                            )
                        }
                    }

                    // Already Paid Card
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = EmeraldPaid.copy(alpha = 0.15f))
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                if (isHindi) "भुगतान किया" else "Paid Commission",
                                fontSize = 10.sp,
                                color = EmeraldPaid,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "₹${member.paidCommission.toInt()}",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldPaid
                            )
                        }
                    }

                    // Pending Balance Card
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                if (isHindi) "शेष बकाया" else "Pending Payout",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "₹$pendingBalance",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                // Amount Input
                OutlinedTextField(
                    value = paidAmountInput,
                    onValueChange = {
                        paidAmountInput = it
                        errorMessage = null
                    },
                    label = { Text(if (isHindi) "कुल भुगतान की गई राशि (₹) *" else "Total Paid Commission Amount (₹) *") },
                    leadingIcon = { Icon(Icons.Default.AttachMoney, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("paid_commission_amount_input")
                )

                // Quick Action Presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { paidAmountInput = earnedCommission.toString() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(if (isHindi) "पूरा ₹$earnedCommission" else "Full ₹$earnedCommission", fontSize = 10.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            val curr = paidAmountInput.toDoubleOrNull() ?: 0.0
                            paidAmountInput = (curr + 50).toInt().toString()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("+ ₹50", fontSize = 10.sp)
                    }

                    OutlinedButton(
                        onClick = { paidAmountInput = "0" },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(if (isHindi) "रीसेट ₹0" else "Reset ₹0", fontSize = 10.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = paidAmountInput.toDoubleOrNull()
                    if (amount == null || amount < 0) {
                        errorMessage = if (isHindi) "कृपया सही राशि दर्ज करें" else "Please enter a valid non-negative amount"
                        return@Button
                    }
                    onConfirmPay(member.memberId, amount)
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid),
                modifier = Modifier.testTag("save_commission_payout_button")
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isHindi) "भुगतान अपडेट करें" else "Save Commission Payout")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(if (isHindi) "रद्द करें" else "Cancel")
            }
        }
    )
}
