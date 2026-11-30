
package com.shubham.study

import android.os.Bundle
import android.content.Context
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

data class Quest(val title: String, var done: Boolean = false)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { StudyApp(this) }
    }
}

@Composable
fun StudyApp(context: Context) {
    val prefs = remember {
        context.getSharedPreferences("study_data", Context.MODE_PRIVATE)
    }

    val quests = remember {
        mutableStateListOf<Quest>().apply {
            val saved = prefs.getString("quests", null)
            if (saved != null) {
                try {
                    val array = JSONArray(saved)
                    for (i in 0 until array.length()) {
                        val item = array.getJSONObject(i)
                        add(Quest(item.getString("title"), item.getBoolean("done")))
                    }
                } catch (_: Exception) { }
            }
        }
    }

    var newQuest by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    fun save() {
        val array = JSONArray()
        quests.forEach {
            array.put(
                JSONObject()
                    .put("title", it.title)
                    .put("done", it.done)
            )
        }
        prefs.edit().putString("quests", array.toString()).apply()
    }

    val xp = quests.count { it.done } * 10
    val level = (xp / 100) + 1
    val progress = (xp % 100) / 100f

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val data = JSONObject().put("version", 1)
                val array = JSONArray()
                quests.forEach {
                    array.put(
                        JSONObject()
                            .put("title", it.title)
                            .put("done", it.done)
                    )
                }
                data.put("quests", array)
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(data.toString(2).toByteArray())
                }
                message = "Backup saved successfully!"
            } catch (e: Exception) {
                message = "Backup failed: ${e.message}"
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val text = context.contentResolver
                    .openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Could not read backup")

                val data = JSONObject(text)
                require(data.getInt("version") == 1)
                val array = data.getJSONArray("quests")
                val restored = mutableListOf<Quest>()

                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    restored.add(
                        Quest(item.getString("title"), item.getBoolean("done"))
                    )
                }

                quests.clear()
                quests.addAll(restored)
                save()
                message = "Backup restored successfully!"
            } catch (e: Exception) {
                message = "Invalid backup: ${e.message}"
            }
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF00E5FF),
            secondary = Color(0xFFB388FF),
            background = Color(0xFF090D18),
            surface = Color(0xFF151D30)
        )
    ) {
        Scaffold(
            containerColor = Color(0xFF090D18)
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Text(
                        "🎮 STUDY COMMAND CENTER",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color(0xFF00E5FF)
                    )
                    Text(
                        "YOUR STUDY. YOUR LEVEL. YOUR VICTORY.",
                        color = Color.LightGray
                    )
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFF151D30)
                        ),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Text("PLAYER LEVEL $level",
                                color = Color(0xFFB388FF))
                            Text("$xp XP",
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color(0xFF00E5FF))
                            Text("${100 - (xp % 100)} XP TO NEXT LEVEL",
                                color = Color.LightGray)
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth()
                                    .padding(top = 12.dp),
                            )
                            Text(
                                "${quests.count { it.done }} / ${quests.size} quests completed",
                                color = Color.White
                            )
                        }
                    }
                }

                item {
                    Text("⚔️ DAILY QUESTS",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color(0xFF00E5FF))
                    OutlinedTextField(
                        value = newQuest,
                        onValueChange = { newQuest = it },
                        label = { Text("Enter a study mission") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (newQuest.isNotBlank()) {
                                quests.add(Quest(newQuest.trim()))
                                newQuest = ""
                                save()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("ADD QUEST")
                    }
                }

                itemsIndexed(quests) { index, quest ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFF151D30)
                        )
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(quest.title, color = Color.White)
                                Text(
                                    if (quest.done) "COMPLETED · +10 XP"
                                    else "REWARD · 10 XP",
                                    color = Color(0xFF00E5FF)
                                )
                            }
                            Checkbox(
                                checked = quest.done,
                                onCheckedChange = {
                                    quests[index] = quest.copy(done = it)
                                    save()
                                }
                            )
                        }
                    }
                }

                item {
                    Text("💾 DATA MANAGEMENT",
                        color = Color(0xFFB388FF),
                        style = MaterialTheme.typography.titleLarge)
                    Button(
                        onClick = {
                            backupLauncher.launch("StudyCommandCenterBackup.json")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("BACKUP MY DATA")
                    }
                    OutlinedButton(
                        onClick = {
                            restoreLauncher.launch(arrayOf("application/json"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("RESTORE MY DATA")
                    }
                    Text(message, color = Color(0xFF00E676))
                }
            }
        }
    }
}
