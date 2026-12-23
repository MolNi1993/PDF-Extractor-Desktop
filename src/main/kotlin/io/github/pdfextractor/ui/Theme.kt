package io.github.pdfextractor.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.LocalScrollbarStyle
import androidx.compose.foundation.defaultScrollbarStyle
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.pdfextractor.AppLanguage
import io.github.pdfextractor.DesktopIntegration
import io.github.pdfextractor.ThemeMode

// Farben der Android-App: Indigo und Türkis aus dem App-Symbol, Orange für „Exportieren und löschen“
private val Light = lightColorScheme(
    primary = Color(0xFF1A237E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE1FF),
    onPrimaryContainer = Color(0xFF0A0F4F),
    secondary = Color(0xFF00838F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFB2EBF2),
    onSecondaryContainer = Color(0xFF00363C),
    tertiary = Color(0xFFBF4400),
    onTertiary = Color.White,
    error = Color(0xFFBA1A1A),
    background = Color(0xFFF6F7FB),
    onBackground = Color(0xFF1A1C25),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1C25),
    surfaceVariant = Color(0xFFE6E8F2),
    onSurfaceVariant = Color(0xFF464A5A),
    outline = Color(0xFF767A8C),
    outlineVariant = Color(0xFFC8CBD9),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF0F1F8),
    surfaceContainerHigh = Color(0xFFF3F4FA),
    surfaceContainerHighest = Color(0xFFE6E8F2)
)

private val Dark = darkColorScheme(
    primary = Color(0xFFB8C3FF),
    onPrimary = Color(0xFF0A0F4F),
    primaryContainer = Color(0xFF2C3794),
    onPrimaryContainer = Color(0xFFDDE1FF),
    secondary = Color(0xFF4DD0E1),
    onSecondary = Color(0xFF00363C),
    secondaryContainer = Color(0xFF004F58),
    onSecondaryContainer = Color(0xFFB2EBF2),
    tertiary = Color(0xFFFFB74D),
    onTertiary = Color(0xFF3E2200),
    error = Color(0xFFFFB4AB),
    background = Color(0xFF11131A),
    onBackground = Color(0xFFE2E3EC),
    surface = Color(0xFF1A1C25),
    onSurface = Color(0xFFE2E3EC),
    surfaceVariant = Color(0xFF2A2D3A),
    onSurfaceVariant = Color(0xFFC2C5D3),
    outline = Color(0xFF8C90A1),
    outlineVariant = Color(0xFF43475A),
    surfaceContainerLowest = Color(0xFF0C0E14),
    surfaceContainerLow = Color(0xFF1A1C25),
    surfaceContainer = Color(0xFF1E212B),
    surfaceContainerHigh = Color(0xFF252834),
    surfaceContainerHighest = Color(0xFF2F3340)
)

/** Linux meldet das Farbschema nicht über Compose; einmal beim Start abgefragt. */
private val linuxDark: Boolean? by lazy { DesktopIntegration.linuxPrefersDark() }

@Composable
fun isDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
    ThemeMode.SYSTEM -> linuxDark ?: isSystemInDarkTheme()
}

/** Farben, Leserichtung und Schriftwahl passend zur Sprache (z. B. chinesische statt japanischer Zeichenformen). */
@Composable
fun AppTheme(dark: Boolean, content: @Composable () -> Unit) {
    val scheme = if (dark) Dark else Light
    val lang = AppLanguage.code
    val typography = remember(lang) { Typography().withLocale(LocaleList(AppLanguage.localeOf(lang).toLanguageTag())) }
    MaterialTheme(colorScheme = scheme, typography = typography) {
        CompositionLocalProvider(
            LocalLayoutDirection provides if (AppLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            // Mausbedienung: etwas dichter als auf dem Telefon
            LocalMinimumInteractiveComponentSize provides 32.dp,
            LocalScrollbarStyle provides defaultScrollbarStyle().copy(
                unhoverColor = scheme.onSurface.copy(alpha = 0.18f), hoverColor = scheme.onSurface.copy(alpha = 0.45f)
            ),
            content = content
        )
    }
}

private fun Typography.withLocale(l: LocaleList): Typography {
    fun TextStyle.x() = copy(localeList = l)
    return copy(
        displayLarge.x(), displayMedium.x(), displaySmall.x(), headlineLarge.x(), headlineMedium.x(), headlineSmall.x(),
        titleLarge.x(), titleMedium.x(), titleSmall.x(), bodyLarge.x(), bodyMedium.x(), bodySmall.x(),
        labelLarge.x(), labelMedium.x(), labelSmall.x()
    )
}
