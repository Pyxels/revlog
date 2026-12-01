package de.revlog.app.ui.vehicle

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import de.revlog.app.RevlogApplication
import kotlinx.coroutines.flow.first

/**
 * Asks once for the notification permission, the first time a vehicle is shown (right after the first vehicle
 * was added). Never asks again on its own and blocks nothing; settings offer it later.
 */
@Composable
fun NotificationPermissionPrompt() {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        val preferences = (context.applicationContext as RevlogApplication).container.preferences
        if (preferences.notificationPermissionAsked.first()) return@LaunchedEffect
        preferences.setNotificationPermissionAsked()
        val granted =
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!granted) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
