package com.detox.app.presentation.theme

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.delay

/**
 * Runs [block] inside a platform dialog whose background is blurred on
 * Android 12+ (API 31). On older versions it degrades to a normal dialog.
 * Used for the Liquid Glass style so popups look like frosted panels.
 */
@Composable
fun GlassDialog(
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val view = LocalView.current
            LaunchedEffect(Unit) {
                // The dialog window isn't attached synchronously; retry briefly.
                repeat(10) {
                    val window = (view.parent as? DialogWindowProvider)?.window
                    if (window != null) {
                        runCatching { window.setBackgroundBlurRadius(48) }
                        return@LaunchedEffect
                    }
                    delay(30)
                }
            }
        }
        content()
    }
}
