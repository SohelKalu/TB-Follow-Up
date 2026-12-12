package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.domain.CalendarDate
import com.example.domain.DateSpanCalculation
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

data class AlarmScheduleOutcome(
    val scheduledCount: Int,
    val ipScheduled: Boolean,
    val cpScheduled: Boolean
)

data class StoredPatientAlarm(
    val alarmRequestBase: Long,
    val patientName: String,
    val startDateEpochDay: Long,
    val ipFollowUpEpochDay: Long,
    val cpFollowUpEpochDay: Long,
    val alarmHour: Int = FollowUpAlarmScheduler.DEFAULT_REMINDER_HOUR,
    val alarmMinute: Int = FollowUpAlarmScheduler.DEFAULT_REMINDER_MINUTE
)

class FollowUpAlarmScheduler(private val context: Context) {

    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun generateAlarmRequestBase(): Long {
        val raw = abs((System.currentTimeMillis() % 400_000_000L) * 2L + 10L)
        return raw.coerceIn(10L, 900_000_000L)
    }

    fun schedulePatientFollowUps(
        alarmRequestBase: Long,
        patientName: String,
        startDate: CalendarDate,
        alarmHour: Int = DEFAULT_REMINDER_HOUR,
        alarmMinute: Int = DEFAULT_REMINDER_MINUTE
    ): AlarmScheduleOutcome {
        val safeHour = alarmHour.coerceIn(0, 23)
        val safeMinute = alarmMinute.coerceIn(0, 59)
        val ipDate = startDate.plusDays(DateSpanCalculation.OFFSET_SHORT_DAYS)
        val cpDate = startDate.plusDays(DateSpanCalculation.OFFSET_LONG_DAYS)

        val nowMillis = System.currentTimeMillis()
        val ipTriggerMillis = triggerMillisForDate(ipDate, safeHour, safeMinute)
        val cpTriggerMillis = triggerMillisForDate(cpDate, safeHour, safeMinute)

        val ipScheduled = if (ipTriggerMillis > nowMillis) {
            scheduleSingleAlarm(
                requestCode = ipRequestCode(alarmRequestBase),
                triggerAtMillis = ipTriggerMillis,
                patientName = patientName,
                phaseType = PHASE_IP,
                startDateFormatted = startDate.formatDdMmYyyy()
            )
            true
        } else {
            false
        }

        val cpScheduled = if (cpTriggerMillis > nowMillis) {
            scheduleSingleAlarm(
                requestCode = cpRequestCode(alarmRequestBase),
                triggerAtMillis = cpTriggerMillis,
                patientName = patientName,
                phaseType = PHASE_CP,
                startDateFormatted = startDate.formatDdMmYyyy()
            )
            true
        } else {
            false
        }

        if (ipScheduled || cpScheduled) {
            saveAlarmRecord(
                StoredPatientAlarm(
                    alarmRequestBase = alarmRequestBase,
                    patientName = patientName,
                    startDateEpochDay = startDate.toEpochDay(),
                    ipFollowUpEpochDay = ipDate.toEpochDay(),
                    cpFollowUpEpochDay = cpDate.toEpochDay(),
                    alarmHour = safeHour,
                    alarmMinute = safeMinute
                )
            )
        }

        val count = (if (ipScheduled) 1 else 0) + (if (cpScheduled) 1 else 0)
        return AlarmScheduleOutcome(
            scheduledCount = count,
            ipScheduled = ipScheduled,
            cpScheduled = cpScheduled
        )
    }

    fun cancelPatientFollowUps(alarmRequestBase: Long) {
        cancelSingleAlarm(ipRequestCode(alarmRequestBase))
        cancelSingleAlarm(cpRequestCode(alarmRequestBase))
        removeAlarmRecord(alarmRequestBase)
    }

    fun rescheduleAllStoredAlarms() {
        val nowMillis = System.currentTimeMillis()
        val records = loadAlarmRecords()
        val stillActive = mutableListOf<StoredPatientAlarm>()

        for (record in records) {
            val startDate = CalendarDate.fromEpochDay(record.startDateEpochDay)
            val ipDate = CalendarDate.fromEpochDay(record.ipFollowUpEpochDay)
            val cpDate = CalendarDate.fromEpochDay(record.cpFollowUpEpochDay)

            val safeHour = record.alarmHour.coerceIn(0, 23)
            val safeMinute = record.alarmMinute.coerceIn(0, 59)
            val ipTrigger = triggerMillisForDate(ipDate, safeHour, safeMinute)
            val cpTrigger = triggerMillisForDate(cpDate, safeHour, safeMinute)

            var anyActive = false
            if (ipTrigger > nowMillis) {
                scheduleSingleAlarm(
                    requestCode = ipRequestCode(record.alarmRequestBase),
                    triggerAtMillis = ipTrigger,
                    patientName = record.patientName,
                    phaseType = PHASE_IP,
                    startDateFormatted = startDate.formatDdMmYyyy()
                )
                anyActive = true
            }
            if (cpTrigger > nowMillis) {
                scheduleSingleAlarm(
                    requestCode = cpRequestCode(record.alarmRequestBase),
                    triggerAtMillis = cpTrigger,
                    patientName = record.patientName,
                    phaseType = PHASE_CP,
                    startDateFormatted = startDate.formatDdMmYyyy()
                )
                anyActive = true
            }
            if (anyActive) {
                stillActive.add(record)
            }
        }
        persistAlarmRecords(stillActive)
    }

    private fun scheduleSingleAlarm(
        requestCode: Int,
        triggerAtMillis: Long,
        patientName: String,
        phaseType: String,
        startDateFormatted: String
    ) {
        val intent = Intent(appContext, FollowUpAlarmReceiver::class.java).apply {
            putExtra(EXTRA_PATIENT_NAME, patientName)
            putExtra(EXTRA_PHASE_TYPE, phaseType)
            putExtra(EXTRA_START_DATE, startDateFormatted)
            putExtra(EXTRA_NOTIFICATION_ID, requestCode)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canUseExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            alarmManager.canScheduleExactAlarms()

        try {
            if (canUseExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    private fun cancelSingleAlarm(requestCode: Int) {
        val intent = Intent(appContext, FollowUpAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun triggerMillisForDate(date: CalendarDate, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance()
        cal.set(date.year, date.month - 1, date.day, hour, minute, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun ipRequestCode(base: Long): Int = (base % Int.MAX_VALUE).toInt()

    private fun cpRequestCode(base: Long): Int = ((base + 1L) % Int.MAX_VALUE).toInt()

    private fun saveAlarmRecord(record: StoredPatientAlarm) {
        val existing = loadAlarmRecords().filterNot { it.alarmRequestBase == record.alarmRequestBase }
        persistAlarmRecords(existing + record)
    }

    private fun removeAlarmRecord(alarmRequestBase: Long) {
        val remaining = loadAlarmRecords().filterNot { it.alarmRequestBase == alarmRequestBase }
        persistAlarmRecords(remaining)
    }

    private fun loadAlarmRecords(): List<StoredPatientAlarm> {
        val raw = prefs.getString(KEY_STORED_ALARMS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        StoredPatientAlarm(
                            alarmRequestBase = obj.getLong("alarmRequestBase"),
                            patientName = obj.getString("patientName"),
                            startDateEpochDay = obj.getLong("startDateEpochDay"),
                            ipFollowUpEpochDay = obj.getLong("ipFollowUpEpochDay"),
                            cpFollowUpEpochDay = obj.getLong("cpFollowUpEpochDay"),
                            alarmHour = obj.optInt("alarmHour", DEFAULT_REMINDER_HOUR),
                            alarmMinute = obj.optInt("alarmMinute", DEFAULT_REMINDER_MINUTE)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistAlarmRecords(records: List<StoredPatientAlarm>) {
        val array = JSONArray()
        records.forEach { rec ->
            array.put(
                JSONObject().apply {
                    put("alarmRequestBase", rec.alarmRequestBase)
                    put("patientName", rec.patientName)
                    put("startDateEpochDay", rec.startDateEpochDay)
                    put("ipFollowUpEpochDay", rec.ipFollowUpEpochDay)
                    put("cpFollowUpEpochDay", rec.cpFollowUpEpochDay)
                    put("alarmHour", rec.alarmHour)
                    put("alarmMinute", rec.alarmMinute)
                }
            )
        }
        prefs.edit().putString(KEY_STORED_ALARMS, array.toString()).apply()
    }

    companion object {
        const val PHASE_IP = "IP"
        const val PHASE_CP = "CP"
        const val EXTRA_PATIENT_NAME = "extra_patient_name"
        const val EXTRA_PHASE_TYPE = "extra_phase_type"
        const val EXTRA_START_DATE = "extra_start_date"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val DEFAULT_REMINDER_HOUR = 9
        const val DEFAULT_REMINDER_MINUTE = 0
        private const val PREFS_NAME = "tb_follow_up_alarms"
        private const val KEY_STORED_ALARMS = "stored_alarms_json"

        fun formatAlarmTime(hour: Int, minute: Int): String {
            val safeHour = hour.coerceIn(0, 23)
            val safeMinute = minute.coerceIn(0, 59)
            val period = if (safeHour < 12) "AM" else "PM"
            val displayHour = when {
                safeHour == 0 -> 12
                safeHour > 12 -> safeHour - 12
                else -> safeHour
            }
            return String.format(Locale.US, "%02d:%02d %s", displayHour, safeMinute, period)
        }
    }
}
