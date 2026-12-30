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
import androidx.compose.ui.unit.dp
import com.nexus.developer.agent.AgentTask

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NexusDeveloperApp() }
    }
}

@Composable
private fun NexusDeveloperApp() {
    var task by remember { mutableStateOf("") }
    var status by remember {
        mutableStateOf("Локальная модель ещё не установлена. Задачи пока не исполняются.")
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
                        Text("Безопасность: опасные действия потребуют подтверждения")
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
                    onClick = {
                        status = AgentTask.create(task).fold(
                            onSuccess = { draft ->
                                "Черновик задачи подготовлен (${draft.instruction.length} символов). Исполнитель пока не подключён."
                            },
                            onFailure = { error -> error.message ?: "Не удалось создать задачу." }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("ПОДГОТОВИТЬ ЗАДАЧУ") }
                Text(status, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}
