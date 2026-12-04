package com.shamim.projectnexus

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NexusApp(applicationContext) }
    }
}

private data class ChatLine(val text: String, val fromUser: Boolean)

@Composable
private fun NexusApp(context: Context) {
    val prefs = remember { context.getSharedPreferences("nexus", Context.MODE_PRIVATE) }
    var tab by remember { mutableStateOf("Home") }
    var endpoint by remember { mutableStateOf(prefs.getString("endpoint", "") ?: "") }
    var accessToken by remember { mutableStateOf(prefs.getString("access_token", "") ?: "") }
    var memory by remember { mutableStateOf(prefs.getString("memory", "") ?: "") }
    var topic by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("30 seconds") }
    var tone by remember { mutableStateOf("Emotional + inspiring") }
    var output by remember { mutableStateOf(prefs.getString("last_output", "") ?: "") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Ready") }
    var message by remember { mutableStateOf("") }
    var confirmClearChat by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val history = remember {
        mutableStateListOf<ChatLine>().apply {
            val saved = prefs.getString("chat", "") ?: ""
            if (saved.isNotBlank()) {
                try {
                    val savedItems = JSONArray(saved)
                    for (i in 0 until savedItems.length()) {
                        val item = savedItems.getJSONObject(i)
                        add(ChatLine(item.optString("text"), item.optBoolean("fromUser")))
                    }
                } catch (_: Exception) { }
            }
        }
    }
    val chatListState = rememberLazyListState()

    fun saveHistory() {
        val saved = JSONArray()
        history.takeLast(60).forEach { line ->
            saved.put(JSONObject().put("text", line.text).put("fromUser", line.fromUser))
        }
        prefs.edit().putString("chat", saved.toString()).apply()
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Color(0xFFB7A7FF), background = Color(0xFF090A10),
        surface = Color(0xFF151722), onBackground = Color(0xFFF4F2FA),
        onSurface = Color(0xFFF4F2FA)
    )) {
        LaunchedEffect(history.size) {
            if (history.isNotEmpty()) chatListState.animateScrollToItem(history.lastIndex)
        }
        if (confirmClearChat) {
            AlertDialog(
                onDismissRequest = { confirmClearChat = false },
                title = { Text("Clear chat history?") },
                text = { Text("This removes the saved conversation from this phone.") },
                confirmButton = {
                    TextButton(onClick = {
                        history.clear()
                        saveHistory()
                        confirmClearChat = false
                    }) { Text("Clear") }
                },
                dismissButton = { TextButton(onClick = { confirmClearChat = false }) { Text("Cancel") } }
            )
        }

        Scaffold(containerColor = Color(0xFF090A10), bottomBar = {
            NavigationBar(containerColor = Color(0xFF11131C)) {
                listOf("Home", "Creator", "Memory", "Settings").forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item },
                        icon = { Text(when(item) { "Home" -> "⌂"; "Creator" -> "✦"; "Memory" -> "◈"; else -> "⚙" }, fontSize = 18.sp) },
                        label = { Text(item) }
                    )
                }
            }
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp)) {
                Spacer(Modifier.height(18.dp))
                Text("PROJECT NEXUS", color = Color(0xFFB7A7FF), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text(when(tab) { "Home" -> "Your personal AI"; "Creator" -> "Content studio"; "Memory" -> "Your memory"; else -> "App settings" },
                    color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(18.dp))
                when(tab) {
                    "Home" -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Your private assistant chat", color = Color.LightGray, modifier = Modifier.weight(1f))
                            TextButton(onClick = { confirmClearChat = true }, enabled = history.isNotEmpty() && !busy) { Text("Clear chat") }
                        }
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(
                            state = chatListState,
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (history.isEmpty()) item { Panel {
                                Text("Hello. I’m Nexus.", color = Color(0xFFB7A7FF), fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(5.dp))
                                Text("Ask a question, plan a task, or open Creator to prepare a short-form video package.", color = Color.LightGray)
                            } }
                            items(history) { line -> Panel {
                                Text(if (line.fromUser) "YOU" else "NEXUS", color = Color(0xFFB7A7FF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Text(line.text)
                            } }
                            if (busy) item { Text("Nexus is thinking…", color = Color.LightGray, fontSize = 13.sp) }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Field(message, { message = it }, "Message Nexus", Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            Button(enabled = !busy && message.isNotBlank(), onClick = {
                                val prompt = message.trim()
                                message = ""
                                history.add(ChatLine(prompt, true))
                                saveHistory()
                                busy = true
                                scope.launch {
                                    val previous = history.dropLast(1).takeLast(12).joinToString("\n") {
                                        (if (it.fromUser) "User: " else "Nexus: ") + it.text
                                    }
                                    val fullPrompt = if (previous.isBlank()) prompt else "Recent conversation:\n$previous\n\nUser: $prompt"
                                    val answer = askBackend(endpoint, accessToken, fullPrompt, memory)
                                    history.add(ChatLine(answer, false))
                                    saveHistory()
                                    busy = false
                                }
                            }) { Text("Send") }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    "Creator" -> {
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                            Text("Build an original, faceless short-form video package. Nexus prepares the script and production plan; it does not render a finished video yet.", color = Color.LightGray)
                            Spacer(Modifier.height(14.dp))
                            Text("TOPIC", color = Color(0xFFB7A7FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Field(topic, { topic = it }, "e.g. Poor boy becomes rich", Modifier.fillMaxWidth())
                            Spacer(Modifier.height(12.dp))
                            Text("VIDEO LENGTH", color = Color(0xFFB7A7FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("15 seconds", "20 seconds", "30 seconds").forEach { v ->
                                    FilterChip(selected = duration == v, onClick = { duration = v }, label = { Text(v) })
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("STYLE", color = Color(0xFFB7A7FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("Funny", "Emotional + inspiring").forEach { v ->
                                    FilterChip(selected = tone == v, onClick = { tone = v }, label = { Text(v) })
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Button(enabled = !busy && topic.isNotBlank(), onClick = {
                                busy = true
                                scope.launch {
                                    val result = askBackend(endpoint, accessToken,
                                        "MAKE VIDEO: $topic. Duration: $duration. Style: $tone. Create a complete production-ready package with: (1) title and one-line concept, (2) first 2-second hook, (3) timed voiceover script matching the requested duration, (4) shot-by-shot visual prompts with timing, (5) on-screen captions, (6) sound design direction using royalty-free/original audio only, (7) editing instructions, (8) platform description and hashtags. Keep it faceless, original and copyright-safe.",
                                        memory)
                                    output = result
                                    prefs.edit().putString("last_output", result).apply()
                                    busy = false
                                }
                            }, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Working…" else "MAKE VIDEO PACKAGE") }
                            if (busy) {
                                Spacer(Modifier.height(10.dp))
                                Text("Preparing your script and production plan…", color = Color.LightGray)
                            }
                            if (output.isNotBlank()) {
                                Spacer(Modifier.height(14.dp))
                                Panel {
                                    Text("LATEST PACKAGE", color = Color(0xFFB7A7FF), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Spacer(Modifier.height(8.dp))
                                    Text(output)
                                    Spacer(Modifier.height(10.dp))
                                    OutlinedButton(onClick = { shareText(context, "Project Nexus video package", output) }) {
                                        Text("Share / Export package")
                                    }
                                }
                            }
                            Spacer(Modifier.height(18.dp))
                        }
                    }
                    "Memory" -> {
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                            Text("Save useful facts, preferences and project notes Nexus should consider in future requests. This is stored locally on this phone and sent to your configured AI backend with requests.", color = Color.LightGray)
                            Spacer(Modifier.height(12.dp))
                            Field(memory, { memory = it }, "Write your preferences and project notes…", Modifier.fillMaxWidth(), 8)
                            Spacer(Modifier.height(10.dp))
                            Button(onClick = { prefs.edit().putString("memory", memory).apply(); status = "Memory saved on this phone." }) { Text("Save memory") }
                            TextButton(onClick = { memory = ""; prefs.edit().remove("memory").apply(); status = "Local memory cleared." }) { Text("Clear memory") }
                            Text(status, color = Color(0xFFB7A7FF))
                        }
                    }
                    else -> {
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                            Text("AI connection", color = Color(0xFFB7A7FF), fontWeight = FontWeight.Bold)
                            Text("Add your deployed HTTPS backend URL and private Nexus access token. Never paste an OpenAI API key here.", color = Color.LightGray)
                            Spacer(Modifier.height(8.dp))
                            Field(endpoint, { endpoint = it }, "https://your-server.example.com", Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                            Field(accessToken, { accessToken = it }, "Nexus access token", Modifier.fillMaxWidth())
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    prefs.edit().putString("endpoint", endpoint.trim().trimEnd('/')).putString("access_token", accessToken.trim()).apply()
                                    status = "Connection settings saved."
                                }) { Text("Save") }
                                OutlinedButton(enabled = !busy && endpoint.isNotBlank(), onClick = {
                                    busy = true
                                    status = "Checking backend…"
                                    scope.launch {
                                        status = checkBackend(endpoint)
                                        busy = false
                                    }
                                }) { Text(if (busy) "Checking…" else "Test backend") }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(status, color = Color(0xFFB7A7FF))
                            Spacer(Modifier.height(18.dp))
                            Text("Version 0.2.0 • Android foundation", color = Color.Gray, fontSize = 12.sp)
                            Text("Chat and memory are stored locally. AI features require your own configured backend and API billing.", color = Color.Gray, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color(0xFF151722), RoundedCornerShape(18.dp)).padding(14.dp), content = content)
}

@Composable
private fun Field(value: String, onValue: (String) -> Unit, hint: String, modifier: Modifier = Modifier, minLines: Int = 1) {
    BasicTextField(value = value, onValueChange = onValue, modifier = modifier
        .background(Color(0xFF171A25), RoundedCornerShape(14.dp)).padding(14.dp),
        textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 15.sp),
        minLines = minLines, decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(hint, color = Color.Gray)
                inner()
            }
        })
}

private fun shareText(context: Context, title: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private suspend fun checkBackend(endpoint: String): String = withContext(Dispatchers.IO) {
    try {
        val url = URL(endpoint.trim().trimEnd('/') + "/health")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 10000
        }
        val code = conn.responseCode
        val body = (if (code in 200..299) conn.inputStream else conn.errorStream).bufferedReader().use { it.readText() }
        if (code in 200..299) "Backend is online: $body" else "Backend responded with HTTP $code."
    } catch (e: Exception) {
        "Backend test failed: ${e.message ?: "connection error"}"
    }
}

private suspend fun askBackend(endpoint: String, accessToken: String, prompt: String, memory: String): String = withContext(Dispatchers.IO) {
    if (endpoint.isBlank()) return@withContext "AI connection is not configured yet. Open Settings and add the secure Nexus backend URL. Your chat and memory stay on this phone for now."
    try {
        val url = URL(endpoint.trimEnd('/') + "/api/generate")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 90000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("X-Nexus-Token", accessToken)
        }
        val body = JSONObject().put("prompt", prompt).put("memory", memory).toString()
        conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val responseCode = conn.responseCode
        val stream = if (responseCode in 200..299) conn.inputStream else conn.errorStream
        val response = stream.bufferedReader().use { it.readText() }
        if (responseCode !in 200..299) {
            val error = try { JSONObject(response).optString("error", "Request failed.") } catch (_: Exception) { "Request failed." }
            "Backend error (HTTP $responseCode): $error"
        } else JSONObject(response).let {
            it.optString("text").ifBlank { it.optString("error", "The server returned an empty response.") }
        }
    } catch (e: Exception) {
        "Could not reach Nexus backend: ${e.message ?: "connection failed"}. Check the server URL and internet connection."
    }
}
