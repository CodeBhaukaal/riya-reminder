package com.riya.reminder.ui

import android.media.MediaPlayer
import android.provider.Settings
import androidx.activity.compose.LocalActivity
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
import com.riya.reminder.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime

private val TUNES = listOf("sitar" to R.string.tune_sitar, "musicbox" to R.string.tune_musicbox, "bells" to R.string.tune_bells)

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
        Text(tr(R.string.settings), Modifier.padding(start = 4.dp), style = MaterialTheme.typography.headlineMedium)
        SetupCard()
        Section(tr(R.string.language)) { LanguagePicker(p.language) }
        Section(tr(R.string.your_buddy)) {
            CharacterPicker(p.character) { id -> App.prefs.update { it.copy(character = id) }; characterOf(id).let { App.voice.play(Lines.hello(it, Lang.hindi), it) } }
            OutlinedTextField(p.userName, { n -> App.prefs.update { it.copy(userName = n.take(24)) } }, Modifier.fillMaxWidth().padding(top = 12.dp), label = { Text(tr(R.string.your_name)) }, singleLine = true, shape = MaterialTheme.shapes.medium)
        }
        Section(tr(R.string.no_answer)) {
            Text(tr(R.string.ring_again), style = MaterialTheme.typography.bodyLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { for (m in listOf(2, 5, 10, 15)) FilterChip(p.nagMinutes == m, { App.prefs.update { it.copy(nagMinutes = m) } }, { Text(tr(R.string.n_min, m)) }) }
            Toggle(tr(R.string.nonstop), tr(R.string.nonstop_sub), p.continuous) { v -> App.prefs.update { it.copy(continuous = v) } }
        }
        Section(tr(R.string.sound)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((id, name) in TUNES) FilterChip(p.tune == id, { App.prefs.update { it.copy(tune = id) }; hush(); player = tunePlayer(c, id)?.also { it.start() } }, { Text(tr(name)) }, leadingIcon = { Icon(Icons.Rounded.MusicNote, null, Modifier.size(18.dp)) })
                if (player != null) TextButton(::hush) { Text(tr(R.string.stop)) }
            }
            Toggle(tr(R.string.loud), tr(R.string.loud_sub), p.forceLoud) { v -> App.prefs.update { it.copy(forceLoud = v) } }
            Toggle(tr(R.string.vibrate), null, p.vibrate) { v -> App.prefs.update { it.copy(vibrate = v) } }
            Toggle(tr(R.string.ai_voice), tr(R.string.ai_voice_sub), p.aiVoice) { v -> App.prefs.update { it.copy(aiVoice = v) } }
            TextButton({ characterOf(p.character).let { App.voice.play(Lines.hello(it, Lang.hindi), it) } }) { Icon(Icons.AutoMirrored.Rounded.VolumeUp, null); Spacer(Modifier.width(8.dp)); Text(tr(R.string.hear_voice)) }
        }
        Section(tr(R.string.ai_plan)) {
            Text(tr(R.string.ai_plan_sub), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            when (Nano.state) {
                Nano.State.READY -> Toggle("Gemini Nano", tr(R.string.nano_sub), p.nano) { v -> App.prefs.update { it.copy(nano = v) } }
                Nano.State.DOWNLOADABLE -> Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(R.string.nano_can), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Button({ scope.launch { Nano.download(); if (Nano.state == Nano.State.READY) App.prefs.update { it.copy(nano = true) } } }) { Text(tr(R.string.download)) }
                }
                Nano.State.DOWNLOADING -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
                else -> Text(tr(R.string.nano_no), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
        Section(tr(R.string.test)) {
            Text(tr(R.string.test_sub), style = MaterialTheme.typography.bodyMedium)
            Button({
                val t = LocalDateTime.now().plusMinutes(1)
                App.engine.save(Reminder(title = tr(R.string.test_title), times = listOf(t.hour * 60 + t.minute), startDate = t.toLocalDate(), character = p.character)); testing = true
            }, Modifier.padding(top = 8.dp), enabled = !testing) { Text(if (testing) tr(R.string.test_wait) else tr(R.string.test_set)) }
            TextButton({ openSetting(c, Settings.ACTION_APPLICATION_DETAILS_SETTINGS) }) { Text(tr(R.string.open_settings)) }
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
        LanguagePicker(p.language, onColour = true)
        Text(tr(R.string.welcome), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.displaySmall, color = Color.White)
        Text(tr(R.string.welcome_sub), style = MaterialTheme.typography.titleMedium, color = Color.White, textAlign = TextAlign.Center)
        Character(who, Modifier.weight(1f).fillMaxWidth().padding(top = 10.dp), mouth = mouth, waving = true)
        Surface(Modifier.fillMaxWidth().padding(12.dp), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                CharacterPicker(p.character) { id -> App.prefs.update { it.copy(character = id) }; characterOf(id).let { App.voice.play(Lines.hello(it, Lang.hindi), it) } }
                Button({ App.voice.stop(); App.prefs.update { it.copy(onboarded = true) } }, Modifier.fillMaxWidth().height(58.dp)) { Text(tr(R.string.start), style = MaterialTheme.typography.titleLarge) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguagePicker(current: String, onColour: Boolean = false) {
    val activity = LocalActivity.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((code, name) in listOf("system" to tr(R.string.lang_system), "en" to "English", "hi" to "हिंदी")) FilterChip(
            current == code, { if (current != code) { Lang.choose(code); activity?.recreate() } }, { Text(name) },
            colors = if (onColour) FilterChipDefaults.filterChipColors(labelColor = Color.White) else FilterChipDefaults.filterChipColors(),
        )
    }
}
