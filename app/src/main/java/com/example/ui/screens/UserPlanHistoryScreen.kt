package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.MemberEntity
import com.example.data.db.PlanEntity
import com.example.ui.components.StatusBadge
import com.example.ui.theme.NavyPrimary

import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserPlanHistoryScreen(
    user: MemberEntity,
    plans: List<PlanEntity>,
    language: String = "en",
    onBack: () -> Unit,
    onSelectPlan: (Long) -> Unit
) {
    val isHindi = language == "hi"
    var planSearchQuery by remember { mutableStateOf("") }

    val filteredPlans = remember(plans, planSearchQuery) {
        if (planSearchQuery.isBlank()) plans
        else plans.filter { plan ->
            "Plan ${plan.planNumber}".contains(planSearchQuery, ignoreCase = true) ||
            "Plan #${plan.planId}".contains(planSearchQuery, ignoreCase = true) ||
            plan.status.contains(planSearchQuery, ignoreCase = true) ||
            plan.startDate.contains(planSearchQuery, ignoreCase = true)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (isHindi) "प्लांस का इतिहास (Plan History)" else "Plan History",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NavyPrimary)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp)
        ) {
            Text(
                text = "Member: ${user.name} (${user.memberId})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = NavyPrimary
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = if (isHindi) "सभी पुराने और सक्रिय प्लांस एक ही ID के अंतर्गत सुरक्षित हैं:" else "All previous & active plans registered under your Member ID:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (plans.size > 1) {
                OutlinedTextField(
                    value = planSearchQuery,
                    onValueChange = { planSearchQuery = it },
                    placeholder = { Text(if (isHindi) "प्लान खोजें (Plan #, स्थिति, दिनांक)..." else "Search plans (Plan #, Status, Date)...", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = NavyPrimary) },
                    trailingIcon = {
                        if (planSearchQuery.isNotBlank()) {
                            IconButton(onClick = { planSearchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear", tint = Color.Gray)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(14.dp))
            }

            if (filteredPlans.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        text = if (isHindi) "कोई प्लान नहीं मिला।" else "No matching plans found.",
                        modifier = Modifier.padding(20.dp)
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredPlans) { plan ->
                        PlanHistoryCard(
                            plan = plan,
                            isHindi = isHindi,
                            onClick = {
                                onSelectPlan(plan.planId)
                                onBack()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanHistoryCard(
    plan: PlanEntity,
    isHindi: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("plan_history_card_${plan.planNumber}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = NavyPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Plan #${plan.planNumber}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                }

                StatusBadge(status = plan.status)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isHindi) "मासिक किश्त: ₹${plan.monthlyAmount.toInt()}" else "Monthly: ₹${plan.monthlyAmount.toInt()}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = if (isHindi) "अवधि: 24 महीने" else "Duration: 24 Months",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = if (isHindi) "प्रारंभ तिथि: ${plan.startDate}" else "Start Date: ${plan.startDate}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = if (isHindi) "👉 24-महीने का रिकॉर्ड देखने के लिए क्लिक करें" else "👉 Tap to view 24-month payment breakdown",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = NavyPrimary
            )
        }
    }
}
