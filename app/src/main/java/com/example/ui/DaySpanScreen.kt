package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.CalendarViewWeek
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.CalendarDate
import com.example.domain.DateFormatStyle
import com.example.domain.DateSpanCalculation
import com.example.ui.components.AddPatientDialog
import com.example.ui.components.MilestoneResultCard
import com.example.ui.components.PatientRecordCard
import com.example.ui.components.StartDateHeroCard
import com.example.ui.theme.LocalFollowUpPhaseColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaySpanScreen(
    viewModel: DaySpanViewModel,
    onShareSummary: (calculation: DateSpanCalculation, formatStyle: DateFormatStyle) -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val patientsState by viewModel.patientsState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var pendingSave by remember { mutableStateOf<PendingPatientSave?>(null) }

    val savedBothTemplate = stringResource(R.string.snackbar_patient_saved_both)
    val savedOneTemplate = stringResource(R.string.snackbar_patient_saved_one)
    val savedPastTemplate = stringResource(R.string.snackbar_patient_saved_past)
    val deletedTemplate = stringResource(R.string.snackbar_patient_deleted)
    val notificationDeniedMsg = stringResource(R.string.snackbar_notification_denied)

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        pendingSave?.let { pending ->
            pendingSave = null
            viewModel.addPatient(
                name = pending.name,
                treatmentStartDate = pending.startDate,
                alarmHour = pending.alarmHour,
                alarmMinute = pending.alarmMinute
            )
            if (!granted) {
                coroutineScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(notificationDeniedMsg)
                }
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.feedbackEvents.collect { event ->
            val msg = when (event) {
                is PatientFeedbackEvent.Saved -> when (event.scheduledAlarmCount) {
                    2 -> String.format(
                        savedBothTemplate,
                        event.patientName,
                        event.formattedAlarmTime
                    )
                    1 -> String.format(
                        savedOneTemplate,
                        event.patientName,
                        event.formattedAlarmTime
                    )
                    else -> String.format(savedPastTemplate, event.patientName)
                }
                is PatientFeedbackEvent.Deleted -> String.format(deletedTemplate, event.patientName)
                is PatientFeedbackEvent.Error -> event.message
            }
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    val handleConfirmAddPatient = {
            name: String,
            startDate: CalendarDate,
            alarmHour: Int,
            alarmMinute: Int ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                viewModel.addPatient(name, startDate, alarmHour, alarmMinute)
            } else {
                pendingSave = PendingPatientSave(name, startDate, alarmHour, alarmMinute)
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            viewModel.addPatient(name, startDate, alarmHour, alarmMinute)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DateRange,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                actions = {
                    Surface(
                        onClick = viewModel::cycleDateFormat,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("format_toggle_button"),
                        shape = RoundedCornerShape(100.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarViewWeek,
                                contentDescription = stringResource(R.string.action_cycle_format),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = when (uiState.dateFormatStyle) {
                                    DateFormatStyle.DD_MM_YYYY -> "DD/MM"
                                    DateFormatStyle.LONG_INTL -> "DMY"
                                    DateFormatStyle.LONG_US -> "MDY"
                                    DateFormatStyle.ISO -> "ISO"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    IconButton(
                        onClick = { onShareSummary(uiState.calculation, uiState.dateFormatStyle) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("share_summary_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = stringResource(R.string.action_share_summary),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            val phaseColors = LocalFollowUpPhaseColors.current
            val patientListState = rememberLazyListState()
            val pinTopControls = maxHeight >= 540.dp

            if (pinTopControls) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 780.dp)
                ) {
                    // Pinned top calculator blocks + Add Patient toggle
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StartDateHeroCard(
                            startDate = uiState.startDate,
                            today = uiState.today,
                            formatStyle = uiState.dateFormatStyle,
                            onOpenDatePicker = viewModel::openDatePicker,
                            onShiftDays = viewModel::shiftStartDate,
                            onJumpToToday = viewModel::jumpToToday
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MilestoneResultCard(
                                title = stringResource(R.string.milestone_56_title),
                                targetDate = uiState.calculation.dateAfter56Days,
                                formatStyle = uiState.dateFormatStyle,
                                accentColor = phaseColors.ipAccent,
                                cardTestTag = "milestone_56_card",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )

                            MilestoneResultCard(
                                title = stringResource(R.string.milestone_168_title),
                                targetDate = uiState.calculation.dateAfter168Days,
                                formatStyle = uiState.dateFormatStyle,
                                accentColor = phaseColors.cpAccent,
                                cardTestTag = "milestone_168_card",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }

                        AddPatientButton(onClick = viewModel::openAddPatientDialog)
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                    )

                    // Independently scrollable patient list below "Add Patient"
                    LazyColumn(
                        state = patientListState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("patients_scroll_list"),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 10.dp,
                            bottom = 20.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        patientListItems(
                            patientsState = patientsState,
                            formatStyle = uiState.dateFormatStyle,
                            onSelectPatient = { viewModel.selectDate(it.startDate()) },
                            onDeletePatient = viewModel::deletePatient
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = patientListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 780.dp)
                        .testTag("patients_scroll_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "start_date_block") {
                        StartDateHeroCard(
                            startDate = uiState.startDate,
                            today = uiState.today,
                            formatStyle = uiState.dateFormatStyle,
                            onOpenDatePicker = viewModel::openDatePicker,
                            onShiftDays = viewModel::shiftStartDate,
                            onJumpToToday = viewModel::jumpToToday
                        )
                    }

                    item(key = "milestones_block") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MilestoneResultCard(
                                title = stringResource(R.string.milestone_56_title),
                                targetDate = uiState.calculation.dateAfter56Days,
                                formatStyle = uiState.dateFormatStyle,
                                accentColor = phaseColors.ipAccent,
                                cardTestTag = "milestone_56_card",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )

                            MilestoneResultCard(
                                title = stringResource(R.string.milestone_168_title),
                                targetDate = uiState.calculation.dateAfter168Days,
                                formatStyle = uiState.dateFormatStyle,
                                accentColor = phaseColors.cpAccent,
                                cardTestTag = "milestone_168_card",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }

                    item(key = "add_patient_toggle") {
                        AddPatientButton(onClick = viewModel::openAddPatientDialog)
                    }

                    patientListItems(
                        patientsState = patientsState,
                        formatStyle = uiState.dateFormatStyle,
                        onSelectPatient = { viewModel.selectDate(it.startDate()) },
                        onDeletePatient = viewModel::deletePatient
                    )
                }
            }
        }
    }

    if (uiState.isDatePickerOpen) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = uiState.startDate.toUtcMidnightMillis(),
            yearRange = CalendarDate.MIN_SUPPORTED_YEAR..CalendarDate.MAX_SUPPORTED_YEAR
        )
        DatePickerDialog(
            onDismissRequest = viewModel::closeDatePicker,
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedMillis = datePickerState.selectedDateMillis
                        if (selectedMillis != null) {
                            viewModel.selectDateFromUtcMillis(selectedMillis)
                        } else {
                            viewModel.closeDatePicker()
                        }
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("date_picker_confirm_button")
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::closeDatePicker,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("date_picker_cancel_button")
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (uiState.isAddPatientDialogOpen) {
        AddPatientDialog(
            formatStyle = uiState.dateFormatStyle,
            isSaving = uiState.isSavingPatient,
            onDismiss = viewModel::closeAddPatientDialog,
            onConfirmSave = handleConfirmAddPatient
        )
    }
}

private data class PendingPatientSave(
    val name: String,
    val startDate: CalendarDate,
    val alarmHour: Int,
    val alarmMinute: Int
)

@Composable
private fun AddPatientButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .testTag("add_patient_button"),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.PersonAddAlt1,
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.action_add_patient),
            style = MaterialTheme.typography.titleSmall
        )
    }
}

private fun LazyListScope.patientListItems(
    patientsState: PatientsUiState,
    formatStyle: DateFormatStyle,
    onSelectPatient: (com.example.data.PatientRecord) -> Unit,
    onDeletePatient: (com.example.data.PatientRecord) -> Unit
) {
    when (patientsState) {
        is PatientsUiState.Loading -> {
            item(key = "patients_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(26.dp),
                        strokeWidth = 2.5.dp
                    )
                }
            }
        }

        is PatientsUiState.Error -> {
            item(key = "patients_error") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = patientsState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        is PatientsUiState.Success -> {
            if (patientsState.patients.isEmpty()) {
                item(key = "patients_empty") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("patients_empty_state"),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PersonAdd,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.patients_empty_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.patients_empty_tip),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(
                    items = patientsState.patients,
                    key = { it.id }
                ) { patient ->
                    PatientRecordCard(
                        patient = patient,
                        formatStyle = formatStyle,
                        onSelectPatient = { onSelectPatient(patient) },
                        onDeletePatient = { onDeletePatient(patient) }
                    )
                }
            }
        }
    }
}
