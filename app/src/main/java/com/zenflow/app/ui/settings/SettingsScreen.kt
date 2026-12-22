package com.zenflow.app.ui.settings

import com.zenflow.app.ui.theme.TimeButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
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
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var newPin by remember { mutableStateOf("") }
    var userNameInput by remember(state.userName) { mutableStateOf(state.userName) }
    var wake by remember(state.wakeUpHour, state.wakeUpMinute) {
        mutableStateOf("%02d:%02d".format(java.util.Locale.ROOT, state.wakeUpHour, state.wakeUpMinute))
    }
    var sleep by remember(state.bedtimeHour, state.bedtimeMinute) {
        mutableStateOf("%02d:%02d".format(java.util.Locale.ROOT, state.bedtimeHour, state.bedtimeMinute))
    }
    val context = LocalContext.current
    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_LONG).show()
            viewModel.clearStatus()
        }
    }
    var confirmImport by remember { mutableStateOf(false) }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> viewModel.setRemindersEnabled(granted) }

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

    if (confirmImport) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmImport = false },
            title = { Text("Import a backup?") },
            text = { Text("Imported data can change existing entries. Export your current data first if you want to keep a copy.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    confirmImport = false
                    importLauncher.launch(arrayOf("application/json", "*/*"))
                }) { Text("Choose file") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmImport = false }) { Text("Cancel") }
            }
        )
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(state.userName.ifBlank { "Your profile" }, style = MaterialTheme.typography.headlineMedium)
                    Text(if (state.security.hasPin) "PIN lock on" else "PIN lock off", color = ZenTextMuted)
                }
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(com.zenflow.app.R.drawable.reading_nook),
                    contentDescription = null, modifier = Modifier.height(56.dp)
                )
            }
        }
        // 1. User Section: Name, Wake Up, Sleep At
        item {
            ZenCard(modifier = Modifier.fillMaxWidth()) {
                Text("Profile & daily rhythm", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = userNameInput,
                    onValueChange = { if (it.length <= 40) userNameInput = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                TimeButton("Wake up", wake, Modifier.fillMaxWidth()) { wake = it }
                TimeButton("Bedtime", sleep, Modifier.fillMaxWidth()) { sleep = it }
                Spacer(Modifier.height(12.dp))
                Column(Modifier.fillMaxWidth()) {
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            viewModel.saveUserSettings(
                                userNameInput.trim(), wake.take(2).toInt(), wake.takeLast(2).toInt(),
                                sleep.take(2).toInt(), sleep.takeLast(2).toInt()
                            )
                        }
                    ) {
                        Text("Save profile")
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
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Button(
                        enabled = newPin.length in 4..8,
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
                        Text("Daily goals, habits, study revisions and Sunday reviews", style = MaterialTheme.typography.labelMedium, color = ZenTextMuted)
                    }
                    Switch(
                        checked = state.security.remindersEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && android.os.Build.VERSION.SDK_INT >= 33) {
                                notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            } else viewModel.setRemindersEnabled(enabled)
                        }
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
                    "Save a JSON copy of your data in a private location. You can also import a ZenFlow backup.",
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
                        onClick = { confirmImport = true },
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
