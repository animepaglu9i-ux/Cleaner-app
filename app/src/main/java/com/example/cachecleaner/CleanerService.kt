package com.example.cachecleaner

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.ContextCompat

/**
 * Android doesn't let normal apps clear other apps' cache directly.
 * So this service does what you'd do by hand: opens App info -> Storage -> taps "Clear cache".
 */
class CleanerService : AccessibilityService() {

    companion object {
        @Volatile var instance: CleanerService? = null
        // Button/row labels. Add your phone language / brand wording here if needed.
        val STORAGE = listOf("Storage & cache", "Storage usage", "Storage", "Memory", "स्टोरेज")
        val CLEAR = listOf("Clear cache", "कैश साफ़ करें", "कैश साफ करें")
    }

    private val handler = Handler(Looper.getMainLooper())
    private val queue = ArrayDeque<String>()
    private var running = false
    private var busy = false
    private var step = 0          // 1 = looking for Storage row, 2 = looking for Clear cache
    private var generation = 0
    private var pending: List<String>? = null

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            pending?.let { p -> pending = null; handler.postDelayed({ begin(p) }, 1500) }
        }
    }

    override fun onServiceConnected() {
        instance = this
        ContextCompat.registerReceiver(
            this, unlockReceiver, IntentFilter(Intent.ACTION_USER_PRESENT),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onDestroy() {
        instance = null
        runCatching { unregisterReceiver(unlockReceiver) }
        super.onDestroy()
    }

    override fun onInterrupt() {}

    /** Called by the alarm or the "Clean now" button. */
    fun start(pkgs: List<String>) {
        if (running || pkgs.isEmpty()) return
        val km = getSystemService(KeyguardManager::class.java)
        if (km.isKeyguardLocked) { pending = pkgs; return } // runs as soon as you unlock
        begin(pkgs)
    }

    private fun begin(pkgs: List<String>) {
        if (running) return
        queue.clear(); queue.addAll(pkgs)
        running = true
        next()
    }

    private fun next() {
        val pkg = queue.removeFirstOrNull()
        if (pkg == null) {
            running = false; step = 0; busy = false
            performGlobalAction(GLOBAL_ACTION_HOME)
            return
        }
        busy = false; step = 1
        val gen = ++generation
        startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        // Give up on this app if nothing happens in 9 seconds.
        handler.postDelayed({ if (running && gen == generation && !busy) finishCurrent() }, 9000)
    }

    private fun finishCurrent() {
        busy = true; step = 3
        handler.postDelayed({
            performGlobalAction(GLOBAL_ACTION_BACK)
            handler.postDelayed({
                performGlobalAction(GLOBAL_ACTION_BACK)
                handler.postDelayed({ next() }, 500)
            }, 400)
        }, 700)
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        if (!running || busy) return
        val root = rootInActiveWindow ?: return
        if (root.packageName == packageName) return
        when (step) {
            1 -> {
                if (tapClearCache(root)) return
                val row = findClickable(root, STORAGE, skipDangerous = true)
                if (row != null) { row.performAction(AccessibilityNodeInfo.ACTION_CLICK); step = 2 }
            }
            2 -> tapClearCache(root)
        }
    }

    private fun tapClearCache(root: AccessibilityNodeInfo): Boolean {
        val btn = findClickable(root, CLEAR, skipDangerous = false) ?: return false
        if (!btn.isEnabled) return false // still calculating, or cache already empty
        btn.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        finishCurrent()
        return true
    }

    private fun findClickable(
        root: AccessibilityNodeInfo, labels: List<String>, skipDangerous: Boolean
    ): AccessibilityNodeInfo? {
        for (label in labels) {
            for (n in root.findAccessibilityNodeInfosByText(label)) {
                val t = n.text?.toString()?.lowercase() ?: continue
                // Never go near "Clear data / Clear storage" buttons.
                if (skipDangerous && (t.contains("clear") || t.contains("data"))) continue
                var cur: AccessibilityNodeInfo? = n
                while (cur != null && !cur.isClickable) cur = cur.parent
                if (cur != null) return cur
            }
        }
        return null
    }
}
