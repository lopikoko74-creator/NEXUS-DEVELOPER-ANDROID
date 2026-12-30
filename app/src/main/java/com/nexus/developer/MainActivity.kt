package com.nexus.developer

import android.app.ActivityManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.nexus.developer.github.GitHubApiClient
import com.nexus.developer.github.GitHubTokenVault
import com.nexus.developer.github.GitHubWorkflowRun
import com.nexus.developer.agent.AgentRun
import com.nexus.developer.agent.AgentTask
import com.nexus.developer.agent.SqliteAgentRunStore
import com.nexus.developer.model.ChatHistoryStore
import com.nexus.developer.model.ChatMessage
import com.nexus.developer.model.ChatPromptBuilder
import com.nexus.developer.model.ChatRole
import com.nexus.developer.model.LocalModelRuntime
import com.nexus.developer.model.ModelFileStore
import com.nexus.developer.model.ModelRuntimeProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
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
    val modelStore = remember(context) { ModelFileStore(context) }
    val chatStore = remember(context) { ChatHistoryStore(context) }
    val runtime = remember { LocalModelRuntime() }
    val scope = rememberCoroutineScope()
    var task by remember { mutableStateOf("") }
    var githubToken by remember { mutableStateOf("") }
    var githubRepo by remember { mutableStateOf("lopikoko74-creator/NEXUS-DEVELOPER-ANDROID") }
    var githubStatus by remember { mutableStateOf("GitHub не подключён.") }
    var githubBusy by remember { mutableStateOf(false) }
    var workflowRuns by remember { mutableStateOf(emptyList<GitHubWorkflowRun>()) }
    var githubFilePreview by remember { mutableStateOf("") }
    val tokenVault = remember(context) { GitHubTokenVault(context) }
    var prompt by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var chatMessages by remember { mutableStateOf(emptyList<ChatMessage>()) }
    var status by remember { mutableStateOf("Готов к настройке локальной модели.") }
    var saving by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var modelFile by remember { mutableStateOf<File?>(modelStore.currentModel().takeIf { it.isFile }) }
    var recentRuns by remember { mutableStateOf(emptyList<AgentRun>()) }
    val systemPrompt = remember(context) { runCatching { context.assets.open("nexus-system-prompt.txt").bufferedReader().use { it.readText() } }.getOrDefault(LocalModelRuntime.DEFAULT_SYSTEM_PROMPT) }

    val modelPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            busy = true
            status = "Импортирую GGUF в защищённое хранилище приложения…"
            scope.launch {
                val imported = withContext(Dispatchers.IO) { modelStore.import(uri) }
                imported.fold(
                    onSuccess = {
                        modelFile = it
                        status = "Модель скопирована: ${it.name} · ${it.length() / (1024 * 1024)} МБ. Можно загружать."
                    },
                    onFailure = { status = "Ошибка импорта: ${it.message}" }
                )
                busy = false
            }
        }
    }

    LaunchedEffect(chatStore) {
        chatMessages = withContext(Dispatchers.IO) { runCatching { chatStore.listRecent(20) }.getOrDefault(emptyList()) }
    }

    LaunchedEffect(runStore) {
        recentRuns = withContext(Dispatchers.IO) {
            runCatching { runStore.listRecent(5) }.getOrDefault(emptyList())
        }
    }

    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("NEXUS DEVELOPER", style = MaterialTheme.typography.headlineSmall)
                Text("ANDROID • LOCAL AI • GITHUB BUILDS", style = MaterialTheme.typography.labelMedium)

                Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ЛОКАЛЬНЫЙ ИНТЕЛЛЕКТ", style = MaterialTheme.typography.titleMedium)
                        Text(if (runtime.isAvailable) "Нативный движок llama.cpp встроен в приложение." else "Нативный движок не загружен.")
                        Text(if (runtime.isLoaded) "Модель: загружена в память" else "Модель: не загружена")
                        Text("Веса GGUF хранятся локально. Запросы не отправляются в облако.")
                        Button(
                            enabled = !busy,
                            onClick = { modelPicker.launch(arrayOf("*/*")) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("ВЫБРАТЬ GGUF-МОДЕЛЬ") }
                        Text(modelFile?.let { "Файл: ${it.name} · ${it.length() / (1024 * 1024)} МБ" } ?: "GGUF ещё не выбран.")
                        Button(
                            enabled = !busy && modelFile != null && runtime.isAvailable,
                            onClick = {
                                busy = true
                                status = "Загружаю модель в оперативную память…"
                                val selected = modelFile
                                val memoryInfo = ActivityManager.MemoryInfo().also {
                                    (context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as ActivityManager)
                                        .getMemoryInfo(it)
                                }
                                val profile = ModelRuntimeProfile.forDevice(
                                    memoryInfo.totalMem,
                                    Runtime.getRuntime().availableProcessors()
                                )
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        runtime.load(selected!!, contextSize = profile.contextSize, threads = profile.threads)
                                    }
                                    status = result.fold(
                                        onSuccess = { "Модель загружена локально · контекст ${profile.contextSize} · потоков ${profile.threads}." },
                                        onFailure = { "Ошибка загрузки: ${it.message}" }
                                    )
                                    busy = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("ЗАГРУЗИТЬ МОДЕЛЬ") }
                        Button(
                            enabled = !busy && runtime.isLoaded,
                            onClick = {
                                scope.launch {
                                    withContext(Dispatchers.IO) { runtime.unload() }
                                    status = "Модель выгружена из памяти."
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("ВЫГРУЗИТЬ МОДЕЛЬ") }
                    }
                }

                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Запрос локальному ИИ") },
                    placeholder = { Text("Например: проанализируй архитектуру Android-проекта…") },
                    minLines = 3,
                    maxLines = 6
                )
                Button(
                    enabled = !busy && runtime.isLoaded && prompt.isNotBlank(),
                    onClick = {
                        busy = true
                        answer = ""
                        status = "Модель обрабатывает запрос на устройстве…"
                        val userPrompt = prompt.trim()
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    chatStore.append(ChatRole.USER, userPrompt)
                                    val contextPrompt = ChatPromptBuilder.build(chatStore.listRecent(8))
                                    runtime.generate(contextPrompt, 256, systemPrompt).getOrThrow()
                                }
                            }
                            if (result.isSuccess) {
                                val generated = result.getOrThrow()
                                withContext(Dispatchers.IO) { chatStore.append(ChatRole.ASSISTANT, generated) }
                                chatMessages = withContext(Dispatchers.IO) { chatStore.listRecent(20) }
                                answer = generated
                                prompt = ""
                                status = "Ответ добавлен в локальную историю диалога."
                            } else {
                                chatMessages = withContext(Dispatchers.IO) { chatStore.listRecent(20) }
                                answer = "Ошибка генерации: ${result.exceptionOrNull()?.message}"
                                status = "Генерация завершилась ошибкой."
                            }
                            busy = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (busy) "ОБРАБОТКА…" else "ОТПРАВИТЬ ЗАПРОС") }
                if (answer.isNotBlank()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text("ПОСЛЕДНИЙ ОТВЕТ", style = MaterialTheme.typography.titleMedium)
                            Text(answer)
                        }
                    }
                }
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ЛОКАЛЬНАЯ ИСТОРИЯ ДИАЛОГА", style = MaterialTheme.typography.titleMedium)
                        Text("Последние сообщения хранятся только в базе данных приложения.")
                        chatMessages.takeLast(10).forEach { message ->
                            Text(if (message.role == ChatRole.USER) "ВЫ" else "NEXUS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary)
                            Text(message.content)
                        }
                        Button(
                            enabled = !busy && chatMessages.isNotEmpty(),
                            onClick = {
                                scope.launch {
                                    withContext(Dispatchers.IO) { chatStore.clear() }
                                    chatMessages = emptyList()
                                    answer = ""
                                    status = "Локальная история диалога очищена."
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("ОЧИСТИТЬ ИСТОРИЮ ДИАЛОГА") }
                    }
                }

                Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("GITHUB ИНТЕГРАЦИЯ", style = MaterialTheme.typography.titleMedium)
                        Text("Токен шифруется Android Keystore. В запросах используется только HTTPS.")
                        Text("Минимальные права fine-grained PAT: Metadata read, Contents read; Actions read для просмотра CI.")
                        OutlinedTextField(
                            value = githubToken,
                            onValueChange = { githubToken = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Fine-grained GitHub token") },
                            singleLine = true,
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation()
                        )
                        OutlinedTextField(
                            value = githubRepo,
                            onValueChange = { githubRepo = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("owner/repository") },
                            singleLine = true
                        )
                        Button(
                            enabled = !githubBusy && githubToken.isNotBlank(),
                            onClick = {
                                githubBusy = true
                                githubStatus = "Сохраняю токен в Android Keystore…"
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        runCatching { tokenVault.save(githubToken); true }
                                    }
                                    githubStatus = if (result.isSuccess) "Токен зашифрован и сохранён локально." else
                                        "Ошибка сохранения токена: ${result.exceptionOrNull()?.message}"
                                    githubToken = ""
                                    githubBusy = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("ЗАШИФРОВАТЬ И СОХРАНИТЬ ТОКЕН") }
                        Button(
                            enabled = !githubBusy && githubRepo.contains("/") &&
                                (githubToken.isNotBlank() || tokenVault.hasToken()),
                            onClick = {
                                githubBusy = true
                                githubStatus = "Проверяю GitHub API и доступ к репозиторию…"
                                val suppliedToken = githubToken
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val token = suppliedToken.takeIf { it.isNotBlank() } ?: tokenVault.load()
                                                ?: error("Сначала сохраните GitHub token.")
                                            val parts = githubRepo.trim().split("/")
                                            require(parts.size == 2) { "Формат репозитория: owner/repository." }
                                            val api = GitHubApiClient(token)
                                            api.getRepository(parts[0], parts[1])
                                        }
                                    }
                                    githubStatus = result.fold(
                                        onSuccess = { repository ->
                                            "Доступ подтверждён: ${repository.fullName} · ветка ${repository.defaultBranch}"
                                        },
                                        onFailure = { "Ошибка GitHub: ${it.message}" }
                                    )
                                    githubToken = ""
                                    githubBusy = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (githubBusy) "ПРОВЕРКА…" else "ПРОВЕРИТЬ ДОСТУП К РЕПОЗИТОРИЮ") }
                        Button(
                            enabled = !githubBusy && tokenVault.hasToken() && githubRepo.contains("/"),
                            onClick = {
                                githubBusy = true
                                githubStatus = "Читаю README.md из репозитория…"
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val token = tokenVault.load() ?: error("Сохранённый токен недоступен.")
                                            val parts = githubRepo.trim().split("/")
                                            require(parts.size == 2) { "Формат репозитория: owner/repository." }
                                            GitHubApiClient(token).readFile(parts[0], parts[1], "README.md").content
                                        }
                                    }
                                    result.fold(
                                        onSuccess = {
                                            githubFilePreview = it.take(4000)
                                            githubStatus = "README.md прочитан. Показаны первые 4000 символов."
                                        },
                                        onFailure = { githubStatus = "Ошибка чтения README: ${it.message}" }
                                    )
                                    githubBusy = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("ПРОЧИТАТЬ README ИЗ GITHUB") }
                        if (githubFilePreview.isNotBlank()) {
                            Text("ПРЕДПРОСМОТР README.md", style = MaterialTheme.typography.titleSmall)
                            Text(githubFilePreview, style = MaterialTheme.typography.bodySmall)
                        }
                        Button(
                            enabled = !githubBusy && tokenVault.hasToken() && githubRepo.contains("/"),
                            onClick = {
                                githubBusy = true
                                githubStatus = "Загружаю последние GitHub Actions…"
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val token = tokenVault.load() ?: error("Сохранённый токен недоступен.")
                                            val parts = githubRepo.trim().split("/")
                                            require(parts.size == 2) { "Формат репозитория: owner/repository." }
                                            GitHubApiClient(token).latestWorkflowRuns(parts[0], parts[1], 10)
                                        }
                                    }
                                    result.fold(
                                        onSuccess = {
                                            workflowRuns = it
                                            githubStatus = "Получено запусков GitHub Actions: ${it.size}"
                                        },
                                        onFailure = { githubStatus = "Ошибка получения CI: ${it.message}" }
                                    )
                                    githubBusy = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("ЗАГРУЗИТЬ ПОСЛЕДНИЕ СБОРКИ CI") }
                        workflowRuns.forEach { run ->
                            Text("${run.name} · ${run.status} · ${run.conclusion ?: "выполняется"}",
                                style = MaterialTheme.typography.bodySmall)
                        }
                        Button(
                            enabled = !githubBusy && tokenVault.hasToken(),
                            onClick = {
                                scope.launch {
                                    withContext(Dispatchers.IO) { tokenVault.clear() }
                                    githubStatus = "GitHub-токен удалён из локального хранилища."
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("УДАЛИТЬ СОХРАНЁННЫЙ ТОКЕН") }
                        Text(githubStatus, style = MaterialTheme.typography.bodySmall)
                    }
                }

                Text(status, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(4.dp))

                Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ЗАДАЧИ РАЗРАБОТКИ", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = task,
                            onValueChange = { task = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Новая задача") },
                            minLines = 2,
                            maxLines = 5
                        )
                        Button(
                            enabled = !saving,
                            onClick = {
                                AgentTask.create(task).fold(
                                    onSuccess = { draft ->
                                        saving = true
                                        scope.launch {
                                            val result = withContext(Dispatchers.IO) {
                                                runCatching {
                                                    runStore.create(AgentRun(UUID.randomUUID().toString(), draft))
                                                    runStore.listRecent(5)
                                                }
                                            }
                                            result.fold(
                                                onSuccess = { recentRuns = it; status = "Черновик задачи сохранён локально." },
                                                onFailure = { status = "Ошибка сохранения: ${it.message}" }
                                            )
                                            saving = false
                                        }
                                    },
                                    onFailure = { status = it.message ?: "Некорректная задача." }
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (saving) "СОХРАНЕНИЕ…" else "СОХРАНИТЬ ЗАДАЧУ") }
                        recentRuns.forEach { run ->
                            Text("• ${run.task.instruction.take(100)}")
                            Text("Статус: ${run.status}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}
