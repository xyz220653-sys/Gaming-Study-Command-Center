
package com.shubham.study

import android.os.Bundle
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

private val Neon = Color(0xFF65FF85)
private val Cyan = Color(0xFF42E8E8)
private val Background = Color(0xFF080D0B)
private val Panel = Color(0xFF142019)
private val Muted = Color(0xFF9AB9A2)

data class StudyTask(
    val id: String,
    val title: String,
    val done: Boolean = false
)

data class StudyModule(
    val id: String,
    val title: String,
    val subtitle: String,
    val tasks: List<StudyTask>
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            GamingStudyApp()
        }
    }
}

@Composable
fun GamingStudyApp() {
    val context = androidx.compose.ui.platform.LocalContext.current

    var modules by remember {
        mutableStateOf(loadModules(context))
    }

    var showIntro by remember { mutableStateOf(true) }
    var selectedModule by remember { mutableStateOf<String?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var newTaskTitle by remember { mutableStateOf("") }
    var showLevelUp by remember { mutableStateOf(false) }

    val completedCount = modules.sumOf { module ->
        module.tasks.count { it.done }
    }

    val totalCount = modules.sumOf { it.tasks.size }
    val xp = completedCount * 25
    val level = (xp / 500) + 1
    val levelXp = xp % 500
    val progress = levelXp / 500f

    var previousLevel by remember { mutableIntStateOf(level) }

    LaunchedEffect(Unit) {
        delay(2800)
        showIntro = false
    }

    LaunchedEffect(level) {
        if (level > previousLevel) {
            showLevelUp = true
        }
        previousLevel = level
    }

    LaunchedEffect(modules) {
        saveModules(context, modules)
    }

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(exportModules(modules).toByteArray())
                }
                Toast.makeText(context, "Backup saved successfully", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Backup failed", Toast.LENGTH_LONG).show()
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val json = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()?.use { it.readText() }
                if (!json.isNullOrBlank()) {
                    modules = importModules(json)
                    Toast.makeText(context, "Backup restored!", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Could not restore this backup", Toast.LENGTH_LONG).show()
            }
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Neon,
            secondary = Cyan,
            background = Background,
            surface = Panel,
            onPrimary = Background,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Background)
        ) {
            AnimatedVisibility(
                visible = showIntro,
                exit = fadeOut(animationSpec = tween(650))
            ) {
                HologramIntro()
            }

            AnimatedVisibility(
                visible = !showIntro,
                enter = fadeIn(tween(700)) +
                    slideInVertically(
                        initialOffsetY = { it / 8 },
                        animationSpec = tween(650)
                    )
            ) {
                if (selectedModule == null) {
                    DashboardScreen(
                        modules = modules,
                        xp = xp,
                        level = level,
                        progress = progress,
                        levelXp = levelXp,
                        completedCount = completedCount,
                        totalCount = totalCount,
                        onOpenModule = { selectedModule = it },
                        onBackup = {
                            backupLauncher.launch("Shubham_Study_Backup.json")
                        },
                        onRestore = {
                            restoreLauncher.launch(arrayOf(
                                "application/json",
                                "text/plain",
                                "*/*"
                            ))
                        }
                    )
                } else {
                    val module = modules.firstOrNull {
                        it.id == selectedModule
                    }

                    if (module != null) {
                        ModuleScreen(
                            module = module,
                            onBack = { selectedModule = null },
                            onAddTask = { showAddDialog = true },
                            onToggleTask = { taskId, checked ->
                                modules = modules.map { item ->
                                    if (item.id == module.id) {
                                        item.copy(
                                            tasks = item.tasks.map { task ->
                                                if (task.id == taskId) {
                                                    task.copy(done = checked)
                                                } else task
                                            }
                                        )
                                    } else item
                                }
                            }
                        )
                    }
                }
            }

            if (showAddDialog && selectedModule != null) {
                AlertDialog(
                    onDismissRequest = {
                        showAddDialog = false
                        newTaskTitle = ""
                    },
                    title = { Text("ADD NEW MISSION", color = Neon) },
                    text = {
                        OutlinedTextField(
                            value = newTaskTitle,
                            onValueChange = { newTaskTitle = it },
                            label = { Text("Mission or study topic") },
                            singleLine = true
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val title = newTaskTitle.trim()
                                if (title.isNotEmpty()) {
                                    modules = modules.map { module ->
                                        if (module.id == selectedModule) {
                                            module.copy(
                                                tasks = module.tasks + StudyTask(
                                                    id = System.currentTimeMillis().toString(),
                                                    title = title
                                                )
                                            )
                                        } else module
                                    }
                                }
                                newTaskTitle = ""
                                showAddDialog = false
                            }
                        ) {
                            Text("ADD MISSION", color = Neon)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = {
                            showAddDialog = false
                            newTaskTitle = ""
                        }) {
                            Text("CANCEL")
                        }
                    },
                    containerColor = Panel
                )
            }

            if (showLevelUp) {
                AlertDialog(
                    onDismissRequest = { showLevelUp = false },
                    containerColor = Panel,
                    title = {
                        Text(
                            "LEVEL UP!",
                            color = Neon,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Black
                        )
                    },
                    text = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("★", color = Neon, fontSize = 58.sp)
                            Text(
                                "COMMANDER LEVEL $level",
                                color = Color.White,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Your hard work earned you a new rank.",
                                color = Muted
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showLevelUp = false }) {
                            Text("LET'S GO!", color = Neon)
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun HologramIntro() {
    val transition = rememberInfiniteTransition(label = "hologram")

    val pulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val glow by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow"
    )

    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = androidx.compose.animation.core.LinearEasing)
        ),
        label = "rotation"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Background),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(290.dp)
                .graphicsLayer {
                    scaleX = pulse
                    scaleY = pulse
                    rotationZ = rotation
                }
                .border(
                    1.dp,
                    Neon.copy(alpha = glow),
                    CircleShape
                )
        )

        Box(
            modifier = Modifier
                .size(220.dp)
                .graphicsLayer {
                    scaleX = 1.2f - (pulse - 0.88f)
                    scaleY = 1.2f - (pulse - 0.88f)
                }
                .border(
                    2.dp,
                    Cyan.copy(alpha = glow),
                    CircleShape
                )
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp)
        ) {
            Text(
                "◈",
                color = Neon,
                fontSize = 82.sp,
                modifier = Modifier.graphicsLayer {
                    alpha = glow
                    scaleX = pulse
                    scaleY = pulse
                }
            )

            Spacer(Modifier.height(18.dp))

            Text(
                "COMMANDER",
                color = Neon,
                fontSize = 27.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 5.sp
            )

            Text(
                "STUDY COMMAND CENTER",
                color = Color.White,
                fontSize = 13.sp,
                letterSpacing = 2.sp
            )

            Spacer(Modifier.height(34.dp))

            Text(
                "HOLOGRAM SYSTEM INITIALIZING",
                color = Cyan,
                fontSize = 10.sp,
                letterSpacing = 2.sp
            )

            Spacer(Modifier.height(12.dp))

            LinearProgressIndicator(
                modifier = Modifier.width(190.dp).height(4.dp),
                color = Neon,
                trackColor = Panel
            )

            Spacer(Modifier.height(14.dp))

            Text(
                "PREPARE FOR YOUR NEXT MISSION",
                color = Muted,
                fontSize = 10.sp,
                letterSpacing = 1.sp
            )
        }
    }
}

@Composable
fun DashboardScreen(
    modules: List<StudyModule>,
    xp: Int,
    level: Int,
    progress: Float,
    levelXp: Int,
    completedCount: Int,
    totalCount: Int,
    onOpenModule: (String) -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(900),
        label = "xpProgress"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    "SHUBHAM // HQ",
                    color = Neon,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp
                )
                Text(
                    "STUDY COMMAND SYSTEM",
                    color = Muted,
                    fontSize = 10.sp,
                    letterSpacing = 2.sp
                )
            }
            Surface(
                color = Color(0xFF173821),
                shape = RoundedCornerShape(20.dp)
            ) {
                Text(
                    "● ONLINE",
                    color = Neon,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = Panel),
            border = BorderStroke(1.dp, Neon.copy(alpha = 0.65f)),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "PLAYER PROFILE",
                    color = Cyan,
                    fontSize = 11.sp,
                    letterSpacing = 2.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "LEVEL $level",
                            color = Neon,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            rankForLevel(level),
                            color = Color.White,
                            fontSize = 13.sp,
                            letterSpacing = 2.sp
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            "$xp XP",
                            color = Neon,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text("TOTAL EXPERIENCE", color = Muted, fontSize = 9.sp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("NEXT LEVEL", color = Muted, fontSize = 10.sp)
                    Text("$levelXp / 500 XP", color = Neon, fontSize = 10.sp)
                }

                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier.fillMaxWidth().height(9.dp),
                    color = Neon,
                    trackColor = Color(0xFF294332)
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(
                modifier = Modifier.weight(1f),
                value = "$completedCount",
                label = "MISSIONS DONE"
            )
            StatCard(
                modifier = Modifier.weight(1f),
                value = "${totalCount - completedCount}",
                label = "MISSIONS LEFT"
            )
            StatCard(
                modifier = Modifier.weight(1f),
                value = "${if (totalCount == 0) 0 else completedCount * 100 / totalCount}%",
                label = "COMPLETION"
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "MISSION SELECT",
                color = Neon,
                fontSize = 17.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp
            )
            Text("08 MODULES", color = Muted, fontSize = 10.sp)
        }

        modules.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { module ->
                    ModuleCard(
                        module = module,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenModule(module.id) }
                    )
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        Text(
            "SYSTEM DATA",
            color = Cyan,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onBackup,
                modifier = Modifier.weight(1f),
                border = BorderStroke(1.dp, Neon)
            ) {
                Text("BACKUP", color = Neon)
            }
            OutlinedButton(
                onClick = onRestore,
                modifier = Modifier.weight(1f),
                border = BorderStroke(1.dp, Cyan)
            ) {
                Text("RESTORE", color = Cyan)
            }
        }

        Text(
            "OFFLINE MODE // YOUR PROGRESS IS SAVED ON THIS DEVICE",
            color = Muted,
            fontSize = 9.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
        )
    }
}

@Composable
fun StatCard(
    modifier: Modifier = Modifier,
    value: String,
    label: String
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Panel),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color(0xFF294332))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 15.dp, horizontal = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                value,
                color = Neon,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                label,
                color = Muted,
                fontSize = 8.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun ModuleCard(
    module: StudyModule,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val done = module.tasks.count { it.done }
    val total = module.tasks.size
    val fraction = if (total == 0) 0f else done.toFloat() / total

    Card(
        modifier = modifier
            .height(132.dp)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = Panel),
        border = BorderStroke(1.dp, Neon.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                module.title.uppercase(),
                color = Neon,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                module.subtitle,
                color = Muted,
                fontSize = 10.sp
            )
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().height(5.dp),
                color = Neon,
                trackColor = Color(0xFF294332)
            )
            Text(
                "$done / $total COMPLETE",
                color = Color.White,
                fontSize = 9.sp
            )
        }
    }
}

@Composable
fun ModuleScreen(
    module: StudyModule,
    onBack: () -> Unit,
    onAddTask: () -> Unit,
    onToggleTask: (String, Boolean) -> Unit
) {
    val done = module.tasks.count { it.done }
    val total = module.tasks.size
    val progress = if (total == 0) 0f else done.toFloat() / total

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TextButton(onClick = onBack) {
            Text("← BACK TO COMMAND HQ", color = Neon)
        }

        Text(
            module.title.uppercase(),
            color = Neon,
            fontSize = 25.sp,
            fontWeight = FontWeight.Black
        )

        Text(module.subtitle, color = Muted, fontSize = 13.sp)

        Card(
            colors = CardDefaults.cardColors(containerColor = Panel),
            border = BorderStroke(1.dp, Neon.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("MISSION PROGRESS", color = Cyan, fontSize = 12.sp)
                Text(
                    "$done / $total COMPLETED",
                    color = Neon,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold
                )
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(9.dp),
                    color = Neon,
                    trackColor = Color(0xFF294332)
                )
                Text("Each completed mission earns 25 XP.", color = Muted, fontSize = 11.sp)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("YOUR MISSIONS", color = Neon, fontWeight = FontWeight.Bold)
            Button(
                onClick = onAddTask,
                colors = ButtonDefaults.buttonColors(containerColor = Neon)
            ) {
                Text("+ ADD", color = Background, fontWeight = FontWeight.Bold)
            }
        }

        if (module.tasks.isEmpty()) {
            Text(
                "No missions yet. Add your first study task.",
                color = Muted
            )
        }

        module.tasks.forEach { task ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Panel),
                border = BorderStroke(
                    1.dp,
                    if (task.done) Neon.copy(alpha = 0.8f)
                    else Color(0xFF294332)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleTask(task.id, !task.done) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = task.done,
                        onCheckedChange = {
                            onToggleTask(task.id, it)
                        },
                        colors = CheckboxDefaults.colors(
                            checkedColor = Neon,
                            uncheckedColor = Muted,
                            checkmarkColor = Background
                        )
                    )
                    Text(
                        task.title,
                        modifier = Modifier.weight(1f),
                        color = if (task.done) Muted else Color.White,
                        fontSize = 14.sp
                    )
                    if (task.done) {
                        Text("+25 XP", color = Neon, fontSize = 11.sp)
                    }
                }
            }
        }

        Spacer(Modifier.height(25.dp))
    }
}

private fun rankForLevel(level: Int): String {
    return when {
        level >= 20 -> "LEGENDARY COMMANDER"
        level >= 15 -> "ELITE COMMANDER"
        level >= 10 -> "MASTER OPERATIVE"
        level >= 5 -> "VETERAN OPERATIVE"
        level >= 3 -> "ADVANCED ROOKIE"
        else -> "ROOKIE OPERATIVE"
    }
}

private fun defaultModules(): List<StudyModule> {
    return listOf(
        StudyModule(
            "dashboard",
            "Dashboard",
            "Command HQ and weekly goals",
            listOf(
                StudyTask("d1", "Set today's study target"),
                StudyTask("d2", "Review overall study progress")
            )
        ),
        StudyModule(
            "daily",
            "Daily Tracker",
            "Your daily study missions",
            listOf(
                StudyTask("dt1", "Plan today's study session"),
                StudyTask("dt2", "Complete a focused study session"),
                StudyTask("dt3", "Review what you learned")
            )
        ),
        StudyModule(
            "civil",
            "Civil Engineering",
            "Core engineering syllabus",
            listOf(
                StudyTask("c1", "Add your first syllabus topic"),
                StudyTask("c2", "Study one engineering topic")
            )
        ),
        StudyModule(
            "quant",
            "Quant Aptitude",
            "Numerical and reasoning practice",
            listOf(
                StudyTask("q1", "Practice quantitative questions"),
                StudyTask("q2", "Review mistakes")
            )
        ),
        StudyModule(
            "revision",
            "Revision Tracker",
            "Revisit and retain knowledge",
            listOf(
                StudyTask("r1", "Revise a previous topic"),
                StudyTask("r2", "Test your memory")
            )
        ),
        StudyModule(
            "mcq",
            "MCQ Practice",
            "Question practice arena",
            listOf(
                StudyTask("m1", "Complete an MCQ practice set"),
                StudyTask("m2", "Review incorrect answers")
            )
        ),
        StudyModule(
            "mock",
            "Mock Test Tracker",
            "Test performance and analysis",
            listOf(
                StudyTask("mt1", "Attempt a mock test"),
                StudyTask("mt2", "Analyse your test result")
            )
        ),
        StudyModule(
            "extra",
            "Extra Work Log",
            "Additional study and activities",
            listOf(
                StudyTask("e1", "Log extra study work"),
                StudyTask("e2", "Record a learning achievement")
            )
        )
    )
}

private fun saveModules(
    context: Context,
    modules: List<StudyModule>
) {
    context.getSharedPreferences("study_command", Context.MODE_PRIVATE)
        .edit()
        .putString("modules_json", exportModules(modules))
        .apply()
}

private fun loadModules(context: Context): List<StudyModule> {
    return try {
        val saved = context.getSharedPreferences(
            "study_command",
            Context.MODE_PRIVATE
        ).getString("modules_json", null)

        if (saved.isNullOrBlank()) defaultModules()
        else importModules(saved)
    } catch (e: Exception) {
        defaultModules()
    }
}

private fun exportModules(modules: List<StudyModule>): String {
    val root = JSONObject()
    val moduleArray = JSONArray()

    modules.forEach { module ->
        val moduleObject = JSONObject()
        moduleObject.put("id", module.id)
        moduleObject.put("title", module.title)
        moduleObject.put("subtitle", module.subtitle)

        val taskArray = JSONArray()
        module.tasks.forEach { task ->
            val taskObject = JSONObject()
            taskObject.put("id", task.id)
            taskObject.put("title", task.title)
            taskObject.put("done", task.done)
            taskArray.put(taskObject)
        }

        moduleObject.put("tasks", taskArray)
        moduleArray.put(moduleObject)
    }

    root.put("modules", moduleArray)
    return root.toString(2)
}

private fun importModules(json: String): List<StudyModule> {
    val root = JSONObject(json)
    val moduleArray = root.getJSONArray("modules")
    val result = mutableListOf<StudyModule>()

    for (i in 0 until moduleArray.length()) {
        val obj = moduleArray.getJSONObject(i)
        val taskArray = obj.getJSONArray("tasks")
        val tasks = mutableListOf<StudyTask>()

        for (j in 0 until taskArray.length()) {
            val task = taskArray.getJSONObject(j)
            tasks.add(
                StudyTask(
                    id = task.getString("id"),
                    title = task.getString("title"),
                    done = task.optBoolean("done", false)
                )
            )
        }

        result.add(
            StudyModule(
                id = obj.getString("id"),
                title = obj.getString("title"),
                subtitle = obj.optString("subtitle", ""),
                tasks = tasks
            )
        )
    }

    if (result.isEmpty()) throw IllegalArgumentException("Empty backup")
    return result
}
