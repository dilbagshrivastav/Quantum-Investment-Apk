package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import kotlinx.coroutines.delay
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class PlannerGoal(val title: String, val progress: Int)
private data class PlannerHabit(val title: String, val completedDates: List<String> = emptyList())
private data class PlannerTodo(val title: String, val done: Boolean = false)
private data class PlannerState(
    val name: String = "",
    val wordSections: List<String> = listOf("Growth", "Discipline", "Success", "Peace"),
    val goals: List<PlannerGoal> = emptyList(),
    val habits: List<PlannerHabit> = emptyList(),
    val todos: List<PlannerTodo> = emptyList(),
    val moodByDate: Map<String, Int> = emptyMap(),
    val journalByDate: Map<String, String> = emptyMap(),
    val plansByDate: Map<String, List<String>> = emptyMap(),
    val colors: List<String> = listOf("#DDE8E2", "#E9DDF0")
)

private val plannerColorChoices = listOf(
    "#DDE8E2", "#E9DDF0", "#DCE7F7", "#F7E2D8", "#F5EFCB",
    "#D5E9E7", "#E8D9E7", "#DCE8D2", "#F2D9DF", "#D9E2F0",
    "#EADFCF", "#D8E5EC", "#E6E1F5", "#F1E4C9", "#D4E6D8"
)
private val plannerMoodNames = listOf("बहुत अच्छा", "अच्छा", "ठीक", "उदास", "तनाव")
private val plannerMoodColors = listOf(0xFF38A77B, 0xFF8BCB75, 0xFFF0C65B, 0xFF6E9BCB, 0xFF9A79B8)

private fun plannerDecode(raw: String): PlannerState {
    return runCatching {
        val o = JSONObject(raw)
        fun strings(key: String) = o.optJSONArray(key)?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
        val goals = o.optJSONArray("goals")?.let { a -> (0 until a.length()).map { i -> a.getJSONObject(i).let { PlannerGoal(it.optString("title"), it.optInt("progress").coerceIn(0,100)) } } } ?: emptyList()
        val habits = o.optJSONArray("habits")?.let { a -> (0 until a.length()).map { i ->
            a.getJSONObject(i).let { item -> PlannerHabit(item.optString("title"), item.optJSONArray("completedDates")?.let { dates -> (0 until dates.length()).map { n -> dates.optString(n) } } ?: emptyList()) }
        } } ?: emptyList()
        val todos = o.optJSONArray("todos")?.let { a -> (0 until a.length()).map { i ->
            val item = a.opt(i)
            if(item is JSONObject) PlannerTodo(item.optString("title"),item.optBoolean("done")) else PlannerTodo(item.toString())
        } } ?: emptyList()
        fun stringMap(key: String): Map<String,String> {
            val j=o.optJSONObject(key) ?: return emptyMap()
            return j.keys().asSequence().associateWith { j.optString(it) }
        }
        val moodObj=o.optJSONObject("moodByDate") ?: JSONObject()
        val moods=moodObj.keys().asSequence().associateWith { moodObj.optInt(it) }
        val plansObj=o.optJSONObject("plansByDate") ?: JSONObject()
        val plans=plansObj.keys().asSequence().associateWith { k -> plansObj.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList() }
        PlannerState(
            name=o.optString("name"),
            wordSections=strings("wordSections").let { if(it.size==4) it else listOf("Growth","Discipline","Success","Peace") },
            goals=goals, habits=habits, todos=todos, moodByDate=moods,
            journalByDate=stringMap("journalByDate"), plansByDate=plans,
            colors=strings("colors").let { if(it.size==2) it else PlannerState().colors }
        )
    }.getOrDefault(PlannerState())
}
private fun plannerLoad(context: Context, memberId: String): PlannerState =
    context.getSharedPreferences("life_planner_2027", Context.MODE_PRIVATE)
        .getString("member_$memberId", null)?.let(::plannerDecode) ?: PlannerState()

private fun plannerEncode(s: PlannerState): String {
    val o=JSONObject().put("name",s.name).put("wordSections",JSONArray(s.wordSections))
        .put("todos",JSONArray().apply { s.todos.forEach { put(JSONObject().put("title",it.title).put("done",it.done)) } })
        .put("colors",JSONArray(s.colors))
    o.put("goals",JSONArray().apply { s.goals.forEach { put(JSONObject().put("title",it.title).put("progress",it.progress)) } })
    o.put("habits",JSONArray().apply { s.habits.forEach { put(JSONObject().put("title",it.title).put("completedDates",JSONArray(it.completedDates))) } })
    o.put("moodByDate",JSONObject().apply { s.moodByDate.forEach { (k,v)->put(k,v) } })
    o.put("journalByDate",JSONObject().apply { s.journalByDate.forEach { (k,v)->put(k,v) } })
    o.put("plansByDate",JSONObject().apply { s.plansByDate.forEach { (k,v)->put(k,JSONArray(v)) } })
    return o.toString()
}
private fun plannerSave(context: Context, memberId: String, s: PlannerState) {
    context.getSharedPreferences("life_planner_2027",Context.MODE_PRIVATE).edit()
        .putString("member_$memberId",plannerEncode(s)).apply()
}
private fun plannerColor(hex: String): Color = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.LightGray)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LifePlanner2027Screen(memberId: String, language: String = "en", onLoadData: (((String?) -> Unit) -> Unit), onSaveData: (String) -> Unit) {
    val context= LocalContext.current
    var state by remember(memberId) { mutableStateOf(plannerLoad(context,memberId)) }
    var remoteLoaded by remember(memberId) { mutableStateOf(false) }
    var page by remember { mutableStateOf("Today") }
    var drawerOpen by remember { mutableStateOf(false) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    LaunchedEffect(drawerOpen) {
        if (drawerOpen) drawerState.open() else drawerState.close()
    }
    var todoDraft by remember { mutableStateOf("") }
    var todoEditing by remember { mutableIntStateOf(-1) }
    var showTodoDialog by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var goalEditing by remember { mutableIntStateOf(-1) }
    var habitDraft by remember { mutableStateOf("") }
    var habitEditing by remember { mutableIntStateOf(-1) }
    var showHabitDialog by remember { mutableStateOf(false) }
    var selectedDate by remember { mutableStateOf(LocalDate.of(2027,1,1)) }
    var planInput by remember { mutableStateOf("") }
    var editingPlan by remember { mutableIntStateOf(-1) }
    var showPlanDialog by remember { mutableStateOf(false) }
    var goalDraft by remember { mutableStateOf("") }
    var month by remember { mutableStateOf(YearMonth.of(2027,1)) }
    var showSetup by remember(state.name) { mutableStateOf(state.name.isBlank()) }
    var nameDraft by remember { mutableStateOf(state.name) }
    var wordDrafts by remember { mutableStateOf(state.wordSections) }
    var colorDrafts by remember { mutableStateOf(state.colors) }
    var selectedColorSlot by remember { mutableIntStateOf(0) }
    val today=LocalDate.now().let { if(it.year==2027) it else LocalDate.of(2027,1,1) }
    val dateKey=selectedDate.toString()
    val bg1=plannerColor(state.colors[0]); val bg2=plannerColor(state.colors[1])
    val gradient=Brush.linearGradient(listOf(bg1.copy(alpha=.78f),bg2.copy(alpha=.78f),MaterialTheme.colorScheme.background))
    LaunchedEffect(memberId) {
        onLoadData { raw ->
            if(!raw.isNullOrBlank()) state=plannerDecode(raw)
            remoteLoaded=true
        }
    }
    LaunchedEffect(state,memberId,remoteLoaded) {
        plannerSave(context,memberId,state)
        if(remoteLoaded) { delay(700); onSaveData(plannerEncode(state)) }
    }

    ModalNavigationDrawer(
        drawerState=drawerState,
        drawerContent={
            ModalDrawerSheet {
                Text("2027 LIFE PLANNER",modifier=Modifier.padding(20.dp),fontWeight=FontWeight.Bold,letterSpacing=1.2.sp)
                listOf("Today","Goals","Calendar","Year").forEach { item ->
                    NavigationDrawerItem(label={Text(item)},selected=page==item,onClick={page=item;drawerOpen=false},
                        icon={Icon(when(item){"Today"->Icons.Default.Today;"Goals"->Icons.Default.Flag;"Calendar"->Icons.Default.CalendarMonth;else->Icons.Default.GridView},null)},
                        modifier=Modifier.padding(horizontal=12.dp))
                }
                Divider(Modifier.padding(vertical=8.dp))
                NavigationDrawerItem(label={Text("Personalize / Edit")},selected=false,onClick={showSetup=true;drawerOpen=false},
                    icon={Icon(Icons.Default.Edit,null)},modifier=Modifier.padding(horizontal=12.dp))
            }
        },
        gesturesEnabled=true
    ) {
        Column(Modifier.fillMaxSize().background(gradient)) {
            Row(Modifier.fillMaxWidth().padding(horizontal=16.dp, vertical=10.dp),verticalAlignment=Alignment.CenterVertically) {
                IconButton(onClick={drawerOpen=true}) { Icon(Icons.Default.Menu,null) }
                Column(Modifier.weight(1f)) {
                    Text("2027 LIFE PLANNER",fontSize=12.sp,fontWeight=FontWeight.Bold,letterSpacing=1.4.sp)
                    Text(if(state.name.isBlank()) "Your year, your way" else "Hello, ${state.name}",fontFamily=FontFamily.Serif,fontSize=22.sp,fontWeight=FontWeight.Bold)
                }
                IconButton(onClick={showSetup=true}) { Icon(Icons.Default.Tune,null) }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal=12.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                listOf("Today","Goals","Calendar","Year").forEach { item ->
                    FilterChip(selected=page==item,onClick={page=item},label={Text(item)},modifier=Modifier.weight(1f))
                }
            }
            when(page) {
                "Today" -> TodayPlannerPage(state,onState={state=it},today=today,onAddTodo={todoEditing=-1;todoDraft="";showTodoDialog=true},onEditTodo={i->todoEditing=i;todoDraft=state.todos[i].title;showTodoDialog=true},onAddHabit={habitEditing=-1;habitDraft="";showHabitDialog=true},onEditHabit={i->habitEditing=i;habitDraft=state.habits[i].title;showHabitDialog=true})
                "Goals" -> GoalsPlannerPage(state,onState={state=it},onAdd={goalEditing=-1;goalDraft="";showGoalDialog=true},onEdit={i->goalEditing=i;goalDraft=state.goals[i].title;showGoalDialog=true})
                "Calendar" -> CalendarPlannerPage(state,onState={state=it},month=month,onMonth={month=it},onSelectDate={selectedDate=it;editingPlan=-1;planInput="";showPlanDialog=true},onEditPlan={d,i,p->selectedDate=d;editingPlan=i;planInput=p;showPlanDialog=true})
                else -> YearPlannerPage(state,onState={state=it})
            }
        }
    }

    if(showSetup) AlertDialog(onDismissRequest={showSetup=false},title={Text("Personalize your planner",fontFamily=FontFamily.Serif)},
        text={
            LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.heightIn(max=520.dp)) {
                item { OutlinedTextField(nameDraft,{nameDraft=it},label={Text("Your name")},singleLine=true,modifier=Modifier.fillMaxWidth()) }
                item { Text("Your four 2027 words / sections",fontWeight=FontWeight.Bold) }
                items(listOf("Growth","Discipline","Success","Peace").indices.toList()) { i ->
                    OutlinedTextField(wordDrafts[i],{v->wordDrafts=wordDrafts.toMutableList().also{it[i]=v}},label={Text(listOf("Growth","Discipline","Success","Peace")[i])},singleLine=true,modifier=Modifier.fillMaxWidth())
                }
                item { Text("Choose your two colours",fontWeight=FontWeight.Bold) }
                items(listOf(0,1)) { slot ->
                    Column {
                        Text(if(slot==0) "Colour 1" else "Colour 2")
                        Row(horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                            plannerColorChoices.chunked(8).first().forEach { hex ->
                                Box(Modifier.size(28.dp).clip(CircleShape).background(plannerColor(hex)).clickable { colorDrafts=colorDrafts.toMutableList().also{it[slot]=hex} },
                                    contentAlignment=Alignment.Center) { if(colorDrafts[slot]==hex) Icon(Icons.Default.Check,null,tint=Color.DarkGray,modifier=Modifier.size(16.dp)) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton={TextButton(onClick={state=state.copy(name=nameDraft.trim(),wordSections=wordDrafts,colors=colorDrafts);showSetup=false}){Text("Save")}},
        dismissButton={TextButton(onClick={showSetup=false}){Text("Cancel")}}
    )
    if(showTodoDialog) SimplePlannerDialog(if(todoEditing<0) "Add a to-do" else "Edit to-do",todoDraft,{todoDraft=it},{if(todoDraft.isNotBlank()){val a=state.todos.toMutableList();if(todoEditing<0)a.add(PlannerTodo(todoDraft.trim())) else a[todoEditing]=a[todoEditing].copy(title=todoDraft.trim());state=state.copy(todos=a)};todoDraft="";showTodoDialog=false},{showTodoDialog=false})
    if(showHabitDialog) SimplePlannerDialog(if(habitEditing<0) "Add a habit" else "Edit habit",habitDraft,{habitDraft=it},{if(habitDraft.isNotBlank()){val a=state.habits.toMutableList();if(habitEditing<0)a.add(PlannerHabit(habitDraft.trim())) else a[habitEditing]=a[habitEditing].copy(title=habitDraft.trim());state=state.copy(habits=a)};habitDraft="";showHabitDialog=false},{showHabitDialog=false},
        suggestions=listOf("Wake up early","Drink water","Exercise","Walk","Meditate","Read","Study","Eat healthy","Sleep on time","Save money","Journal","Learn a skill","Family time","Limit screen time","Yoga","Gratitude"))
    if(showGoalDialog) SimplePlannerDialog(if(goalEditing<0) "Add a goal" else "Edit goal",goalDraft,{goalDraft=it},{if(goalDraft.isNotBlank()){val g=state.goals.toMutableList();val item=PlannerGoal(goalDraft.trim(),if(goalEditing<0)0 else g[goalEditing].progress);if(goalEditing<0)g.add(item) else g[goalEditing]=item;state=state.copy(goals=g)};showGoalDialog=false},{showGoalDialog=false})
    if(showPlanDialog) AlertDialog(onDismissRequest={showPlanDialog=false},title={Text(selectedDate.format(DateTimeFormatter.ofPattern("d MMMM yyyy")))},
        text={OutlinedTextField(planInput,{planInput=it},label={Text("Plan")},modifier=Modifier.fillMaxWidth())},
        confirmButton={TextButton(onClick={val plans=state.plansByDate.toMutableMap();val day=plans[dateKey].orEmpty().toMutableList();if(planInput.isNotBlank()){if(editingPlan<0)day.add(planInput.trim()) else if(editingPlan<day.size)day[editingPlan]=planInput.trim();plans[dateKey]=day;state=state.copy(plansByDate=plans)};showPlanDialog=false}){Text("Save")}},
        dismissButton={Row { if(editingPlan>=0) TextButton(onClick={val plans=state.plansByDate.toMutableMap();val day=plans[dateKey].orEmpty().toMutableList();if(editingPlan<day.size)day.removeAt(editingPlan);plans[dateKey]=day;state=state.copy(plansByDate=plans);showPlanDialog=false}){Text("Delete",color=MaterialTheme.colorScheme.error)};TextButton(onClick={showPlanDialog=false}){Text("Cancel")} }})
}

@Composable
private fun SimplePlannerDialog(title:String,value:String,onValue:(String)->Unit,onSave:()->Unit,onDismiss:()->Unit,suggestions:List<String> = emptyList()) {
    AlertDialog(onDismissRequest=onDismiss,title={Text(title,fontFamily=FontFamily.Serif)},
        text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value,onValue,label={Text("Type here")},modifier=Modifier.fillMaxWidth())
            if(suggestions.isNotEmpty()) { Text("Suggestions",fontWeight=FontWeight.Bold); suggestions.chunked(2).forEach { row -> Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) { row.forEach { s -> AssistChip(onClick={onValue(s)},label={Text(s,fontSize=11.sp)}) } } } }
        }},
        confirmButton={TextButton(onClick=onSave){Text("Save")}},dismissButton={TextButton(onClick=onDismiss){Text("Cancel")}})
}

@Composable
private fun PlannerCard(content:@Composable ColumnScope.()->Unit) {
    Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(22.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface.copy(alpha=.94f)),elevation=CardDefaults.cardElevation(3.dp)) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
    }
}

@Composable
private fun TodayPlannerPage(state:PlannerState,onState:(PlannerState)->Unit,today:LocalDate,onAddTodo:()->Unit,onEditTodo:(Int)->Unit,onAddHabit:()->Unit,onEditHabit:(Int)->Unit) {
    val key=today.toString()
    LazyColumn(Modifier.fillMaxSize().padding(14.dp),verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(bottom=24.dp)) {
        item { PlannerCard {
            Text(today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy",Locale.getDefault())),color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.SemiBold)
            Text(if(state.name.isBlank()) "Make today count" else "Good day, ${state.name}",fontFamily=FontFamily.Serif,fontSize=27.sp,fontWeight=FontWeight.Bold)
            Text("A fresh page for your 2027.")
        } }
        item { PlannerCard {
            Row(verticalAlignment=Alignment.CenterVertically) { Text("To-do list",fontFamily=FontFamily.Serif,fontSize=22.sp,modifier=Modifier.weight(1f));IconButton(onClick=onAddTodo){Icon(Icons.Default.AddCircle,null)} }
            if(state.todos.isEmpty()) Text("No tasks yet. Add your first task.")
            state.todos.forEachIndexed { i, task -> Row(verticalAlignment=Alignment.CenterVertically) {
                Checkbox(checked=task.done,onCheckedChange={v->val a=state.todos.toMutableList();a[i]=task.copy(done=v);onState(state.copy(todos=a))})
                Text(task.title,Modifier.weight(1f),textDecoration=if(task.done) androidx.compose.ui.text.style.TextDecoration.LineThrough else null)
                IconButton(onClick={onEditTodo(i)}){Icon(Icons.Default.Edit,null)}
                IconButton(onClick={val a=state.todos.toMutableList();a.removeAt(i);onState(state.copy(todos=a))}){Icon(Icons.Default.DeleteOutline,null)}
            } }
        } }
        item { PlannerCard {
            Row(verticalAlignment=Alignment.CenterVertically) { Text("Daily habits",fontFamily=FontFamily.Serif,fontSize=22.sp,modifier=Modifier.weight(1f));IconButton(onClick=onAddHabit){Icon(Icons.Default.Add,null)} }
            if(state.habits.isEmpty()) Text("Add habits that matter to you.")
            state.habits.forEachIndexed { i,h -> Row(verticalAlignment=Alignment.CenterVertically) {
                Checkbox(checked=today.toString() in h.completedDates,onCheckedChange={v->val a=state.habits.toMutableList();val dates=h.completedDates.toMutableList();if(v && today.toString() !in dates) dates.add(today.toString());if(!v) dates.remove(today.toString());a[i]=h.copy(completedDates=dates);onState(state.copy(habits=a))})
                Text(h.title,Modifier.weight(1f))
                IconButton(onClick={onEditHabit(i)}){Icon(Icons.Default.Edit,null)}
                IconButton(onClick={val a=state.habits.toMutableList();a.removeAt(i);onState(state.copy(habits=a))}){Icon(Icons.Default.DeleteOutline,null)}
            } }
        } }
        item { PlannerCard {
            Text("How are you feeling?",fontFamily=FontFamily.Serif,fontSize=22.sp)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                plannerMoodNames.forEachIndexed { i,m -> Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.clickable{onState(state.copy(moodByDate=state.moodByDate+(key to i)))}) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(Color(plannerMoodColors[i])),contentAlignment=Alignment.Center) { if(state.moodByDate[key]==i) Icon(Icons.Default.Check,null,tint=Color.White) }
                    Text(m,fontSize=9.sp)
                } }
            }
        } }
        item { var journal by remember(state.journalByDate[key]) { mutableStateOf(state.journalByDate[key].orEmpty()) }
            PlannerCard {
                Text("A little journal",fontFamily=FontFamily.Serif,fontSize=22.sp)
                OutlinedTextField(journal,{journal=it;onState(state.copy(journalByDate=state.journalByDate+(key to it)))},modifier=Modifier.fillMaxWidth(),minLines=3,placeholder={Text("Write what is on your mind…")})
                Text("Your notes are saved automatically.",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun GoalsPlannerPage(state:PlannerState,onState:(PlannerState)->Unit,onAdd:()->Unit,onEdit:(Int)->Unit) {
    val total=if(state.goals.isEmpty())0 else state.goals.sumOf{it.progress}/state.goals.size
    LazyColumn(Modifier.fillMaxSize().padding(14.dp),verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(bottom=24.dp)) {
        item { PlannerCard {
            Text("Your progress",fontFamily=FontFamily.Serif,fontSize=22.sp)
            Text("$total%",fontSize=44.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary)
            LinearProgressIndicator(progress={total/100f},modifier=Modifier.fillMaxWidth())
            Text("Average progress across your goals")
        } }
        item { Row(verticalAlignment=Alignment.CenterVertically) { Text("My 3 biggest goals",fontFamily=FontFamily.Serif,fontSize=22.sp,modifier=Modifier.weight(1f));if(state.goals.size<3) IconButton(onClick=onAdd){Icon(Icons.Default.AddCircle,null)} } }
        if(state.goals.isEmpty()) item { Text("Add your goals to begin. You can edit or remove them anytime.") }
        items(state.goals.size) { i ->
            val goal=state.goals[i]
            PlannerCard {
                Row(verticalAlignment=Alignment.CenterVertically) { Text(goal.title,Modifier.weight(1f),fontWeight=FontWeight.Bold);IconButton(onClick={onEdit(i)}){Icon(Icons.Default.Edit,null)};IconButton(onClick={onState(state.copy(goals=state.goals.filterIndexed{idx,_->idx!=i}))}){Icon(Icons.Default.DeleteOutline,null)} }
                Text("${goal.progress}%",color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.Bold)
                LinearProgressIndicator(progress={goal.progress/100f},modifier=Modifier.fillMaxWidth())
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.End,modifier=Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick={val a=state.goals.toMutableList();a[i]=goal.copy(progress=(goal.progress-5).coerceAtLeast(0));onState(state.copy(goals=a))}) { Text("− 5") }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick={val a=state.goals.toMutableList();a[i]=goal.copy(progress=(goal.progress+5).coerceAtMost(100));onState(state.copy(goals=a))}) { Text("+ 5") }
                }
            }
        }
    }
}

@Composable
private fun CalendarPlannerPage(state:PlannerState,onState:(PlannerState)->Unit,month:YearMonth,onMonth:(YearMonth)->Unit,onSelectDate:(LocalDate)->Unit,onEditPlan:(LocalDate,Int,String)->Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(14.dp),verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(bottom=24.dp)) {
        item { PlannerCard {
            Row(verticalAlignment=Alignment.CenterVertically) { IconButton(onClick={if(month.monthValue>1)onMonth(month.minusMonths(1))}){Icon(Icons.Default.ChevronLeft,null)};Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")),Modifier.weight(1f),fontFamily=FontFamily.Serif,fontSize=22.sp);IconButton(onClick={if(month.monthValue<12)onMonth(month.plusMonths(1))}){Icon(Icons.Default.ChevronRight,null)} }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) { listOf("M","T","W","T","F","S","S").forEach { Text(it,Modifier.weight(1f),textAlign=androidx.compose.ui.text.style.TextAlign.Center,fontWeight=FontWeight.Bold) } }
            val firstOffset=(month.atDay(1).dayOfWeek.value-1)
            val slots: List<Int?> = (0 until firstOffset).map { null as Int? } + (1..month.lengthOfMonth()).map { it }
            slots.chunked(7).forEach { chunk ->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    chunk.forEach { d ->
                        if(d==null) Spacer(Modifier.weight(1f).aspectRatio(1f)) else {
                            val date=month.atDay(d);val plans=state.plansByDate[date.toString()].orEmpty()
                            Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(if(plans.isNotEmpty())MaterialTheme.colorScheme.primary.copy(alpha=.14f) else MaterialTheme.colorScheme.surface.copy(alpha=.75f)).clickable{onSelectDate(date)},contentAlignment=Alignment.Center) {
                                Column(horizontalAlignment=Alignment.CenterHorizontally) { Text(d.toString(),fontWeight=FontWeight.SemiBold);if(plans.isNotEmpty())Box(Modifier.size(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)) }
                            }
                        }
                    }
                    repeat(7-chunk.size){Spacer(Modifier.weight(1f).aspectRatio(1f))}
                }
            }
        } }
        item { Text("Plans this month",fontFamily=FontFamily.Serif,fontSize=22.sp) }
        val all=state.plansByDate.filterKeys{it.startsWith(month.toString())}.toSortedMap()
        all.forEach { (date,plans) ->
            item(key=date) { PlannerCard {
                Text(runCatching{LocalDate.parse(date).format(DateTimeFormatter.ofPattern("EEE, d MMM"))}.getOrDefault(date),fontWeight=FontWeight.Bold)
                plans.forEachIndexed { i,p -> Row(verticalAlignment=Alignment.CenterVertically) { Text(p,Modifier.weight(1f));IconButton(onClick={onEditPlan(LocalDate.parse(date),i,p)}){Icon(Icons.Default.Edit,null)} } }
            } }
        }
    }
}

@Composable
private fun YearPlannerPage(state:PlannerState,onState:(PlannerState)->Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(14.dp),verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(bottom=24.dp)) {
        item { PlannerCard { Text("Your 2027 in moods",fontFamily=FontFamily.Serif,fontSize=24.sp);Text("One dot for every day. Pick a mood in Today to colour its day.") } }
        items((1..12).toList()) { m ->
            val month=YearMonth.of(2027,m)
            PlannerCard {
                Text(month.format(DateTimeFormatter.ofPattern("MMMM")),fontWeight=FontWeight.Bold)
                val start=month.atDay(1).dayOfWeek.value-1
                Row(horizontalArrangement=Arrangement.spacedBy(3.dp)) { repeat(start){Spacer(Modifier.size(9.dp))};(1..month.lengthOfMonth()).forEach { d ->
                    val key=month.atDay(d).toString();val mood=state.moodByDate[key]
                    Box(Modifier.size(9.dp).clip(CircleShape).background(mood?.let{Color(plannerMoodColors[it.coerceIn(0,4)])} ?: MaterialTheme.colorScheme.outlineVariant))
                } }
            }
        }
        item { Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) { plannerMoodNames.forEachIndexed{i,n->Box(Modifier.size(10.dp).clip(CircleShape).background(Color(plannerMoodColors[i])));Text(n,fontSize=9.sp)} } }
    }
}
