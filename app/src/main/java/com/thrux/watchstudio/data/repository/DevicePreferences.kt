package com.thrux.watchstudio.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.thrux.watchstudio.core.model.SupportedWatchProfiles
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "thrux_settings")

data class AppSettings(
    val selectedProfileId: String = SupportedWatchProfiles.GOBOULT_THRUX.id,
    val lastDeviceAddress: String = "",
    val lastDeviceName: String = "",
    val showCircularMask: Boolean = true,
    val exportJpegQuality: Int = 95,
    val backgroundOnlyExportHint: Boolean = true
)

class DevicePreferences(private val context: Context) {
    private object Keys {
        val PROFILE_ID = stringPreferencesKey("selected_profile_id")
        val LAST_DEVICE_ADDRESS = stringPreferencesKey("last_device_address")
        val LAST_DEVICE_NAME = stringPreferencesKey("last_device_name")
        val SHOW_CIRCULAR_MASK = booleanPreferencesKey("show_circular_mask")
        val BG_ONLY_HINT = booleanPreferencesKey("background_only_hint")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            selectedProfileId = prefs[Keys.PROFILE_ID] ?: SupportedWatchProfiles.GOBOULT_THRUX.id,
            lastDeviceAddress = prefs[Keys.LAST_DEVICE_ADDRESS] ?: "",
            lastDeviceName = prefs[Keys.LAST_DEVICE_NAME] ?: "",
            showCircularMask = prefs[Keys.SHOW_CIRCULAR_MASK] ?: true,
            backgroundOnlyExportHint = prefs[Keys.BG_ONLY_HINT] ?: true
        )
    }

    suspend fun saveLastDevice(name: String, address: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_DEVICE_NAME] = name
            prefs[Keys.LAST_DEVICE_ADDRESS] = address
        }
    }

    suspend fun setShowCircularMask(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SHOW_CIRCULAR_MASK] = enabled
        }
    }

    suspend fun setSelectedProfile(profileId: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PROFILE_ID] = profileId
        }
    }
}
