package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.navigation.QrVaultApp
import com.example.ui.theme.QrVaultTheme
import com.example.viewmodel.QrVaultViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vaultViewModel: QrVaultViewModel = viewModel(
                factory = QrVaultViewModel.provideFactory(application)
            )
            val settings by vaultViewModel.settings.collectAsStateWithLifecycle()

            QrVaultTheme(themePreference = settings.themePreference) {
                QrVaultApp(viewModel = vaultViewModel)
            }
        }
    }
}
