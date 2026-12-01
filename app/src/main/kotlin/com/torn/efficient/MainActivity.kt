package com.torn.efficient

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.ui.AppRoot
import com.torn.efficient.ui.theme.TornEfficientTheme

class MainActivity : ComponentActivity() {

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // Result ignored: NotificationScheduler gates on the permission itself.
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = ServiceContainer.init(this)

        setContent {
            TornEfficientTheme {
                Scaffold(modifier = Modifier) { innerPadding ->
                    AppRoot(
                        modifier = Modifier.padding(innerPadding),
                        container = container,
                    )
                }
            }
        }

        // Ask for the notification permission once on Android 13+ (best effort).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}