package com.zenflow.app.ui.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.zenflow.app.core.security.BiometricHelper
import com.zenflow.app.ui.theme.ZenBackground
import com.zenflow.app.ui.theme.ZenRose
import com.zenflow.app.ui.theme.ZenTerracotta
import com.zenflow.app.ui.theme.ZenTextMuted

@Composable
fun LockScreen(
    uiState: LockUiState,
    onSubmitPin: (String) -> Unit,
    onBiometricSuccess: () -> Unit,
    onBiometricError: (String) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    var pinInput by remember { mutableStateOf("") }

    val canUseBiometric = uiState.biometricEnabled &&
        activity != null &&
        BiometricHelper.isBiometricAvailable(context)

    LaunchedEffect(canUseBiometric) {
        if (canUseBiometric && activity != null) {
            BiometricHelper.authenticate(
                activity = activity,
                onSuccess = onBiometricSuccess,
                onError = onBiometricError
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZenBackground)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = ZenTerracotta.copy(alpha = 0.14f),
            modifier = Modifier.size(72.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Locked",
                tint = ZenTerracotta,
                modifier = Modifier.padding(18.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text("ZenFlow is Locked", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            "Enter your PIN to access your encrypted journal",
            style = MaterialTheme.typography.bodyMedium,
            color = ZenTextMuted
        )

        Spacer(modifier = Modifier.height(24.dp))
        OutlinedTextField(
            value = pinInput,
            onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pinInput = it },
            label = { Text("PIN") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth(0.75f)
        )

        if (!uiState.errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(uiState.errorMessage, color = ZenRose, style = MaterialTheme.typography.bodyMedium)
        }

        Spacer(modifier = Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = { onSubmitPin(pinInput) },
                colors = ButtonDefaults.buttonColors(containerColor = ZenTerracotta)
            ) {
                Text("Unlock")
            }

            if (canUseBiometric && activity != null) {
                OutlinedButton(
                    onClick = {
                        BiometricHelper.authenticate(
                            activity = activity,
                            onSuccess = onBiometricSuccess,
                            onError = onBiometricError
                        )
                    }
                ) {
                    Icon(Icons.Default.Fingerprint, contentDescription = null)
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Biometric")
                }
            }
        }
    }
}
