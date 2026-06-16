package com.aimassist.overlay.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.aimassist.overlay.R
import com.aimassist.overlay.service.AimOverlayService

/**
 * Single-activity entry point that handles:
 * 1. SYSTEM_ALERT_WINDOW permission check + runtime grant flow.
 * 2. Starting / stopping the [AimOverlayService].
 *
 * On Android 6+ the user must manually enable "Draw over other apps"
 * for this app. We present a clear UI explaining the requirement and
 * redirect them to the system settings overlay permission screen.
 */
class MainActivity : ComponentActivity() {

    private var serviceRunning by mutableStateOf(false)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* no-op — we proceed regardless since it's only needed for Android 13+ */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val hasOverlayPermission = Settings.canDrawOverlays(this)

            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen(
                        hasOverlayPermission = hasOverlayPermission,
                        serviceRunning = serviceRunning,
                        onGrantPermission = { openOverlaySettings() },
                        onToggleService = { toggleService() }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresh the permission state when returning from system settings
        // (Jetpack Compose recomposition handles this via Settings.canDrawOverlays read).
    }

    private fun openOverlaySettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        ).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(intent)
    }

    private fun toggleService() {
        if (serviceRunning) {
            stopService()
        } else {
            startService()
        }
    }

    private fun startService() {
        // Android 13+ requires POST_NOTIFICATIONS for foreground services
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        val intent = Intent(this, AimOverlayService::class.java)
        ContextCompat.startForegroundService(this, intent)
        serviceRunning = true
    }

    private fun stopService() {
        val intent = Intent(this, AimOverlayService::class.java).apply {
            action = AimOverlayService.ACTION_STOP
        }
        startService(intent)
        serviceRunning = false
    }
}

// ── Compose UI ────────────────────────────────────────────────────────────────

@Composable
fun MainScreen(
    hasOverlayPermission: Boolean,
    serviceRunning: Boolean,
    onGrantPermission: () -> Unit,
    onToggleService: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Aim Assist Overlay",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Educational pool aiming tool. Draws a geometric ruler overlay on screen using standard ghost-ball physics. Does not read game memory or inject code.",
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(40.dp))

        // ── Overlay permission card ────────────────────────────────────────────
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = if (hasOverlayPermission)
                MaterialTheme.colorScheme.primaryContainer
            else
                MaterialTheme.colorScheme.errorContainer
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = if (hasOverlayPermission)
                        "✓ Overlay permission granted"
                    else
                        "\"Draw over other apps\" permission required",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (hasOverlayPermission)
                        MaterialTheme.colorScheme.onPrimaryContainer
                    else
                        MaterialTheme.colorScheme.onErrorContainer
                )
                if (!hasOverlayPermission) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onGrantPermission,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Grant Permission")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // ── Service toggle ─────────────────────────────────────────────────────
        val buttonEnabled = hasOverlayPermission

        Button(
            onClick = onToggleService,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            enabled = buttonEnabled,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (serviceRunning)
                    MaterialTheme.colorScheme.error
                else
                    MaterialTheme.colorScheme.primary
            )
        ) {
            Text(
                text = if (serviceRunning) "Stop Overlay" else "Start Overlay",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = if (serviceRunning)
                "● Overlay is active — switch to your game"
            else
                "○ Overlay is stopped",
            fontSize = 14.sp,
            color = if (serviceRunning)
                MaterialTheme.colorScheme.primary
            else
                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
        )

        Spacer(modifier = Modifier.height(32.dp))

        // ── Instructions ───────────────────────────────────────────────────────
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "How to use",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "1. Start the overlay\n2. Switch to your pool game\n3. Drag the 3 anchor circles to position them:\n   • CB = Cue Ball\n   • OB = Object Ball\n   • P = Target Pocket\n4. The line shows your aim trajectory\n5. Use the floating [━ ◉ ✕] bar to hide/show/close",
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun MainScreenPreview() {
    MaterialTheme {
        MainScreen(
            hasOverlayPermission = false,
            serviceRunning = false,
            onGrantPermission = {},
            onToggleService = {}
        )
    }
}
