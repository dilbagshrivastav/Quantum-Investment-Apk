package com.example.ui.screens

import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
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
    val reportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) writeHealthReportPdf(context, uri, memberId, profile, entries, advice)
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
            val activityGroups = todayEntries.groupBy { it.activity.trim().ifBlank { it.category } }
                .toList().sortedBy { it.first.lowercase(Locale.getDefault()) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("आज की सभी गतिविधियाँ", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (activityGroups.isEmpty()) {
                    Text("आज अभी कोई हेल्थ गतिविधि दर्ज नहीं हुई है।", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    activityGroups.chunked(2).forEach { groupRow ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            groupRow.forEach { (name, records) ->
                                val first = records.first()
                                val amountText = records.sumOf { it.value }.let { total ->
                                    if (total % 1.0 == 0.0) total.toInt().toString() else String.format(Locale.US, "%.1f", total)
                                } + " " + first.unit
                                val durationTotal = records.sumOf { it.durationMinutes }
                                HealthActivityCard(name, amountText, durationTotal, first.category, Modifier.weight(1f))
                            }
                            if (groupRow.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        item {
            HealthReportCard(entries = entries, today = today, advice = advice,
                onDownloadPdf = { reportLauncher.launch("Quantum_Health_Report_${today}.pdf") })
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


@Composable
private fun HealthReportCard(entries: List<HealthEntry>, today: String, advice: String, onDownloadPdf: () -> Unit) {
    var period by remember { mutableStateOf("MONTH") }
    val now = java.time.LocalDate.parse(today)
    val from = when (period) { "DAY" -> now; "WEEK" -> now.minusDays(6); else -> now.withDayOfMonth(1) }
    val rows = entries.filter { runCatching { val d=java.time.LocalDate.parse(it.entryDate); !d.isBefore(from) && !d.isAfter(now) }.getOrDefault(false) }
    fun minutes(test: (HealthEntry)->Boolean) = rows.filter(test).sumOf { it.durationMinutes }
    val yoga=minutes { it.category.equals("YOGA",true) || it.activity.contains("yoga",true) }
    val walk=minutes { it.activity.contains("walk",true) }
    val workout=minutes { it.category.equals("EXERCISE",true) && !it.activity.contains("walk",true) && !it.activity.contains("yoga",true) }
    val total=rows.sumOf { it.durationMinutes }
    val days=rows.groupBy { it.entryDate }.toSortedMap(compareByDescending { it })
    Card(Modifier.fillMaxWidth(), shape=RoundedCornerShape(28.dp), colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface), elevation=CardDefaults.cardElevation(8.dp)) {
        Column(Modifier.background(Brush.linearGradient(listOf(Color(0xFF142B70),Color(0xFF6626A8),Color(0xFF087F8C)))).padding(1.dp)) {
            Column(Modifier.background(MaterialTheme.colorScheme.surface,RoundedCornerShape(27.dp)).padding(16.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(Brush.linearGradient(listOf(Color(0xFFFF5577),Color(0xFFFFA34D)))),contentAlignment=Alignment.Center) { Icon(Icons.Default.Favorite,null,tint=Color.White) }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("HEALTH REPORT",color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.labelLarge)
                        Text("मेरी सेहत, मेरी प्रगति",fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.titleLarge)
                        Text(when(period) { "DAY" -> "आज • " + today; "WEEK" -> "पिछले 7 दिन"; else -> now.month.name.lowercase().replaceFirstChar{it.uppercase()}+" "+now.year },color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.labelMedium)
                    }
                    Icon(Icons.Default.AutoGraph,null,tint=Color(0xFF12A783),modifier=Modifier.size(28.dp))
                }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                    listOf("DAY" to "दैनिक","WEEK" to "साप्ताहिक","MONTH" to "मासिक").forEach { (key,label)->
                        val selected=period==key
                        Box(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if(selected) Brush.linearGradient(listOf(Color(0xFF315BEB),Color(0xFF792FE0))) else Brush.linearGradient(listOf(Color.Transparent,Color.Transparent))).clickable{period=key}.padding(10.dp),contentAlignment=Alignment.Center) {
                            Text(label,color=if(selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,fontWeight=FontWeight.Bold)
                        }
                    }
                }
                val activitySummaries = rows.groupBy { it.activity.trim().ifBlank { it.category } }
                    .toList().sortedBy { it.first.lowercase(Locale.getDefault()) }
                Text("इस अवधि की सभी गतिविधियाँ", fontWeight=FontWeight.ExtraBold, style=MaterialTheme.typography.titleMedium)
                if (activitySummaries.isEmpty()) {
                    Text("इस अवधि में कोई गतिविधि दर्ज नहीं है।", color=MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    activitySummaries.chunked(2).forEach { summaryRow ->
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            summaryRow.forEach { (name, records) ->
                                val first = records.first()
                                val totalValue = records.sumOf { it.value }
                                val valueText = (if (totalValue % 1.0 == 0.0) totalValue.toInt().toString() else String.format(Locale.US, "%.1f", totalValue)) + " " + first.unit
                                HealthActivityCard(name, valueText, records.sumOf { it.durationMinutes }, first.category, Modifier.weight(1f))
                            }
                            if (summaryRow.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Brush.horizontalGradient(listOf(Color(0xFFEAF0FF),Color(0xFFF3EAFE)))).padding(13.dp),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("कुल एक्टिविटी टाइम",color=Color(0xFF38466C),style=MaterialTheme.typography.labelMedium)
                        Text("$total मिनट",color=Color(0xFF242D63),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.ExtraBold)
                    }
                    Text("${days.size} सक्रिय दिन",color=Color(0xFF4C3BB0),fontWeight=FontWeight.Bold)
                }
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Icon(Icons.Default.CalendarMonth,null,tint=MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(7.dp))
                    Text("दिन के अनुसार गतिविधियाँ",fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.titleMedium)
                }
                if(days.isEmpty()) Text("इस अवधि में अभी कोई हेल्थ रिकॉर्ड नहीं है। नई एंट्री जोड़ने पर रिपोर्ट यहाँ अपने आप दिखेगी।",color=MaterialTheme.colorScheme.onSurfaceVariant)
                else days.forEach { (date,dayRows)->
                    val parsed=runCatching{java.time.LocalDate.parse(date)}.getOrNull()
                    val grouped=dayRows.filter{it.durationMinutes>0}.groupBy{it.activity.trim().ifBlank{it.category}}.mapValues{(_,v)->v.sumOf{it.durationMinutes}}
                    val dayTotal=grouped.values.sum()
                    Card(shape=RoundedCornerShape(18.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceVariant.copy(alpha=.7f))) {
                        Row(Modifier.fillMaxWidth().padding(10.dp),verticalAlignment=Alignment.CenterVertically) {
                            Column(Modifier.width(68.dp).clip(RoundedCornerShape(13.dp)).background(Brush.verticalGradient(listOf(Color(0xFF5A42D5),Color(0xFF2683D8)))).padding(vertical=9.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                                Text(parsed?.dayOfMonth?.toString()?:date.take(2),color=Color.White,fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.headlineSmall)
                                Text(parsed?.format(java.time.format.DateTimeFormatter.ofPattern("MMM",Locale.ENGLISH))?:"",color=Color.White,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelSmall)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                grouped.forEach{(name,value)->Row(verticalAlignment=Alignment.CenterVertically){
                                    Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF16A58A)))
                                    Spacer(Modifier.width(5.dp))
                                    Text(name,Modifier.weight(1f),style=MaterialTheme.typography.bodySmall,fontWeight=FontWeight.SemiBold,maxLines=1)
                                    Text("$value min",style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary)
                                }}
                                if(grouped.isEmpty()) Text(dayRows.joinToString(" • "){it.activity},style=MaterialTheme.typography.bodySmall)
                            }
                            Column(horizontalAlignment=Alignment.CenterHorizontally) {
                                Text("$dayTotal",color=Color(0xFF0B9870),fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.titleMedium)
                                Text("मिनट",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                if(advice.isNotBlank()) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Color(0xFFFFF4DF)).padding(11.dp),verticalAlignment=Alignment.Top) {
                    Icon(Icons.Default.Lightbulb,null,tint=Color(0xFFB66B08)); Spacer(Modifier.width(7.dp))
                    Column { Text("आज का सुझाव",fontWeight=FontWeight.Bold,color=Color(0xFF8A5200)); Text(advice,color=Color(0xFF634A2C),style=MaterialTheme.typography.bodySmall) }
                }
                OutlinedButton(onClick=onDownloadPdf,modifier=Modifier.align(Alignment.End)) { Icon(Icons.Default.PictureAsPdf,null); Spacer(Modifier.width(6.dp)); Text("PDF डाउनलोड (वैकल्पिक)") }
            }
        }
    }
}
@Composable
private fun HealthActivityCard(
    title: String,
    amountText: String,
    durationMinutes: Int,
    category: String,
    modifier: Modifier = Modifier
) {
    val key = title.trim().lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()
    val categoryKey = category.uppercase(Locale.ROOT)
    val displayTitle = when (key) {
        "bench press", "benchpress" -> "Bench Press"
        "jumping jacks", "jumping jack" -> "Jumping Jacks"
        "squat", "squats", "spate" -> "Squats"
        "kapalbhati", "kapal bhati", "kapal bhaati" -> "Kapal Bhati"
        "book reading", "reading" -> "Book Reading"
        "meal", "meals", "food" -> "Meal"
        "sleep" -> "Sleep"
        "water" -> "Water"
        "yoga" -> "Yoga"
        else -> title.trim().ifBlank { category.replaceFirstChar { it.uppercase() } }
    }
    val accent = when {
        key in setOf("water") || categoryKey == "WATER" -> Color(0xFF168BD2)
        key in setOf("yoga", "kapal bhati", "kapalbhati", "kapal bhaati") || categoryKey == "YOGA" -> Color(0xFF8054D8)
        key in setOf("book reading", "reading") || categoryKey == "READING" -> Color(0xFFB7791F)
        key == "sleep" || categoryKey == "SLEEP" -> Color(0xFF5265B8)
        key in setOf("meal", "meals", "food") || categoryKey == "FOOD" -> Color(0xFFDB7840)
        key in setOf("personal note", "note") || categoryKey == "NOTE" -> Color(0xFF64748B)
        key in setOf("jumping jacks", "jumping jack") -> Color(0xFF159A78)
        key in setOf("squat", "squats", "spate") -> Color(0xFF237F9B)
        else -> Color(0xFF247B68)
    }
    val icon = when {
        key in setOf("water") || categoryKey == "WATER" -> Icons.Default.WaterDrop
        key in setOf("yoga", "kapal bhati", "kapalbhati", "kapal bhaati") || categoryKey == "YOGA" -> Icons.Default.SelfImprovement
        key in setOf("book reading", "reading") || categoryKey == "READING" -> Icons.Default.MenuBook
        key == "sleep" || categoryKey == "SLEEP" -> Icons.Default.Bedtime
        key in setOf("meal", "meals", "food") || categoryKey == "FOOD" -> Icons.Default.Restaurant
        key in setOf("personal note", "note") || categoryKey == "NOTE" -> Icons.Default.Notes
        key in setOf("jumping jacks", "jumping jack") -> Icons.Default.DirectionsRun
        key in setOf("squat", "squats", "spate") -> Icons.Default.AccessibilityNew
        key in setOf("bench press", "benchpress") -> Icons.Default.FitnessCenter
        else -> when (categoryKey) {
            "EXERCISE" -> Icons.Default.FitnessCenter
            else -> Icons.Default.Category
        }
    }
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.11f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 82.dp).padding(horizontal = 11.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(accent.copy(alpha = 0.17f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = displayTitle, tint = accent, modifier = Modifier.size(23.dp))
            }
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    displayTitle,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
                Text(
                    amountText,
                    color = accent,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1
                )
                if (durationMinutes > 0) {
                    Text("$durationMinutes मिनट", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun HealthColorMetric(icon:String,label:String,minutes:Int,color:Color,modifier:Modifier=Modifier) {
    Column(modifier.clip(RoundedCornerShape(17.dp)).background(Brush.linearGradient(listOf(color.copy(alpha=.22f),color.copy(alpha=.07f)))).border(1.dp,color.copy(alpha=.45f),RoundedCornerShape(17.dp)).padding(vertical=11.dp,horizontal=4.dp),horizontalAlignment=Alignment.CenterHorizontally) {
        Text(icon,style=MaterialTheme.typography.titleLarge)
        Text(minutes.toString(),color=color,fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.headlineSmall)
        Text(label,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelSmall,maxLines=1)
        Text("मिनट",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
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
