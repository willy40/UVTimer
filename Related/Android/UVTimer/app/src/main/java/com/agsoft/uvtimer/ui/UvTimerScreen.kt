package com.agsoft.uvtimer.ui

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.agsoft.uvtimer.ConnectionState
import com.agsoft.uvtimer.R
import com.agsoft.uvtimer.TimerProfile
import com.agsoft.uvtimer.UvTimerViewModel
import com.agsoft.uvtimer.ble.DiscoveredDevice
import com.agsoft.uvtimer.ui.theme.UVTimerTheme

@Composable
fun UvTimerScreen(
    viewModel: UvTimerViewModel,
    modifier: Modifier = Modifier,
) {
    val enableBluetooth = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { viewModel.onScanClicked() }

    val onScan: () -> Unit = {
        if (viewModel.isBluetoothEnabled()) {
            viewModel.onScanClicked()
        } else {
            runCatching {
                enableBluetooth.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            }.onFailure { viewModel.onScanClicked() }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when (viewModel.connectionState) {
            ConnectionState.DISCONNECTED, ConnectionState.SCANNING -> ScanContent(
                scanning = viewModel.connectionState == ConnectionState.SCANNING,
                bluetoothOff = viewModel.bluetoothOff,
                devices = viewModel.devices,
                onScan = onScan,
                onDeviceSelected = viewModel::onDeviceSelected,
            )

            ConnectionState.CONNECTING -> ConnectingContent()

            ConnectionState.READY -> {
                IdleContent(
                    seconds = viewModel.selectedSeconds,
                    running = viewModel.isRunning,
                    remainingSeconds = viewModel.remainingSeconds,
                    recentTimes = viewModel.recentTimes,
                    profiles = viewModel.profiles,
                    selectedProfile = viewModel.selectedProfile,
                    onSeconds = viewModel::setSeconds,
                    onRecentSelected = viewModel::onRecentTimeSelected,
                    onProfileSelected = viewModel::onProfileSelected,
                    onSaveProfile = viewModel::saveProfile,
                    onDeleteProfile = viewModel::deleteProfile,
                    onStartStop = viewModel::onStartStopClicked,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UvTimerTopBar(
    connected: Boolean,
    onDisconnect: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    TopAppBar(
        title = { Text(stringResource(R.string.app_name)) },
        actions = {
            if (connected) {
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        MoreVertIcon()
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.disconnect)) },
                            onClick = {
                                menuOpen = false
                                onDisconnect()
                            },
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun MoreVertIcon() {
    val color = LocalContentColor.current
    Canvas(Modifier.size(24.dp)) {
        val r = 2.dp.toPx()
        listOf(0.25f, 0.5f, 0.75f).forEach { y ->
            drawCircle(color = color, radius = r, center = Offset(size.width / 2f, size.height * y))
        }
    }
}

@Composable
private fun ScanContent(
    scanning: Boolean,
    bluetoothOff: Boolean,
    devices: List<DiscoveredDevice>,
    onScan: () -> Unit,
    onDeviceSelected: (String) -> Unit,
) {
    Text(
        text = stringResource(R.string.devices_header),
        style = MaterialTheme.typography.headlineSmall,
    )
    Spacer(Modifier.height(24.dp))

    if (scanning) {
        CircularProgressIndicator()
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.scanning))
    } else {
        Button(onClick = onScan) { Text(stringResource(R.string.scan)) }
        if (bluetoothOff) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.bluetooth_off),
                color = MaterialTheme.colorScheme.error,
            )
        }
    }

    Spacer(Modifier.height(24.dp))

    if (devices.isEmpty()) {
        if (!scanning) {
            Text(
                text = stringResource(R.string.no_devices),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(devices, key = { it.address }) { device ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onDeviceSelected(device.address) },
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = device.name.ifBlank { stringResource(R.string.unknown_device) },
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = device.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectingContent() {
    CircularProgressIndicator()
    Spacer(Modifier.height(16.dp))
    Text(stringResource(R.string.connecting))
}

@Composable
private fun IdleContent(
    seconds: Int,
    running: Boolean,
    remainingSeconds: Int,
    recentTimes: List<Int>,
    profiles: List<TimerProfile>,
    selectedProfile: TimerProfile?,
    onSeconds: (Int) -> Unit,
    onRecentSelected: (Int) -> Unit,
    onProfileSelected: (TimerProfile) -> Unit,
    onSaveProfile: (String) -> Unit,
    onDeleteProfile: (TimerProfile) -> Unit,
    onStartStop: () -> Unit,
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val focusManager = LocalFocusManager.current
    LaunchedEffect(seconds) { focusManager.clearFocus() }

    RotaryKnob(
        seconds = if (running) remainingSeconds else seconds,
        onSecondsChange = onSeconds,
        enabled = !running,
    )
    Spacer(Modifier.height(24.dp))
    ProfilesDropdown(
        profiles = profiles,
        selected = selectedProfile,
        onSelected = onProfileSelected,
        enabled = !running,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(12.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(32.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(
            onClick = { showSaveDialog = true },
            enabled = !running && seconds > 0,
            modifier = Modifier.weight(1.4f),
        ) {
            Text(stringResource(R.string.save))
        }
        OutlinedButton(
            onClick = { showDeleteDialog = true },
            enabled = !running && selectedProfile != null,
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error,
            ),
            modifier = Modifier.weight(1f),
        ) {
            Text(stringResource(R.string.delete))
        }
    }
    Spacer(Modifier.height(32.dp))
    Button(
        onClick = onStartStop,
        enabled = running || seconds > 0,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (running) Color(0xFFD32F2F) else Color(0xFF43A047),
        ),
    ) {
        Text(
            text = stringResource(if (running) R.string.stop else R.string.start),
            fontWeight = FontWeight.Bold,
        )
    }
    if (recentTimes.isNotEmpty()) {
        Spacer(Modifier.height(24.dp))
        RecentTimesDropdown(
            recentTimes = recentTimes,
            onSelected = onRecentSelected,
            enabled = !running,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    if (showSaveDialog) {
        SaveProfileDialog(
            seconds = seconds,
            initialName = selectedProfile?.name.orEmpty(),
            existingNames = profiles.map { it.name },
            onConfirm = { name ->
                onSaveProfile(name)
                showSaveDialog = false
            },
            onDismiss = { showSaveDialog = false },
        )
    }

    if (showDeleteDialog && selectedProfile != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_profile)) },
            text = { Text(stringResource(R.string.delete_profile_confirm, selectedProfile.name)) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteProfile(selectedProfile)
                    showDeleteDialog = false
                }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun SaveProfileDialog(
    seconds: Int,
    initialName: String,
    existingNames: List<String>,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    val trimmed = name.trim()
    val overwrites = existingNames.any { it.equals(trimmed, ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.save_profile_title, formatSeconds(seconds))) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(MAX_PROFILE_NAME_LENGTH) },
                singleLine = true,
                label = { Text(stringResource(R.string.profile_name)) },
                supportingText = if (overwrites) {
                    { Text(stringResource(R.string.profile_overwrite_hint)) }
                } else {
                    null
                },
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(trimmed) },
                enabled = trimmed.isNotEmpty(),
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

private const val MAX_PROFILE_NAME_LENGTH = 30

private fun formatSeconds(totalSeconds: Int): String = "${totalSeconds.coerceAtLeast(0)} s"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfilesDropdown(
    profiles: List<TimerProfile>,
    selected: TimerProfile?,
    onSelected: (TimerProfile) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    val canExpand = enabled && profiles.isNotEmpty()
    ExposedDropdownMenuBox(
        expanded = expanded && canExpand,
        onExpandedChange = { expanded = it && canExpand },
        modifier = modifier,
    ) {
        OutlinedTextField(
            enabled = enabled,
            value = selected?.let { "${it.name} — ${formatSeconds(it.seconds)}" }.orEmpty(),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.profiles)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            profiles.forEach { profile ->
                DropdownMenuItem(
                    text = { Text("${profile.name} — ${formatSeconds(profile.seconds)}") },
                    onClick = {
                        onSelected(profile)
                        expanded = false
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecentTimesDropdown(
    recentTimes: List<Int>,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded && enabled,
        onExpandedChange = { expanded = it && enabled },
        modifier = modifier,
    ) {
        OutlinedTextField(
            enabled = enabled,
            value = "",
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.recent_times)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            recentTimes.forEach { total ->
                DropdownMenuItem(
                    text = { Text(formatSeconds(total)) },
                    onClick = {
                        onSelected(total)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Preview(showBackground = true, name = "Idle (time selection)")
@Composable
private fun IdleContentPreview() {
    UVTimerTheme {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IdleContent(
                seconds = 80,
                running = false,
                remainingSeconds = 0,
                recentTimes = listOf(80, 300, 45),
                profiles = listOf(TimerProfile("PCB board", 120)),
                selectedProfile = TimerProfile("PCB board", 120),
                onSeconds = {},
                onRecentSelected = {},
                onProfileSelected = {},
                onSaveProfile = {},
                onDeleteProfile = {},
                onStartStop = {},
            )
        }
    }
}
