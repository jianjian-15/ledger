package app.ledger.packages.ui.lib.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Calm, high-contrast ledger palette: warm paper, deep green, and restrained coral.
private val Primary = Color(0xFF285C49)
private val OnPrimary = Color(0xFFFFFFFF)
private val PrimaryContainer = Color(0xFFDCEDE4)
private val OnPrimaryContainer = Color(0xFF123B2E)

private val Secondary = Color(0xFFB85C38)
private val OnSecondary = Color(0xFFFFFFFF)
private val SecondaryContainer = Color(0xFFF6E2D9)
private val OnSecondaryContainer = Color(0xFF4C2417)

private val Tertiary = Color(0xFF54758B)
private val OnTertiary = Color(0xFFFFFFFF)
private val TertiaryContainer = Color(0xFFE0EAF0)
private val OnTertiaryContainer = Color(0xFF172F3D)

private val OnSurface = Color(0xFF1D302B)
private val OnSurfaceVariant = Color(0xFF657264)
private val SurfaceVariant = Color(0xFFECF0E5)
private val SurfaceColor = Color(0xFFFFFFFF)
private val Background = Color(0xFFF7F8F4)
private val OnBackground = Color(0xFF1D302B)

private val Error = Color(0xFFB7463A)
private val OnError = Color(0xFFFFFFFF)

// 亮色方案
private val LightColorScheme = lightColorScheme(
    primary = Primary,
    onPrimary = OnPrimary,
    primaryContainer = PrimaryContainer,
    onPrimaryContainer = OnPrimaryContainer,
    secondary = Secondary,
    onSecondary = OnSecondary,
    secondaryContainer = SecondaryContainer,
    onSecondaryContainer = OnSecondaryContainer,
    tertiary = Tertiary,
    onTertiary = OnTertiary,
    tertiaryContainer = TertiaryContainer,
    onTertiaryContainer = OnTertiaryContainer,
    surface = SurfaceColor,
    surfaceVariant = SurfaceVariant,
    background = Background,
    onBackground = OnBackground,
    onSurface = OnSurface,
    onSurfaceVariant = OnSurfaceVariant,
    error = Error,
    onError = OnError
)

// 暗黑模式颜色
private val darkPrimary = Color(0xFF9ED0B9)
private val darkOnPrimary = Color(0xFF173B2D)
private val darkPrimaryContainer = Color(0xFF244F3F)
private val darkOnPrimaryContainer = Color(0xFFDCEDE4)

private val darkSecondary = Color(0xFFFFB69B)
private val darkOnSecondary = Color(0xFF5B2819)
private val darkSecondaryContainer = Color(0xFF783D2B)
private val darkOnSecondaryContainer = Color(0xFFFFE1D5)

private val darkSurface = Color(0xFF151A17)
private val darkSurfaceVariant = Color(0xFF343B36)
private val darkOnSurface = Color(0xFFE6ECE7)
private val darkOnSurfaceVariant = Color(0xFFBBC6BE)
private val darkBackground = Color(0xFF101512)
private val darkOnBackground = Color(0xFFE6ECE7)

private val darkError = Color(0xFFFFB4A9)
private val darkOnError = Color(0xFF690005)

// 暗黑方案
private val DarkColorScheme = darkColorScheme(
    primary = darkPrimary,
    onPrimary = darkOnPrimary,
    primaryContainer = darkPrimaryContainer,
    onPrimaryContainer = darkOnPrimaryContainer,
    secondary = darkSecondary,
    onSecondary = darkOnSecondary,
    secondaryContainer = darkSecondaryContainer,
    onSecondaryContainer = darkOnSecondaryContainer,
    tertiary = Tertiary,
    onTertiary = OnTertiary,
    tertiaryContainer = TertiaryContainer,
    onTertiaryContainer = OnTertiaryContainer,
    surface = darkSurface,
    surfaceVariant = darkSurfaceVariant,
    background = darkBackground,
    onBackground = darkOnBackground,
    onSurface = darkOnSurface,
    onSurfaceVariant = darkOnSurfaceVariant,
    error = darkError,
    onError = darkOnError
)

@Composable
fun AutoBookingTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(
            headlineLarge = TextStyle(fontSize = 38.sp, lineHeight = 44.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp),
            headlineMedium = TextStyle(fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold),
            titleLarge = TextStyle(fontSize = 23.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold),
            titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold),
            bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 22.sp),
            bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp),
            labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 16.sp)
        ),
        shapes = Shapes(
            small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(18.dp),
            large = RoundedCornerShape(22.dp), extraLarge = RoundedCornerShape(28.dp)
        ),
        content = content
    )
}
