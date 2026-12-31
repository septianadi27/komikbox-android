package id.septianadi27.komikbox.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object AppColor {
    val accent = Color(0xFF5856D6)
    val accentDark = Color(0xFF7B7BF7)
    val background = Color(0xFFF7F7F5)
    val surface = Color(0xFFFFFFFF)
    val textPrimary = Color(0xFF1C1C1E)
    val textSecondary = Color(0xFF7A7A80)
    val backgroundDark = Color(0xFF0E0E10)
    val surfaceDark = Color(0xFF1C1C1F)
    val textPrimaryDark = Color(0xFFF2F2F2)
    val textSecondaryDark = Color(0xFF9A9AA0)
}

@Composable
fun komikAccent(): Color = if (isSystemInDarkTheme()) AppColor.accentDark else AppColor.accent

@Composable
fun KomikBoxTheme(themeMode: String, content: @Composable () -> Unit) {
    val dark = when (themeMode) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val scheme = if (dark) darkColorScheme(
        primary = AppColor.accentDark, onPrimary = Color.White,
        background = AppColor.backgroundDark, onBackground = AppColor.textPrimaryDark,
        surface = AppColor.surfaceDark, onSurface = AppColor.textPrimaryDark,
        surfaceVariant = Color(0xFF26262A), onSurfaceVariant = AppColor.textSecondaryDark,
        outline = Color(0xFF3A3A40)
    ) else lightColorScheme(
        primary = AppColor.accent, onPrimary = Color.White,
        background = AppColor.background, onBackground = AppColor.textPrimary,
        surface = AppColor.surface, onSurface = AppColor.textPrimary,
        surfaceVariant = Color(0xFFEFEFF1), onSurfaceVariant = AppColor.textSecondary,
        outline = Color(0xFFD9D9DE)
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun AppBackground() {
    val dark = isSystemInDarkTheme()
    val top = if (dark) Color(0xFF131316) else Color(0xFFFBFBFA)
    val bottom = if (dark) Color(0xFF0B0B0D) else Color(0xFFF1F1EE)
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(top, bottom),
                    start = Offset.Zero,
                    end = Offset.Infinite
                )
            )
    )
}
