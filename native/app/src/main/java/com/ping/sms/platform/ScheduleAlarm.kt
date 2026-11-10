package com.ping.sms.platform

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ping.sms.AppGraph
import com.ping.sms.BuildConfig
import com.ping.sms.graph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

object ScheduleAlarmRules {
    /** A text that is already due is released a moment after the alarm is set, never "in the past". */
    const val OVERDUE_DELAY_MS = 1_000L

    /** When to wake: the earliest scheduled time (or a second from now when it has already passed); null = nothing waits. */
    fun nextWake(scheduledFor: List<Long>, nowMs: Long): Long? {
        val earliest = scheduledFor.minOrNull() ?: return null
        return maxOf(earliest, nowMs + OVERDUE_DELAY_MS)
    }
}

/**
 * Scheduled texts that go out while Ping is CLOSED (new feature, decided by the user on 10 Nov 2026; the old app released them only while it was open).
 * One alarm for the earliest scheduled text. It is NOT exact: Android does not give a messaging app the exact-alarm permission, so a text goes out
 * at the set time or shortly after it (a few minutes in the worst case while the phone is in deep sleep). The in-app ticker still releases at once while Ping is open;
 * both go through the same release, which never sends a text twice.
 */
object ScheduleAlarm {
    private const val ACTION = "com.ping.sms.action.SCHEDULED_DUE"

    /** Keeps the alarm in step with the database for as long as the process lives (an alarm is lost at reboot: [BootReceiver] only starts the process). */
    fun start(app: Context, graph: AppGraph, scope: CoroutineScope) {
        if (BuildConfig.READ_ONLY) return // `dev` never sends
        scope.launch(Dispatchers.IO) {
            graph.db.messages().observeScheduledTimes().map { ScheduleAlarmRules.nextWake(it, System.currentTimeMillis()) }.distinctUntilChanged().collect { set(app, it) }
        }
    }

    fun set(context: Context, wakeAt: Long?) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = pending(context)
        if (wakeAt == null) { am.cancel(pending); return }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, wakeAt, pending)
    }

    private fun pending(context: Context): PendingIntent =
        PendingIntent.getBroadcast(context, 7, Intent(context, ScheduledSendReceiver::class.java).setAction(ACTION), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}

/** The alarm went off: release what is due. The next alarm is set by [ScheduleAlarm.start] when the database changes. */
class ScheduledSendReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val n = app.graph.sender.releaseDue(System.currentTimeMillis())
                if (n > 0) AppLog.log("scheduled: released $n text(s) in the background")
            } catch (e: Throwable) {
                AppLog.log("scheduled: background release failed: ${e.message}", "ERROR")
            } finally { pending.finish() }
        }
    }
}

/** After a reboot all alarms are gone: starting the app's process re-creates them (see PingApplication). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) { context.applicationContext.graph /* touch: Application.onCreate starts the alarm watcher */ }
}
