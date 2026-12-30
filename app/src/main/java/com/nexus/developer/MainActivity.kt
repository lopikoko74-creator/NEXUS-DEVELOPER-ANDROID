package com.nexus.developer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NexusDeveloperApp() }
    }
}

@Composable
private fun NexusDeveloperApp() {
    var task by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Локальный интеллект ещё не подключён") }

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
                        Text("Модель: ожидает установки GGUF")
                        Text("Сборка: GitHub Actions")
                        Text("Режим: автономный")
                    }
                }
                OutlinedTextField(
                    value = task,
                    onValueChange = { task = it },
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                    label = { Text("Задача для NEXUS") },
                    placeholder = { Text("Например: создай Android-приложение заметок…") },
                    minLines = 4
                )
                Button(
                    onClick = { status = if (task.isBlank()) "Сначала опиши задачу" else "Задача принята. Подключение агента будет следующим этапом." },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("ЗАПУСТИТЬ ЗАДАЧУ") }
                Text(status, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}
