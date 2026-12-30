package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.InstallmentEntity
import com.example.data.db.MemberEntity
import com.example.ui.components.StatusBadge
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.NavyPrimary
import com.example.util.WhatsAppHelper

@Composable
fun PaymentDetailDialog(
    installment: InstallmentEntity,
    member: MemberEntity? = null,
    totalPaidMonths: Int = 0,
    totalPaidAmount: Int = 0,
    remainingAmount: Int = 0,
    isAdmin: Boolean = false,
    language: String = "hi",
    onDismiss: () -> Unit,
    onUpdateStatus: (InstallmentEntity, String, String?, String?, String?) -> Unit
) {
    val context = LocalContext.current
    val isHindi = language == "hi"

    var selectedStatus by remember { mutableStateOf(installment.status) }
    var paymentDateInput by remember { mutableStateOf(installment.paymentDate ?: "09-08-2026") }
    var txnInput by remember { mutableStateOf(installment.transactionNumber ?: "TXN${System.currentTimeMillis() % 100000}") }
    var remarksInput by remember { mutableStateOf(installment.remarks ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isHindi) "महीना ${installment.monthNumber} भुगतान विवरण" else "Month ${installment.monthNumber} Installment",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = NavyPrimary
                )
                StatusBadge(status = installment.status)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalDivider()

                if (member != null) {
                    DetailRow(
                        label = if (isHindi) "सदस्य नाम / ID:" else "Member Name / ID:",
                        value = "${member.name} (${member.memberId})"
                    )
                    DetailRow(
                        label = if (isHindi) "मोबाइल नंबर:" else "Mobile Number:",
                        value = member.mobile
                    )
                }

                DetailRow(
                    label = if (isHindi) "किश्त की राशि (Amount):" else "Installment Amount:",
                    value = "₹${installment.amount.toInt()}"
                )

                DetailRow(
                    label = if (isHindi) "देय तिथि (Due Date):" else "Due Date:",
                    value = installment.dueDate
                )

                if (installment.status == "Paid") {
                    DetailRow(
                        label = if (isHindi) "भुगतान तिथि (Payment Date):" else "Payment Date:",
                        value = installment.paymentDate ?: "N/A"
                    )

                    DetailRow(
                        label = if (isHindi) "लेन-देन रसीद सं. (Txn/Receipt #):" else "Transaction / Receipt #:",
                        value = installment.transactionNumber ?: "N/A"
                    )

                    if (!installment.remarks.isNull_Blank()) {
                        DetailRow(
                            label = if (isHindi) "टिप्पणी (Remarks):" else "Remarks:",
                            value = installment.remarks ?: ""
                        )
                    }

                    // Direct WhatsApp Share Button for Paid Installments
                    if (member != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = {
                                WhatsAppHelper.sendPaymentReceipt(
                                    context = context,
                                    member = member,
                                    installment = installment,
                                    totalPaidMonths = totalPaidMonths,
                                    totalPaidAmount = totalPaidAmount,
                                    remainingAmount = remainingAmount,
                                    isHindi = isHindi
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("whatsapp_receipt_button"),
                            contentPadding = PaddingValues(vertical = 10.dp)
                        ) {
                            Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isHindi) "📲 सदस्य को WhatsApp रसीद भेजें" else "📲 Send Receipt on WhatsApp",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (isAdmin) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (isHindi) "एडमिन संपादन (Admin Status Update):" else "Admin Update Payment:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = NavyPrimary
                    )

                    // Status Dropdown / Segmented Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Paid", "Pending", "Unpaid").forEach { st ->
                            FilterChip(
                                selected = selectedStatus == st,
                                onClick = { selectedStatus = st },
                                label = { Text(st) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("status_chip_$st")
                            )
                        }
                    }

                    if (selectedStatus == "Paid") {
                        OutlinedTextField(
                            value = paymentDateInput,
                            onValueChange = { paymentDateInput = it },
                            label = { Text(if (isHindi) "भुगतान तिथि (DD-MM-YYYY)" else "Payment Date") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        )

                        OutlinedTextField(
                            value = txnInput,
                            onValueChange = { txnInput = it },
                            label = { Text(if (isHindi) "रसीद / Txn ID" else "Txn / Receipt No.") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        )

                        OutlinedTextField(
                            value = remarksInput,
                            onValueChange = { remarksInput = it },
                            label = { Text(if (isHindi) "टिप्पणी (उदा. UPI / Cash)" else "Remarks (e.g. UPI / Cash)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (isAdmin) {
                Button(
                    onClick = {
                        val updatedInst = installment.copy(
                            status = selectedStatus,
                            paymentDate = if (selectedStatus == "Paid") paymentDateInput else null,
                            transactionNumber = if (selectedStatus == "Paid") txnInput else null,
                            remarks = remarksInput
                        )
                        onUpdateStatus(
                            installment,
                            selectedStatus,
                            paymentDateInput,
                            txnInput,
                            remarksInput
                        )
                        // If updated to Paid and member is available, trigger WhatsApp receipt
                        if (selectedStatus == "Paid" && member != null) {
                            WhatsAppHelper.sendPaymentReceipt(
                                context = context,
                                member = member,
                                installment = updatedInst,
                                totalPaidMonths = if (totalPaidMonths > 0) totalPaidMonths else 1,
                                totalPaidAmount = if (totalPaidAmount > 0) totalPaidAmount else updatedInst.amount.toInt(),
                                remainingAmount = remainingAmount,
                                isHindi = isHindi
                            )
                        }
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid),
                    modifier = Modifier.testTag("save_installment_button")
                ) {
                    Text(if (isHindi) "सहेजें एवं WhatsApp भेजें" else "Save & Send Receipt")
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text(if (isHindi) "बंद करें" else "Close")
                }
            }
        },
        dismissButton = {
            if (isAdmin) {
                TextButton(onClick = onDismiss) {
                    Text(if (isHindi) "रद्द करें" else "Cancel")
                }
            }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = NavyPrimary
        )
    }
}

private fun String?.isNull_Blank(): Boolean = this == null || this.isBlank()
