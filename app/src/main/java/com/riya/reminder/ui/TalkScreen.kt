package com.riya.reminder.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.riya.reminder.*
import com.riya.reminder.R

private val EXAMPLES_HI = listOf("रोज़ सुबह 8 बजे दवा खाना", "10 मिनट बाद गैस बंद करना", "हर 2 घंटे में पानी पीना", "सोमवार बुधवार शाम 6 बजे जिम", "मेरे दिन का routine बना दो")
private val EXAMPLES_EN = listOf("Take medicine every day at 8 am", "Turn off the gas in 10 minutes", "Drink water every 2 hours", "Gym on Monday and Wednesday at 6 pm", "Make a daily routine")

@Composable
fun TalkScreen(chat: Chat, prefs: Prefs, onEdit: (Reminder) -> Unit) {
    val context = LocalContext.current; val keyboard = LocalSoftwareKeyboardController.current; val focus = LocalFocusManager.current
    val who = characterOf(prefs.character)
    val mouth by App.voice.mouth.collectAsStateWithLifecycle()
    var text by remember { mutableStateOf("") }
    val ear = remember { Ear(context, onText = chat::send, onProblem = chat::problem) }
    DisposableEffect(Unit) { onDispose { ear.stop() } }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) ear.start() else chat.problem(tr(R.string.mic_denied)) }
    val list = rememberLazyListState()
    LaunchedEffect(chat.messages.size) { if (chat.messages.isNotEmpty()) list.animateScrollToItem(chat.messages.lastIndex) }
    fun submit() { chat.send(text); text = ""; keyboard?.hide(); focus.clearFocus() }

    Column(Modifier.fillMaxSize().imePadding()) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 34.dp, bottomEnd = 34.dp)).background(Brush.verticalGradient(listOf(Color(who.top), Color(who.bottom)))).statusBarsPadding()) {
            Character(who, Modifier.fillMaxWidth().height(if (chat.messages.isEmpty()) 230.dp else 150.dp).padding(top = 8.dp), mouth = mouth, waving = chat.messages.isEmpty())
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), list, PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (chat.messages.isEmpty()) item {
                Text(tr(R.string.talk_title), style = MaterialTheme.typography.headlineSmall)
                Text(tr(R.string.talk_sub), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(chat.messages) { m ->
                when (m) {
                    is Msg.Me -> Box(Modifier.fillMaxWidth(), Alignment.CenterEnd) { Bubble(m.text, true) }
                    is Msg.Bot -> BotMessage(m, chat, onEdit)
                }
            }
            if (chat.busy) item { LinearProgressIndicator(Modifier.width(120.dp)) }
        }
        if (ear.listening) Text(ear.partial.ifEmpty { tr(if (who.female) R.string.listening_f else R.string.listening_m) }, Modifier.padding(horizontal = 20.dp, vertical = 4.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        else Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip({ chat.propose(GeminiApp.pasted(context)) }, { Text(tr(R.string.paste_gemini)) }, leadingIcon = { Icon(Icons.Rounded.ContentPaste, null, Modifier.size(18.dp)) })
            for (e in if (Lang.hindi) EXAMPLES_HI else EXAMPLES_EN) SuggestionChip({ chat.send(e) }, { Text(e) })
        }
        Row(Modifier.padding(12.dp, 6.dp, 12.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(text, { text = it }, Modifier.weight(1f), placeholder = { Text(tr(R.string.or_type)) }, shape = RoundedCornerShape(28.dp), maxLines = 3,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { submit() }),
                trailingIcon = { if (text.isNotBlank()) IconButton(::submit) { Icon(Icons.AutoMirrored.Rounded.Send, tr(R.string.send)) } })
            Spacer(Modifier.width(10.dp))
            FilledIconButton({
                App.voice.stop()
                if (ear.listening) ear.stop()
                else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) ear.start()
                else askMic.launch(Manifest.permission.RECORD_AUDIO)
            }, Modifier.size(64.dp).scale(1f + ear.level * .18f), colors = IconButtonDefaults.filledIconButtonColors(if (ear.listening) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary)) {
                Icon(if (ear.listening) Icons.Rounded.Stop else Icons.Rounded.Mic, if (ear.listening) tr(R.string.stop) else tr(R.string.speak), Modifier.size(32.dp))
            }
        }
    }
}

@Composable
private fun Bubble(text: String, mine: Boolean) = Text(text, Modifier.widthIn(max = 310.dp).background(if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
    RoundedCornerShape(20.dp, 20.dp, if (mine) 6.dp else 20.dp, if (mine) 20.dp else 6.dp)).padding(14.dp, 10.dp), style = MaterialTheme.typography.bodyLarge, color = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)

@Composable
private fun BotMessage(m: Msg.Bot, chat: Chat, onEdit: (Reminder) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val all by App.store.reminders.collectAsStateWithLifecycle()
    Bubble(m.text, false)
    val made = m.created.mapNotNull { id -> all.firstOrNull { it.id == id } }
    for (r in made) ReminderCard(r, onEdit)
    if (made.isNotEmpty()) TextButton({ made.forEach { App.engine.delete(it.id) } }) { Icon(Icons.AutoMirrored.Rounded.Undo, null); Spacer(Modifier.width(6.dp)); Text(tr(R.string.undo)) }
    else if (m.created.isNotEmpty()) Text(tr(R.string.removed), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (m.proposal.isNotEmpty()) {
        for (r in m.proposal) Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CategoryBadge(r.category); Column(Modifier.padding(start = 12.dp)) { Text(r.title, style = MaterialTheme.typography.titleMedium); Text("${r.times.joinToString(", ") { timeText(it) }}, ${r.repeatText()}", style = MaterialTheme.typography.bodySmall) }
        }
        Button({ chat.accept(m) }, Modifier.height(50.dp)) { Text(tr(R.string.set_all)) }
    }
    m.offerGemini?.let { q -> Button({ chat.gemini(q) }, Modifier.height(50.dp)) { Icon(Icons.Rounded.AutoAwesome, null); Spacer(Modifier.width(8.dp)); Text(tr(R.string.make_gemini)) } }
}
