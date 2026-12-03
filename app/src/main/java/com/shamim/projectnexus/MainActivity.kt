package com.shamim.projectnexus

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
    var output by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Ready") }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val history = remember {
        mutableStateListOf<ChatLine>().apply {
            val saved = prefs.getString("chat", "") ?: ""
            if (saved.isNotBlank()) {
                try {
                    val items = JSONArray(saved)
                    for (i in 0 until items.length()) {
                        val item = items.getJSONObject(i)
                        add(ChatLine(item.optString("text"), item.optBoolean("fromUser")))
                    }
                } catch (_: Exception) {
                    saved.split("\n---\n").filter { it.isNotBlank() }.takeLast(30).forEach { add(ChatLine(it, false)) }
                }
            }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Color(0xFFB7A7FF), background = Color(0xFF090A10),
        surface = Color(0xFF151722), onBackground = Color(0xFFF4F2FA),
        onSurface = Color(0xFFF4F2FA)
    )) {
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
                        Text("A personal assistant that grows with your workflow.", color = Color.LightGray)
                        Spacer(Modifier.height(14.dp))
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (history.isEmpty()) item { Panel { Text("Hello. I’m Nexus. Ask me something, or open Creator to build a short-form video package.", color = Color.LightGray) } }
                            items(history) { line -> Panel {
                                Text(if (line.fromUser) "YOU" else "NEXUS", color = Color(0xFFB7A7FF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp)); Text(line.text)
                            } }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Field(message, { message = it }, "Message Nexus", Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            Button(enabled = !busy && message.isNotBlank(), onClick = {
                                val prompt = message.trim()
                                message = ""
                                history.add(ChatLine(prompt, true))
                                busy = true
                                scope.launch {
                                    val previous = history.dropLast(1).takeLast(10).joinToString("\n") {
                                        (if (it.fromUser) "User: " else "Nexus: ") + it.text
                                    }
                                    val answer = askBackend(endpoint, accessToken, if (previous.isBlank()) prompt else "Recent conversation:\n$previous\n\nUser: $prompt", memory)
                                    history.add(ChatLine(answer, false))
                                    val savedHistory = JSONArray()
                                    history.takeLast(30).forEach { line ->
                                        savedHistory.put(JSONObject().put("text", line.text).put("fromUser", line.fromUser))
                                    }
                                    prefs.edit().putString("chat", savedHistory.toString()).apply()
                                    busy = false
                                }
                            }) { Text(if (busy) "…" else "Send") }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    "Creator" -> {
                        Text("Create a faceless short-form video package: script, scenes, captions and posting copy.", color = Color.LightGray)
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
                                output = askBackend(endpoint, accessToken,
                                    "MAKE VIDEO: $topic. Duration: $duration. Style: $tone. Return: hook, complete voiceover script, scene-by-scene visual prompts, on-screen captions, sound direction, title, description and platform hashtags. Keep it faceless and copyright-safe.",
                                    memory)
                                busy = false
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Working…" else "MAKE VIDEO") }
                        Spacer(Modifier.height(14.dp))
                        if (output.isNotBlank()) Panel { Text(output) }
                    }
                    "Memory" -> {
                        Text("Save useful facts or preferences Nexus should consider in future requests. Stored on this phone.", color = Color.LightGray)
                        Spacer(Modifier.height(12.dp))
                        Field(memory, { memory = it }, "Write your preferences and project notes…", Modifier.fillMaxWidth(), 6)
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = { prefs.edit().putString("memory", memory).apply(); status = "Memory saved on this phone." }) { Text("Save memory") }
                        Text(status, color = Color(0xFFB7A7FF))
                    }
                    else -> {
                        Text("AI connection", color = Color(0xFFB7A7FF), fontWeight = FontWeight.Bold)
                        Text("Backend URL and private app access token. Never paste an OpenAI API key here.", color = Color.LightGray)
                        Spacer(Modifier.height(8.dp))
                        Field(endpoint, { endpoint = it }, "https://your-server.example.com", Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Field(accessToken, { accessToken = it }, "Nexus access token", Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = { prefs.edit().putString("endpoint", endpoint.trim().trimEnd('/')).putString("access_token", accessToken.trim()).apply(); status = "Connection settings saved." }) { Text("Save connection") }
                        Spacer(Modifier.height(8.dp))
                        Text(status, color = Color(0xFFB7A7FF))
                        Spacer(Modifier.height(18.dp))
                        Text("Version 0.1.0 • Local-first foundation", color = Color.Gray, fontSize = 12.sp)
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

private suspend fun askBackend(endpoint: String, accessToken: String, prompt: String, memory: String): String = withContext(Dispatchers.IO) {
    if (endpoint.isBlank()) return@withContext "AI connection is not configured yet. Open Settings and add the secure Nexus backend URL. Your chat and memory stay on this phone for now."
    try {
        val url = URL(endpoint.trimEnd('/') + "/api/generate")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 60000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("X-Nexus-Token", accessToken)
        }
        val body = JSONObject().put("prompt", prompt).put("memory", memory).toString()
        conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val responseCode = conn.responseCode
        val stream = if (responseCode in 200..299) conn.inputStream else conn.errorStream
        val response = stream.bufferedReader().use { it.readText() }
        if (responseCode !in 200..299) "Backend error: $response"
        else JSONObject(response).let { it.optString("text").ifBlank { it.optString("error", "The server returned an empty response.") } }
    } catch (e: Exception) {
        "Could not reach Nexus backend: ${e.message ?: "connection failed"}. Check the server URL and internet connection."
    }
}
