package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.pow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorsScreen(language: String) {
    val hi = language == "hi"
    var selected by remember { mutableStateOf("SIP") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(if (hi) "कैलकुलेटर" else "Calculators", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            SegmentedButton(selected == "Basic", onClick = { selected = "Basic" }, shape = SegmentedButtonDefaults.itemShape(0, 2)) {
                Text(if (hi) "साधारण" else "Basic")
            }
            SegmentedButton(selected == "SIP", onClick = { selected = "SIP" }, shape = SegmentedButtonDefaults.itemShape(1, 2)) {
                Text("SIP")
            }
        }
        if (selected == "Basic") BasicCalculator(hi) else SipCalculator(hi)
    }
}

@Composable
private fun BasicCalculator(hi: Boolean) {
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    var operation by remember { mutableStateOf("+") }
    val a = first.toDoubleOrNull()
    val b = second.toDoubleOrNull()
    val result = if (a != null && b != null) when (operation) {
        "+" -> a + b
        "-" -> a - b
        "×" -> a * b
        "÷" -> if (b != 0.0) a / b else null
        else -> null
    } else null
    Card {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (hi) "साधारण कैलकुलेटर" else "Basic Calculator", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(first, { first = it.filter { c -> c.isDigit() || c == '.' } }, Modifier.fillMaxWidth(), label = { Text(if (hi) "पहली संख्या" else "First number") }, singleLine = true)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("+", "-", "×", "÷").forEachIndexed { index, op ->
                    SegmentedButton(operation == op, onClick = { operation = op }, shape = SegmentedButtonDefaults.itemShape(index, 4)) { Text(op) }
                }
            }
            OutlinedTextField(second, { second = it.filter { c -> c.isDigit() || c == '.' } }, Modifier.fillMaxWidth(), label = { Text(if (hi) "दूसरी संख्या" else "Second number") }, singleLine = true)
            Text(
                (if (hi) "परिणाम: " else "Result: ") + (result?.let { String.format(Locale.US, "%,.4f", it).trimEnd('0').trimEnd('.') } ?: "—"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun SipCalculator(hi: Boolean) {
    var monthly by remember { mutableStateOf("1000") }
    var years by remember { mutableStateOf("10") }
    var annualRate by remember { mutableStateOf("12") }
    val p = monthly.toDoubleOrNull() ?: 0.0
    val y = years.toIntOrNull() ?: 0
    val r = annualRate.toDoubleOrNull() ?: 0.0
    val months = (y * 12).coerceIn(0, 1200)
    val monthlyRate = r / 1200.0
    val invested = p * months
    val futureValue = when {
        p <= 0 || months <= 0 || r < 0 -> 0.0
        monthlyRate == 0.0 -> invested
        else -> p * (((1 + monthlyRate).pow(months) - 1) / monthlyRate) * (1 + monthlyRate)
    }
    val fmt = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply { maximumFractionDigits = 0 }
    Card {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (hi) "SIP कैलकुलेटर" else "SIP Calculator", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(monthly, { monthly = it.filter(Char::isDigit) }, Modifier.fillMaxWidth(), label = { Text(if (hi) "मासिक निवेश (₹)" else "Monthly investment (₹)") }, singleLine = true)
            OutlinedTextField(years, { years = it.filter(Char::isDigit) }, Modifier.fillMaxWidth(), label = { Text(if (hi) "अवधि (वर्ष)" else "Duration (years)") }, singleLine = true)
            OutlinedTextField(annualRate, { annualRate = it.filter { c -> c.isDigit() || c == '.' } }, Modifier.fillMaxWidth(), label = { Text(if (hi) "अनुमानित सालाना रिटर्न (%)" else "Expected annual return (%)") }, singleLine = true)
            Divider()
            ResultRow(if (hi) "कुल निवेश" else "Total invested", fmt.format(invested))
            ResultRow(if (hi) "अनुमानित मूल्य" else "Estimated value", fmt.format(futureValue))
            ResultRow(if (hi) "अनुमानित लाभ" else "Estimated gain", fmt.format((futureValue - invested).coerceAtLeast(0.0)), true)
            Text(
                if (hi) "यह अनुमान है, गारंटीड रिटर्न नहीं। वास्तविक परिणाम बाजार पर निर्भर करेंगे।"
                else "Illustration only, not a guaranteed return. Actual results depend on market performance.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ResultRow(label: String, value: String, emphasize: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Medium, color = if (emphasize) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
    }
}
