package com.agsoft.uvtimer

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.agsoft.uvtimer.ble.DiscoveredDevice
import com.agsoft.uvtimer.ble.UvTimerBleManager
import org.json.JSONArray
import org.json.JSONObject

enum class ConnectionState { DISCONNECTED, SCANNING, CONNECTING, READY }

data class TimerProfile(val name: String, val seconds: Int)

class UvTimerViewModel(application: Application) : AndroidViewModel(application) {

    var connectionState by mutableStateOf(ConnectionState.DISCONNECTED)
        private set

    var devices by mutableStateOf<List<DiscoveredDevice>>(emptyList())
        private set

    var selectedSeconds by mutableStateOf(0)
        private set

    var remainingSeconds by mutableStateOf(0)
        private set

    var startedTotalSeconds by mutableStateOf(0)
        private set

    var recentTimes by mutableStateOf<List<Int>>(emptyList())
        private set

    var profiles by mutableStateOf<List<TimerProfile>>(emptyList())
        private set

    var selectedProfileName by mutableStateOf<String?>(null)
        private set

    val selectedProfile: TimerProfile?
        get() = profiles.find { it.name.equals(selectedProfileName, ignoreCase = true) }

    var bluetoothOff by mutableStateOf(false)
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
        onScanStopped = {
            if (connectionState == ConnectionState.SCANNING) {
                connectionState = ConnectionState.DISCONNECTED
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
            startedTotalSeconds = if (seconds == 0) 0 else maxOf(startedTotalSeconds, seconds)
        },
    )

    init {
        recentTimes = loadRecentTimes()
        profiles = loadProfiles()
    }

    fun isBluetoothEnabled(): Boolean = ble.isBluetoothEnabled()

    fun onScanClicked() {
        if (connectionState != ConnectionState.DISCONNECTED) return
        devices = emptyList()
        bluetoothOff = !ble.isBluetoothEnabled()
        if (bluetoothOff) return
        connectionState = ConnectionState.SCANNING
        if (!ble.startScan()) connectionState = ConnectionState.DISCONNECTED
    }

    fun onDeviceSelected(address: String) {
        ble.connect(address)
    }

    fun onDisconnect() {
        ble.disconnect()
    }

    fun setSeconds(value: Int) {
        selectedSeconds = value.coerceIn(0, MAX_SECONDS)
    }

    fun onRecentTimeSelected(totalSeconds: Int) {
        setSeconds(totalSeconds)
    }

    fun onProfileSelected(profile: TimerProfile) {
        selectedProfileName = profile.name
        setSeconds(profile.seconds)
    }

    fun saveProfile(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || selectedSeconds <= 0) return
        val profile = TimerProfile(trimmed, selectedSeconds)
        profiles = (profiles.filterNot { it.name.equals(trimmed, ignoreCase = true) } + profile)
            .sortedBy { it.name.lowercase() }
        selectedProfileName = trimmed
        persistProfiles()
    }

    fun deleteProfile(profile: TimerProfile) {
        profiles = profiles - profile
        if (selectedProfileName.equals(profile.name, ignoreCase = true)) selectedProfileName = null
        persistProfiles()
    }

    fun onStartStopClicked() {
        if (isRunning) {
            ble.stopExposure()
        } else {
            val total = selectedSeconds
            if (total <= 0) return
            rememberTime(total)
            startedTotalSeconds = 0
            remainingSeconds = 0
            ble.startExposure(total)
        }
    }

    private fun rememberTime(totalSeconds: Int) {
        recentTimes = (listOf(totalSeconds) + recentTimes.filter { it != totalSeconds })
            .take(MAX_RECENT_TIMES)
        prefs.edit().putString(KEY_RECENT_TIMES, recentTimes.joinToString(",")).apply()
    }

    private fun loadRecentTimes(): List<Int> =
        (prefs.getString(KEY_RECENT_TIMES, "") ?: "")
            .split(",")
            .mapNotNull { it.toIntOrNull() }
            .filter { it in 1..MAX_SECONDS }
            .take(MAX_RECENT_TIMES)

    private fun persistProfiles() {
        val json = JSONArray()
        profiles.forEach { json.put(JSONObject().put("name", it.name).put("seconds", it.seconds)) }
        prefs.edit().putString(KEY_PROFILES, json.toString()).apply()
    }

    private fun loadProfiles(): List<TimerProfile> = runCatching {
        val json = JSONArray(prefs.getString(KEY_PROFILES, "[]") ?: "[]")
        (0 until json.length()).map { i ->
            val o = json.getJSONObject(i)
            TimerProfile(o.getString("name"), o.getInt("seconds"))
        }.filter { it.name.isNotBlank() && it.seconds in 1..MAX_SECONDS }
    }.getOrDefault(emptyList())

    override fun onCleared() {
        super.onCleared()
        ble.disconnect()
    }

    companion object {
        const val MAX_SECONDS = 999
        private const val MAX_RECENT_TIMES = 5
        private const val PREFS_NAME = "uvtimer_prefs"
        private const val KEY_RECENT_TIMES = "recent_times"
        private const val KEY_PROFILES = "profiles"
    }
}
