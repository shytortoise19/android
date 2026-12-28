package com.zenflow.app.ui.settings

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.R
import com.zenflow.app.core.util.DateUtils
import com.zenflow.app.ui.theme.*
import java.util.Locale

@Composable
fun SettingsScreen(
    onLockNow: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var newPin by remember { mutableStateOf("") }
    var showPin by remember { mutableStateOf(false) }
    var confirmDisablePin by remember { mutableStateOf(false) }
    var userNameInput by remember(state.userName) { mutableStateOf(state.userName) }
    var wake by remember(state.wakeUpHour, state.wakeUpMinute) {
        mutableStateOf("%02d:%02d".format(Locale.ROOT, state.wakeUpHour, state.wakeUpMinute))
    }
    var sleep by remember(state.bedtimeHour, state.bedtimeMinute) {
        mutableStateOf("%02d:%02d".format(Locale.ROOT, state.bedtimeHour, state.bedtimeMinute))
    }
    val context = LocalContext.current
    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.clearStatus()
        }
    }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> viewModel.setRemindersEnabled(granted) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Profile Header Banner
        item {
            NotebookCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = PastelMint
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            state.userName.ifBlank { "Your profile" },
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusChip(
                                label = if (state.security.hasPin) "PIN on" else "PIN off",
                                active = state.security.hasPin
                            )
                            StatusChip(
                                label = if (state.security.remindersEnabled) "Reminders on" else "Reminders off",
                                active = state.security.remindersEnabled
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ZenSurface,
                        border = BorderStroke(1.dp, ZenTextPrimary.copy(alpha = 0.2f))
                    ) {
                        Image(
                            painter = painterResource(R.drawable.reading_nook),
                            contentDescription = null,
                            modifier = Modifier.size(64.dp).padding(4.dp)
                        )
                    }
                }
            }
        }

        // 1. Profile & daily rhythm
        item {
            NotebookCard(modifier = Modifier.fillMaxWidth()) {
                SettingsSectionTitle(Icons.Outlined.Person, "Profile & daily rhythm", ZenForest)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = userNameInput,
                    onValueChange = { if (it.length <= 40) userNameInput = it },
                    label = { Text("Display name") },
                    placeholder = { Text("How should ZenFlow greet you?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TimeButton("Wake up", wake, Modifier.weight(1f)) { wake = it }
                    TimeButton("Bedtime", sleep, Modifier.weight(1f)) { sleep = it }
                }
                Spacer(Modifier.height(12.dp))
                ShadowPillButton(
                    text = "Save profile",
                    containerColor = ZenForest,
                    enabled = true,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        viewModel.saveUserSettings(
                            userNameInput.trim(),
                            wake.take(2).toInt(),
                            wake.takeLast(2).toInt(),
                            sleep.take(2).toInt(),
                            sleep.takeLast(2).toInt()
                        )
                    }
                )
            }
        }

        // 2. Security
        item {
            NotebookCard(modifier = Modifier.fillMaxWidth()) {
                SettingsSectionTitle(Icons.Outlined.Lock, "Security", ZenTerracotta)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Encrypted locally with SQLCipher & Android Keystore.",
                    style = MaterialTheme.typography.labelMedium,
                    color = ZenTextMuted
                )
                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) newPin = it },
                    label = { Text(if (state.security.hasPin) "Change PIN (4–8 digits)" else "Set PIN (4–8 digits)") },
                    visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    trailingIcon = {
                        IconButton(onClick = { showPin = !showPin }) {
                            Icon(
                                if (showPin) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (showPin) "Hide PIN" else "Show PIN",
                                tint = ZenTextMuted
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShadowPillButton(
                        text = if (state.security.hasPin) "Update PIN" else "Enable PIN",
                        containerColor = ZenTerracotta,
                        enabled = newPin.length in 4..8,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            viewModel.setPin(newPin)
                            newPin = ""
                        }
                    )
                    if (state.security.hasPin) {
                        OutlinedButton(
                            onClick = onLockNow,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, ZenTextPrimary.copy(alpha = 0.4f)),
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                        ) {
                            Icon(Icons.Outlined.LockClock, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Lock now", maxLines = 1)
                        }
                    }
                }
                if (state.security.hasPin) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TextButton(onClick = { confirmDisablePin = true }) {
                            Text("Disable PIN", color = ZenRose)
                        }
                    }
                }

                if (state.security.hasPin && state.biometricHardwareAvailable) {
                    HorizontalDivider(color = ZenSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Biometric unlock", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Use fingerprint or face to unlock",
                                style = MaterialTheme.typography.labelMedium,
                                color = ZenTextMuted
                            )
                        }
                        Switch(
                            checked = state.security.biometricEnabled,
                            onCheckedChange = viewModel::setBiometricEnabled
                        )
                    }
                }
            }
        }

        // 3. Notifications
        item {
            NotebookCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(38.dp).clip(CircleShape).background(PastelHoney)
                        ) {
                            Icon(
                                Icons.Outlined.Notifications,
                                contentDescription = null,
                                tint = ZenTerracotta,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Wellness reminders", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Goals, habits, revisions & weekly reviews",
                                style = MaterialTheme.typography.labelMedium,
                                color = ZenTextMuted
                            )
                        }
                    }
                    Switch(
                        checked = state.security.remindersEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= 33) {
                                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else viewModel.setRemindersEnabled(enabled)
                        }
                    )
                }
            }
        }

        // 4. Backup & restore
        item { BackupControls(viewModel) }
        item { com.zenflow.app.ui.library.DeskSettings() }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (confirmDisablePin) {
        AlertDialog(
            onDismissRequest = { confirmDisablePin = false },
            title = { Text("Disable PIN lock?") },
            text = { Text("Anyone with access to your unlocked device can open ZenFlow without a PIN.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDisablePin = false
                    viewModel.removePin()
                }) { Text("Disable", color = ZenRose) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDisablePin = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsSectionTitle(icon: ImageVector, title: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(32.dp).clip(CircleShape).background(tint.copy(alpha = 0.14f))
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun StatusChip(label: String, active: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (active) ZenForest.copy(alpha = 0.16f) else ZenSurface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, if (active) ZenForest.copy(alpha = 0.45f) else ZenBorder)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                color = if (active) ZenForest else ZenTextMuted
            ),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun ShadowPillButton(
    text: String,
    containerColor: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier
            .padding(end = 1.dp, bottom = 2.dp)
            .notebookShadow(
                cornerRadius = 24.dp,
                offsetX = 1.dp,
                offsetY = 2.dp,
                color = if (enabled) ZenTextPrimary else ZenTextPrimary.copy(alpha = 0.25f)
            )
    ) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = RoundedCornerShape(50),
            color = if (enabled) containerColor else containerColor.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, if (enabled) ZenTextPrimary else ZenTextPrimary.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(
                    text,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BackupControls(vm: SettingsViewModel) {
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var plain by remember { mutableStateOf(false) }
    val summary by vm.preview.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null && password.length >= 12 && password == confirm) vm.export(uri, password)
        password = ""
        confirm = ""
    }
    val legacy = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
        if (it != null) vm.export(it, "")
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) vm.inspect(it, password)
        password = ""
        confirm = ""
    }

    val passwordsValid = password.length >= 12 && password == confirm
    val passwordHint = when {
        password.isEmpty() -> "At least 12 characters. Cannot be recovered if forgotten."
        password.length < 12 -> "${12 - password.length} more character(s) needed."
        confirm.isNotEmpty() && password != confirm -> "Passwords don't match yet."
        passwordsValid -> "Ready to export."
        else -> "Repeat the password below to export."
    }

    NotebookCard(Modifier.fillMaxWidth()) {
        SettingsSectionTitle(Icons.Outlined.Shield, "Private backup", ZenForest)
        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            label = { Text("Backup password") },
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (showPassword) "Hide password" else "Show password",
                        tint = ZenTextMuted
                    )
                }
            }
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = confirm,
            onValueChange = { confirm = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            label = { Text("Repeat for export") }
        )
        Spacer(Modifier.height(4.dp))
        Text(
            passwordHint,
            style = MaterialTheme.typography.labelMedium,
            color = when {
                passwordsValid -> ZenForest
                confirm.isNotEmpty() && password != confirm -> ZenRose
                else -> ZenTextMuted
            }
        )
        Spacer(Modifier.height(10.dp))
        ShadowPillButton(
            text = "Export encrypted backup",
            containerColor = ZenForest,
            enabled = !busy && passwordsValid,
            modifier = Modifier.fillMaxWidth(),
            onClick = { export.launch("ZenFlow-${DateUtils.todayIso()}.zen") }
        )

        if (busy) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)),
                color = ZenForest,
                trackColor = ZenSurfaceVariant
            )
        }

        HorizontalDivider(color = ZenSurfaceVariant, modifier = Modifier.padding(vertical = 14.dp))

        Text("Restore or recover", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(4.dp))
        Text(
            "Leave password blank for an older JSON file. Restore replaces local data after preview.",
            style = MaterialTheme.typography.labelMedium,
            color = ZenTextMuted
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                enabled = !busy,
                onClick = { pick.launch(arrayOf("*/*")) },
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, ZenTextPrimary.copy(alpha = 0.35f)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f).heightIn(min = 44.dp)
            ) {
                Text("Preview backup", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                enabled = !busy,
                onClick = { vm.inspect(null, "") },
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, ZenTextPrimary.copy(alpha = 0.35f)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f).heightIn(min = 44.dp)
            ) {
                Text("Recovery copy", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextButton(enabled = !busy, onClick = { plain = true }) {
                Text("Export readable JSON", color = ZenTextMuted)
            }
        }
    }

    if (plain || summary != null) {
        fun cancel() { plain = false; vm.discard() }
        AlertDialog(
            onDismissRequest = ::cancel,
            title = { Text(if (plain) "Export without encryption?" else "Confirm replacement") },
            text = {
                Text(
                    if (plain) "Anyone with the file can read your journal, moods and other personal records."
                    else summary.orEmpty()
                )
            },
            confirmButton = {
                Button(
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = if (plain) ZenRose else ZenForest),
                    shape = RoundedCornerShape(50),
                    onClick = {
                        if (plain) {
                            plain = false
                            legacy.launch("ZenFlow-${DateUtils.todayIso()}.json")
                        } else vm.restore()
                    }
                ) { Text(if (plain) "Export JSON" else "Replace data") }
            },
            dismissButton = { OutlinedButton(onClick = ::cancel, shape = RoundedCornerShape(50)) { Text("Cancel") } }
        )
    }
}
