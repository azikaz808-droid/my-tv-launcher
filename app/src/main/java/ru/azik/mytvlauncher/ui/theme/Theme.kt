package ru.azik.mytvlauncher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Палитра лаунчера. Одна палитра = одна тема: цвета карточек, текста,
 * Liquid Glass и акцентов. Виджеты и кнопки берут её из [LocalTvPalette].
 */
data class TvPalette(
    val id: String,
    val title: String,
    val isLight: Boolean,
    val scrimTop: Color,
    val scrimMid: Color,
    val scrimBottom: Color,
    val cardTop: Color,
    val cardBottom: Color,
    val cardBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val accentAlt: Color,
    val focus: Color,
    val glassTop: Color,
    val glassBottom: Color,
    val glassBorder: Color,
    val glassTint: Color,
    val up: Color = Color(0xFF2FD08C),
    val down: Color = Color(0xFFE2564B),
) {
    /** Цвета MaterialTheme, чтобы стандартные компоненты подхватывали тему. */
    fun scheme() = (if (isLight) lightColorScheme() else darkColorScheme()).copy(
        primary = accent,
        onPrimary = if (isLight) Color.White else Color(0xFF04101F),
        secondary = accentAlt,
        background = cardBottom,
        onBackground = textPrimary,
        surface = cardTop,
        onSurface = textPrimary,
        surfaceVariant = cardBottom,
        onSurfaceVariant = textSecondary,
    )
}

private val DarkBlue = TvPalette(
    id = "dark-blue",
    title = "Тёмно-синяя",
    isLight = false,
    scrimTop = Color(0xB8040A14),
    scrimMid = Color(0xC208101E),
    scrimBottom = Color(0xD9040A14),
    cardTop = Color(0xF2131821),
    cardBottom = Color(0xF20A0E14),
    cardBorder = Color(0x26FFFFFF),
    textPrimary = Color(0xFFF2F6FF),
    textSecondary = Color(0x99D7E1F5),
    accent = Color(0xFF7FB2FF),
    accentAlt = Color(0xFF2FD08C),
    focus = Color(0xFFFFFFFF),
    glassTop = Color(0x33FFFFFF),
    glassBottom = Color(0x0DFFFFFF),
    glassBorder = Color(0x2EFFFFFF),
    glassTint = Color(0x66070C14),
)

private val Oled = TvPalette(
    id = "oled",
    title = "Чёрная (OLED)",
    isLight = false,
    scrimTop = Color(0xD9000000),
    scrimMid = Color(0xEB000000),
    scrimBottom = Color(0xFF000000),
    cardTop = Color(0xFF000000),
    cardBottom = Color(0xFF000000),
    cardBorder = Color(0x33FFFFFF),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0x99AEB6C2),
    accent = Color(0xFF6FC3FF),
    accentAlt = Color(0xFF37E2A0),
    focus = Color(0xFFFFFFFF),
    glassTop = Color(0x1FFFFFFF),
    glassBottom = Color(0x08000000),
    glassBorder = Color(0x3DFFFFFF),
    glassTint = Color(0x80000000),
)

private val Light = TvPalette(
    id = "light",
    title = "Светлая",
    isLight = true,
    scrimTop = Color(0xCCFFFFFF),
    scrimMid = Color(0xE6F4F7FB),
    scrimBottom = Color(0xF7F2F5FA),
    cardTop = Color(0xF7FFFFFF),
    cardBottom = Color(0xF2E6ECF6),
    cardBorder = Color(0x331B2B48),
    textPrimary = Color(0xFF101722),
    textSecondary = Color(0xB339465A),
    accent = Color(0xFF2F6FD0),
    accentAlt = Color(0xFF159A6B),
    focus = Color(0xFF101722),
    glassTop = Color(0x99FFFFFF),
    glassBottom = Color(0x66EEF3FA),
    glassBorder = Color(0x4D0B1B3A),
    glassTint = Color(0x33FFFFFF),
    up = Color(0xFF159A6B),
    down = Color(0xFFC53A2F),
)

private val Neon = TvPalette(
    id = "neon",
    title = "Неон",
    isLight = false,
    scrimTop = Color(0xCC0A0218),
    scrimMid = Color(0xDD100528),
    scrimBottom = Color(0xF205010F),
    cardTop = Color(0xF2140A24),
    cardBottom = Color(0xF2090312),
    cardBorder = Color(0x59FF4FD8),
    textPrimary = Color(0xFFF7E9FF),
    textSecondary = Color(0x99C3A6E6),
    accent = Color(0xFFFF4FD8),
    accentAlt = Color(0xFF4FE8FF),
    focus = Color(0xFFFF4FD8),
    glassTop = Color(0x3DD46BFF),
    glassBottom = Color(0x11130124),
    glassBorder = Color(0x66FF4FD8),
    glassTint = Color(0x66140528),
)

private val Emerald = TvPalette(
    id = "emerald",
    title = "Изумруд",
    isLight = false,
    scrimTop = Color(0xCC04120E),
    scrimMid = Color(0xDD06201A),
    scrimBottom = Color(0xF2030E0B),
    cardTop = Color(0xF20A1F19),
    cardBottom = Color(0xF204100D),
    cardBorder = Color(0x3D2FD08C),
    textPrimary = Color(0xFFE9FFF6),
    textSecondary = Color(0x9986C7B3),
    accent = Color(0xFF2FD08C),
    accentAlt = Color(0xFFFFD166),
    focus = Color(0xFF7CFFC4),
    glassTop = Color(0x332FD08C),
    glassBottom = Color(0x0D2FD08C),
    glassBorder = Color(0x4D2FD08C),
    glassTint = Color(0x66031A14),
)

private val Graphite = TvPalette(
    id = "graphite",
    title = "Графит",
    isLight = false,
    scrimTop = Color(0xCC0C0E11),
    scrimMid = Color(0xDD14171B),
    scrimBottom = Color(0xF20A0C0F),
    cardTop = Color(0xF21A1D22),
    cardBottom = Color(0xF2101215),
    cardBorder = Color(0x33FFFFFF),
    textPrimary = Color(0xFFF1F4F8),
    textSecondary = Color(0x999AA3AE),
    accent = Color(0xFFA9BCD0),
    accentAlt = Color(0xFFFFB35C),
    focus = Color(0xFFE6EDF5),
    glassTop = Color(0x2EFFFFFF),
    glassBottom = Color(0x0AFFFFFF),
    glassBorder = Color(0x33FFFFFF),
    glassTint = Color(0x660A0C0F),
)

private val Beige = TvPalette(
    id = "beige",
    title = "Светло-бежевая",
    isLight = true,
    scrimTop = Color(0xE6F4ECD8),
    scrimMid = Color(0xF2EDE0C4),
    scrimBottom = Color(0xF7E3D2AE),
    cardTop = Color(0xFFF7EFDC),
    cardBottom = Color(0xFFEAD9B8),
    cardBorder = Color(0x402B1F0E),
    textPrimary = Color(0xFF2A2114),
    textSecondary = Color(0xB33A2E1C),
    accent = Color(0xFFB4761F),
    accentAlt = Color(0xFF8A5512),
    focus = Color(0xFF2A2114),
    glassTop = Color(0x99FFF6E4),
    glassBottom = Color(0x44FFF6E4),
    glassBorder = Color(0x552A2114),
    glassTint = Color(0x4DFFF6E4),
    up = Color(0xFF1E8E4E),
    down = Color(0xFFC0392B),
)

private val Crimson = TvPalette(
    id = "crimson",
    title = "Малиновая",
    isLight = false,
    scrimTop = Color(0xE6140510),
    scrimMid = Color(0xF0180712),
    scrimBottom = Color(0xF70C0309),
    cardTop = Color(0xF5260A19),
    cardBottom = Color(0xF5140510),
    cardBorder = Color(0x40FF6FA8),
    textPrimary = Color(0xFFFFF1F6),
    textSecondary = Color(0x99E0A8BF),
    accent = Color(0xFFFF4F8B),
    accentAlt = Color(0xFFFF9CC2),
    focus = Color(0xFFFFC2D8),
    glassTop = Color(0x3DFFFFFF),
    glassBottom = Color(0x0FFFFFFF),
    glassBorder = Color(0x40FF6FA8),
    glassTint = Color(0x6612060D),
    up = Color(0xFF3DDC84),
    down = Color(0xFFFF6B6B),
)

private val DarkBrown = TvPalette(
    id = "dark-brown",
    title = "Тёмно-коричневая",
    isLight = false,
    scrimTop = Color(0xE616100A),
    scrimMid = Color(0xF01D150D),
    scrimBottom = Color(0xF70E0906),
    cardTop = Color(0xF5261B11),
    cardBottom = Color(0xF5181108),
    cardBorder = Color(0x40E0C39A),
    textPrimary = Color(0xFFF6EDE2),
    textSecondary = Color(0x99C9B49A),
    accent = Color(0xFFD9A46A),
    accentAlt = Color(0xFF8FBF9F),
    focus = Color(0xFFFFE2BC),
    glassTop = Color(0x33FFF1DC),
    glassBottom = Color(0x0AFFF1DC),
    glassBorder = Color(0x40E0C39A),
    glassTint = Color(0x66140D07),
    up = Color(0xFF57B87A),
    down = Color(0xFFE0654F),
)

val TvThemes: List<TvPalette> =
    listOf(DarkBlue, Oled, Light, Beige, Crimson, DarkBrown, Neon, Emerald, Graphite)

val DefaultPalette: TvPalette = DarkBlue

fun paletteById(id: String?): TvPalette {
    // «black» — исторический/скриптовый алиас чёрной OLED-темы.
    val normalized = if (id == "black") Oled.id else id
    return TvThemes.firstOrNull { it.id == normalized } ?: DefaultPalette
}

val LocalTvPalette = staticCompositionLocalOf { DefaultPalette }

@Composable
fun MyTvLauncherTheme(palette: TvPalette = DefaultPalette, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTvPalette provides palette) {
        MaterialTheme(colorScheme = palette.scheme(), content = content)
    }
}
