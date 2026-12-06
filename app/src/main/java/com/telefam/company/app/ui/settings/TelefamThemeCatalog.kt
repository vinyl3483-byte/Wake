package com.telefam.company.app.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telefam.company.app.R
import com.telefam.company.app.ui.theme.InterFamily
import com.telefam.company.app.ui.theme.PlusJakartaSansFamily
import com.telefam.company.app.ui.theme.TelefamCrimson
import com.telefam.company.app.ui.theme.TelefamWhite
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class ThemeCategory {
    ALL,
    LANDSCAPES,
    WILDLIFE,
    ARCHITECTURE,
    CLASSIC
}

data class TelefamThemePreset(
    val id: String,
    val title: String,
    val category: ThemeCategory,
    val skyTop: Color,
    val skyBottom: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val surfaceTint: Color
)

enum class BubbleDecorationType {
    SILK_SHEEN,
    AURORA_WAVE,
    FROSTED_GLASS,
    CORAL_HORIZON,
    AMETHYST_DIAMOND,
    GOLD_FILIGREE,
    SAKURA_PETALS,
    CYBER_SCAN,
    DESERT_STITCH,
    ARCTIC_DOTS
}

data class TelefamBubblePreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val outgoingStart: Color,
    val outgoingEnd: Color,
    val outgoingText: Color,
    val incomingLightBg: Color,
    val incomingDarkBg: Color,
    val borderColor: Color,
    val decoration: BubbleDecorationType
)

val TelefamThemePresets: List<TelefamThemePreset> = listOf(
    TelefamThemePreset(
        id = "classic_telefam",
        title = "Telefam Classic",
        category = ThemeCategory.CLASSIC,
        skyTop = Color(0xFFFFF5F6),
        skyBottom = Color(0xFFFEE4E7),
        primaryAccent = Color(0xFFD60000),
        secondaryAccent = Color(0xFFE63946),
        surfaceTint = Color(0xFF280B0E)
    ),
    // Landscapes (matching uploaded Landscapes grid)
    TelefamThemePreset(
        id = "dolomite_peaks",
        title = "Dolomite Peaks",
        category = ThemeCategory.LANDSCAPES,
        skyTop = Color(0xFF9ACCE8),
        skyBottom = Color(0xFFE2F1F8),
        primaryAccent = Color(0xFF3E5641),
        secondaryAccent = Color(0xFF938A7E),
        surfaceTint = Color(0xFF19242E)
    ),
    TelefamThemePreset(
        id = "glacier_horizon",
        title = "Glacier Horizon",
        category = ThemeCategory.LANDSCAPES,
        skyTop = Color(0xFFECE5CD),
        skyBottom = Color(0xFFDDE8EE),
        primaryAccent = Color(0xFF5D768A),
        secondaryAccent = Color(0xFF8C7B63),
        surfaceTint = Color(0xFF1B242D)
    ),
    TelefamThemePreset(
        id = "autumn_valley",
        title = "Autumn Valley",
        category = ThemeCategory.LANDSCAPES,
        skyTop = Color(0xFF0A669C),
        skyBottom = Color(0xFF7EC2DF),
        primaryAccent = Color(0xFFE39E18),
        secondaryAccent = Color(0xFF1E3750),
        surfaceTint = Color(0xFF132234)
    ),
    TelefamThemePreset(
        id = "basalt_canyon",
        title = "Basalt Gorge",
        category = ThemeCategory.LANDSCAPES,
        skyTop = Color(0xFF7D90A1),
        skyBottom = Color(0xFFB3C3CD),
        primaryAccent = Color(0xFF008F86),
        secondaryAccent = Color(0xFF7B3D26),
        surfaceTint = Color(0xFF122629)
    ),
    TelefamThemePreset(
        id = "antelope_sunbeam",
        title = "Canyon Sunbeam",
        category = ThemeCategory.LANDSCAPES,
        skyTop = Color(0xFF6B1E0D),
        skyBottom = Color(0xFFD8682C),
        primaryAccent = Color(0xFFFCD89E),
        secondaryAccent = Color(0xFFA73B18),
        surfaceTint = Color(0xFF281109)
    ),
    TelefamThemePreset(
        id = "redwood_canopy",
        title = "Redwood Canopy",
        category = ThemeCategory.LANDSCAPES,
        skyTop = Color(0xFF263B1F),
        skyBottom = Color(0xFF99AE6D),
        primaryAccent = Color(0xFF5E7E2E),
        secondaryAccent = Color(0xFF3E2618),
        surfaceTint = Color(0xFF141E11)
    ),
    TelefamThemePreset(
        id = "pacific_cliffs",
        title = "Pacific Cliffs",
        category = ThemeCategory.LANDSCAPES,
        skyTop = Color(0xFF1F4E6C),
        skyBottom = Color(0xFF709EB2),
        primaryAccent = Color(0xFFC5652F),
        secondaryAccent = Color(0xFFE5EFF4),
        surfaceTint = Color(0xFF152531)
    ),
    TelefamThemePreset(
        id = "emerald_island",
        title = "Emerald Lake",
        category = ThemeCategory.LANDSCAPES,
        skyTop = Color(0xFF025E7A),
        skyBottom = Color(0xFF0087A3),
        primaryAccent = Color(0xFF427E3B),
        secondaryAccent = Color(0xFF6BB545),
        surfaceTint = Color(0xFF0D252E)
    ),
    TelefamThemePreset(
        id = "meadow_grove",
        title = "Meadow Grove",
        category = ThemeCategory.LANDSCAPES,
        skyTop = Color(0xFFC8DBE6),
        skyBottom = Color(0xFFECEFF1),
        primaryAccent = Color(0xFF466927),
        secondaryAccent = Color(0xFF839B43),
        surfaceTint = Color(0xFF1D281D)
    ),
    TelefamThemePreset(
        id = "twilight_boat",
        title = "Twilight Boat",
        category = ThemeCategory.LANDSCAPES,
        skyTop = Color(0xFF819AB5),
        skyBottom = Color(0xFFF3D9BD),
        primaryAccent = Color(0xFF22303D),
        secondaryAccent = Color(0xFF5A728A),
        surfaceTint = Color(0xFF18202B)
    ),
    TelefamThemePreset(
        id = "misty_tundra",
        title = "Misty Tundra",
        category = ThemeCategory.LANDSCAPES,
        skyTop = Color(0xFFC7BFC2),
        skyBottom = Color(0xFFE8DFE0),
        primaryAccent = Color(0xFF66534C),
        secondaryAccent = Color(0xFF938889),
        surfaceTint = Color(0xFF221D20)
    ),
    // Wildlife (matching uploaded Wildlife grid)
    TelefamThemePreset(
        id = "golden_macaque",
        title = "Golden Sunset",
        category = ThemeCategory.WILDLIFE,
        skyTop = Color(0xFFF4B662),
        skyBottom = Color(0xFF9CA5AF),
        primaryAccent = Color(0xFF8E633A),
        secondaryAccent = Color(0xFFFBD89C),
        surfaceTint = Color(0xFF2A2118)
    ),
    TelefamThemePreset(
        id = "alpine_meadow_horse",
        title = "Alpine Meadow",
        category = ThemeCategory.WILDLIFE,
        skyTop = Color(0xFFB3E6E8),
        skyBottom = Color(0xFFE8F7F2),
        primaryAccent = Color(0xFF8B562E),
        secondaryAccent = Color(0xFF6D6A43),
        surfaceTint = Color(0xFF1F2722)
    ),
    TelefamThemePreset(
        id = "soaring_eagle",
        title = "Pine Ridge",
        category = ThemeCategory.WILDLIFE,
        skyTop = Color(0xFF7B939D),
        skyBottom = Color(0xFF43604B),
        primaryAccent = Color(0xFF2B4631),
        secondaryAccent = Color(0xFF3E2D25),
        surfaceTint = Color(0xFF17221B)
    ),
    TelefamThemePreset(
        id = "emerald_duck_pond",
        title = "Teal Ripples",
        category = ThemeCategory.WILDLIFE,
        skyTop = Color(0xFF005C63),
        skyBottom = Color(0xFF003B42),
        primaryAccent = Color(0xFFFDFEFE),
        secondaryAccent = Color(0xFF089199),
        surfaceTint = Color(0xFF092327)
    ),
    TelefamThemePreset(
        id = "barbet_bark",
        title = "Forest Plumage",
        category = ThemeCategory.WILDLIFE,
        skyTop = Color(0xFF746B58),
        skyBottom = Color(0xFF4C4334),
        primaryAccent = Color(0xFF29A97D),
        secondaryAccent = Color(0xFFD65A31),
        surfaceTint = Color(0xFF1E1C17)
    ),
    TelefamThemePreset(
        id = "golden_sparrow",
        title = "Moss Perch",
        category = ThemeCategory.WILDLIFE,
        skyTop = Color(0xFF7EA202),
        skyBottom = Color(0xFF476303),
        primaryAccent = Color(0xFF9C8466),
        secondaryAccent = Color(0xFFDFC163),
        surfaceTint = Color(0xFF1E2610)
    ),
    TelefamThemePreset(
        id = "flamingo_lagoon",
        title = "Flamingo Bloom",
        category = ThemeCategory.WILDLIFE,
        skyTop = Color(0xFF2D3C2E),
        skyBottom = Color(0xFF161D17),
        primaryAccent = Color(0xFFFA989C),
        secondaryAccent = Color(0xFF4BA64F),
        surfaceTint = Color(0xFF26171A)
    ),
    TelefamThemePreset(
        id = "azure_honeybee",
        title = "Azure Blossom",
        category = ThemeCategory.WILDLIFE,
        skyTop = Color(0xFF799C18),
        skyBottom = Color(0xFF49640E),
        primaryAccent = Color(0xFF2E6BF5),
        secondaryAccent = Color(0xFFF6C23E),
        surfaceTint = Color(0xFF18242D)
    ),
    // Architecture (matching uploaded Architecture grid)
    TelefamThemePreset(
        id = "golden_spiral",
        title = "Golden Spiral",
        category = ThemeCategory.ARCHITECTURE,
        skyTop = Color(0xFF5D2D0F),
        skyBottom = Color(0xFFC58034),
        primaryAccent = Color(0xFFFCE4B8),
        secondaryAccent = Color(0xFF9B5A1C),
        surfaceTint = Color(0xFF26160A)
    ),
    TelefamThemePreset(
        id = "sunlit_monolith",
        title = "Sunlit Monolith",
        category = ThemeCategory.ARCHITECTURE,
        skyTop = Color(0xFFDFEFFF),
        skyBottom = Color(0xFFE7DFC7),
        primaryAccent = Color(0xFF73675D),
        secondaryAccent = Color(0xFFC5BA9F),
        surfaceTint = Color(0xFF24211D)
    ),
    TelefamThemePreset(
        id = "brutalist_rotunda",
        title = "Rotunda Vault",
        category = ThemeCategory.ARCHITECTURE,
        skyTop = Color(0xFF6A6657),
        skyBottom = Color(0xFFCEC7B4),
        primaryAccent = Color(0xFF444238),
        secondaryAccent = Color(0xFFAFA792),
        surfaceTint = Color(0xFF1F1E1A)
    ),
    TelefamThemePreset(
        id = "glass_atrium",
        title = "Steel Atrium",
        category = ThemeCategory.ARCHITECTURE,
        skyTop = Color(0xFF4C555B),
        skyBottom = Color(0xFFB4BCC2),
        primaryAccent = Color(0xFF2C343A),
        secondaryAccent = Color(0xFF83929B),
        surfaceTint = Color(0xFF1A1F23)
    ),
    TelefamThemePreset(
        id = "serpentine_stone",
        title = "Serpentine Stone",
        category = ThemeCategory.ARCHITECTURE,
        skyTop = Color(0xFF687985),
        skyBottom = Color(0xFFBAC4CB),
        primaryAccent = Color(0xFF46535C),
        secondaryAccent = Color(0xFF8E9CA5),
        surfaceTint = Color(0xFF1B2125)
    ),
    TelefamThemePreset(
        id = "sculpted_stairwell",
        title = "Warm Stairwell",
        category = ThemeCategory.ARCHITECTURE,
        skyTop = Color(0xFFDFD8CD),
        skyBottom = Color(0xFFC4B6A4),
        primaryAccent = Color(0xFF9E5118),
        secondaryAccent = Color(0xFFF46D38),
        surfaceTint = Color(0xFF251D17)
    ),
    TelefamThemePreset(
        id = "diamond_facade",
        title = "Diamond Lattice",
        category = ThemeCategory.ARCHITECTURE,
        skyTop = Color(0xFF16212C),
        skyBottom = Color(0xFFD6B985),
        primaryAccent = Color(0xFF9F814D),
        secondaryAccent = Color(0xFF293746),
        surfaceTint = Color(0xFF141B22)
    ),
    TelefamThemePreset(
        id = "amber_colonnade",
        title = "Amber Arches",
        category = ThemeCategory.ARCHITECTURE,
        skyTop = Color(0xFF3E94D1),
        skyBottom = Color(0xFF87C4EB),
        primaryAccent = Color(0xFFC89B54),
        secondaryAccent = Color(0xFF241A10),
        surfaceTint = Color(0xFF1B222A)
    ),
    TelefamThemePreset(
        id = "sky_lattice",
        title = "Sky Dome",
        category = ThemeCategory.ARCHITECTURE,
        skyTop = Color(0xFF91BDDF),
        skyBottom = Color(0xFFE7F2FA),
        primaryAccent = Color(0xFF39444D),
        secondaryAccent = Color(0xFF6E7C87),
        surfaceTint = Color(0xFF192229)
    )
)

fun findThemePreset(id: String): TelefamThemePreset =
    TelefamThemePresets.firstOrNull { it.id == id } ?: TelefamThemePresets.first()

val TelefamBubblePresets: List<TelefamBubblePreset> = listOf(
    TelefamBubblePreset(
        id = "crimson_classic",
        name = "Crimson Silk",
        subtitle = "Glossy diagonal ribbon",
        outgoingStart = Color(0xFFDF0016),
        outgoingEnd = Color(0xFFB30010),
        outgoingText = Color.White,
        incomingLightBg = Color(0xFFFFFFFF),
        incomingDarkBg = Color(0xFF261E21),
        borderColor = Color(0xFFFF8A93),
        decoration = BubbleDecorationType.SILK_SHEEN
    ),
    TelefamBubblePreset(
        id = "emerald_aurora",
        name = "Emerald Aurora",
        subtitle = "Shimmering wave arcs",
        outgoingStart = Color(0xFF009B5A),
        outgoingEnd = Color(0xFF006D40),
        outgoingText = Color.White,
        incomingLightBg = Color(0xFFF2FBF7),
        incomingDarkBg = Color(0xFF172821),
        borderColor = Color(0xFF69F0AE),
        decoration = BubbleDecorationType.AURORA_WAVE
    ),
    TelefamBubblePreset(
        id = "ocean_glass",
        name = "Ocean Glass",
        subtitle = "Frosted prism sheen",
        outgoingStart = Color(0xFF0284C7),
        outgoingEnd = Color(0xFF035E93),
        outgoingText = Color.White,
        incomingLightBg = Color(0xFFF0F9FF),
        incomingDarkBg = Color(0xFF162533),
        borderColor = Color(0xFF7DD3FC),
        decoration = BubbleDecorationType.FROSTED_GLASS
    ),
    TelefamBubblePreset(
        id = "sunset_coral",
        name = "Sunset Coral",
        subtitle = "Warm horizon rays",
        outgoingStart = Color(0xFFF95738),
        outgoingEnd = Color(0xFFD9381E),
        outgoingText = Color.White,
        incomingLightBg = Color(0xFFFFF6F3),
        incomingDarkBg = Color(0xFF2B1C19),
        borderColor = Color(0xFFFDBA74),
        decoration = BubbleDecorationType.CORAL_HORIZON
    ),
    TelefamBubblePreset(
        id = "royal_amethyst",
        name = "Royal Amethyst",
        subtitle = "Faceted crystal lines",
        outgoingStart = Color(0xFF7E22CE),
        outgoingEnd = Color(0xFF581C87),
        outgoingText = Color.White,
        incomingLightBg = Color(0xFFFAF5FF),
        incomingDarkBg = Color(0xFF23192D),
        borderColor = Color(0xFFD8B4FE),
        decoration = BubbleDecorationType.AMETHYST_DIAMOND
    ),
    TelefamBubblePreset(
        id = "midnight_gold",
        name = "Midnight Gold",
        subtitle = "Gilded corner filigree",
        outgoingStart = Color(0xFF1E222D),
        outgoingEnd = Color(0xFF101319),
        outgoingText = Color(0xFFFDE68A),
        incomingLightBg = Color(0xFFFCFBF7),
        incomingDarkBg = Color(0xFF24211A),
        borderColor = Color(0xFFF59E0B),
        decoration = BubbleDecorationType.GOLD_FILIGREE
    ),
    TelefamBubblePreset(
        id = "sakura_blush",
        name = "Sakura Blush",
        subtitle = "Soft blossom petals",
        outgoingStart = Color(0xFFE11D74),
        outgoingEnd = Color(0xFFBE185D),
        outgoingText = Color.White,
        incomingLightBg = Color(0xFFFFF1F6),
        incomingDarkBg = Color(0xFF2D1924),
        borderColor = Color(0xFFF9A8D4),
        decoration = BubbleDecorationType.SAKURA_PETALS
    ),
    TelefamBubblePreset(
        id = "cyber_mint",
        name = "Cyber Mint",
        subtitle = "Precision circuit trace",
        outgoingStart = Color(0xFF0D9488),
        outgoingEnd = Color(0xFF115E59),
        outgoingText = Color(0xFFE6FFFA),
        incomingLightBg = Color(0xFFF0FDFA),
        incomingDarkBg = Color(0xFF142624),
        borderColor = Color(0xFF2DD4BF),
        decoration = BubbleDecorationType.CYBER_SCAN
    ),
    TelefamBubblePreset(
        id = "desert_terracotta",
        name = "Desert Clay",
        subtitle = "Woven canyon stitch",
        outgoingStart = Color(0xFFC2592B),
        outgoingEnd = Color(0xFF9A3E1A),
        outgoingText = Color(0xFFFFF7ED),
        incomingLightBg = Color(0xFFFFF8F3),
        incomingDarkBg = Color(0xFF2A1D17),
        borderColor = Color(0xFFFDBA74),
        decoration = BubbleDecorationType.DESERT_STITCH
    ),
    TelefamBubblePreset(
        id = "arctic_pearl",
        name = "Arctic Pearl",
        subtitle = "Ice-prism sparkle",
        outgoingStart = Color(0xFF334155),
        outgoingEnd = Color(0xFF1E293B),
        outgoingText = Color(0xFFF8FAFC),
        incomingLightBg = Color(0xFFF8FAFC),
        incomingDarkBg = Color(0xFF1F2733),
        borderColor = Color(0xFF94A3B8),
        decoration = BubbleDecorationType.ARCTIC_DOTS
    )
)

fun findBubblePreset(id: String): TelefamBubblePreset =
    TelefamBubblePresets.firstOrNull { it.id == id } ?: TelefamBubblePresets.first()

@Composable
fun TelefamWavyCrimsonHeader(
    title: String,
    isWatch: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backTestTag: String = "settings_back_button",
    rightContent: (@Composable () -> Unit)? = null
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isWatch) 72.dp else 104.dp)
        ) {
            val w = size.width
            val h = size.height

            val baseWave = Path().apply {
                moveTo(0f, 0f)
                lineTo(w, 0f)
                lineTo(w, h * 0.84f)
                cubicTo(
                    w * 0.72f, h * 1.04f,
                    w * 0.30f, h * 0.72f,
                    0f, h * 0.90f
                )
                close()
            }
            drawPath(
                path = baseWave,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFD6000A), Color(0xFFEB1019)),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
            )

            // Decorative deeper crimson ribbon swirls matching screenshot
            val ribbon = Path().apply {
                moveTo(0f, h * 0.42f)
                cubicTo(
                    w * 0.25f, h * 0.16f,
                    w * 0.56f, h * 0.92f,
                    w, h * 0.52f
                )
                lineTo(w, h * 0.84f)
                cubicTo(
                    w * 0.72f, h * 1.04f,
                    w * 0.30f, h * 0.72f,
                    0f, h * 0.90f
                )
                close()
            }
            drawPath(
                path = ribbon,
                color = Color(0xFFB20009).copy(alpha = 0.42f)
            )

            val upperGlow = Path().apply {
                moveTo(w * 0.35f, 0f)
                lineTo(w, 0f)
                lineTo(w, h * 0.45f)
                cubicTo(
                    w * 0.78f, h * 0.28f,
                    w * 0.54f, h * 0.46f,
                    w * 0.35f, 0f
                )
                close()
            }
            drawPath(
                path = upperGlow,
                color = Color(0xFFFF4D55).copy(alpha = 0.24f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(
                    horizontal = if (isWatch) 8.dp else 16.dp,
                    vertical = if (isWatch) 6.dp else 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF7D0006).copy(alpha = 0.78f))
                    .testTag(backTestTag)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = TelefamWhite,
                    modifier = Modifier.size(28.dp)
                )
            }

            Text(
                text = title,
                style = TextStyle(
                    fontFamily = PlusJakartaSansFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isWatch) 16.sp else 22.sp,
                    color = TelefamWhite
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            if (rightContent != null) {
                rightContent()
            } else {
                Spacer(modifier = Modifier.size(48.dp))
            }
        }
    }
}

@Composable
fun TelefamThemeWallpaperCanvas(
    presetId: String,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val preset = findThemePreset(presetId)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(preset.skyTop, preset.skyBottom)
            )
        )

        when (preset.category) {
            ThemeCategory.CLASSIC -> drawClassicThemeArt(preset, w, h)
            ThemeCategory.LANDSCAPES -> drawLandscapeThemeArt(preset, w, h)
            ThemeCategory.WILDLIFE -> drawWildlifeThemeArt(preset, w, h)
            ThemeCategory.ARCHITECTURE -> drawArchitectureThemeArt(preset, w, h)
            ThemeCategory.ALL -> drawClassicThemeArt(preset, w, h)
        }

        if (isDark) {
            drawRect(color = Color.Black.copy(alpha = 0.24f))
        }
    }
}

private fun DrawScope.drawClassicThemeArt(preset: TelefamThemePreset, w: Float, h: Float) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(preset.primaryAccent.copy(alpha = 0.14f), Color.Transparent),
            center = Offset(w * 0.85f, h * 0.18f),
            radius = w * 0.6f
        ),
        center = Offset(w * 0.85f, h * 0.18f),
        radius = w * 0.6f
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(preset.secondaryAccent.copy(alpha = 0.12f), Color.Transparent),
            center = Offset(w * 0.15f, h * 0.82f),
            radius = w * 0.55f
        ),
        center = Offset(w * 0.15f, h * 0.82f),
        radius = w * 0.55f
    )
    val wave = Path().apply {
        moveTo(0f, h * 0.68f)
        cubicTo(w * 0.35f, h * 0.56f, w * 0.7f, h * 0.78f, w, h * 0.64f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(wave, color = preset.primaryAccent.copy(alpha = 0.08f))
}

private fun DrawScope.drawLandscapeThemeArt(preset: TelefamThemePreset, w: Float, h: Float) {
    when (preset.id) {
        "antelope_sunbeam" -> {
            val ray = Path().apply {
                moveTo(w * 0.48f, h * 0.06f)
                lineTo(w * 0.60f, h * 0.78f)
                lineTo(w * 0.38f, h * 0.78f)
                close()
            }
            drawPath(
                ray,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.85f), preset.primaryAccent.copy(alpha = 0.92f))
                )
            )
            val leftWall = Path().apply {
                moveTo(0f, 0f)
                lineTo(w * 0.45f, 0f)
                cubicTo(w * 0.28f, h * 0.35f, w * 0.48f, h * 0.62f, w * 0.34f, h)
                lineTo(0f, h)
                close()
            }
            drawPath(leftWall, color = preset.secondaryAccent.copy(alpha = 0.85f))
            val rightWall = Path().apply {
                moveTo(w, 0f)
                lineTo(w * 0.64f, 0f)
                cubicTo(w * 0.78f, h * 0.36f, w * 0.58f, h * 0.68f, w * 0.72f, h)
                lineTo(w, h)
                close()
            }
            drawPath(rightWall, color = Color(0xFF7D270E).copy(alpha = 0.85f))
        }
        "basalt_canyon", "emerald_island", "twilight_boat" -> {
            // Distant peaks + serene reflecting water
            val peakPath = Path().apply {
                moveTo(0f, h * 0.52f)
                lineTo(w * 0.25f, h * 0.30f)
                lineTo(w * 0.52f, h * 0.42f)
                lineTo(w * 0.78f, h * 0.26f)
                lineTo(w, h * 0.46f)
                lineTo(w, h * 0.55f)
                lineTo(0f, h * 0.55f)
                close()
            }
            drawPath(peakPath, color = preset.secondaryAccent.copy(alpha = 0.78f))
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(preset.primaryAccent.copy(alpha = 0.88f), preset.skyTop.copy(alpha = 0.65f))
                ),
                topLeft = Offset(0f, h * 0.52f),
                size = Size(w, h * 0.48f)
            )
            if (preset.id == "emerald_island") {
                drawOval(
                    color = preset.secondaryAccent,
                    topLeft = Offset(w * 0.28f, h * 0.50f),
                    size = Size(w * 0.44f, h * 0.14f)
                )
            } else if (preset.id == "twilight_boat") {
                val boat = Path().apply {
                    moveTo(w * 0.38f, h * 0.54f)
                    lineTo(w * 0.62f, h * 0.54f)
                    lineTo(w * 0.57f, h * 0.575f)
                    lineTo(w * 0.43f, h * 0.575f)
                    close()
                }
                drawPath(boat, color = Color(0xFF101720))
            }
        }
        "redwood_canopy" -> {
            val sunGlow = Offset(w * 0.52f, h * 0.22f)
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xFFFFF3B0).copy(alpha = 0.75f), Color.Transparent), sunGlow, w * 0.55f),
                center = sunGlow,
                radius = w * 0.55f
            )
            val trunkXs = listOf(0.10f, 0.28f, 0.70f, 0.88f)
            trunkXs.forEachIndexed { idx, xFrac ->
                val trunkW = w * (if (idx == 0 || idx == 3) 0.11f else 0.06f)
                drawLine(
                    color = preset.secondaryAccent,
                    start = Offset(w * xFrac, h),
                    end = Offset(w * (xFrac + (0.5f - xFrac) * 0.22f), 0f),
                    strokeWidth = trunkW
                )
            }
            drawOval(
                color = preset.primaryAccent.copy(alpha = 0.65f),
                topLeft = Offset(w * 0.15f, h * 0.15f),
                size = Size(w * 0.70f, h * 0.32f)
            )
        }
        else -> {
            // Dolomites, Glacier, Autumn Valley, Pacific Cliffs, Meadow Grove, Misty Tundra
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.45f), Color.Transparent),
                    Offset(w * 0.76f, h * 0.22f),
                    w * 0.36f
                ),
                center = Offset(w * 0.76f, h * 0.22f),
                radius = w * 0.36f
            )
            val backRidge = Path().apply {
                moveTo(0f, h * 0.56f)
                lineTo(w * 0.22f, h * 0.34f)
                lineTo(w * 0.45f, h * 0.45f)
                lineTo(w * 0.68f, h * 0.24f)
                lineTo(w, h * 0.48f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(backRidge, color = preset.secondaryAccent.copy(alpha = 0.85f))

            val frontHill = Path().apply {
                moveTo(0f, h * 0.70f)
                cubicTo(w * 0.35f, h * 0.58f, w * 0.65f, h * 0.74f, w, h * 0.62f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(frontHill, color = preset.primaryAccent.copy(alpha = 0.92f))
        }
    }
}

private fun DrawScope.drawWildlifeThemeArt(preset: TelefamThemePreset, w: Float, h: Float) {
    // Organic bokeh + stylized wildlife silhouette motif
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.35f), Color.Transparent),
            center = Offset(w * 0.72f, h * 0.26f),
            radius = w * 0.42f
        ),
        center = Offset(w * 0.72f, h * 0.26f),
        radius = w * 0.42f
    )
    drawCircle(
        color = preset.secondaryAccent.copy(alpha = 0.32f),
        radius = w * 0.16f,
        center = Offset(w * 0.20f, h * 0.20f)
    )
    drawCircle(
        color = preset.primaryAccent.copy(alpha = 0.24f),
        radius = w * 0.22f,
        center = Offset(w * 0.84f, h * 0.72f)
    )

    when (preset.id) {
        "emerald_duck_pond" -> {
            // Water ripples + clean white bird silhouette
            for (i in 1..3) {
                drawOval(
                    color = Color.White.copy(alpha = 0.22f),
                    topLeft = Offset(w * (0.24f - i * 0.06f), h * (0.62f - i * 0.02f)),
                    size = Size(w * (0.52f + i * 0.12f), h * (0.10f + i * 0.04f)),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
            drawOval(
                color = Color.White.copy(alpha = 0.94f),
                topLeft = Offset(w * 0.32f, h * 0.56f),
                size = Size(w * 0.34f, h * 0.14f)
            )
            drawCircle(
                color = Color.White,
                radius = w * 0.065f,
                center = Offset(w * 0.62f, h * 0.49f)
            )
        }
        "flamingo_lagoon" -> {
            val leaf = Path().apply {
                moveTo(w * 0.55f, 0f)
                cubicTo(w * 0.9f, h * 0.12f, w * 0.95f, h * 0.36f, w * 0.62f, h * 0.42f)
                close()
            }
            drawPath(leaf, color = preset.secondaryAccent.copy(alpha = 0.75f))
            drawOval(
                color = preset.primaryAccent.copy(alpha = 0.92f),
                topLeft = Offset(w * 0.18f, h * 0.45f),
                size = Size(w * 0.56f, h * 0.24f)
            )
            drawLine(
                color = Color(0xFFFF758F),
                start = Offset(w * 0.48f, h * 0.66f),
                end = Offset(w * 0.48f, h * 0.95f),
                strokeWidth = 3.dp.toPx()
            )
        }
        "azure_honeybee" -> {
            val stem = Path().apply {
                moveTo(w * 0.52f, h)
                lineTo(w * 0.56f, h * 0.24f)
            }
            drawPath(stem, color = Color(0xFF2D5A12), style = Stroke(width = 4.dp.toPx()))
            listOf(
                Offset(w * 0.55f, h * 0.28f),
                Offset(w * 0.42f, h * 0.42f),
                Offset(w * 0.68f, h * 0.46f),
                Offset(w * 0.46f, h * 0.60f),
                Offset(w * 0.64f, h * 0.64f)
            ).forEach { pt ->
                drawCircle(color = preset.primaryAccent, radius = w * 0.085f, center = pt)
                drawCircle(color = Color(0xFF93C5FD), radius = w * 0.032f, center = pt)
            }
            drawOval(
                color = preset.secondaryAccent,
                topLeft = Offset(w * 0.24f, h * 0.49f),
                size = Size(w * 0.15f, h * 0.09f)
            )
        }
        else -> {
            // Sunlit horizon + foliage / perch accent
            val hill = Path().apply {
                moveTo(0f, h * 0.74f)
                cubicTo(w * 0.35f, h * 0.64f, w * 0.72f, h * 0.78f, w, h * 0.68f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(hill, color = preset.primaryAccent.copy(alpha = 0.85f))
            drawLine(
                color = preset.secondaryAccent.copy(alpha = 0.7f),
                start = Offset(0f, h * 0.66f),
                end = Offset(w, h * 0.58f),
                strokeWidth = 5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawArchitectureThemeArt(preset: TelefamThemePreset, w: Float, h: Float) {
    when (preset.id) {
        "golden_spiral", "brutalist_rotunda", "sky_lattice" -> {
            val center = Offset(w * 0.52f, h * 0.42f)
            for (ring in 1..6) {
                drawCircle(
                    color = preset.primaryAccent.copy(alpha = (0.85f - ring * 0.10f).coerceAtLeast(0.18f)),
                    radius = w * (0.10f + ring * 0.11f),
                    center = Offset(center.x - ring * 3f, center.y + ring * 4f),
                    style = Stroke(width = (10 - ring).coerceAtLeast(2).dp.toPx())
                )
            }
            if (preset.id == "sky_lattice") {
                for (i in 0 until 8) {
                    val angle = (i * PI / 4.0)
                    drawLine(
                        color = preset.primaryAccent.copy(alpha = 0.75f),
                        start = center,
                        end = Offset(
                            center.x + (w * cos(angle)).toFloat(),
                            center.y + (h * sin(angle)).toFloat()
                        ),
                        strokeWidth = 2.5.dp.toPx()
                    )
                }
            }
        }
        "diamond_facade" -> {
            val split = Path().apply {
                moveTo(0f, h * 0.62f)
                lineTo(w, h * 0.28f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(split, color = preset.primaryAccent.copy(alpha = 0.82f))
            val step = (w / 5f).coerceAtLeast(18f)
            var y = 0f
            while (y < h + step) {
                var x = 0f
                while (x < w + step) {
                    val diamond = Path().apply {
                        moveTo(x + step / 2f, y)
                        lineTo(x + step, y + step / 2f)
                        lineTo(x + step / 2f, y + step)
                        lineTo(x, y + step / 2f)
                        close()
                    }
                    drawPath(diamond, color = Color.White.copy(alpha = 0.14f), style = Stroke(1.dp.toPx()))
                    x += step
                }
                y += step
            }
        }
        "amber_colonnade" -> {
            val wall = Path().apply {
                moveTo(0f, h * 0.34f)
                lineTo(w, h * 0.62f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(wall, color = preset.primaryAccent)
            for (i in 0..4) {
                val ax = w * (0.08f + i * 0.19f)
                val ay = h * (0.48f + i * 0.055f)
                drawRoundRect(
                    color = preset.secondaryAccent,
                    topLeft = Offset(ax, ay),
                    size = Size(w * 0.13f, h * 0.55f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.065f, w * 0.065f)
                )
            }
        }
        else -> {
            // Geometric sculptural planes & curves
            val ribbon = Path().apply {
                moveTo(w * 0.15f, h * 0.12f)
                cubicTo(w * 0.92f, h * 0.25f, w * 0.08f, h * 0.58f, w * 0.85f, h * 0.78f)
                cubicTo(w * 0.32f, h * 0.85f, w * 0.20f, h * 0.96f, w * 0.45f, h)
            }
            drawPath(
                ribbon,
                color = preset.primaryAccent.copy(alpha = 0.82f),
                style = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Round)
            )
            drawPath(
                ribbon,
                color = preset.secondaryAccent.copy(alpha = 0.45f),
                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
fun TelefamStyledChatBubble(
    bubblePreset: TelefamBubblePreset,
    isOutgoing: Boolean,
    text: String,
    timestamp: String,
    isDark: Boolean,
    showDeliveryCheck: Boolean = true,
    showReadCheck: Boolean = true,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bgBrush = if (isOutgoing) {
        Brush.linearGradient(listOf(bubblePreset.outgoingStart, bubblePreset.outgoingEnd))
    } else {
        val bg = if (isDark) bubblePreset.incomingDarkBg else bubblePreset.incomingLightBg
        Brush.linearGradient(listOf(bg, bg.copy(alpha = 0.96f)))
    }
    val textColor = if (isOutgoing) {
        bubblePreset.outgoingText
    } else {
        if (isDark) Color(0xFFF3F4F6) else Color(0xFF1F2430)
    }
    val shape = RoundedCornerShape(
        topStart = if (compact) 14.dp else 18.dp,
        topEnd = if (compact) 14.dp else 18.dp,
        bottomStart = if (isOutgoing) (if (compact) 14.dp else 18.dp) else 5.dp,
        bottomEnd = if (isOutgoing) 5.dp else (if (compact) 14.dp else 18.dp)
    )
    val borderStrokeColor = if (isOutgoing) {
        bubblePreset.borderColor.copy(alpha = 0.55f)
    } else {
        bubblePreset.borderColor.copy(alpha = if (isDark) 0.35f else 0.45f)
    }

    Box(
        modifier = modifier
            .widthIn(max = if (compact) 150.dp else 260.dp)
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, borderStrokeColor, shape)
    ) {
        // Distinct per-bubble Canvas decoration!
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val accent = if (isOutgoing) Color.White else bubblePreset.outgoingStart
            when (bubblePreset.decoration) {
                BubbleDecorationType.SILK_SHEEN -> {
                    val sheen = Path().apply {
                        moveTo(0f, h * 0.25f)
                        lineTo(w * 0.65f, 0f)
                        lineTo(w, 0f)
                        lineTo(w * 0.25f, h)
                        lineTo(0f, h)
                        close()
                    }
                    drawPath(sheen, color = accent.copy(alpha = 0.11f))
                }
                BubbleDecorationType.AURORA_WAVE -> {
                    val wave = Path().apply {
                        moveTo(0f, h * 0.65f)
                        cubicTo(w * 0.35f, h * 0.32f, w * 0.68f, h * 0.85f, w, h * 0.38f)
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                    drawPath(wave, color = bubblePreset.borderColor.copy(alpha = 0.18f))
                }
                BubbleDecorationType.FROSTED_GLASS -> {
                    drawRect(
                        color = accent.copy(alpha = 0.16f),
                        topLeft = Offset(0f, 0f),
                        size = Size(w, h * 0.36f)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.18f),
                        radius = h * 0.45f,
                        center = Offset(w * 0.88f, h * 0.22f)
                    )
                }
                BubbleDecorationType.CORAL_HORIZON -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFFDE047).copy(alpha = 0.28f), Color.Transparent),
                            center = Offset(w * 0.82f, h * 0.85f),
                            radius = w * 0.55f
                        ),
                        center = Offset(w * 0.82f, h * 0.85f),
                        radius = w * 0.55f
                    )
                }
                BubbleDecorationType.AMETHYST_DIAMOND -> {
                    val p = Path().apply {
                        moveTo(w * 0.80f, 0f)
                        lineTo(w, h * 0.48f)
                        lineTo(w * 0.72f, h)
                        lineTo(w * 0.52f, h * 0.45f)
                        close()
                    }
                    drawPath(p, color = accent.copy(alpha = 0.12f))
                }
                BubbleDecorationType.GOLD_FILIGREE -> {
                    drawArc(
                        color = bubblePreset.borderColor.copy(alpha = 0.55f),
                        startAngle = 180f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(4.dp.toPx(), 4.dp.toPx()),
                        size = Size(18.dp.toPx(), 18.dp.toPx()),
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                    drawArc(
                        color = bubblePreset.borderColor.copy(alpha = 0.55f),
                        startAngle = 0f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(w - 22.dp.toPx(), h - 22.dp.toPx()),
                        size = Size(18.dp.toPx(), 18.dp.toPx()),
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                }
                BubbleDecorationType.SAKURA_PETALS -> {
                    listOf(
                        Offset(w * 0.16f, h * 0.28f),
                        Offset(w * 0.86f, h * 0.34f),
                        Offset(w * 0.74f, h * 0.78f)
                    ).forEach { center ->
                        drawOval(
                            color = accent.copy(alpha = 0.20f),
                            topLeft = Offset(center.x - 5.dp.toPx(), center.y - 3.dp.toPx()),
                            size = Size(10.dp.toPx(), 6.dp.toPx())
                        )
                    }
                }
                BubbleDecorationType.CYBER_SCAN -> {
                    drawLine(
                        color = bubblePreset.borderColor.copy(alpha = 0.45f),
                        start = Offset(0f, h * 0.26f),
                        end = Offset(w * 0.45f, h * 0.26f),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawCircle(
                        color = bubblePreset.borderColor.copy(alpha = 0.65f),
                        radius = 2.dp.toPx(),
                        center = Offset(w * 0.46f, h * 0.26f)
                    )
                }
                BubbleDecorationType.DESERT_STITCH -> {
                    val step = 10.dp.toPx()
                    var x = 8.dp.toPx()
                    while (x < w - 8.dp.toPx()) {
                        drawLine(
                            color = accent.copy(alpha = 0.25f),
                            start = Offset(x, 3.dp.toPx()),
                            end = Offset(x + 4.dp.toPx(), 3.dp.toPx()),
                            strokeWidth = 1.2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        x += step
                    }
                }
                BubbleDecorationType.ARCTIC_DOTS -> {
                    listOf(
                        Offset(w * 0.14f, h * 0.24f),
                        Offset(w * 0.88f, h * 0.22f),
                        Offset(w * 0.65f, h * 0.76f),
                        Offset(w * 0.32f, h * 0.82f)
                    ).forEach { pt ->
                        drawCircle(
                            color = accent.copy(alpha = 0.22f),
                            radius = 2.4.dp.toPx(),
                            center = pt
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier.padding(
                horizontal = if (compact) 10.dp else 13.dp,
                vertical = if (compact) 6.dp else 9.dp
            )
        ) {
            Text(
                text = text,
                style = TextStyle(
                    fontFamily = InterFamily,
                    fontSize = if (compact) 11.sp else 13.5.sp,
                    lineHeight = if (compact) 14.sp else 18.sp,
                    color = textColor
                ),
                maxLines = if (compact) 1 else 4,
                overflow = TextOverflow.Ellipsis
            )
            if (!compact) {
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = timestamp,
                        style = TextStyle(
                            fontFamily = InterFamily,
                            fontSize = 10.5.sp,
                            color = textColor.copy(alpha = 0.75f)
                        )
                    )
                    if (isOutgoing && (showDeliveryCheck || showReadCheck)) {
                        Icon(
                            imageVector = if (showReadCheck) Icons.Rounded.DoneAll else Icons.Rounded.Done,
                            contentDescription = null,
                            tint = if (showReadCheck) Color(0xFF93C5FD) else textColor.copy(alpha = 0.85f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}
