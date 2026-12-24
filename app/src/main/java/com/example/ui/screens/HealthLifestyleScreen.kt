package com.example.ui.screens

import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.MemberEntity
import com.example.ui.viewmodel.HealthEntry
import com.example.ui.viewmodel.HealthProfile
import com.example.ui.viewmodel.QuantumViewModel
import com.example.ui.theme.LocalQuantumDesignStyle
import com.example.ui.theme.quantumSurfaceModifier
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HealthLifestyleScreen(viewModel: QuantumViewModel, memberId: String, language: String) {
    val profile by viewModel.healthProfile.collectAsStateWithLifecycle()
    val entries by viewModel.healthEntries.collectAsStateWithLifecycle()
    val message by viewModel.healthMessage.collectAsStateWithLifecycle()
    var age by remember(profile) { mutableStateOf(profile.age.toString()) }
    var height by remember(profile) { mutableStateOf(profile.heightCm.toString()) }
    var weight by remember(profile) { mutableStateOf(profile.weightKg.toString()) }
    var target by remember(profile) { mutableStateOf(profile.targetWeightKg.toString()) }
    var goal by remember(profile) { mutableStateOf(profile.fitnessGoal) }
    var level by remember(profile) { mutableStateOf(profile.activityLevel) }
    var category by remember { mutableStateOf("EXERCISE") }
    var activity by remember { mutableStateOf("Jumping Jacks") }
    var amount by remember { mutableStateOf("20") }
    var unit by remember { mutableStateOf("reps") }
    var duration by remember { mutableStateOf("5") }
    var details by remember { mutableStateOf("") }
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val context = LocalContext.current
    val reportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) writeHealthReportPdf(context, uri, memberId, profile, entries, advice)
    }
    LaunchedEffect(memberId) { viewModel.loadMemberHealth(memberId) }
    val todayEntries = entries.filter { it.entryDate == today }
    val water = todayEntries.filter { it.category == "WATER" }.sumOf { it.value }
    val exercise = todayEntries.filter { it.category == "EXERCISE" || it.category == "YOGA" }.sumOf { it.durationMinutes }
    val pages = todayEntries.filter { it.category == "READING" }.sumOf { it.value }
    val advice = when {
        todayEntries.isEmpty() -> "आज की गतिविधियाँ दर्ज करें। फिर Trainer आपकी प्रगति के आधार पर सुझाव देगा।"
        exercise < 20 -> "आज अपनी क्षमता के अनुसार थोड़ी वॉक या हल्की गतिविधि जोड़ें।"
        water < 2 -> "आज पानी की दर्ज मात्रा कम है। अपनी जरूरत और स्वास्थ्य स्थिति के अनुसार पानी लें।"
        pages < 5 -> "आज 10 मिनट पढ़ने का लक्ष्य रखें और पेज दर्ज करें।"
        else -> "अच्छी प्रगति! नियमितता बनाए रखें और आराम के लिए भी समय निकालें।"
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), modifier = Modifier.fillMaxWidth().quantumSurfaceModifier()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("MY HEALTH & LIFESTYLE", style = MaterialTheme.typography.labelLarge)
                    Text("अपनी सेहत, अपनी प्रगति", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                    Text("Member ID: " + memberId, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HealthMetricCard("पानी", water.toInt().toString() + " L", Icons.Default.WaterDrop, Modifier.weight(1f))
                HealthMetricCard("एक्सरसाइज", exercise.toString() + " min", Icons.Default.FitnessCenter, Modifier.weight(1f))
                HealthMetricCard("रीडिंग", pages.toInt().toString() + " पेज", Icons.Default.MenuBook, Modifier.weight(1f))
            }
        }
        item {
            val todayDate = java.time.LocalDate.parse(today)
            val weekStart = todayDate.minusDays(6).toString()
            val monthStart = todayDate.withDayOfMonth(1).toString()
            val weekEntries = entries.filter { it.entryDate >= weekStart && it.entryDate <= today }
            val monthEntries = entries.filter { it.entryDate >= monthStart && it.entryDate <= today }
            val weekExercise = weekEntries.filter { it.category == "EXERCISE" || it.category == "YOGA" }.sumOf { it.durationMinutes }
            val weekWater = weekEntries.filter { it.category == "WATER" }.sumOf { it.value }
            val weekSleep = weekEntries.filter { it.category == "SLEEP" }.sumOf { it.value }
            val monthExercise = monthEntries.filter { it.category == "EXERCISE" || it.category == "YOGA" }.sumOf { it.durationMinutes }
            val monthWater = monthEntries.filter { it.category == "WATER" }.sumOf { it.value }
            Card(shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Assessment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("मेरी हेल्थ रिपोर्ट", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                    }
                    Text("यह रिपोर्ट Google Sheet से मिली आपकी वास्तविक एंट्री के आधार पर तैयार है। इसमें AI का उपयोग नहीं होता।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = { reportLauncher.launch("Quantum_Health_Report_${today}.pdf") }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("PDF हेल्थ रिपोर्ट बनाएं / डाउनलोड करें")
                    }
                    Text("पिछले 7 दिन", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HealthMetricCard("एंट्री", weekEntries.size.toString(), Icons.Default.EditNote, Modifier.weight(1f))
                        HealthMetricCard("एक्सरसाइज", weekExercise.toString() + " min", Icons.Default.FitnessCenter, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HealthMetricCard("पानी", String.format(Locale.US, "%.1f L", weekWater), Icons.Default.WaterDrop, Modifier.weight(1f))
                        HealthMetricCard("नींद", String.format(Locale.US, "%.1f घंटे", weekSleep), Icons.Default.Bedtime, Modifier.weight(1f))
                    }
                    HorizontalDivider()
                    Text("आज की प्रगति पर सुझाव", fontWeight = FontWeight.Bold)
                    Text(advice, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("इस महीने की प्रगति", fontWeight = FontWeight.Bold)
                    Text("कुल एंट्री: " + monthEntries.size + " • एक्सरसाइज: " + monthExercise + " मिनट • पानी: " + String.format(Locale.US, "%.1f", monthWater) + " लीटर", style = MaterialTheme.typography.bodyMedium)
                    if (monthEntries.isEmpty()) {
                        Text("इस महीने अभी कोई हेल्थ रिकॉर्ड उपलब्ध नहीं है।", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text("तारीख के अनुसार रिकॉर्ड", fontWeight = FontWeight.SemiBold)
                        monthEntries.groupBy { it.entryDate }.toSortedMap(compareByDescending { it }).forEach { (date, dayEntries) ->
                            ListItem(
                                headlineContent = { Text(date, fontWeight = FontWeight.SemiBold) },
                                supportingContent = { Text(dayEntries.joinToString(" • ") { it.category + ": " + it.activity }) },
                                trailingContent = { Text(dayEntries.size.toString() + " रिकॉर्ड", color = MaterialTheme.colorScheme.primary) }
                            )
                        }
                    }
                }
            }
        }
        item {
            Text("मेरी Health Profile", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Card(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(age, { age = it }, label = { Text("उम्र") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(height, { height = it }, label = { Text("लंबाई cm") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(weight, { weight = it }, label = { Text("वजन kg") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(target, { target = it }, label = { Text("लक्ष्य वजन") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    OutlinedTextField(goal, { goal = it }, label = { Text("Fitness Goal") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(level, { level = it }, label = { Text("Activity Level") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Button(onClick = {
                        val a=age.toIntOrNull(); val h=height.toDoubleOrNull(); val w=weight.toDoubleOrNull(); val t=target.toDoubleOrNull()
                        if (a!=null && h!=null && w!=null && t!=null) viewModel.saveHealthProfile(HealthProfile(a,h,w,t,goal,level))
                    }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Save, null); Spacer(Modifier.width(8.dp)); Text("प्रोफाइल सेव करें") }
                }
            }
        }
        item {
            Text("आज की नई एंट्री", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Card(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    listOf("EXERCISE","YOGA","WATER","READING","SLEEP","FOOD","NOTE").chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            row.forEach { type ->
                                FilterChip(selected = category==type, onClick = {
                                    category=type
                                    when(type) {
                                        "WATER" -> { activity="Water"; unit="litres"; amount="1" }
                                        "READING" -> { activity="Book reading"; unit="pages"; amount="10" }
                                        "SLEEP" -> { activity="Sleep"; unit="hours"; amount="7" }
                                        "YOGA" -> { activity="Yoga"; unit="minutes"; amount="15" }
                                        "FOOD" -> { activity="Meal"; unit="meal"; amount="1" }
                                        "NOTE" -> { activity="Personal note"; unit="note"; amount="1" }
                                        else -> { activity="Jumping Jacks"; unit="reps"; amount="20" }
                                    }
                                }, label = { Text(type) })
                            }
                        }
                    }
                    OutlinedTextField(activity, { activity=it }, label = { Text("गतिविधि / किताब / भोजन") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(amount, { amount=it }, label = { Text("मात्रा") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(unit, { unit=it }, label = { Text("Unit") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    OutlinedTextField(duration, { duration=it }, label = { Text("समय (मिनट)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(details, { details=it }, label = { Text("विवरण / नोट") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                    Button(onClick = {
                        viewModel.saveHealthEntry(HealthEntry("",today,category,activity,amount.toDoubleOrNull() ?: 0.0,unit,duration.toIntOrNull() ?: 0,details))
                        details=""
                    }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.AddCircle, null); Spacer(Modifier.width(8.dp)); Text("Google Sheet में सेव करें") }
                }
            }
        }
        item { Text("मेरी हाल की एंट्री", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        items(entries.take(40), key = { it.recordId }) { entry ->
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(entry.activity, fontWeight = FontWeight.Bold)
                        Text(entry.category + " • " + entry.entryDate, style = MaterialTheme.typography.labelSmall)
                        Text(entry.value.toString() + " " + entry.unit + " • " + entry.durationMinutes + " min", style = MaterialTheme.typography.bodySmall)
                        if (entry.details.isNotBlank()) Text(entry.details, style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { viewModel.deleteHealthEntry(entry.recordId) }) { Icon(Icons.Default.DeleteOutline, contentDescription = "Delete entry", tint = MaterialTheme.colorScheme.error) }
                }
            }
        }
        if (message.isNotBlank()) item { Text(message, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }
    }
}

private fun writeHealthReportPdf(context: Context, uri: Uri, memberId: String, profile: HealthProfile, entries: List<HealthEntry>, advice: String) {
    val document = PdfDocument()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK; textSize = 11f }
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(18, 55, 91); textSize = 19f; typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD) }
    val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK; textSize = 12f; typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD) }
    val today = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
    val exercise = entries.filter { it.category == "EXERCISE" || it.category == "YOGA" }.sumOf { it.durationMinutes }
    val water = entries.filter { it.category == "WATER" }.sumOf { it.value }
    val sleep = entries.filter { it.category == "SLEEP" }.sumOf { it.value }
    val lines = mutableListOf(
        "Member ID: $memberId",
        "Report generated: $today",
        "Age: ${profile.age} years   Height: ${profile.heightCm} cm   Weight: ${profile.weightKg} kg",
        "Target weight: ${profile.targetWeightKg} kg   Goal: ${profile.fitnessGoal}",
        "",
        "SUMMARY",
        "Total records: ${entries.size}",
        "Exercise / Yoga duration: $exercise minutes",
        "Water recorded: ${"%.1f".format(Locale.US, water)} litres",
        "Sleep recorded: ${"%.1f".format(Locale.US, sleep)} hours",
        "",
        "PROGRESS NOTE",
        advice,
        "",
        "DATE-WISE HEALTH RECORDS"
    )
    if (entries.isEmpty()) lines.add("No health records have been entered yet.")
    entries.sortedByDescending { it.entryDate }.forEach {
        lines.add("${it.entryDate} | ${it.category} | ${it.activity} | ${it.value} ${it.unit} | ${it.durationMinutes} min")
        if (it.details.isNotBlank()) lines.add("   Note: ${it.details}")
    }
    val pageWidth = 595
    val pageHeight = 842
    var pageNumber = 1
    var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
    var canvas = page.canvas
    var y = 52f
    canvas.drawText("QUANTUM INVESTMENT", 40f, y, titlePaint); y += 28f
    canvas.drawText("HEALTH & LIFESTYLE REPORT", 40f, y, boldPaint); y += 26f
    lines.forEachIndexed { index, line ->
        if (y > 800f) {
            document.finishPage(page); pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas; y = 48f
        }
        canvas.drawText(line.take(95), 40f, y, if (line == "SUMMARY" || line == "DATE-WISE HEALTH RECORDS") boldPaint else paint)
        y += if (line.isBlank()) 10f else 19f
    }
    document.finishPage(page)
    try { context.contentResolver.openOutputStream(uri)?.use { document.writeTo(it) } } finally { document.close() }
}

@Composable
private fun HealthMetricCard(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier) {
    Card(modifier=modifier.quantumSurfaceModifier(), shape=MaterialTheme.shapes.large, colors=CardDefaults.cardColors(containerColor=if (LocalQuantumDesignStyle.current == "Glassmorphism") MaterialTheme.colorScheme.secondaryContainer.copy(alpha=0.82f) else MaterialTheme.colorScheme.secondaryContainer), elevation=CardDefaults.cardElevation(defaultElevation=if (LocalQuantumDesignStyle.current == "Neumorphism") 0.dp else 4.dp)) {
        Column(Modifier.padding(10.dp), verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Icon(icon, contentDescription=null, tint=MaterialTheme.colorScheme.onSecondaryContainer)
            Text(value, style=MaterialTheme.typography.titleMedium, fontWeight=FontWeight.ExtraBold)
            Text(label, style=MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
fun AdminHealthScreen(viewModel: QuantumViewModel, members: List<MemberEntity>, language: String) {
    val overview by viewModel.healthAdminOverview.collectAsStateWithLifecycle()
    val reportEntries by viewModel.healthAdminMemberEntries.collectAsStateWithLifecycle()
    val reportProfile by viewModel.healthAdminMemberProfile.collectAsStateWithLifecycle()
    var selectedId by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { viewModel.loadHealthAdminOverview() }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=16.dp), contentPadding=PaddingValues(vertical=16.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            Text("Health & Lifestyle Admin", style=MaterialTheme.typography.headlineSmall, fontWeight=FontWeight.ExtraBold)
            Text("सदस्यों की वास्तविक Health Trainer गतिविधि", color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                HealthMetricCard("Registered", overview.registeredMembers.toString(), Icons.Default.People, Modifier.weight(1f))
                HealthMetricCard("आज Active", overview.activeToday.toString(), Icons.Default.Bolt, Modifier.weight(1f))
            }
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                HealthMetricCard("7 दिन Active", overview.active7Days.toString(), Icons.Default.DateRange, Modifier.weight(1f))
                HealthMetricCard("30 दिन Active", overview.active30Days.toString(), Icons.Default.Insights, Modifier.weight(1f))
            }
            HealthMetricCard("आज की Entries", overview.entriesToday.toString(), Icons.Default.EditNote, Modifier.fillMaxWidth())
        }
        item {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Member Reports", style=MaterialTheme.typography.titleLarge, fontWeight=FontWeight.Bold, modifier=Modifier.weight(1f))
                IconButton(onClick={ viewModel.loadHealthAdminOverview() }) { Icon(Icons.Default.Refresh, contentDescription="Refresh") }
            }
        }
        items(members, key={it.memberId}) { member ->
            Card(modifier=Modifier.fillMaxWidth().quantumSurfaceModifier().clickable { selectedId=member.memberId; viewModel.loadHealthAdminMemberReport(member.memberId) }, shape=MaterialTheme.shapes.medium) {
                Row(Modifier.padding(14.dp), verticalAlignment=Alignment.CenterVertically) {
                    Icon(Icons.Default.AccountCircle, null); Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) { Text(member.name, fontWeight=FontWeight.Bold); Text(member.memberId, style=MaterialTheme.typography.labelSmall) }
                    Icon(Icons.Default.ChevronRight, null)
                }
            }
        }
        if (selectedId.isNotBlank()) {
            item {
                Text("Report: " + selectedId, style=MaterialTheme.typography.titleMedium, fontWeight=FontWeight.Bold)
                Text("Profile: " + (reportProfile?.age ?: 0) + " yrs • " + (reportProfile?.weightKg ?: 0.0) + " kg • " + (reportProfile?.fitnessGoal ?: ""))
                Text("कुल हेल्थ रिकॉर्ड: " + reportEntries.size, color=MaterialTheme.colorScheme.primary, fontWeight=FontWeight.Bold)
                Text(
                    "Exercise/Yoga: " + reportEntries.count { it.category == "EXERCISE" || it.category == "YOGA" } +
                        " • Water: " + reportEntries.count { it.category == "WATER" } +
                        " • Sleep: " + reportEntries.count { it.category == "SLEEP" } +
                        " • Food: " + reportEntries.count { it.category == "FOOD" },
                    style=MaterialTheme.typography.bodySmall
                )
            }
            items(reportEntries, key={"admin_"+it.recordId}) { entry ->
                ListItem(headlineContent={Text(entry.activity, fontWeight=FontWeight.Bold)}, supportingContent={Text(entry.entryDate+" • "+entry.category+" • "+entry.value+" "+entry.unit+" • "+entry.durationMinutes+" min")})
            }
        }
    }
}
