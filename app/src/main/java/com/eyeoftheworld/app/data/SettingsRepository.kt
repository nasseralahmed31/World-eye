package com.eyeoftheworld.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.eyeoftheworld.app.vision.VisionSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.visionDataStore by preferencesDataStore(name = "eye_of_the_world_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val CONFIDENCE = floatPreferencesKey("confidence_threshold")
        val EDGE_REFINEMENT = booleanPreferencesKey("edge_refinement")
        val SHOW_CONTOURS = booleanPreferencesKey("show_contours")
        val SHOW_VELOCITY = booleanPreferencesKey("show_velocity")
        val SHOW_GRID = booleanPreferencesKey("show_grid")
        val SHOW_RADAR = booleanPreferencesKey("show_radar")
        val VOICE_TTS = booleanPreferencesKey("voice_tts")
    }

    val settingsFlow: Flow<VisionSettings> = context.visionDataStore.data.map { prefs ->
        VisionSettings(
            confidenceThreshold = prefs[Keys.CONFIDENCE] ?: 0.35f,
            edgeRefinementEnabled = prefs[Keys.EDGE_REFINEMENT] ?: true,
            showContours = prefs[Keys.SHOW_CONTOURS] ?: true,
            showVelocityVectors = prefs[Keys.SHOW_VELOCITY] ?: true,
            showGrid = prefs[Keys.SHOW_GRID] ?: true,
            showMiniRadar = prefs[Keys.SHOW_RADAR] ?: true,
            voiceAnnouncements = prefs[Keys.VOICE_TTS] ?: false
        )
    }

    suspend fun updateSettings(transform: (VisionSettings) -> VisionSettings) {
        context.visionDataStore.edit { prefs ->
            val current = VisionSettings(
                confidenceThreshold = prefs[Keys.CONFIDENCE] ?: 0.35f,
                edgeRefinementEnabled = prefs[Keys.EDGE_REFINEMENT] ?: true,
                showContours = prefs[Keys.SHOW_CONTOURS] ?: true,
                showVelocityVectors = prefs[Keys.SHOW_VELOCITY] ?: true,
                showGrid = prefs[Keys.SHOW_GRID] ?: true,
                showMiniRadar = prefs[Keys.SHOW_RADAR] ?: true,
                voiceAnnouncements = prefs[Keys.VOICE_TTS] ?: false
            )
            val updated = transform(current)
            prefs[Keys.CONFIDENCE] = updated.confidenceThreshold
            prefs[Keys.EDGE_REFINEMENT] = updated.edgeRefinementEnabled
            prefs[Keys.SHOW_CONTOURS] = updated.showContours
            prefs[Keys.SHOW_VELOCITY] = updated.showVelocityVectors
            prefs[Keys.SHOW_GRID] = updated.showGrid
            prefs[Keys.SHOW_RADAR] = updated.showMiniRadar
            prefs[Keys.VOICE_TTS] = updated.voiceAnnouncements
        }
    }
}
