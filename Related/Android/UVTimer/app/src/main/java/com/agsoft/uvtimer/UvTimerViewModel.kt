package com.agsoft.uvtimer

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.agsoft.uvtimer.ble.DiscoveredDevice
import com.agsoft.uvtimer.ble.UvTimerBleManager

enum class ConnectionState { DISCONNECTED, SCANNING, CONNECTING, READY }

/**
 * Jedyne źródło prawdy dla ekranu UVTimer. Spina UI z [UvTimerBleManager]:
 * przechowuje stan połączenia, listę urządzeń, wybrany czas oraz odliczanie
 * raportowane przez urządzenie (notify STATUS).
 */
class UvTimerViewModel(application: Application) : AndroidViewModel(application) {

    var connectionState by mutableStateOf(ConnectionState.DISCONNECTED)
        private set

    var devices by mutableStateOf<List<DiscoveredDevice>>(emptyList())
        private set

    var selectedMinutes by mutableStateOf(0)
        private set

    var selectedSeconds by mutableStateOf(0)
        private set

    /** Pozostałe sekundy odliczania z notify STATUS (0 = bezczynny). */
    var remainingSeconds by mutableStateOf(0)
        private set

    /** Czas wysłany przy ostatnim starcie — do wyliczenia postępu pierścienia. */
    var startedTotalSeconds by mutableStateOf(0)
        private set

    /**
     * Ostatnio użyte czasy (w sekundach), od najnowszego. Zapisywane przy STARCIE
     * i trwałe między uruchomieniami apki ([SharedPreferences]) — do szybkiego wyboru.
     */
    var recentTimes by mutableStateOf<List<Int>>(emptyList())
        private set

    val isRunning: Boolean get() = remainingSeconds > 0

    private val prefs =
        application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val ble = UvTimerBleManager(
        context = application,
        onScanResult = { device ->
            if (devices.none { it.address == device.address }) {
                devices = devices + device
            }
        },
        onConnecting = { connectionState = ConnectionState.CONNECTING },
        onReady = { connectionState = ConnectionState.READY },
        onDisconnected = {
            connectionState = ConnectionState.DISCONNECTED
            devices = emptyList()
            remainingSeconds = 0
            startedTotalSeconds = 0
        },
        onRemainingSeconds = { seconds ->
            remainingSeconds = seconds
            // Mianownik postępu (total) wyprowadzamy z pierwszej/najwyższej wartości
            // STATUS, a NIE z SET_TIME — wyświetlacz jest w 100% sterowany
            // powiadomieniami. Pierwsze "5" jest więc pełnoprawną, liczoną sekundą.
            startedTotalSeconds = if (seconds == 0) 0 else maxOf(startedTotalSeconds, seconds)
        },
    )

    init {
        recentTimes = loadRecentTimes()
    }

    fun isBluetoothEnabled(): Boolean = ble.isBluetoothEnabled()

    fun onScanClicked() {
        if (connectionState != ConnectionState.DISCONNECTED) return
        devices = emptyList()
        connectionState = ConnectionState.SCANNING
        ble.startScan()
    }

    fun onDeviceSelected(address: String) {
        ble.connect(address)
    }

    fun onDisconnect() {
        ble.disconnect()
    }

    fun setMinutes(value: Int) {
        selectedMinutes = value.coerceIn(0, MAX_MINUTES)
        // Max 99:00 — przy 99 minutach sekundy muszą być 0.
        if (selectedMinutes == MAX_MINUTES) selectedSeconds = 0
    }

    fun setSeconds(value: Int) {
        selectedSeconds = if (selectedMinutes == MAX_MINUTES) 0 else value.coerceIn(0, 59)
    }

    /** Ustawia koła na wybrany z listy czas (w sekundach). */
    fun onRecentTimeSelected(totalSeconds: Int) {
        setMinutes(totalSeconds / 60)
        setSeconds(totalSeconds % 60)
    }

    fun onStartStopClicked() {
        if (isRunning) {
            ble.stopExposure()
        } else {
            val total = selectedMinutes * 60 + selectedSeconds
            if (total <= 0) return
            rememberTime(total)
            // Nie zasiewamy ekranu — total i licznik ustawi dopiero pierwszy STATUS.
            startedTotalSeconds = 0
            remainingSeconds = 0
            ble.startExposure(total)
        }
    }

    /** Dokłada czas na początek listy ostatnich (bez duplikatów) i utrwala. */
    private fun rememberTime(totalSeconds: Int) {
        recentTimes = (listOf(totalSeconds) + recentTimes.filter { it != totalSeconds })
            .take(MAX_RECENT_TIMES)
        prefs.edit().putString(KEY_RECENT_TIMES, recentTimes.joinToString(",")).apply()
    }

    private fun loadRecentTimes(): List<Int> =
        (prefs.getString(KEY_RECENT_TIMES, "") ?: "")
            .split(",")
            .mapNotNull { it.toIntOrNull() }
            .filter { it > 0 }
            .take(MAX_RECENT_TIMES)

    override fun onCleared() {
        super.onCleared()
        ble.disconnect()
    }

    companion object {
        const val MAX_MINUTES = 99
        private const val MAX_RECENT_TIMES = 5
        private const val PREFS_NAME = "uvtimer_prefs"
        private const val KEY_RECENT_TIMES = "recent_times"
    }
}
