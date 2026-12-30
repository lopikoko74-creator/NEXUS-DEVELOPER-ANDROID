package com.nexus.developer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nexus.developer.agent.AgentRun
import com.nexus.developer.agent.AgentTask
import com.nexus.developer.agent.SqliteAgentRunStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NexusDeveloperApp() }
    }
}

@Composable
private fun NexusDeveloperApp() {
    val context = LocalContext.current
    val runStore = remember(context) { SqliteAgentRunStore(context) }
    val scope = rememberCoroutineScope()
    var task by remember { mutableStateOf("") }
    var status by remember {
        mutableStateOf("Локальная модель ещё не установлена. Исполнитель не подключён.")
    }
    var saving by remember { mutableStateOf(false) }
    var recentRuns by remember { mutableStateOf(emptyList<AgentRun>()) }

    LaunchedEffect(runStore) {
        recentRuns = withContext(Dispatchers.IO) {
            runCatching { runStore.listRecent(5) }.getOrDefault(emptyList())
        }
    }

    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.fillMaxSize().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("NEXUS DEVELOPER", style = MaterialTheme.typography.headlineSmall)
                Text("ANDROID • LOCAL AI • GITHUB BUILDS", style = MaterialTheme.typography.labelMedium)
                Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("АГЕНТ РАЗРАБОТКИ", style = MaterialTheme.typography.titleMedium)
                        Text("Интеллект: локальная модель, пока не подключена")
                        Text("Сборка: GitHub Actions")
                        Text("Защита: опасные действия требуют подтверждения")
                    }
                }
                OutlinedTextField(
                    value = task,
                    onValueChange = { task = it },
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                    label = { Text("Задача для NEXUS") },
                    placeholder = { Text("Например: создай Android-приложение заметок…") },
                    minLines = 4,
                    maxLines = 8
                )
                Button(
                    enabled = !saving,
                    onClick = {
                        val created = AgentTask.create(task)
                        created.fold(
                            onSuccess = { draft ->
                                saving = true
                                status = "Сохраняю задачу локально…"
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val run = AgentRun(UUID.randomUUID().toString(), draft)
                                            runStore.create(run)
                                            runStore.listRecent(5)
                                        }
                                    }
                                    result.fold(
                                        onSuccess = { history ->
                                            recentRuns = history
                                            status = "Задача сохранена локально. Исполнение ещё не запускалось."
                                        },
                                        onFailure = { error ->
                                            status = "Не удалось сохранить задачу: ${error.message ?: "ошибка БД"}"
                                        }
                                    )
                                    saving = false
                                }
                            },
                            onFailure = { error -> status = error.message ?: "Не удалось создать задачу." }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (saving) "СОХРАНЕНИЕ…" else "СОХРАНИТЬ ЗАДАЧУ") }
                Text(status, style = MaterialTheme.typography.bodySmall)
                if (recentRuns.isNotEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("ПОСЛЕДНИЕ ЗАДАЧИ", style = MaterialTheme.typography.titleSmall)
                            recentRuns.forEach { run ->
                                Text("• ${run.task.instruction.take(90)}")
                                Text(
                                    "Статус: ${run.status} · ревизия ${run.revision}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}
