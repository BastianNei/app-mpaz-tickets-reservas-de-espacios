package cl.escuelamarcelapaz.reservas.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = SchoolBlue,
    secondary = SchoolTeal,
    tertiary = SchoolGold,
    background = AppBackground,
    surface = Color.White,
    surfaceVariant = AppSurfaceVariant,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE5FF),
    secondaryContainer = Color(0xFFD9EFE8),
    onSecondaryContainer = Color(0xFF143D31),
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHighest = Color.White,
    onPrimaryContainer = Color(0xFF10275C),
    onBackground = AppInk,
    onSurface = AppInk
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF8DC9E0),
    secondary = Color(0xFFB0CEC4),
    tertiary = Color(0xFFF1C875),
    background = Color(0xFF111A20),
    surface = Color(0xFF1A252D),
    surfaceVariant = Color(0xFF35444D),
    onPrimary = Color(0xFF07384E),
    primaryContainer = Color(0xFF1C3A6E),
    onPrimaryContainer = Color(0xFFDCE5FF),
    secondaryContainer = Color(0xFF24483D),
    onSecondaryContainer = Color(0xFFD9EFE8),
    surfaceContainerLow = Color(0xFF1A252D),
    surfaceContainer = Color(0xFF1A252D),
    surfaceContainerHighest = Color(0xFF25333C),
    onBackground = Color(0xFFE2EAF0),
    onSurface = Color(0xFFE2EAF0)
)

@Composable
fun ReservaEspaciosColegioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        shapes = androidx.compose.material3.Shapes(extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(14.dp), medium = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)),
        content = content
    )
}
