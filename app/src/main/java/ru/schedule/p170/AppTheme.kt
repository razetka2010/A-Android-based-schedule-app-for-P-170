package ru.schedule.p170

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFF3568E8),
    onPrimary = Color.White,
    background = Color(0xFFF5F6FA),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFE9ECF4),
    onSurfaceVariant = Color(0xFF667085),
    outline = Color(0xFFC9CFDB),
    outlineVariant = Color(0xFFE1E5ED)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8BAAFF),
    onPrimary = Color.White,
    background = Color(0xFF10131A),
    onBackground = Color.White,
    surface = Color(0xFF191E28),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF252C39),
    onSurfaceVariant = Color(0xFFA3ADC0),
    outline = Color(0xFF485164),
    outlineVariant = Color(0xFF303847)
)

private val IosTypography = Typography().let { defaults ->
    defaults.copy(
        headlineLarge = defaults.headlineLarge.merge(
            TextStyle(fontSize = 34.sp, lineHeight = 41.sp, fontWeight = FontWeight.Bold)
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleTheme(dark: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalRippleConfiguration provides null) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = IosTypography,
            content = content
        )
    }
}
