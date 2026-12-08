package com.example.cachecleaner

import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppInfo(val label: String, val pkg: String)

class MainActivity : ComponentActivity() {
    private val tick = mutableIntStateOf(0)
    override fun onResume() { super.onResume(); tick.intValue++ }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { Screen(tick.intValue) } }
    }
}

private fun loadApps(ctx: Context): List<AppInfo> {
    val pm = ctx.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(intent, 0)
        .map { AppInfo(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
        .filter { it.pkg != ctx.packageName }
        .distinctBy { it.pkg }
        .sortedBy { it.label.lowercase() }
}

private fun accessibilityOn(ctx: Context): Boolean {
    val s = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
    return s.contains(ctx.packageName)
}

@Composable
fun Screen(tick: Int) {
    val ctx = LocalContext.current
    var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var selected by remember { mutableStateOf(Prefs.selected(ctx)) }
    var enabled by remember { mutableStateOf(Prefs.enabled(ctx)) }
    var time by remember { mutableStateOf(Prefs.time(ctx)) }
    var query by remember { mutableStateOf("") }
    val accOn = remember(tick) { accessibilityOn(ctx) }

    LaunchedEffect(Unit) { apps = withContext(Dispatchers.Default) { loadApps(ctx) } }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Auto Cache Cleaner", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))

        if (!accOn) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("One-time setup: turn on \"Auto Cache Cleaner\" in Accessibility settings. " +
                        "It's how the app taps \"Clear cache\" for you.")
                    Button(onClick = { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
                        Text("Open Accessibility settings")
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = enabled, onCheckedChange = {
                enabled = it; Prefs.setEnabled(ctx, it)
                if (it) Scheduler.schedule(ctx) else Scheduler.cancel(ctx)
            })
            Spacer(Modifier.width(8.dp))
            Text("Clean daily at")
            TextButton(onClick = {
                TimePickerDialog(ctx, { _, h, m ->
                    time = h to m; Prefs.setTime(ctx, h, m)
                    if (enabled) Scheduler.schedule(ctx)
                }, time.first, time.second, false).show()
            }) { Text("%02d:%02d".format(time.first, time.second)) }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = {
                val svc = CleanerService.instance
                if (svc == null) Toast.makeText(ctx, "Enable the accessibility service first", Toast.LENGTH_LONG).show()
                else if (selected.isEmpty()) Toast.makeText(ctx, "Select some apps first", Toast.LENGTH_SHORT).show()
                else svc.start(selected.toList())
            }) { Text("Clean now (${selected.size})") }
        }

        OutlinedTextField(
            value = query, onValueChange = { query = it },
            label = { Text("Search apps") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
        )

        LazyColumn(Modifier.fillMaxSize()) {
            items(apps.filter { it.label.contains(query, ignoreCase = true) }, key = { it.pkg }) { app ->
                val checked = app.pkg in selected
                val toggle = {
                    selected = if (checked) selected - app.pkg else selected + app.pkg
                    Prefs.setSelected(ctx, selected)
                }
                Row(
                    Modifier.fillMaxWidth().clickable { toggle() }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val icon = remember(app.pkg) {
                        runCatching { ctx.packageManager.getApplicationIcon(app.pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull()
                    }
                    if (icon != null) Image(icon, null, Modifier.size(40.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(app.label, Modifier.weight(1f))
                    Checkbox(checked = checked, onCheckedChange = { toggle() })
                }
            }
        }
    }
}
