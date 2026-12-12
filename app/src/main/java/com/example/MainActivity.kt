package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.alarm.FollowUpAlarmScheduler
import com.example.data.AppDatabase
import com.example.data.PatientRepository
import com.example.data.PreferencesRepository
import com.example.domain.DateFormatStyle
import com.example.domain.DateSpanCalculation
import com.example.ui.DaySpanScreen
import com.example.ui.DaySpanViewModel
import com.example.ui.theme.DaySpanTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            DaySpanTheme {
                val viewModel: DaySpanViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val patientDao = AppDatabase.getInstance(app).patientDao()
                            DaySpanViewModel(
                                preferencesRepository = PreferencesRepository(app),
                                patientRepository = PatientRepository(patientDao),
                                alarmScheduler = FollowUpAlarmScheduler(app)
                            )
                        }
                    }
                )

                DaySpanScreen(
                    viewModel = viewModel,
                    onShareSummary = { calculation, formatStyle ->
                        shareCalculationSummary(calculation, formatStyle)
                    }
                )
            }
        }
    }

    private fun shareCalculationSummary(
        calculation: DateSpanCalculation,
        formatStyle: DateFormatStyle
    ) {
        val body = getString(
            R.string.share_summary_body,
            calculation.startDate.format(formatStyle),
            calculation.startDate.dayOfWeekName(),
            calculation.dateAfter56Days.format(formatStyle),
            calculation.dateAfter56Days.dayOfWeekName(),
            calculation.dateAfter168Days.format(formatStyle),
            calculation.dateAfter168Days.dayOfWeekName()
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, body)
        }
        startActivity(Intent.createChooser(sendIntent, getString(R.string.share_chooser_title)))
    }
}
