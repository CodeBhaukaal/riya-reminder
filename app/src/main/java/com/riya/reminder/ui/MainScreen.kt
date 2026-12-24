package com.riya.reminder.ui

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.riya.reminder.*
import com.riya.reminder.R
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime

private enum class Tab(val label: Int) { TODAY(R.string.today), ALL(R.string.tab_all), TALK(R.string.tab_talk), SETTINGS(R.string.settings) }

@Composable
fun MainScreen(shared: String?, onSharedTaken: () -> Unit) {
    val context = LocalContext.current
    val prefs by App.prefs.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    var editing by remember { mutableStateOf<Reminder?>(null) }
    val chat = remember { Chat(context.applicationContext) }

    LaunchedEffect(shared) { if (shared != null) { tab = Tab.TALK; editing = null; chat.propose(shared); onSharedTaken() } }
    // White status icons over the coloured header, dark ones over plain pages
    val view = LocalView.current; val night = isSystemInDarkTheme()
    val colourful = !prefs.onboarded || (editing == null && (tab == Tab.TODAY || tab == Tab.TALK))
    LaunchedEffect(colourful, night) { (view.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = !colourful && !night } }
    if (!prefs.onboarded) return Welcome()
    editing?.let { r -> BackHandler { editing = null }; return Editor(r, onClose = { editing = null }) }
    BackHandler(tab != Tab.TODAY) { tab = Tab.TODAY }
    val new = { editing = Reminder(title = "", times = emptyList(), repeat = Repeat.DAILY, startDate = LocalDate.now(), character = prefs.character) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background, contentWindowInsets = WindowInsets(0),
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                for (t in Tab.entries) NavigationBarItem(
                    selected = tab == t, onClick = { tab = t }, label = { Text(tr(t.label)) },
                    icon = { Icon(when (t) { Tab.TODAY -> Icons.Rounded.Today; Tab.ALL -> Icons.AutoMirrored.Rounded.List; Tab.TALK -> Icons.Rounded.Mic; Tab.SETTINGS -> Icons.Rounded.Settings }, null) },
                    colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer, selectedIconColor = MaterialTheme.colorScheme.primary, selectedTextColor = MaterialTheme.colorScheme.primary),
                )
            }
        },
        floatingActionButton = {
            if (tab == Tab.TODAY || tab == Tab.ALL) ExtendedFloatingActionButton(onClick = new, containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
                Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(8.dp)); Text(tr(R.string.new_reminder), style = MaterialTheme.typography.labelLarge)
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad)) {
            when (tab) {
                Tab.TODAY -> TodayScreen(prefs, onTalk = { tab = Tab.TALK }, onEdit = { editing = it })
                Tab.ALL -> AllScreen(onEdit = { editing = it })
                Tab.TALK -> TalkScreen(chat, prefs, onEdit = { editing = it })
                Tab.SETTINGS -> SettingsScreen(prefs)
            }
        }
    }
}

@Composable
fun rememberNow(): LocalDateTime {
    val now by produceState(LocalDateTime.now()) { while (true) { delay(10_000); value = LocalDateTime.now() } }
    return now
}

@Composable
private fun TodayScreen(prefs: Prefs, onTalk: () -> Unit, onEdit: (Reminder) -> Unit) {
    val reminders by App.store.reminders.collectAsStateWithLifecycle()
    val pending by App.store.pending.collectAsStateWithLifecycle()
    val logs by App.store.logs.collectAsStateWithLifecycle()
    val now = rememberNow()
    val items = remember(reminders, pending, logs, now) { todayItems(reminders, pending, logs, now) }
    val who = characterOf(prefs.character)
    val waiting = items.filter { it.state == ItemState.WAITING }
    val next = items.firstOrNull { it.state == ItemState.UPCOMING }
    val done = items.count { it.state == ItemState.DONE }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 34.dp, bottomEnd = 34.dp)).background(Brush.verticalGradient(listOf(Color(who.top), Color(who.bottom))))) {
                Row(Modifier.statusBarsPadding().padding(start = 20.dp, top = 14.dp).height(232.dp), verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        Text(longDate(now.toLocalDate()), style = MaterialTheme.typography.labelLarge, color = Color.White.copy(.9f))
                        Text(if (prefs.userName.isBlank()) tr(R.string.hello) else tr(R.string.hello_name, prefs.userName), style = MaterialTheme.typography.headlineMedium, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            when {
                                waiting.isNotEmpty() -> tr(R.string.still_left, waiting[0].reminder.title)
                                next != null -> tr(R.string.next_up, timeText(next.minutes), next.reminder.title)
                                items.isNotEmpty() -> tr(R.string.all_done)
                                else -> tr(R.string.what_to_remind)
                            },
                            Modifier.background(Color.White, RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
                            style = MaterialTheme.typography.titleSmall, color = Color(0xFF1B2136), maxLines = 4, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val mouth by App.voice.mouth.collectAsStateWithLifecycle()
                    Character(who, Modifier.width(188.dp).fillMaxHeight().clickable(onClickLabel = tr(R.string.speak)) { App.voice.play(Lines.hello(who, Lang.hindi), who) }, mouth = mouth, waving = waiting.isNotEmpty())
                }
            }
        }
        item { SetupCard(Modifier.padding(horizontal = 16.dp).padding(top = 14.dp)) }
        if (items.isEmpty()) item {
            Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(tr(R.string.none_today), style = MaterialTheme.typography.titleLarge)
                Text(tr(R.string.just_say), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onTalk, Modifier.height(52.dp)) { Icon(Icons.Rounded.Mic, null); Spacer(Modifier.width(8.dp)); Text(tr(R.string.add_by_voice)) }
            }
        } else {
            item {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(R.string.todays_tasks), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    Text(tr(R.string.n_done, done, items.size), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
                }
            }
            items(items, key = { "${it.reminder.id}-${it.dueAt}" }) { TodayRow(it, onEdit) }
        }
    }
}

@Composable
private fun TodayRow(i: TodayItem, onEdit: (Reminder) -> Unit) {
    val r = i.reminder; val open = i.state == ItemState.UPCOMING || i.state == ItemState.WAITING; val waiting = i.state == ItemState.WAITING
    Surface(onClick = { onEdit(r) }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp), shape = MaterialTheme.shapes.large,
        color = if (waiting) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            CategoryBadge(r.category, open)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(r.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    textDecoration = if (i.state == ItemState.DONE) TextDecoration.LineThrough else null, color = if (open) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                Text(timeText(i.minutes) + when (i.state) { ItemState.WAITING -> ", " + tr(R.string.st_waiting); ItemState.DONE -> ", " + tr(R.string.st_done); ItemState.SKIPPED -> ", " + tr(R.string.st_skipped); ItemState.MISSED -> ", " + tr(R.string.st_missed); else -> "" },
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (open) FilledIconButton(onClick = { if (waiting) App.engine.done(r.id) else App.engine.doneEarly(r.id, i.dueAt) }, Modifier.size(48.dp),
                colors = IconButtonDefaults.filledIconButtonColors(if (waiting) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.tertiaryContainer, if (waiting) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onTertiaryContainer)) {
                Icon(Icons.Rounded.Check, tr(R.string.done))
            } else if (i.state == ItemState.DONE) Icon(Icons.Rounded.CheckCircle, null, Modifier.padding(10.dp).size(28.dp), tint = MaterialTheme.colorScheme.tertiary)
        }
    }
}

@Composable
fun CategoryBadge(c: Category, active: Boolean = true) = Box(Modifier.size(48.dp).background(c.tint.copy(if (active) .16f else .08f), CircleShape), Alignment.Center) {
    Icon(c.icon, c.label, tint = c.tint.copy(if (active) 1f else .55f), modifier = Modifier.size(26.dp))
}

@Composable
private fun AllScreen(onEdit: (Reminder) -> Unit) {
    val reminders by App.store.reminders.collectAsStateWithLifecycle()
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text(tr(R.string.all_reminders), Modifier.padding(start = 4.dp, bottom = 4.dp), style = MaterialTheme.typography.headlineMedium) }
        if (reminders.isEmpty()) item { Text(tr(R.string.none_yet), Modifier.padding(4.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(reminders, key = { it.id }) { r -> ReminderCard(r, onEdit) }
    }
}

@Composable
fun ReminderCard(r: Reminder, onEdit: (Reminder) -> Unit) {
    val pending by App.store.pending.collectAsStateWithLifecycle()
    val waiting = pending.any { it.reminderId == r.id }
    val finished = r.enabled && r.nextDueAt == null && !waiting
    Surface(onClick = { onEdit(r) }, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            CategoryBadge(r.category, r.enabled && !finished)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(r.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(r.times.take(3).joinToString(", ") { timeText(it) } + if (r.times.size > 3) tr(R.string.and_more, r.times.size - 3) else "", style = MaterialTheme.typography.bodyMedium)
                Text(if (waiting) tr(R.string.waiting) else if (finished) tr(R.string.finished) else "${r.repeatText()}, ${characterOf(r.character).name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!finished) Switch(r.enabled, { App.engine.setEnabled(r, it) })
        }
    }
}

// ---- permissions ----

data class Health(val notifications: Boolean, val exact: Boolean, val fullScreen: Boolean, val battery: Boolean, val overlay: Boolean)

@Composable
fun rememberHealth(): Health {
    val c = LocalContext.current
    var h by remember { mutableStateOf(health(c)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { h = health(c) }
    return h
}

private fun health(c: Context) = Health(
    NotificationManagerCompat.from(c).areNotificationsEnabled(),
    Build.VERSION.SDK_INT < 31 || c.getSystemService(android.app.AlarmManager::class.java).canScheduleExactAlarms(),
    Build.VERSION.SDK_INT < 34 || c.getSystemService(NotificationManager::class.java).canUseFullScreenIntent(),
    c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName),
    Settings.canDrawOverlays(c),
)

fun openSetting(c: Context, action: String, withPackage: Boolean = true) {
    val i = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (withPackage) i.data = "package:${c.packageName}".toUri()
    runCatching { c.startActivity(i) }.onFailure { runCatching { c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${c.packageName}".toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
}

/** One missing permission at a time, most important first. */
@Composable
fun SetupCard(modifier: Modifier = Modifier) {
    val c = LocalContext.current; val h = rememberHealth()
    val askNotes = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (!ok) runCatching { c.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName)) }
    }
    val (title, why, act) = when {
        !h.notifications -> Triple(tr(R.string.perm_notes), tr(R.string.perm_notes_why), { if (Build.VERSION.SDK_INT >= 33) askNotes.launch(Manifest.permission.POST_NOTIFICATIONS) else runCatching { c.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName)) }.let {} })
        !h.exact && Build.VERSION.SDK_INT >= 31 -> Triple(tr(R.string.perm_exact), tr(R.string.perm_exact_why), { openSetting(c, Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM) })
        !h.fullScreen && Build.VERSION.SDK_INT >= 34 -> Triple(tr(R.string.perm_full), tr(R.string.perm_full_why), { openSetting(c, Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT) })
        !h.battery -> Triple(tr(R.string.perm_battery), tr(R.string.perm_battery_why), { openSetting(c, Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS) })
        !h.overlay -> Triple(tr(R.string.perm_overlay), tr(R.string.perm_overlay_why), { openSetting(c, Settings.ACTION_MANAGE_OVERLAY_PERMISSION) })
        else -> return
    }
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer) {
        Row(Modifier.padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.titleMedium); Text(why, style = MaterialTheme.typography.bodySmall) }
            Button(act, colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.onSecondary)) { Text(tr(R.string.turn_on)) }
        }
    }
}
