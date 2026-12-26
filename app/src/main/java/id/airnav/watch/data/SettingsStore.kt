package id.airnav.watch.data

import android.content.Context
import id.airnav.watch.model.ArrowStyle
import id.airnav.watch.model.NavSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object SettingsStore {
    private const val PREFS_NAME = "airnav_settings"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_NOTIF_MODE = "notif_mode_enabled"
    private const val KEY_MUSIC_MODE = "music_mode_enabled"
    private const val KEY_ARROW_STYLE = "arrow_style"
    private const val KEY_PRE_TURN = "pre_turn_meters"
    private const val KEY_STANDBY_REFRESH = "standby_refresh_sec"
    private const val KEY_MAX_STREET = "max_street_chars"
    private const val KEY_CANCEL_PREV = "cancel_prev_notif"
    private const val KEY_STRIP_JALAN = "strip_jalan"
    private const val KEY_SHOW_ETA = "show_eta"
    private const val KEY_DEBUG_LOG = "debug_log"

    private val _settings = MutableStateFlow(NavSettings())
    val settings: StateFlow<NavSettings> = _settings.asStateFlow()

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val styleName = prefs.getString(KEY_ARROW_STYLE, ArrowStyle.UNICODE.name)
        val style = runCatching { ArrowStyle.valueOf(styleName ?: "") }.getOrDefault(ArrowStyle.UNICODE)
        _settings.value = NavSettings(
            enabled = prefs.getBoolean(KEY_ENABLED, true),
            notificationModeEnabled = prefs.getBoolean(KEY_NOTIF_MODE, true),
            musicModeEnabled = prefs.getBoolean(KEY_MUSIC_MODE, true),
            arrowStyle = style,
            preTurnAlertMeters = prefs.getInt(KEY_PRE_TURN, 150),
            standbyRefreshSeconds = prefs.getInt(KEY_STANDBY_REFRESH, 0),
            maxStreetChars = prefs.getInt(KEY_MAX_STREET, 24),
            cancelPreviousNotification = prefs.getBoolean(KEY_CANCEL_PREV, true),
            stripJalanPrefix = prefs.getBoolean(KEY_STRIP_JALAN, true),
            showEtaInBody = prefs.getBoolean(KEY_SHOW_ETA, true),
            includeDebugLog = prefs.getBoolean(KEY_DEBUG_LOG, true)
        )
        initialized = true
    }

    fun update(context: Context, transform: (NavSettings) -> NavSettings) {
        init(context)
        val updated = transform(_settings.value)
        _settings.value = updated
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_ENABLED, updated.enabled)
            .putBoolean(KEY_NOTIF_MODE, updated.notificationModeEnabled)
            .putBoolean(KEY_MUSIC_MODE, updated.musicModeEnabled)
            .putString(KEY_ARROW_STYLE, updated.arrowStyle.name)
            .putInt(KEY_PRE_TURN, updated.preTurnAlertMeters)
            .putInt(KEY_STANDBY_REFRESH, updated.standbyRefreshSeconds)
            .putInt(KEY_MAX_STREET, updated.maxStreetChars)
            .putBoolean(KEY_CANCEL_PREV, updated.cancelPreviousNotification)
            .putBoolean(KEY_STRIP_JALAN, updated.stripJalanPrefix)
            .putBoolean(KEY_SHOW_ETA, updated.showEtaInBody)
            .putBoolean(KEY_DEBUG_LOG, updated.includeDebugLog)
            .apply()
    }
}
