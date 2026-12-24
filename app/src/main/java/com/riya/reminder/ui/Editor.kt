package com.riya.reminder.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.riya.reminder.*
import com.riya.reminder.R
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun Editor(start: Reminder, onClose: () -> Unit) {
    var r by remember { mutableStateOf(start) }
    var autoCategory by remember { mutableStateOf(start.id == 0L) }
    var askTime by remember { mutableStateOf<Int?>(null) }        // index being edited, or -1 for a new one
    var askDate by remember { mutableStateOf<String?>(null) }
    var askDelete by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }

    fun save() {
        val clean = r.copy(title = r.title.trim(), customLine = r.customLine.trim())
        problem = when {
            clean.title.isEmpty() -> tr(R.string.err_title)
            clean.times.isEmpty() -> tr(R.string.err_time)
            clean.repeat == Repeat.WEEKLY && clean.weekDays.isEmpty() -> tr(R.string.err_day)
            clean.endDate != null && clean.repeat != Repeat.ONCE && clean.endDate < clean.startDate -> tr(R.string.err_end)
            clean.copy(enabled = true).nextAfter(LocalDateTime.now()) == null -> tr(R.string.err_past)
            else -> null
        }
        if (problem != null) return
        App.voice.prepare(App.engine.save(clean.copy(enabled = true, endDate = if (clean.repeat == Repeat.ONCE) null else clean.endDate)))
        onClose()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(title = { Text(if (start.id == 0L) tr(R.string.new_reminder) else tr(R.string.edit_reminder), style = MaterialTheme.typography.titleLarge) },
                navigationIcon = { IconButton(onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr(R.string.back)) } },
                actions = { if (start.id != 0L) IconButton({ askDelete = true }) { Icon(Icons.Rounded.Delete, tr(R.string.delete)) } },
                colors = TopAppBarDefaults.topAppBarColors(MaterialTheme.colorScheme.background))
        },
        bottomBar = {
            Column(Modifier.background(MaterialTheme.colorScheme.background).navigationBarsPadding().imePadding().padding(16.dp, 8.dp)) {
                problem?.let { Text(it, Modifier.padding(start = 6.dp, bottom = 6.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleSmall) }
                Button(::save, Modifier.fillMaxWidth().height(58.dp)) { Text(tr(R.string.set_reminder), style = MaterialTheme.typography.titleLarge) }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Section(tr(R.string.q_what)) {
                OutlinedTextField(r.title, { r = r.copy(title = it.take(80), category = if (autoCategory) guessCategory(it) else r.category); problem = null }, Modifier.fillMaxWidth(),
                    placeholder = { Text(tr(R.string.hint_title)) }, textStyle = MaterialTheme.typography.titleMedium, shape = MaterialTheme.shapes.medium, singleLine = true)
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (k in Category.entries) FilterChip(r.category == k, { autoCategory = false; r = r.copy(category = k) }, { Text(k.label) }, leadingIcon = { Icon(k.icon, null, Modifier.size(18.dp), tint = k.tint) })
                }
            }
            Section(tr(R.string.q_time)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    r.times.forEachIndexed { i, t ->
                        InputChip(true, { askTime = i }, { Text(timeText(t), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 8.dp)) },
                            trailingIcon = { IconButton({ r = r.copy(times = r.times - t) }, Modifier.size(32.dp)) { Icon(Icons.Rounded.Close, tr(R.string.remove_x, timeText(t)), Modifier.size(18.dp)) } })
                    }
                    AssistChip({ askTime = -1 }, { Text(tr(R.string.add_time), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 8.dp)) }, leadingIcon = { Icon(Icons.Rounded.Add, null) })
                }
            }
            Section(tr(R.string.q_repeat)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (k in Repeat.entries) FilterChip(r.repeat == k, { r = r.copy(repeat = k); problem = null }, { Text(k.label) })
                }
                when (r.repeat) {
                    Repeat.WEEKLY -> Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        List(7) { dayShort(it + 1) }.forEachIndexed { i, d ->
                            val on = i + 1 in r.weekDays
                            Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(14.dp)).background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .selectable(on) { r = r.copy(weekDays = if (on) r.weekDays - (i + 1) else r.weekDays + (i + 1)) }, Alignment.Center) {
                                Text(d, style = MaterialTheme.typography.labelMedium, maxLines = 1, color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Repeat.EVERY_N -> Stepper(tr(R.string.every_before), r.everyN, tr(R.string.every_after), 2..365) { r = r.copy(everyN = it) }
                    else -> {}
                }
                PickRow(Icons.Rounded.CalendarMonth, if (r.repeat == Repeat.ONCE) tr(R.string.date) else tr(R.string.starts), dateText(r.startDate)) { askDate = "start" }
                if (r.repeat != Repeat.ONCE) {
                    val days = r.endDate?.let { (it.toEpochDay() - r.startDate.toEpochDay() + 1).toInt() }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr(R.string.stop_after), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        Switch(days != null, { on -> r = r.copy(endDate = if (on) r.startDate.plusDays(6) else null) })
                    }
                    if (days != null) { Stepper(tr(R.string.total_before), days, tr(R.string.days_until, dateText(r.endDate!!)), 1..730) { r = r.copy(endDate = r.startDate.plusDays(it - 1L)) } }
                }
            }
            Section(tr(R.string.q_who)) {
                CharacterPicker(r.character) { r = r.copy(character = it) }
                OutlinedTextField(r.customLine, { r = r.copy(customLine = it.take(200)) }, Modifier.fillMaxWidth().padding(top = 10.dp), label = { Text(tr(R.string.own_line)) },
                    placeholder = { Text(tr(R.string.own_line_hint)) }, shape = MaterialTheme.shapes.medium)
                val speaking by App.voice.line.collectAsStateWithLifecycle()
                TextButton({ if (speaking != null) App.voice.stop() else App.voice.play(Lines.reminder(r.copy(title = r.title.ifBlank { tr(R.string.sample_title) }), false, App.prefs.now.userName), characterOf(r.character)) }) {
                    Icon(if (speaking != null) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp, null); Spacer(Modifier.width(8.dp)); Text(if (speaking != null) tr(R.string.stop) else tr(R.string.listen), style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    askTime?.let { index ->
        val from = r.times.getOrNull(index) ?: LocalTime.now().plusHours(1).let { it.hour * 60 }
        val state = rememberTimePickerState(from / 60, from % 60, is24Hour = false)
        AlertDialog(onDismissRequest = { askTime = null }, title = { Text(tr(R.string.pick_time)) }, text = { Box(Modifier.fillMaxWidth(), Alignment.Center) { TimeInputOrDial(state) } },
            confirmButton = { TextButton({ val t = state.hour * 60 + state.minute; r = r.copy(times = ((if (index >= 0) r.times - from else r.times) + t).distinct().sorted()); askTime = null; problem = null }) { Text(tr(R.string.ok)) } },
            dismissButton = { TextButton({ askTime = null }) { Text(tr(R.string.cancel)) } })
    }
    if (askDate != null) {
        val state = rememberDatePickerState(r.startDate.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(onDismissRequest = { askDate = null }, confirmButton = { TextButton({
            state.selectedDateMillis?.let { val d = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate(); val shift = d.toEpochDay() - r.startDate.toEpochDay(); r = r.copy(startDate = d, endDate = r.endDate?.plusDays(shift)) }
            askDate = null; problem = null }) { Text(tr(R.string.ok)) } }, dismissButton = { TextButton({ askDate = null }) { Text(tr(R.string.cancel)) } }) { DatePicker(state) }
    }
    if (askDelete) AlertDialog({ askDelete = false }, title = { Text(tr(R.string.q_delete)) }, text = { Text(tr(R.string.delete_sub, start.title)) },
        confirmButton = { TextButton({ App.engine.delete(start.id); onClose() }) { Text(tr(R.string.delete), color = MaterialTheme.colorScheme.error) } }, dismissButton = { TextButton({ askDelete = false }) { Text(tr(R.string.cancel)) } })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeInputOrDial(state: TimePickerState) = TimePicker(state)

@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) = Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
    Column(Modifier.padding(16.dp)) { Text(title, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.titleMedium); content() }
}

@Composable
private fun PickRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, onClick: () -> Unit) = Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
    Icon(icon, null, tint = MaterialTheme.colorScheme.primary); Text(label, Modifier.weight(1f).padding(start = 10.dp), style = MaterialTheme.typography.bodyLarge)
    TextButton(onClick) { Text(value, style = MaterialTheme.typography.titleMedium) }
}

@Composable
fun Stepper(before: String, value: Int, after: String, range: IntRange, onChange: (Int) -> Unit) = Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(before, style = MaterialTheme.typography.bodyLarge)
    FilledTonalIconButton({ onChange((value - 1).coerceIn(range)) }, Modifier.padding(horizontal = 6.dp).size(44.dp), enabled = value > range.first) { Icon(Icons.Rounded.Remove, tr(R.string.less)) }
    Text("$value", Modifier.widthIn(min = 34.dp), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    FilledTonalIconButton({ onChange((value + 1).coerceIn(range)) }, Modifier.padding(horizontal = 6.dp).size(44.dp), enabled = value < range.last) { Icon(Icons.Rounded.Add, tr(R.string.more)) }
    Text(after, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
}

@Composable
fun CharacterPicker(selected: String, onPick: (String) -> Unit) = Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    for (p in CHARACTERS) {
        val on = p.id == selected
        Column(Modifier.width(112.dp).clip(RoundedCornerShape(20.dp)).border(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            .selectable(on) { onPick(p.id) }, horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(116.dp).background(Brush.verticalGradient(listOf(Color(p.top), Color(p.bottom))))) { Character(p, Modifier.fillMaxSize().padding(top = 6.dp), animated = on) }
            Text(p.name, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Text(p.about, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}
