package com.agsoft.uvtimer.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.agsoft.uvtimer.ConnectionState
import com.agsoft.uvtimer.R
import com.agsoft.uvtimer.UvTimerViewModel
import com.agsoft.uvtimer.ble.DiscoveredDevice
import com.agsoft.uvtimer.ui.theme.UVTimerTheme

@Composable
fun UvTimerScreen(
    viewModel: UvTimerViewModel,
    modifier: Modifier = Modifier,
) {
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
                devices = viewModel.devices,
                onScan = viewModel::onScanClicked,
                onDeviceSelected = viewModel::onDeviceSelected,
            )

            ConnectionState.CONNECTING -> ConnectingContent()

            ConnectionState.READY -> if (viewModel.isRunning) {
                RunningContent(
                    remainingSeconds = viewModel.remainingSeconds,
                    totalSeconds = viewModel.startedTotalSeconds,
                    onStop = viewModel::onStartStopClicked,
                    onDisconnect = viewModel::onDisconnect,
                )
            } else {
                IdleContent(
                    minutes = viewModel.selectedMinutes,
                    seconds = viewModel.selectedSeconds,
                    recentTimes = viewModel.recentTimes,
                    onMinutes = viewModel::setMinutes,
                    onSeconds = viewModel::setSeconds,
                    onRecentSelected = viewModel::onRecentTimeSelected,
                    onStart = viewModel::onStartStopClicked,
                    onDisconnect = viewModel::onDisconnect,
                )
            }
        }
    }
}

@Composable
private fun ScanContent(
    scanning: Boolean,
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
    minutes: Int,
    seconds: Int,
    recentTimes: List<Int>,
    onMinutes: (Int) -> Unit,
    onSeconds: (Int) -> Unit,
    onRecentSelected: (Int) -> Unit,
    onStart: () -> Unit,
    onDisconnect: () -> Unit,
) {
    TimeWheelPicker(
        minutes = minutes,
        seconds = seconds,
        onMinutesChange = onMinutes,
        onSecondsChange = onSeconds,
        enabled = true,
    )
    if (recentTimes.isNotEmpty()) {
        Spacer(Modifier.height(24.dp))
        RecentTimesDropdown(
            recentTimes = recentTimes,
            onSelected = onRecentSelected,
        )
    }
    Spacer(Modifier.height(40.dp))
    Button(
        onClick = onStart,
        enabled = minutes * 60 + seconds > 0,
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF43A047)),
    ) {
        Text(stringResource(R.string.start), fontWeight = FontWeight.Bold)
    }
    Spacer(Modifier.height(16.dp))
    OutlinedButton(onClick = onDisconnect) { Text(stringResource(R.string.disconnect)) }
}

/**
 * Rozwijana lista ostatnio użytych czasów (MM:SS). Wybór ustawia koła na dany czas.
 * Pole jest tylko do odczytu — służy wyłącznie do szybkiego wyboru z historii.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecentTimesDropdown(
    recentTimes: List<Int>,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = "",
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.recent_times)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            recentTimes.forEach { total ->
                DropdownMenuItem(
                    text = { Text(formatMmSs(total)) },
                    onClick = {
                        onSelected(total)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Preview(showBackground = true, name = "Bezczynny (wybór czasu)")
@Composable
private fun IdleContentPreview() {
    UVTimerTheme {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IdleContent(
                minutes = 1,
                seconds = 20,
                recentTimes = listOf(80, 300, 45),
                onMinutes = {},
                onSeconds = {},
                onRecentSelected = {},
                onStart = {},
                onDisconnect = {},
            )
        }
    }
}

@Composable
private fun RunningContent(
    remainingSeconds: Int,
    totalSeconds: Int,
    onStop: () -> Unit,
    onDisconnect: () -> Unit,
) {
    CountdownRing(
        remainingSeconds = remainingSeconds,
        totalSeconds = totalSeconds,
    )
    Spacer(Modifier.height(40.dp))
    Button(
        onClick = onStop,
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
    ) {
        Text(stringResource(R.string.stop), fontWeight = FontWeight.Bold)
    }
    Spacer(Modifier.height(16.dp))
    OutlinedButton(onClick = onDisconnect) { Text(stringResource(R.string.disconnect)) }
}

@Preview(showBackground = true, name = "Odliczanie (pierścień)")
@Composable
private fun RunningContentPreview() {
    UVTimerTheme {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            RunningContent(
                remainingSeconds = 45,
                totalSeconds = 90,
                onStop = {},
                onDisconnect = {},
            )
        }
    }
}
