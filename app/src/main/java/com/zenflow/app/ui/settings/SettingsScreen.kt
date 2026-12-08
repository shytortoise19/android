package com.zenflow.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.ui.theme.ZenCard
import com.zenflow.app.ui.theme.ZenForest
import com.zenflow.app.ui.theme.ZenOlive
import com.zenflow.app.ui.theme.ZenRose
import com.zenflow.app.ui.theme.ZenTerracotta
import com.zenflow.app.ui.theme.ZenTextMuted

@Composable
fun SettingsScreen(
    onLockNow: () -> Unit,
    onOpenRoutines: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var newPin by remember { mutableStateOf("") }
    var userNameInput by remember(state.userName) { mutableStateOf(state.userName) }
    var wakeHourInput by remember(state.wakeUpHour) { mutableStateOf("%02d".format(state.wakeUpHour)) }
    var wakeMinInput by remember(state.wakeUpMinute) { mutableStateOf("%02d".format(state.wakeUpMinute)) }
    var sleepHourInput by remember(state.bedtimeHour) { mutableStateOf("%02d".format(state.bedtimeHour)) }
    var sleepMinInput by remember(state.bedtimeMinute) { mutableStateOf("%02d".format(state.bedtimeMinute)) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackupToUri(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importBackupFromUri(uri)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        if (!state.statusMessage.isNullOrBlank()) {
            item {
                ZenCard(modifier = Modifier.fillMaxWidth()) {
                    Text(state.statusMessage!!, color = ZenOlive)
                }
            }
        }

        // 1. User Section: Name, Wake Up, Sleep At
        item {
            ZenCard(modifier = Modifier.fillMaxWidth()) {
                Text("User", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = userNameInput,
                    onValueChange = { if (it.length <= 40) userNameInput = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Text("Wake Up", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = wakeHourInput,
                        onValueChange = { wakeHourInput = it.filter(Char::isDigit).take(2) },
                        label = { Text("Hour (0-23)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = wakeMinInput,
                        onValueChange = { wakeMinInput = it.filter(Char::isDigit).take(2) },
                        label = { Text("Min (0-59)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text("Sleep At", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sleepHourInput,
                        onValueChange = { sleepHourInput = it.filter(Char::isDigit).take(2) },
                        label = { Text("Hour (0-23)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sleepMinInput,
                        onValueChange = { sleepMinInput = it.filter(Char::isDigit).take(2) },
                        label = { Text("Min (0-59)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            viewModel.saveUserSettings(
                                name = userNameInput,
                                wakeHour = wakeHourInput.toIntOrNull() ?: state.wakeUpHour,
                                wakeMin = wakeMinInput.toIntOrNull() ?: state.wakeUpMinute,
                                sleepHour = sleepHourInput.toIntOrNull() ?: state.bedtimeHour,
                                sleepMin = sleepMinInput.toIntOrNull() ?: state.bedtimeMinute
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ZenForest),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("Save User Settings")
                    }
                    OutlinedButton(onClick = onOpenRoutines, shape = RoundedCornerShape(50)) {
                        Text("Routines")
                    }
                }
            }
        }

        // 2. Security Section
        item {
            ZenCard(modifier = Modifier.fillMaxWidth()) {
                Text("Security", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Your database is encrypted with SQLCipher & Android Keystore.",
                    style = MaterialTheme.typography.labelMedium,
                    color = ZenTextMuted
                )
                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) newPin = it },
                    label = { Text(if (state.security.hasPin) "Change PIN (4-8 digits)" else "Set PIN (4-8 digits)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            viewModel.setPin(newPin)
                            newPin = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ZenTerracotta),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(if (state.security.hasPin) "Update PIN" else "Enable PIN")
                    }
                    if (state.security.hasPin) {
                        OutlinedButton(onClick = viewModel::removePin, shape = RoundedCornerShape(50)) {
                            Text("Disable PIN", color = ZenRose)
                        }
                        OutlinedButton(onClick = onLockNow, shape = RoundedCornerShape(50)) {
                            Text("Lock Now")
                        }
                    }
                }

                if (state.security.hasPin && state.biometricHardwareAvailable) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Biometric Unlock", style = MaterialTheme.typography.bodyMedium)
                            Text("Use fingerprint or face to unlock", style = MaterialTheme.typography.labelMedium)
                        }
                        Switch(
                            checked = state.security.biometricEnabled,
                            onCheckedChange = viewModel::setBiometricEnabled
                        )
                    }
                }
            }
        }

        // Notifications
        item {
            ZenCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Daily Wellness Reminders", style = MaterialTheme.typography.titleMedium)
                        Text("Background WorkManager check-in", style = MaterialTheme.typography.labelMedium)
                    }
                    Switch(
                        checked = state.security.remindersEnabled,
                        onCheckedChange = viewModel::setRemindersEnabled
                    )
                }
            }
        }

        // Data Backup (JSON)
        item {
            ZenCard(modifier = Modifier.fillMaxWidth()) {
                Text("Data Backup (JSON)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Compatible with ZenFlow web app backups (zenflow-backup-*.json).",
                    style = MaterialTheme.typography.labelMedium,
                    color = ZenTextMuted
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { exportLauncher.launch("zenflow-backup-${DateUtils.todayIso()}.json") },
                        colors = ButtonDefaults.buttonColors(containerColor = ZenTerracotta),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("Export JSON")
                    }
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("Import JSON")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
