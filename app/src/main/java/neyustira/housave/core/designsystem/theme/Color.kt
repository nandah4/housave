package neyustira.housave.core.designsystem.theme

import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Housave Light Mode color tokens (Monveo-inspired cool light gray with Deep Brown brand accent).
 */
object HousaveColors {
    // Brand and primary colors
    val Primary = Color(0xFF4E342E)
    val PrimaryDark = Color(0xFF3E2723)
    val PrimaryContainer = Color(0xFFF1F1F4)
    val OnPrimary = Color(0xFFFFFFFF)
    val OnPrimaryContainer = Color(0xFF3E2723)

    // Cool neutrals (canvas, paper surfaces, hairline borders, text)
    val Background = Color(0xFFF4F4F5)
    val Surface = Color(0xFFFFFFFF)
    val SurfaceVariant = Color(0xFFEAEAEF)
    val BorderSubtle = Color(0xFFE4E4E7)
    val TextPrimary = Color(0xFF18181B)
    val TextSecondary = Color(0xFF63636B)
    // Reserve TextMuted for decorative or disabled elements; its contrast on white is below 4.5:1.
    // Use TextSecondary for readable placeholders, captions, and timestamps.
    val TextMuted = Color(0xFF8E8E95)

    // Semantic indicators (dot / icon) and tinted containers
    val Success = Color(0xFF16A34A)
    val SuccessContainer = Color(0xFFDCFCE7)
    // Darkened text tones ensure WCAG AA (>= 4.5:1) against their light tinted containers.
    val OnSuccessContainer = Color(0xFF166534)

    val Warning = Color(0xFFD97706)
    val WarningContainer = Color(0xFFFEF3C7)
    val OnWarningContainer = Color(0xFF92400E)

    val Danger = Color(0xFFDC2626)
    val DangerContainer = Color(0xFFFEE2E2)
    val OnDangerContainer = Color(0xFF991B1B)

    val Info = Color(0xFF2563EB)
    val InfoContainer = Color(0xFFDBEAFE)
    val OnInfoContainer = Color(0xFF1E40AF)
}

@Immutable
data class HousaveSemanticColors(
    val success: Color = HousaveColors.Success,
    val successContainer: Color = HousaveColors.SuccessContainer,
    val onSuccessContainer: Color = HousaveColors.OnSuccessContainer,
    val warning: Color = HousaveColors.Warning,
    val warningContainer: Color = HousaveColors.WarningContainer,
    val onWarningContainer: Color = HousaveColors.OnWarningContainer,
    val danger: Color = HousaveColors.Danger,
    val dangerContainer: Color = HousaveColors.DangerContainer,
    val onDangerContainer: Color = HousaveColors.OnDangerContainer,
    val info: Color = HousaveColors.Info,
    val infoContainer: Color = HousaveColors.InfoContainer,
    val onInfoContainer: Color = HousaveColors.OnInfoContainer,
    val borderSubtle: Color = HousaveColors.BorderSubtle,
    val textMuted: Color = HousaveColors.TextMuted
)

val LocalHousaveSemanticColors = staticCompositionLocalOf { HousaveSemanticColors() }

val HousaveLightColorScheme = lightColorScheme(
    primary = HousaveColors.Primary,
    onPrimary = HousaveColors.OnPrimary,
    primaryContainer = HousaveColors.PrimaryContainer,
    onPrimaryContainer = HousaveColors.OnPrimaryContainer,
    secondary = HousaveColors.PrimaryDark,
    onSecondary = HousaveColors.OnPrimary,
    secondaryContainer = HousaveColors.SurfaceVariant,
    onSecondaryContainer = HousaveColors.TextPrimary,
    background = HousaveColors.Background,
    onBackground = HousaveColors.TextPrimary,
    surface = HousaveColors.Surface,
    onSurface = HousaveColors.TextPrimary,
    surfaceVariant = HousaveColors.SurfaceVariant,
    onSurfaceVariant = HousaveColors.TextSecondary,
    outline = HousaveColors.BorderSubtle,
    outlineVariant = HousaveColors.BorderSubtle,
    error = HousaveColors.Danger,
    onError = HousaveColors.OnPrimary,
    errorContainer = HousaveColors.DangerContainer,
    onErrorContainer = HousaveColors.OnDangerContainer
)
