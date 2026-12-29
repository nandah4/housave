package neyustira.housave.core.designsystem.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Entry point to the Housave Light Mode theme (Monveo-inspired cool light gray with Deep Brown accent).
 * Dark Mode is intentionally deferred to v1.1 so v1.0 stays consistent.
 */
@Composable
fun HousaveTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = true
            insetsController.isAppearanceLightNavigationBars = true
        }
    }

    CompositionLocalProvider(
        LocalHousaveSemanticColors provides HousaveSemanticColors()
    ) {
        MaterialTheme(
            colorScheme = HousaveLightColorScheme,
            typography = HousaveTypography,
            shapes = HousaveShapes,
            content = content
        )
    }
}

object HousaveTheme {
    val semanticColors: HousaveSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalHousaveSemanticColors.current
}
