package com.riya.reminder.ui

import android.media.MediaPlayer
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.riya.reminder.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime

private val TUNES = listOf("sitar" to "सितार", "musicbox" to "म्यूज़िक बॉक्स", "bells" to "घंटियाँ")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(p: Prefs) {
    val c = LocalContext.current; val scope = rememberCoroutineScope()
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    fun hush() { player?.release(); player = null }
    DisposableEffect(Unit) { onDispose { hush() } }
    LaunchedEffect(player) { if (player != null) { delay(8_000); hush() } }
    LaunchedEffect(Unit) { Nano.refresh() }
    var testing by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp, 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("सेटिंग", Modifier.padding(start = 4.dp), style = MaterialTheme.typography.headlineMedium)
        SetupCard()
        Section("आपका साथी") {
            CharacterPicker(p.character) { id -> App.prefs.update { it.copy(character = id) }; characterOf(id).let { App.voice.play(Lines.hello(it), it) } }
            OutlinedTextField(p.userName, { n -> App.prefs.update { it.copy(userName = n.take(24)) } }, Modifier.fillMaxWidth().padding(top = 12.dp), label = { Text("आपका नाम (किरदार इसी से बुलाएगा)") }, singleLine = true, shape = MaterialTheme.shapes.medium)
        }
        Section("जवाब न मिले तो") {
            Text("कितनी देर में फिर बजे?", style = MaterialTheme.typography.bodyLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { for (m in listOf(2, 5, 10, 15)) FilterChip(p.nagMinutes == m, { App.prefs.update { it.copy(nagMinutes = m) } }, { Text("$m मिनट") }) }
            Toggle("लगातार बजता रहे", "बीच में रुके बिना, 'हो गया' दबाने तक", p.continuous) { v -> App.prefs.update { it.copy(continuous = v) } }
        }
        Section("धुन और आवाज़") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((id, name) in TUNES) FilterChip(p.tune == id, { App.prefs.update { it.copy(tune = id) }; hush(); player = tunePlayer(c, id)?.also { it.start() } }, { Text(name) }, leadingIcon = { Icon(Icons.Rounded.MusicNote, null, Modifier.size(18.dp)) })
                if (player != null) TextButton(::hush) { Text("रोको") }
            }
            Toggle("आवाज़ तेज़ रखो", "अलार्म की आवाज़ कम हो तो बजते समय बढ़ा दे", p.forceLoud) { v -> App.prefs.update { it.copy(forceLoud = v) } }
            Toggle("कंपन", null, p.vibrate) { v -> App.prefs.update { it.copy(vibrate = v) } }
            Toggle("AI आवाज़", "ऐप की अपनी ऑफ़लाइन आवाज़। बंद करने पर फ़ोन की आवाज़ बोलेगी।", p.aiVoice) { v -> App.prefs.update { it.copy(aiVoice = v) } }
            TextButton({ characterOf(p.character).let { App.voice.play(Lines.hello(it), it) } }) { Icon(Icons.AutoMirrored.Rounded.VolumeUp, null); Spacer(Modifier.width(8.dp)); Text("आवाज़ सुनो") }
        }
        Section("AI से शेड्यूल") {
            Text("रोज़मर्रा की बातें ऐप खुद समझता है, बिना इंटरनेट के।", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            when (Nano.state) {
                Nano.State.READY -> Toggle("Gemini Nano", "फ़ोन के अंदर चलने वाला Gemini, मुश्किल बातों के लिए", p.nano) { v -> App.prefs.update { it.copy(nano = v) } }
                Nano.State.DOWNLOADABLE -> Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("इस फ़ोन में Gemini Nano चल सकता है।", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Button({ scope.launch { Nano.download(); if (Nano.state == Nano.State.READY) App.prefs.update { it.copy(nano = true) } } }) { Text("डाउनलोड") }
                }
                Nano.State.DOWNLOADING -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
                else -> Text("Gemini Nano इस फ़ोन में नहीं है। बड़े प्लान के लिए 'बोलकर' में Gemini ऐप वाला बटन इस्तेमाल कीजिए।", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
        Section("जाँच कर लीजिए") {
            Text("एक मिनट के अंदर असली रिमाइंडर बजेगा। फ़ोन लॉक करके देखिए।", style = MaterialTheme.typography.bodyMedium)
            Button({
                val t = LocalDateTime.now().plusMinutes(1)
                App.engine.save(Reminder(title = "जाँच करना", times = listOf(t.hour * 60 + t.minute), startDate = t.toLocalDate(), character = p.character)); testing = true
            }, Modifier.padding(top = 8.dp), enabled = !testing) { Text(if (testing) "लग गया, इंतज़ार कीजिए" else "जाँच वाला रिमाइंडर लगाओ") }
            TextButton({ openSetting(c, Settings.ACTION_APPLICATION_DETAILS_SETTINGS) }) { Text("फ़ोन में ऐप की सेटिंग खोलो") }
        }
    }
}

@Composable
private fun Toggle(title: String, sub: String?, on: Boolean, set: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.bodyLarge); if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    Switch(on, set)
}

@Composable
fun Welcome() {
    val p by App.prefs.state.collectAsStateWithLifecycle(); val who = characterOf(p.character)
    val mouth by App.voice.mouth.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(who.top), Color(who.bottom)))).safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("अब कुछ नहीं भूलेंगे", Modifier.padding(top = 20.dp), style = MaterialTheme.typography.displaySmall, color = Color.White)
        Text("अपना साथी चुनिए, वही बोलकर याद दिलाएगा", style = MaterialTheme.typography.titleMedium, color = Color.White, textAlign = TextAlign.Center)
        Character(who, Modifier.weight(1f).fillMaxWidth().padding(top = 10.dp), mouth = mouth, waving = true)
        Surface(Modifier.fillMaxWidth().padding(12.dp), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                CharacterPicker(p.character) { id -> App.prefs.update { it.copy(character = id) }; characterOf(id).let { App.voice.play(Lines.hello(it), it) } }
                Button({ App.voice.stop(); App.prefs.update { it.copy(onboarded = true) } }, Modifier.fillMaxWidth().height(58.dp)) { Text("शुरू करें", style = MaterialTheme.typography.titleLarge) }
            }
        }
    }
}
