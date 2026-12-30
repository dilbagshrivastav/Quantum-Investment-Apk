package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.viewmodel.SchemeModel

@Composable
fun AdminSchemeCatalogScreen(
    schemes: List<SchemeModel>,
    language: String,
    onSave: (SchemeModel) -> Unit
) {
    val hi = language == "hi"
    var editing by remember { mutableStateOf<SchemeModel?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                if (hi) "स्कीम / प्लान प्रबंधन" else "Scheme & Plan Catalogue",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                if (hi) "यहाँ नई स्कीम जोड़ें। सेव होने पर रिकॉर्ड Google Sheet में जाएगा।"
                else "Create and manage plan offers here. Saved schemes are stored in Google Sheets.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = { editing = null; showEditor = true },
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (hi) "नई स्कीम जोड़ें" else "Add New Scheme")
            }
        }
        if (schemes.isEmpty()) {
            item {
                Card {
                    Text(
                        if (hi) "अभी कोई स्कीम नहीं है। नई स्कीम जोड़ें।" else "No schemes yet. Add your first scheme.",
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        }
        items(schemes, key = { it.schemeId.ifBlank { it.name } }) { scheme ->
            Card(shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(scheme.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(scheme.status, color = if (scheme.status.equals("Active", true)) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                    }
                    Text("₹${scheme.monthlyAmount.toLong()} × ${scheme.durationMonths} months = ₹${(scheme.monthlyAmount * scheme.durationMonths).toLong()}")
                    if (scheme.expectedReturn > 0) Text((if (hi) "अनुमानित रिटर्न: " else "Expected return: ") + "${scheme.expectedReturn}%")
                    if (scheme.description.isNotBlank()) Text(scheme.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { editing = scheme; showEditor = true }) {
                        Icon(Icons.Default.Edit, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (hi) "बदलें" else "Edit")
                    }
                }
            }
        }
    }

    if (showEditor) {
        var name by remember(editing) { mutableStateOf(editing?.name.orEmpty()) }
        var amount by remember(editing) { mutableStateOf(editing?.monthlyAmount?.toLong()?.toString().orEmpty()) }
        var duration by remember(editing) { mutableStateOf(editing?.durationMonths?.toString().orEmpty()) }
        var returnRate by remember(editing) { mutableStateOf(editing?.expectedReturn?.toString().orEmpty()) }
        var description by remember(editing) { mutableStateOf(editing?.description.orEmpty()) }
        var active by remember(editing) { mutableStateOf(editing?.status != "Inactive") }
        val valid = name.isNotBlank() && (amount.toDoubleOrNull() ?: 0.0) > 0 &&
            (duration.toIntOrNull() ?: 0) in 1..600 && (returnRate.toDoubleOrNull() ?: 0.0) in 0.0..1000.0

        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (hi) "स्कीम विवरण" else "Scheme Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text(if (hi) "स्कीम का नाम" else "Scheme name") }, singleLine = true)
                    OutlinedTextField(amount, { amount = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text(if (hi) "मासिक राशि (₹)" else "Monthly amount (₹)") }, singleLine = true)
                    OutlinedTextField(duration, { duration = it.filter(Char::isDigit) }, label = { Text(if (hi) "अवधि (महीने)" else "Duration (months)") }, singleLine = true)
                    OutlinedTextField(returnRate, { returnRate = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text(if (hi) "अनुमानित रिटर्न % (वैकल्पिक)" else "Expected return % (optional)") }, singleLine = true)
                    OutlinedTextField(description, { description = it }, label = { Text(if (hi) "विवरण" else "Description") }, minLines = 2)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (hi) "सक्रिय रखें" else "Active")
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                    Text(
                        if (hi) "यह स्कीम ऑफर की परिभाषा है; सदस्य की किस्तें अलग Plans रिकॉर्ड में रहेंगी।"
                        else "This defines the offer. Individual member enrollments remain separate Plan records.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = valid,
                    onClick = {
                        onSave(
                            SchemeModel(
                                schemeId = editing?.schemeId.orEmpty(),
                                name = name.trim(),
                                monthlyAmount = amount.toDouble(),
                                durationMonths = duration.toInt(),
                                expectedReturn = returnRate.toDoubleOrNull() ?: 0.0,
                                description = description.trim(),
                                status = if (active) "Active" else "Inactive"
                            )
                        )
                        showEditor = false
                    }
                ) { Text(if (hi) "Google Sheet में सेव करें" else "Save to Google Sheet") }
            },
            dismissButton = { TextButton(onClick = { showEditor = false }) { Text(if (hi) "रद्द करें" else "Cancel") } }
        )
    }
}
