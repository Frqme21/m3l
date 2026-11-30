package frqme.isa.m3l

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

internal data class HomeRoleUiState(
    val isDefault: Boolean,
    val showPrompt: Boolean,
    val requestDefault: () -> Unit,
    val dismissPrompt: () -> Unit,
)

@Composable
internal fun rememberHomeRoleUiState(): HomeRoleUiState {
    val context = LocalContext.current
    var isDefault by remember { mutableStateOf(isDefaultHomeApp(context)) }
    var dismissed by remember { mutableStateOf(false) }

    val roleRequest = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        isDefault = isDefaultHomeApp(context)
        if (isDefault) dismissed = false
    }

    // The role can also be changed from system settings, so re-check on resume.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isDefault = isDefaultHomeApp(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    return HomeRoleUiState(
        isDefault = isDefault,
        showPrompt = !isDefault && !dismissed,
        requestDefault = {
            val roleManager = context.getSystemService(RoleManager::class.java)
            val request = roleManager?.createRequestRoleIntent(RoleManager.ROLE_HOME)
            if (request != null) {
                runCatching { roleRequest.launch(request) }
                    .onFailure { context.startActivity(homeSettingsIntent()) }
            } else {
                context.startActivity(homeSettingsIntent())
            }
        },
        dismissPrompt = { dismissed = true },
    )
}

internal fun isDefaultHomeApp(context: Context): Boolean {
    val roleManager = context.getSystemService(RoleManager::class.java)
    if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
        return roleManager.isRoleHeld(RoleManager.ROLE_HOME)
    }
    val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val resolved = context.packageManager.resolveActivity(
        homeIntent,
        PackageManager.MATCH_DEFAULT_ONLY,
    )
    return resolved?.activityInfo?.packageName == context.packageName
}

private fun homeSettingsIntent(): Intent =
    Intent(Settings.ACTION_HOME_SETTINGS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

@Composable
internal fun DefaultLauncherPrompt(
    theme: WallpaperTheme,
    onRequest: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.widthIn(max = 460.dp),
        shape = RoundedCornerShape(24.dp),
        color = theme.containerColor,
        shadowElevation = 10.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Make M3L your home app",
                    style = MaterialTheme.typography.titleSmall,
                    color = theme.inkColor,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Get the full launcher experience.",
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.inkColor.copy(alpha = 0.7f),
                )
            }
            TextButton(onClick = onRequest) {
                Text("Set default", color = theme.accentColor)
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Dismiss",
                    tint = theme.inkColor.copy(alpha = 0.6f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
