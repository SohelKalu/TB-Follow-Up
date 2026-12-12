package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.alarm.FollowUpAlarmScheduler
import com.example.data.PatientRecord
import com.example.data.PatientRepository
import com.example.data.PreferencesRepository
import com.example.domain.CalendarDate
import com.example.domain.DateFormatStyle
import com.example.domain.DateSpanCalculation
import com.example.domain.DateSpanCalculator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface PatientsUiState {
    data object Loading : PatientsUiState
    data class Success(val patients: List<PatientRecord>) : PatientsUiState
    data class Error(val message: String) : PatientsUiState
}

sealed interface PatientFeedbackEvent {
    data class Saved(
        val patientName: String,
        val scheduledAlarmCount: Int,
        val formattedAlarmTime: String
    ) : PatientFeedbackEvent
    data class Deleted(val patientName: String) : PatientFeedbackEvent
    data class Error(val message: String) : PatientFeedbackEvent
}

data class DaySpanUiState(
    val today: CalendarDate = CalendarDate.today(),
    val startDate: CalendarDate = CalendarDate.today(),
    val calculation: DateSpanCalculation = DateSpanCalculator.calculate(CalendarDate.today()),
    val dateFormatStyle: DateFormatStyle = DateFormatStyle.DD_MM_YYYY,
    val isDatePickerOpen: Boolean = false,
    val isAddPatientDialogOpen: Boolean = false,
    val isSavingPatient: Boolean = false
)

class DaySpanViewModel(
    private val preferencesRepository: PreferencesRepository,
    private val patientRepository: PatientRepository,
    private val alarmScheduler: FollowUpAlarmScheduler
) : ViewModel() {

    private val initialToday = CalendarDate.today()

    private val _uiState = MutableStateFlow(
        DaySpanUiState(
            today = initialToday,
            startDate = initialToday,
            calculation = DateSpanCalculator.calculate(initialToday)
        )
    )
    val uiState: StateFlow<DaySpanUiState> = _uiState.asStateFlow()

    private val _feedbackEvents = MutableSharedFlow<PatientFeedbackEvent>(extraBufferCapacity = 4)
    val feedbackEvents: SharedFlow<PatientFeedbackEvent> = _feedbackEvents.asSharedFlow()

    val patientsState: StateFlow<PatientsUiState> = patientRepository.observePatients()
        .map<List<PatientRecord>, PatientsUiState> { PatientsUiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing local patients", error)
            emit(PatientsUiState.Error(error.localizedMessage ?: "Failed to load saved patients."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = PatientsUiState.Loading
        )

    init {
        viewModelScope.launch {
            preferencesRepository.dateFormatStyle.collect { style ->
                _uiState.update { it.copy(dateFormatStyle = style) }
            }
        }
    }

    fun selectDate(date: CalendarDate) {
        val clampedYear = date.year.coerceIn(
            CalendarDate.MIN_SUPPORTED_YEAR,
            CalendarDate.MAX_SUPPORTED_YEAR
        )
        val clampedDay = date.day.coerceIn(1, CalendarDate.daysInMonth(clampedYear, date.month))
        val normalized = CalendarDate(clampedYear, date.month, clampedDay)

        _uiState.update { current ->
            current.copy(
                startDate = normalized,
                calculation = DateSpanCalculator.calculate(normalized),
                isDatePickerOpen = false
            )
        }
    }

    fun selectDateFromUtcMillis(utcMillis: Long) {
        selectDate(CalendarDate.fromUtcMidnightMillis(utcMillis))
    }

    fun shiftStartDate(deltaDays: Long) {
        val next = _uiState.value.startDate.plusDays(deltaDays)
        if (next.year in CalendarDate.MIN_SUPPORTED_YEAR..CalendarDate.MAX_SUPPORTED_YEAR) {
            selectDate(next)
        }
    }

    fun jumpToToday() {
        val currentToday = CalendarDate.today()
        _uiState.update { it.copy(today = currentToday) }
        selectDate(currentToday)
    }

    fun cycleDateFormat() {
        val nextStyle = _uiState.value.dateFormatStyle.next()
        _uiState.update { it.copy(dateFormatStyle = nextStyle) }
        viewModelScope.launch {
            preferencesRepository.setDateFormatStyle(nextStyle)
        }
    }

    fun openDatePicker() {
        _uiState.update { it.copy(isDatePickerOpen = true) }
    }

    fun closeDatePicker() {
        _uiState.update { it.copy(isDatePickerOpen = false) }
    }

    fun openAddPatientDialog() {
        _uiState.update { it.copy(isAddPatientDialogOpen = true) }
    }

    fun closeAddPatientDialog() {
        _uiState.update { it.copy(isAddPatientDialogOpen = false) }
    }

    fun addPatient(
        name: String,
        treatmentStartDate: CalendarDate,
        alarmHour: Int = FollowUpAlarmScheduler.DEFAULT_REMINDER_HOUR,
        alarmMinute: Int = FollowUpAlarmScheduler.DEFAULT_REMINDER_MINUTE
    ) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty() || _uiState.value.isSavingPatient) return

        val safeHour = alarmHour.coerceIn(0, 23)
        val safeMinute = alarmMinute.coerceIn(0, 59)

        viewModelScope.launch {
            _uiState.update { it.copy(isSavingPatient = true) }
            val requestBase = alarmScheduler.generateAlarmRequestBase()
            val alarmOutcome = alarmScheduler.schedulePatientFollowUps(
                alarmRequestBase = requestBase,
                patientName = trimmedName,
                startDate = treatmentStartDate,
                alarmHour = safeHour,
                alarmMinute = safeMinute
            )

            val result = patientRepository.addPatient(
                rawName = trimmedName,
                startDate = treatmentStartDate,
                alarmRequestBase = requestBase,
                alarmsScheduled = alarmOutcome.scheduledCount > 0,
                alarmHour = safeHour,
                alarmMinute = safeMinute
            )

            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSavingPatient = false,
                            isAddPatientDialogOpen = false
                        )
                    }
                    _feedbackEvents.tryEmit(
                        PatientFeedbackEvent.Saved(
                            patientName = trimmedName,
                            scheduledAlarmCount = alarmOutcome.scheduledCount,
                            formattedAlarmTime = FollowUpAlarmScheduler.formatAlarmTime(
                                safeHour,
                                safeMinute
                            )
                        )
                    )
                },
                onFailure = { error ->
                    alarmScheduler.cancelPatientFollowUps(requestBase)
                    _uiState.update { it.copy(isSavingPatient = false) }
                    _feedbackEvents.tryEmit(
                        PatientFeedbackEvent.Error(
                            error.localizedMessage ?: "Failed to save patient."
                        )
                    )
                }
            )
        }
    }

    fun deletePatient(patient: PatientRecord) {
        if (patient.id <= 0L) return
        viewModelScope.launch {
            val result = patientRepository.deletePatient(patient.id)
            result.fold(
                onSuccess = {
                    alarmScheduler.cancelPatientFollowUps(patient.alarmRequestBase)
                    _feedbackEvents.tryEmit(PatientFeedbackEvent.Deleted(patient.name))
                },
                onFailure = { error ->
                    _feedbackEvents.tryEmit(
                        PatientFeedbackEvent.Error(
                            error.localizedMessage ?: "Failed to remove patient."
                        )
                    )
                }
            )
        }
    }

    private companion object {
        const val TAG = "DaySpanViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
