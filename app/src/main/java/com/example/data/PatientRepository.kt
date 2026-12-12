package com.example.data

import com.example.alarm.FollowUpAlarmScheduler
import com.example.domain.CalendarDate
import com.example.domain.DateSpanCalculation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

class PatientRepository(
    private val patientDao: PatientDao
) {
    fun observePatients(): Flow<List<PatientRecord>> = patientDao.getAllPatients()

    suspend fun addPatient(
        rawName: String,
        startDate: CalendarDate,
        alarmRequestBase: Long,
        alarmsScheduled: Boolean,
        alarmHour: Int = FollowUpAlarmScheduler.DEFAULT_REMINDER_HOUR,
        alarmMinute: Int = FollowUpAlarmScheduler.DEFAULT_REMINDER_MINUTE
    ): Result<PatientRecord> {
        val trimmedName = rawName.trim()
        return try {
            require(trimmedName.length in 1..100) {
                "Patient name must be between 1 and 100 characters."
            }
            require(alarmRequestBase in 1L..1_000_000_000L) {
                "Invalid alarm request code."
            }
            require(alarmHour in 0..23) { "Invalid alarm hour." }
            require(alarmMinute in 0..59) { "Invalid alarm minute." }

            val startEpochDay = startDate.toEpochDay()
            val ipEpochDay = startEpochDay + DateSpanCalculation.OFFSET_SHORT_DAYS
            val cpEpochDay = startEpochDay + DateSpanCalculation.OFFSET_LONG_DAYS
            val nowMillis = System.currentTimeMillis()

            val record = PatientRecord(
                name = trimmedName,
                startDateEpochDay = startEpochDay,
                ipFollowUpEpochDay = ipEpochDay,
                cpFollowUpEpochDay = cpEpochDay,
                alarmRequestBase = alarmRequestBase,
                alarmsScheduled = alarmsScheduled,
                alarmHour = alarmHour,
                alarmMinute = alarmMinute,
                createdAtMillis = nowMillis
            )
            val generatedId = patientDao.insertPatient(record)
            Result.success(record.copy(id = generatedId))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePatient(patientId: Long): Result<Unit> {
        return try {
            require(patientId > 0L) { "Invalid patient ID." }
            patientDao.deletePatientById(patientId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
