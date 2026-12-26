package id.airnav.watch.data

import id.airnav.watch.model.FormattedNotification
import id.airnav.watch.model.LogEntry
import id.airnav.watch.model.ParsedNavigation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class UiRelaySnapshot(
    val listenerConnected: Boolean = false,
    val navigationActive: Boolean = false,
    val musicActive: Boolean = false,
    val lastMusicTitle: String? = null,
    val lastMusicArtist: String? = null,
    val lastNavigation: ParsedNavigation? = null,
    val lastPublished: FormattedNotification? = null,
    val publishedCount: Int = 0,
    val suppressedCount: Int = 0,
    val logs: List<LogEntry> = emptyList()
)

object RelayState {
    private const val MAX_LOGS = 30
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale("id", "ID"))

    private val _snapshot = MutableStateFlow(UiRelaySnapshot())
    val snapshot: StateFlow<UiRelaySnapshot> = _snapshot.asStateFlow()

    fun setListenerConnected(connected: Boolean) {
        _snapshot.value = _snapshot.value.copy(listenerConnected = connected)
        log(if (connected) "STATUS" else "WARN", if (connected) "Listener terhubung" else "Listener terputus")
    }

    fun onNavigationParsed(nav: ParsedNavigation) {
        _snapshot.value = _snapshot.value.copy(
            navigationActive = true,
            lastNavigation = nav
        )
    }

    fun onPublished(formatted: FormattedNotification, detail: String = "") {
        val current = _snapshot.value
        _snapshot.value = current.copy(
            lastPublished = formatted,
            publishedCount = current.publishedCount + 1
        )
        log("KIRIM", "${formatted.title} — ${formatted.body.replace("\n", " · ")}", detail)
    }

    fun onMusicUpdated(title: String, artist: String) {
        _snapshot.value = _snapshot.value.copy(
            musicActive = true,
            lastMusicTitle = title,
            lastMusicArtist = artist
        )
        if (SettingsStore.settings.value.includeDebugLog) {
            log("MUSIK", "$title / $artist")
        }
    }

    fun onMusicCleared() {
        _snapshot.value = _snapshot.value.copy(
            musicActive = false,
            lastMusicTitle = null,
            lastMusicArtist = null
        )
    }

    fun onSuppressed(reason: String, detail: String = "") {
        val current = _snapshot.value
        _snapshot.value = current.copy(suppressedCount = current.suppressedCount + 1)
        if (SettingsStore.settings.value.includeDebugLog) {
            log("FILTER", reason, detail)
        }
    }

    fun onNavigationEnded() {
        _snapshot.value = _snapshot.value.copy(
            navigationActive = false,
            lastNavigation = null
        )
        log("STATUS", "Navigasi Google Maps selesai")
    }

    fun log(kind: String, summary: String, detail: String = "") {
        val now = synchronized(timeFormat) { timeFormat.format(Date()) }
        val entry = LogEntry(timeText = now, kind = kind, summary = summary, detail = detail)
        val current = _snapshot.value
        val updated = (listOf(entry) + current.logs).take(MAX_LOGS)
        _snapshot.value = current.copy(logs = updated)
    }

    fun clearLogs() {
        _snapshot.value = _snapshot.value.copy(logs = emptyList())
    }
}
