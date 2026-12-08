package com.example.cachecleaner

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.Calendar

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("cfg", Context.MODE_PRIVATE)
    fun selected(c: Context): Set<String> = sp(c).getStringSet("apps", emptySet())!!.toSet()
    fun setSelected(c: Context, s: Set<String>) = sp(c).edit().putStringSet("apps", s).apply()
    fun time(c: Context) = sp(c).getInt("h", 3) to sp(c).getInt("m", 0)
    fun setTime(c: Context, h: Int, m: Int) = sp(c).edit().putInt("h", h).putInt("m", m).apply()
    fun enabled(c: Context) = sp(c).getBoolean("on", false)
    fun setEnabled(c: Context, v: Boolean) = sp(c).edit().putBoolean("on", v).apply()
}

object Scheduler {
    private fun pi(c: Context) = PendingIntent.getBroadcast(
        c, 1, Intent(c, AlarmReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun schedule(c: Context) {
        val (h, m) = Prefs.time(c)
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        c.getSystemService(AlarmManager::class.java)
            .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi(c))
    }

    fun cancel(c: Context) = c.getSystemService(AlarmManager::class.java).cancel(pi(c))
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (!Prefs.enabled(c)) return
        Scheduler.schedule(c) // set up tomorrow's run
        CleanerService.instance?.start(Prefs.selected(c).toList())
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (Prefs.enabled(c)) Scheduler.schedule(c)
    }
}
