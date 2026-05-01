package com.example.visionavi

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsManager(private val context: Context) {

    companion object {
        val SENSITIVITY = floatPreferencesKey("detection_sensitivity")
        val VOICE_SPEED = floatPreferencesKey("voice_speed")
        val VIBRATION_INTENSITY = floatPreferencesKey("vibration_intensity")
        val SAFETY_MODE = booleanPreferencesKey("safety_mode")
    }

    val sensitivity: Flow<Float> = context.dataStore.data.map { it[SENSITIVITY] ?: 0.5f }
    val voiceSpeed: Flow<Float> = context.dataStore.data.map { it[VOICE_SPEED] ?: 1.0f }
    val vibrationIntensity: Flow<Float> = context.dataStore.data.map { it[VIBRATION_INTENSITY] ?: 1.0f }
    val safetyMode: Flow<Boolean> = context.dataStore.data.map { it[SAFETY_MODE] ?: false }

    suspend fun updateSensitivity(value: Float) {
        context.dataStore.edit { it[SENSITIVITY] = value }
    }

    suspend fun updateVoiceSpeed(value: Float) {
        context.dataStore.edit { it[VOICE_SPEED] = value }
    }

    suspend fun updateVibrationIntensity(value: Float) {
        context.dataStore.edit { it[VIBRATION_INTENSITY] = value }
    }

    suspend fun toggleSafetyMode(value: Boolean) {
        context.dataStore.edit { it[SAFETY_MODE] = value }
    }
}
