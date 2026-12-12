package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.alarm.FollowUpAlarmScheduler
import com.example.domain.CalendarDate

@Entity(tableName = "patients")
data class PatientRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val startDateEpochDay: Long,
    val ipFollowUpEpochDay: Long,
    val cpFollowUpEpochDay: Long,
    val alarmRequestBase: Long,
    val alarmsScheduled: Boolean,
    val alarmHour: Int = FollowUpAlarmScheduler.DEFAULT_REMINDER_HOUR,
    val alarmMinute: Int = FollowUpAlarmScheduler.DEFAULT_REMINDER_MINUTE,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    fun startDate(): CalendarDate = CalendarDate.fromEpochDay(startDateEpochDay)

    fun ipFollowUpDate(): CalendarDate = CalendarDate.fromEpochDay(ipFollowUpEpochDay)

    fun cpFollowUpDate(): CalendarDate = CalendarDate.fromEpochDay(cpFollowUpEpochDay)

    fun formattedAlarmTime(): String = FollowUpAlarmScheduler.formatAlarmTime(alarmHour, alarmMinute)
}
