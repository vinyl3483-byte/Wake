package com.telefam.company.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.telefam.company.app.ui.auth.TelefamAuthViewModel
import com.telefam.company.app.ui.auth.TelefamRootScreen

class MainActivity : ComponentActivity() {

    private val authViewModel: TelefamAuthViewModel by viewModels {
        TelefamAuthViewModel.Factory((application as TelefamApplication).authRepository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        handleVerificationIntent(intent)

        setContent {
            TelefamRootScreen(viewModel = authViewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleVerificationIntent(intent)
    }

    private fun handleVerificationIntent(intent: Intent?) {
        val dataUri = intent?.data?.toString() ?: return
        authViewModel.handleVerificationDeepLink(dataUri)
    }
}
