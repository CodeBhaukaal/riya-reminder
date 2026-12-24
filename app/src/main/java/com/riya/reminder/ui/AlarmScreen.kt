package com.riya.reminder.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.riya.reminder.*
import com.riya.reminder.R
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import kotlin.random.Random

@Composable
fun AlarmScreen(asked: Long, onClose: () -> Unit) {
    val ringing by App.engine.ringing.collectAsStateWithLifecycle()
    val pending by App.store.pending.collectAsStateWithLifecycle()
    val mouth by App.voice.mouth.collectAsStateWithLifecycle()
    val line by App.voice.line.collectAsStateWithLifecycle()
    var cheering by remember { mutableStateOf<Reminder?>(null) }
    val context = LocalContext.current

    val id = ringing.firstOrNull() ?: pending.firstOrNull { it.reminderId == asked }?.reminderId ?: pending.firstOrNull()?.reminderId
    val current = cheering ?: id?.let { App.store.reminder(it) }
    LaunchedEffect(id, cheering) { if (id == null && cheering == null) onClose() }
    LaunchedEffect(cheering) { if (cheering != null) { delay(2600); cheering = null } }
    val r = current ?: return Box(Modifier.fillMaxSize().background(Color(0xFF16225E)))

    val who = characterOf(r.character)
    val happy = cheering != null
    val due = pending.firstOrNull { it.reminderId == r.id }?.dueAt
    val minutes = remember(due, r.id) { due?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()) }?.let { it.hour * 60 + it.minute } }
    val said = remember(r.id) { mutableStateOf(Lines.reminder(r, false, App.prefs.now.userName)) }
    line?.let { said.value = it }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(who.top), Color(who.bottom))))) {
        Rings(!happy, Modifier.fillMaxSize())
        if (happy) Confetti(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(10.dp))
            Text(minutes?.let { timeText(it) } ?: tr(R.string.well_done), style = MaterialTheme.typography.titleLarge, color = Color.White)
            Text(r.title, style = MaterialTheme.typography.displaySmall, color = Color.White, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(10.dp))
            AnimatedContent(if (happy) Lines.thanks(r) else said.value, label = "bubble") { t ->
                Text(t, Modifier.background(Color.White, RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp)).heightIn(max = 130.dp).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.titleMedium, color = Color(0xFF1B2136), textAlign = TextAlign.Center)
            }
            Character(who, Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp), mouth = mouth, waving = !happy, happy = happy)
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(30.dp), color = Color.White) {
                Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            cheering = r; App.engine.done(r.id)
                            if (App.engine.ringing.value.isEmpty()) App.voice.play(Lines.thanks(r), who)
                        },
                        enabled = !happy, modifier = Modifier.fillMaxWidth().height(66.dp),
                        colors = ButtonDefaults.buttonColors(Color(0xFF1B7F5C), Color.White, Color(0xFF1B7F5C), Color.White),
                    ) { Icon(Icons.Rounded.Check, null, Modifier.size(30.dp)); Spacer(Modifier.width(8.dp)); Text(tr(R.string.done), style = MaterialTheme.typography.headlineSmall) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (m in listOf(5, 15, 30)) FilledTonalButton(
                            onClick = { App.engine.snooze(r.id, m); Notes.showWaiting(context, r.id); if (App.engine.ringing.value.isEmpty()) onClose() },
                            enabled = !happy, modifier = Modifier.weight(1f).height(52.dp), contentPadding = PaddingValues(4.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(Color(0xFFE5EAF4), Color(0xFF1B2136)),
                        ) { Icon(Icons.Rounded.Snooze, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text(tr(R.string.n_min, m), style = MaterialTheme.typography.labelLarge, maxLines = 1) }
                    }
                    TextButton(onClick = { App.engine.skip(r.id) }, enabled = !happy) { Text(tr(R.string.skip_once), color = Color(0xFF535C76)) }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** Sound waves spreading from behind the character. */
@Composable
private fun Rings(on: Boolean, modifier: Modifier) {
    if (!on) return
    val t by rememberInfiniteTransition(label = "rings").animateFloat(0f, 1f, infiniteRepeatable(tween(3000, easing = LinearEasing)), label = "r")
    Canvas(modifier) {
        val center = Offset(size.width / 2, size.height * .54f)
        for (i in 0..2) { val p = (t + i / 3f) % 1f; drawCircle(Color.White.copy(alpha = .16f * (1 - p)), size.width * (.25f + .6f * p), center) }
    }
}

@Composable
private fun Confetti(modifier: Modifier) {
    val bits = remember { List(70) { floatArrayOf(Random.nextFloat(), Random.nextFloat() * .5f, .6f + Random.nextFloat() * .8f, Random.nextFloat() * 360, Random.nextFloat()) } }
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(2600, easing = LinearOutSlowInEasing)) }
    val colors = listOf(Color(0xFFFFC145), Color(0xFFFF7A59), Color(0xFF56CFE1), Color.White, Color(0xFFE0447B))
    Canvas(modifier) {
        bits.forEachIndexed { i, b ->
            val p = Offset(b[0] * size.width, (-b[1] + t.value * (1 + b[1]) * b[2]) * size.height)
            rotate(b[3] + t.value * 540 * (b[4] - .5f), p) { drawRoundRect(colors[i % 5], p, Size(9.dp.toPx(), 15.dp.toPx()), CornerRadius(3.dp.toPx())) }
        }
    }
}
