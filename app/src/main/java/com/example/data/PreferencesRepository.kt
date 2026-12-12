package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.DateFormatStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.daySpanDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dayspan_preferences"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val DATE_FORMAT_STYLE = stringPreferencesKey("date_format_style")
    }

    val dateFormatStyle: Flow<DateFormatStyle> = context.daySpanDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            DateFormatStyle.fromName(prefs[Keys.DATE_FORMAT_STYLE])
        }

    suspend fun setDateFormatStyle(style: DateFormatStyle) {
        context.daySpanDataStore.edit { prefs ->
            prefs[Keys.DATE_FORMAT_STYLE] = style.name
        }
    }
}
