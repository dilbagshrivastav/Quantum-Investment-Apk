package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FinanceHomeScreen(onOpen: (String) -> Unit) {
    val items = listOf(
        Triple("₹500 Plan", "Installments, plan history and maturity details", Icons.Default.Savings) to "plan",
        Triple("Trading", "Trading statements and monthly reports", Icons.Default.ShowChart) to "trading",
        Triple("SIP & Portfolio", "Holdings, assets and investment transactions", Icons.Default.AccountBalance) to "portfolio",
        Triple("Commission Reports", "₹500 Plan commission records", Icons.Default.AccountTree) to "commission",
        Triple("Trading Reports", "Trading income and referral records", Icons.Default.BarChart) to "trading",
        Triple("Payment History", "Your recorded plan payments", Icons.Default.ReceiptLong) to "payments",
        Triple("Finance Statements", "Portfolio and trading statements", Icons.Default.Description) to "statement",
        Triple("Calculators", "Financial and investment calculators", Icons.Default.Calculate) to "calculator"
    )
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color.Transparent)) {
                Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF102A43), Color(0xFF24536B), Color(0xFFB28A4A)))).padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("FINANCE OVERVIEW", color = Color(0xFFF5D99B), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                    Text("Your money, clearly organised.", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("₹500 Plan and Trading records remain separate. Only the overview may show combined totals.", color = Color.White.copy(alpha = .85f), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item { Text("Finance Services", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        items.chunked(2).forEach { pair ->
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { (item, destination) ->
                        Card(Modifier.weight(1f).clickable { onOpen(destination) }, shape = RoundedCornerShape(18.dp)) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(item.third, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                                Text(item.first, fontWeight = FontWeight.Bold)
                                Text(item.second, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun PersonalHomeScreen(memberName: String, onOpen: (String) -> Unit) {
    val categories = listOf(
        Triple("Health", "Health and fitness", Icons.Default.Favorite) to "health",
        Triple("Life Planner", "Daily planning and calendar", Icons.Default.EventNote) to "planner",
        Triple("Vision Board", "Your dreams and vision", Icons.Default.Visibility) to "planner",
        Triple("Goals", "Track your important goals", Icons.Default.Flag) to "planner",
        Triple("Daily Habits", "Build consistent habits", Icons.Default.CheckCircle) to "planner",
        Triple("Spiritual Practice", "Ram Naam, Hanuman Chalisa and jap", Icons.Default.Spa) to "planner",
        Triple("Journal", "Personal diary and reflections", Icons.Default.MenuBook) to "planner",
        Triple("Learning", "Study and learning progress", Icons.Default.School) to "planner",
        Triple("Reading Tracker", "Track books and reading", Icons.Default.AutoStories) to "planner",
        Triple("Family", "Family dates and plans", Icons.Default.FamilyRestroom) to "planner"
    )
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color.Transparent)) {
                Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF145A3A), Color(0xFF2E8B57), Color(0xFF9CCB8D)))).padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("YOUR PERSONAL SPACE", color = Color.White.copy(alpha = .85f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    Text(if (memberName.isBlank()) "Welcome" else "Welcome, $memberName", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text("Health, goals, habits and the things that matter to you.", color = Color.White.copy(alpha = .9f), style = MaterialTheme.typography.bodySmall)
                    Text("10 personal areas", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        item { Text("Personal Categories", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        categories.chunked(2).forEach { pair ->
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { (item, destination) ->
                        Card(Modifier.weight(1f).clickable { onOpen(destination) }, shape = RoundedCornerShape(18.dp)) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(item.third, null, tint = Color(0xFF23834F), modifier = Modifier.size(26.dp))
                                Text(item.first, fontWeight = FontWeight.Bold)
                                Text(item.second, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
