package com.huahao.smsmail

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.huahao.smsmail.ui.SmsMailScreen
import com.huahao.smsmail.ui.SmsMailViewModel
import com.huahao.smsmail.ui.theme.SmsMailTheme

class MainActivity : ComponentActivity() {

    private val viewModel: SmsMailViewModel by viewModels()

    private val smsPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            viewModel.onPermissionResult(granted)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            SmsMailTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()

                LaunchedEffect(Unit) {
                    if (!state.hasPermission) {
                        smsPermissionLauncher.launch(Manifest.permission.READ_SMS)
                    } else {
                        viewModel.start()
                    }
                }

                SmsMailScreen(
                    state = state,
                    onSendClick = viewModel::onSendClick,
                    onRequestPermission = {
                        smsPermissionLauncher.launch(Manifest.permission.READ_SMS)
                    },
                    onOpenSettings = { openAppSettings() },
                    onMessageShown = viewModel::consumeMessage
                )
            }
        }
    }

    private fun openAppSettings() {
        runCatching {
            startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", packageName, null)
                )
            )
        }
    }
}
