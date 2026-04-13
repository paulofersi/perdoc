package com.paulofersi.perdoc

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.AlarmManagerCompat

object ConsultaReminderScheduler {

    private const val PREFS = "perdoc_consulta_reminders"
    private const val KEY_SCHEDULED_IDS = "scheduled_consulta_ids"

    private enum class ReminderOffset(val millisBefore: Long) {
        SIX_HOURS(6 * 60 * 60 * 1000L),
        ONE_HOUR(60 * 60 * 1000L),
        THIRTY_MIN(30 * 60 * 1000L)
    }

    fun cancelAllTracked(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val previous = prefs.getStringSet(KEY_SCHEDULED_IDS, emptySet()) ?: emptySet()
        for (id in previous) {
            cancelForConsulta(app, id)
        }
        prefs.edit().remove(KEY_SCHEDULED_IDS).apply()
    }

    fun syncForPaciente(
        context: Context,
        consultas: List<Consulta>,
        nomeMedico: (String) -> String
    ) {
        val app = context.applicationContext
        val statusCancelada = app.getString(R.string.consulta_status_cancelada)
        val now = System.currentTimeMillis()

        val desiredIds = consultas
            .filter { !it.status.equals(statusCancelada, ignoreCase = true) }
            .mapNotNull { c ->
                val start = c.toStartEpochMillis() ?: return@mapNotNull null
                if (start <= now) return@mapNotNull null
                c.id
            }
            .toSet()

        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val previous = prefs.getStringSet(KEY_SCHEDULED_IDS, emptySet()) ?: emptySet()

        for (id in previous - desiredIds) {
            cancelForConsulta(app, id)
        }

        for (c in consultas) {
            if (c.id in desiredIds) {
                scheduleForConsulta(app, c, nomeMedico(c.medicoId))
            }
        }

        prefs.edit().putStringSet(KEY_SCHEDULED_IDS, HashSet(desiredIds)).apply()
    }

    private fun scheduleForConsulta(context: Context, consulta: Consulta, nomeMedico: String) {
        cancelForConsulta(context, consulta.id)
        val start = consulta.toStartEpochMillis() ?: return
        val now = System.currentTimeMillis()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        ReminderOffset.entries.forEach { offset ->
            val triggerAt = start - offset.millisBefore
            if (triggerAt <= now) return@forEach

            val title = context.getString(R.string.notification_consulta_lembrete_title)
            val body = when (offset) {
                ReminderOffset.SIX_HOURS -> context.getString(
                    R.string.notification_consulta_lembrete_6h,
                    nomeMedico,
                    consulta.data,
                    consulta.hora
                )
                ReminderOffset.ONE_HOUR -> context.getString(
                    R.string.notification_consulta_lembrete_1h,
                    nomeMedico,
                    consulta.data,
                    consulta.hora
                )
                ReminderOffset.THIRTY_MIN -> context.getString(
                    R.string.notification_consulta_lembrete_30m,
                    nomeMedico,
                    consulta.data,
                    consulta.hora
                )
            }

            val notificationId = notificationIdFor(consulta.id, offset.ordinal)
            val intent = Intent(context, ConsultaReminderReceiver::class.java).apply {
                putExtra(ConsultaReminderReceiver.EXTRA_TITLE, title)
                putExtra(ConsultaReminderReceiver.EXTRA_BODY, body)
                putExtra(ConsultaReminderReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            }

            val requestCode = pendingRequestCode(consulta.id, offset.ordinal)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            agendarAlarmeDisparo(alarmManager, triggerAt, pendingIntent)
        }
    }

    private fun agendarAlarmeDisparo(alarmManager: AlarmManager, triggerAt: Long, pi: PendingIntent) {
        val podeExato = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            alarmManager.canScheduleExactAlarms()
        try {
            if (podeExato) {
                AlarmManagerCompat.setExactAndAllowWhileIdle(
                    alarmManager,
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pi
                )
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    fun cancelForConsulta(context: Context, consultaId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        ReminderOffset.entries.forEach { offset ->
            val requestCode = pendingRequestCode(consultaId, offset.ordinal)
            val intent = Intent(context, ConsultaReminderReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            pendingIntent?.let {
                alarmManager.cancel(it)
                it.cancel()
            }
        }
    }

    private fun notificationIdFor(consultaId: String, offsetOrdinal: Int): Int {
        var h = consultaId.hashCode()
        h = h xor (offsetOrdinal * 397)
        return h and 0x7fffffff
    }

    private fun pendingRequestCode(consultaId: String, offsetOrdinal: Int): Int {
        var h = consultaId.hashCode()
        h = h xor (offsetOrdinal * 31)
        return h and 0x7fffffff
    }
}
