package com.kaiu.tickcam.settings

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kaiu.tickcam.watermark.AppSettings
import com.kaiu.tickcam.watermark.TimeFormat
import com.kaiu.tickcam.watermark.VideoQuality
import com.kaiu.tickcam.watermark.WatermarkPosition
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

class SettingsRepository(context: Context) {
    private val dataStore = context.applicationContext.settingsDataStore

    val settings: Flow<AppSettings> = dataStore.data.map { preferences -> preferences.toSettings() }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        dataStore.edit { preferences ->
            val updated = transform(preferences.toSettings())
            preferences[Keys.WATERMARK_ENABLED] = updated.watermarkEnabled
            preferences[Keys.TIME_FORMAT] = updated.timeFormat.name
            preferences[Keys.FONT_SCALE] = updated.fontScale
            preferences[Keys.TEXT_COLOR] = updated.textColor
            preferences[Keys.TEXT_OPACITY] = updated.textOpacity
            preferences[Keys.STROKE_ENABLED] = updated.strokeEnabled
            preferences[Keys.BACKGROUND_ENABLED] = updated.backgroundEnabled
            preferences[Keys.BACKGROUND_OPACITY] = updated.backgroundOpacity
            preferences[Keys.POSITION] = updated.position.name
            preferences[Keys.CUSTOM_X] = updated.customX
            preferences[Keys.CUSTOM_Y] = updated.customY
            preferences[Keys.AUDIO_ENABLED] = updated.audioEnabled
            preferences[Keys.VIDEO_QUALITY] = updated.videoQuality.name
        }
    }

    suspend fun reset() {
        dataStore.edit { it.clear() }
    }

    private fun Preferences.toSettings(): AppSettings {
        val defaults = AppSettings.DEFAULT
        return AppSettings(
            watermarkEnabled = this[Keys.WATERMARK_ENABLED] ?: defaults.watermarkEnabled,
            timeFormat = enumValue(this[Keys.TIME_FORMAT], defaults.timeFormat),
            fontScale = this[Keys.FONT_SCALE] ?: defaults.fontScale,
            textColor = this[Keys.TEXT_COLOR] ?: defaults.textColor,
            textOpacity = this[Keys.TEXT_OPACITY] ?: defaults.textOpacity,
            strokeEnabled = this[Keys.STROKE_ENABLED] ?: defaults.strokeEnabled,
            backgroundEnabled = this[Keys.BACKGROUND_ENABLED] ?: defaults.backgroundEnabled,
            backgroundOpacity = this[Keys.BACKGROUND_OPACITY] ?: defaults.backgroundOpacity,
            position = enumValue(this[Keys.POSITION], defaults.position),
            customX = this[Keys.CUSTOM_X] ?: defaults.customX,
            customY = this[Keys.CUSTOM_Y] ?: defaults.customY,
            audioEnabled = this[Keys.AUDIO_ENABLED] ?: defaults.audioEnabled,
            videoQuality = enumValue(this[Keys.VIDEO_QUALITY], defaults.videoQuality)
        )
    }

    private inline fun <reified T : Enum<T>> enumValue(value: String?, default: T): T =
        value?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: default

    private object Keys {
        val WATERMARK_ENABLED = booleanPreferencesKey("watermark_enabled")
        val TIME_FORMAT = stringPreferencesKey("time_format")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val TEXT_COLOR = intPreferencesKey("text_color")
        val TEXT_OPACITY = intPreferencesKey("text_opacity")
        val STROKE_ENABLED = booleanPreferencesKey("stroke_enabled")
        val BACKGROUND_ENABLED = booleanPreferencesKey("background_enabled")
        val BACKGROUND_OPACITY = intPreferencesKey("background_opacity")
        val POSITION = stringPreferencesKey("position")
        val CUSTOM_X = floatPreferencesKey("custom_x")
        val CUSTOM_Y = floatPreferencesKey("custom_y")
        val AUDIO_ENABLED = booleanPreferencesKey("audio_enabled")
        val VIDEO_QUALITY = stringPreferencesKey("video_quality")
    }
}
