package archive.portmarty.connect

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import archive.portmarty.connect.ui.composable.approot.AppRoot
import archive.portmarty.connect.ui.theme.GhvmrktAppTheme
import archive.portmarty.connect.ui.theme.Primary
import archive.portmarty.connect.ui.viewmodel.GhvmrktOverlayViewModel
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : ComponentActivity() {

    // One instance shared by the activity (push handling), the splash and the app root.
    private val ghvmrktOverlayViewModel: GhvmrktOverlayViewModel by viewModel()

    private val ghvmrktNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* result not needed */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Primary.toArgb(), Primary.toArgb())
        )
        ghvmrktRequestNotificationPermission()
        if (savedInstanceState == null) ghvmrktHandlePushIntent(intent)
        setContent {
            GhvmrktAppTheme {
                AppRoot(overlayViewModel = ghvmrktOverlayViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ghvmrktHandlePushIntent(intent)
    }

    // Link from a tapped push: our service puts it in data/KEY_LINK_URL; a system-shown (background)
    // notification delivers the FCM data keys as extras.
    private fun ghvmrktHandlePushIntent(intent: Intent?) {
        val url = intent?.dataString
            ?: intent?.getStringExtra("KEY_LINK_URL")
            ?: intent?.getStringExtra("target_url")
            ?: intent?.getStringExtra("linkUrl")
        if (!url.isNullOrEmpty()) ghvmrktOverlayViewModel.onPushUrl(url)
    }

    // Android 13+: POST_NOTIFICATIONS must be requested at runtime, otherwise notifications are not shown.
    private fun ghvmrktRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ghvmrktNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
