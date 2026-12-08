package com.zenflow.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenflow.app.ui.lock.LockScreen
import com.zenflow.app.ui.lock.LockViewModel
import com.zenflow.app.ui.navigation.ZenFlowApp
import com.zenflow.app.ui.theme.ZenFlowTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ZenFlowTheme {
                val lockViewModel: LockViewModel = hiltViewModel()
                val lockState by lockViewModel.uiState.collectAsStateWithLifecycle()

                when {
                    !lockState.isInitialized -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    !lockState.isUnlocked -> {
                        LockScreen(
                            uiState = lockState,
                            onSubmitPin = lockViewModel::submitPin,
                            onBiometricSuccess = lockViewModel::onBiometricSuccess,
                            onBiometricError = lockViewModel::onBiometricError
                        )
                    }
                    else -> {
                        ZenFlowApp(onLockNow = lockViewModel::lockNow)
                    }
                }
            }
        }
    }
}
