package com.example.pc.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.SpriteSheet3DCache
import com.example.ui.theme.ArcadeIndigo
import com.example.ui.theme.ArcadeIndigoDark
import com.example.ui.theme.BerryMom
import com.example.ui.theme.DeepCardSurface
import com.example.ui.theme.DeepSlateSurface
import com.example.ui.theme.EnergyHigh
import com.example.ui.theme.MangoGold
import com.example.ui.theme.OnDarkMuted
import com.example.ui.theme.OnDarkText
import com.example.ui.theme.SunsetCoral
import com.example.ui.theme.WifiCyan

/**
 * Authentic Carrera WiFi PC Edition theme powered by bundled Fredoka & Nunito TTF fonts
 * and the vibrant arcade color palette.
 */
object PcGameFonts {
    val Fredoka: FontFamily by lazy {
        val bytes = SpriteSheet3DCache.readFontBytes(R.font.fredoka)
        if (bytes != null) {
            FontFamily(
                Font(identity = "fredoka_regular", data = bytes, weight = FontWeight.Normal),
                Font(identity = "fredoka_medium", data = bytes, weight = FontWeight.Medium),
                Font(identity = "fredoka_semibold", data = bytes, weight = FontWeight.SemiBold),
                Font(identity = "fredoka_bold", data = bytes, weight = FontWeight.Bold),
                Font(identity = "fredoka_extrabold", data = bytes, weight = FontWeight.ExtraBold)
            )
        } else {
            FontFamily.SansSerif
        }
    }

    val Nunito: FontFamily by lazy {
        val bytes = SpriteSheet3DCache.readFontBytes(R.font.nunito)
        if (bytes != null) {
            FontFamily(
                Font(identity = "nunito_regular", data = bytes, weight = FontWeight.Normal),
                Font(identity = "nunito_medium", data = bytes, weight = FontWeight.Medium),
                Font(identity = "nunito_semibold", data = bytes, weight = FontWeight.SemiBold),
                Font(identity = "nunito_bold", data = bytes, weight = FontWeight.Bold),
                Font(identity = "nunito_extrabold", data = bytes, weight = FontWeight.ExtraBold)
            )
        } else {
            FontFamily.SansSerif
        }
    }
}

object PcThemeColors {
    val BgDeep = Color(0xFF090E1E)
    val PanelDark = Color(0xE8101830)
    val CardSurface = Color(0xEE172242)
    val CardSelected = Color(0xFF1F3263)
    val BorderSubtle = Color(0x448AB4F8)
    val Gold = MangoGold
    val Cyan = WifiCyan
    val Coral = SunsetCoral
    val Mint = EnergyHigh
    val Berry = BerryMom
    val TextPrimary = OnDarkText
    val TextSecondary = OnDarkMuted
}

private val PcColorScheme = darkColorScheme(
    primary = WifiCyan,
    onPrimary = Color(0xFF041A24),
    secondary = MangoGold,
    onSecondary = Color(0xFF1F1400),
    tertiary = SunsetCoral,
    background = DeepSlateSurface,
    onBackground = OnDarkText,
    surface = DeepCardSurface,
    onSurface = OnDarkText,
    surfaceVariant = ArcadeIndigoDark,
    onSurfaceVariant = OnDarkMuted
)

private val PcTypography: Typography by lazy {
    Typography(
        displayLarge = TextStyle(fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.ExtraBold, fontSize = 44.sp),
        displayMedium = TextStyle(fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 32.sp),
        headlineLarge = TextStyle(fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 26.sp),
        headlineMedium = TextStyle(fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 21.sp),
        titleLarge = TextStyle(fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 18.sp),
        titleMedium = TextStyle(fontFamily = PcGameFonts.Nunito, fontWeight = FontWeight.Bold, fontSize = 15.sp),
        bodyLarge = TextStyle(fontFamily = PcGameFonts.Nunito, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
        bodyMedium = TextStyle(fontFamily = PcGameFonts.Nunito, fontWeight = FontWeight.Normal, fontSize = 13.sp),
        labelLarge = TextStyle(fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 13.sp),
        labelMedium = TextStyle(fontFamily = PcGameFonts.Nunito, fontWeight = FontWeight.Bold, fontSize = 11.sp)
    )
}

@Composable
fun CarreraWiFiPcTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PcColorScheme,
        typography = PcTypography,
        content = content
    )
}

/**
 * Interactive Arcade PC button with crisp hover, keyboard-focused, selected, and disabled states.
 */
@Composable
fun PcArcadeButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    emoji: String? = null,
    accent: Color = WifiCyan,
    selected: Boolean = false,
    enabled: Boolean = true,
    isPrimaryHero: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val highlighted = (selected || hovered) && enabled

    val bgBrush = when {
        !enabled -> Brush.horizontalGradient(listOf(Color(0x881A2236), Color(0x88141B2D)))
        isPrimaryHero -> Brush.horizontalGradient(
            listOf(
                if (highlighted) Color(0xFF00F0A8) else EnergyHigh,
                if (highlighted) Color(0xFF33E8FF) else WifiCyan
            )
        )
        highlighted -> Brush.horizontalGradient(listOf(accent.copy(alpha = 0.38f), ArcadeIndigo.copy(alpha = 0.92f)))
        else -> Brush.horizontalGradient(listOf(Color(0xDE16213E), Color(0xDE111A33)))
    }
    val borderColor = when {
        !enabled -> Color(0x3364748B)
        isPrimaryHero -> if (highlighted) Color.White else Color(0xCCFFFFFF)
        highlighted -> accent
        else -> accent.copy(alpha = 0.35f)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(if (isPrimaryHero) 18.dp else 14.dp))
            .background(bgBrush)
            .border(
                width = if (highlighted || isPrimaryHero) 2.2.dp else 1.2.dp,
                color = borderColor,
                shape = RoundedCornerShape(if (isPrimaryHero) 18.dp else 14.dp)
            )
            .hoverable(interactionSource)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(
                horizontal = if (isPrimaryHero) 24.dp else 16.dp,
                vertical = if (isPrimaryHero) 15.dp else 11.dp
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!emoji.isNullOrBlank()) {
                Text(
                    text = emoji,
                    fontSize = if (isPrimaryHero) 22.sp else 17.sp
                )
            }
            Column {
                Text(
                    text = label,
                    fontFamily = PcGameFonts.Fredoka,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isPrimaryHero) 20.sp else 14.sp,
                    color = when {
                        !enabled -> Color(0x8894A3B8)
                        isPrimaryHero -> Color(0xFF05201A)
                        else -> Color.White
                    }
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontFamily = PcGameFonts.Nunito,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = if (isPrimaryHero) Color(0xCC05201A) else OnDarkMuted
                    )
                }
            }
        }
    }
}

/**
 * Top bar shared across secondary PC screens with Back button, screen title, coin balance, and keyboard hints.
 */
@Composable
fun PcScreenHeader(
    title: String,
    subtitle: String,
    coins: Int,
    accent: Color = WifiCyan,
    onBack: () -> Unit,
    trailingContent: @Composable () -> Unit = {}
) {
    Surface(
        color = Color(0xE60B1226),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PcArcadeButton(
                    label = "← Volver (ESC)",
                    onClick = onBack,
                    accent = accent
                )
                Column {
                    Text(
                        text = title,
                        fontFamily = PcGameFonts.Fredoka,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 22.sp,
                        color = Color.White
                    )
                    Text(
                        text = subtitle,
                        fontFamily = PcGameFonts.Nunito,
                        fontSize = 12.sp,
                        color = OnDarkMuted
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                trailingContent()
                Surface(
                    color = Color(0xFF1E293B),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.2.dp, MangoGold.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("🪙", fontSize = 15.sp)
                        Text(
                            text = "$coins",
                            fontFamily = PcGameFonts.Fredoka,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = MangoGold
                        )
                    }
                }
            }
        }
    }
}

/**
 * Renders an authentic original portrait or artwork loaded from PC classpath resources.
 */
@Composable
fun PcArtworkImage(
    drawableRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val bitmap = remember(drawableRes) { SpriteSheet3DCache.getOrLoadRawArtwork(drawableRes) }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(ArcadeIndigo),
            contentAlignment = Alignment.Center
        ) {
            Text(contentDescription.take(2).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun PcStatPill(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = Color(0xCC0D162C),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) {
            Text(label, fontFamily = PcGameFonts.Nunito, fontSize = 10.sp, color = accent, fontWeight = FontWeight.Bold)
            Text(value, fontFamily = PcGameFonts.Fredoka, fontSize = 15.sp, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun PcColorSwatchBadge(color: Color, size: Dp = 18.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
            .border(1.5.dp, Color.White.copy(alpha = 0.8f), CircleShape)
    )
}
