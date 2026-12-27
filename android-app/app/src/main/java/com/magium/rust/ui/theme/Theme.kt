package com.magium.rust.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.magium.rust.R

data class MagiumPalette(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val isDark: Boolean,
    val background: Color,
    val backgroundAccent: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val borderAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val gold: Color,
    val goldSoft: Color,
    val success: Color,
    val successContainer: Color,
    val failure: Color,
    val failureContainer: Color,
    val aura: Color,
    val auraContainer: Color,
    val magicGold: Color,
    val magicContainer: Color,
)

data class MagiumFontOption(
    val id: String,
    val displayName: String,
    val family: FontFamily,
)

val ClassicVeraSerifFont = FontFamily(Font(R.font.classic_vera_serif, FontWeight.Normal))
val BookSerifFont = FontFamily(Font(R.font.book_serif, FontWeight.Normal))
val ModernAdwaitaSansFont = FontFamily(Font(R.font.modern_adwaita_sans, FontWeight.Normal))
val HumanistSansFont = FontFamily(Font(R.font.humanist_sans, FontWeight.Normal))
val CondensedSansFont = FontFamily(Font(R.font.condensed_sans, FontWeight.Normal))
val RoundedCleanFont = FontFamily(Font(R.font.rounded_clean, FontWeight.Normal))
val TypewriterMonoFont = FontFamily(Font(R.font.typewriter_mono, FontWeight.Normal))

val AllMagiumFonts = listOf(
    MagiumFontOption("serif", "Classic Serif", ClassicVeraSerifFont),
    MagiumFontOption("book", "Book Serif", BookSerifFont),
    MagiumFontOption("sans", "Modern Sans", ModernAdwaitaSansFont),
    MagiumFontOption("humanist", "Humanist", HumanistSansFont),
    MagiumFontOption("condensed", "Condensed", CondensedSansFont),
    MagiumFontOption("rounded", "Clean Round", RoundedCleanFont),
    MagiumFontOption("typewriter", "Typewriter", TypewriterMonoFont),
    MagiumFontOption("mono", "System Mono", FontFamily.Monospace),
)

fun resolveFontFamily(id: String): FontFamily =
    AllMagiumFonts.firstOrNull { it.id == id }?.family ?: ClassicVeraSerifFont

fun eyeFilterOverlayColor(preset: String, strength: Float): Color {
    val a = strength.coerceIn(0.05f, 0.65f)
    return when (preset) {
        "warm" -> Color(0xFFFF9838).copy(alpha = a * 0.65f)
        "sepia" -> Color(0xFFC48B45).copy(alpha = a * 0.65f)
        "rose" -> Color(0xFFFF8898).copy(alpha = a * 0.55f)
        "night-dim" -> Color(0xFF0A0806).copy(alpha = a * 0.85f)
        else -> Color(0xFFFFA834).copy(alpha = a * 0.60f) // "amber"
    }
}

val ObsidianGrimoirePalette = MagiumPalette(
    id = "obsidian-grimoire",
    displayName = "Obsidian Grimoire",
    subtitle = "Deep obsidian & burnished gold",
    isDark = true,
    background = Color(0xFF0C0E14),
    backgroundAccent = Color(0xFF131724),
    surface = Color(0xFF151822),
    surfaceElevated = Color(0xFF1D2231),
    border = Color(0xFF2B3144),
    borderAccent = Color(0x66DFB15B),
    textPrimary = Color(0xFFF0E9DA),
    textSecondary = Color(0xFFA7A094),
    gold = Color(0xFFE2B45A),
    goldSoft = Color(0x26E2B45A),
    success = Color(0xFF4CD69E),
    successContainer = Color(0x1F4CD69E),
    failure = Color(0xFFF26D7D),
    failureContainer = Color(0x21F26D7D),
    aura = Color(0xFFB58CFF),
    auraContainer = Color(0x22B58CFF),
    magicGold = Color(0xFFFFD875),
    magicContainer = Color(0x26FFD875),
)

val VarathiaParchmentPalette = MagiumPalette(
    id = "varathia-parchment",
    displayName = "Varathia Parchment",
    subtitle = "Warm vellum & sepia ink",
    isDark = false,
    background = Color(0xFFF5EDE0),
    backgroundAccent = Color(0xFFECE0CB),
    surface = Color(0xFFFDF8EE),
    surfaceElevated = Color(0xFFFFFFFF),
    border = Color(0xFFDCCCAE),
    borderAccent = Color(0x88A56E1E),
    textPrimary = Color(0xFF241B12),
    textSecondary = Color(0xFF6B5B4A),
    gold = Color(0xFF9F6818),
    goldSoft = Color(0x1F9F6818),
    success = Color(0xFF197A4E),
    successContainer = Color(0x1C197A4E),
    failure = Color(0xFFB92E42),
    failureContainer = Color(0x1CB92E42),
    aura = Color(0xFF6B42C4),
    auraContainer = Color(0x1A6B42C4),
    magicGold = Color(0xFFB3760E),
    magicContainer = Color(0x20B3760E),
)

val OriginalLightPalette = MagiumPalette(
    id = "original-light",
    displayName = "Classic Daylight",
    subtitle = "Crisp white paper & arcane blue",
    isDark = false,
    background = Color(0xFFF7F9FC),
    backgroundAccent = Color(0xFFEDF2F8),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF2F6FC),
    border = Color(0xFFD4DFEE),
    borderAccent = Color(0x881D6AE5),
    textPrimary = Color(0xFF131926),
    textSecondary = Color(0xFF56637A),
    gold = Color(0xFF1D6AE5),
    goldSoft = Color(0x1C1D6AE5),
    success = Color(0xFF15803D),
    successContainer = Color(0x1C15803D),
    failure = Color(0xFFDC2626),
    failureContainer = Color(0x1CDC2626),
    aura = Color(0xFF7C3AED),
    auraContainer = Color(0x1A7C3AED),
    magicGold = Color(0xFFD97706),
    magicContainer = Color(0x20D97706),
)

val OriginalDarkPalette = MagiumPalette(
    id = "original-dark",
    displayName = "Arcane Vortex",
    subtitle = "Magium cyan glow & deep slate",
    isDark = true,
    background = Color(0xFF0A111A),
    backgroundAccent = Color(0xFF0F1B2B),
    surface = Color(0xFF111C2A),
    surfaceElevated = Color(0xFF17263A),
    border = Color(0xFF233952),
    borderAccent = Color(0x7038BDF8),
    textPrimary = Color(0xFFEAF4FF),
    textSecondary = Color(0xFF93AECB),
    gold = Color(0xFF38BDF8),
    goldSoft = Color(0x2438BDF8),
    success = Color(0xFF34D399),
    successContainer = Color(0x1F34D399),
    failure = Color(0xFFFB7185),
    failureContainer = Color(0x21FB7185),
    aura = Color(0xFFC084FC),
    auraContainer = Color(0x22C084FC),
    magicGold = Color(0xFFFBBF24),
    magicContainer = Color(0x24FBBF24),
)

val EmeraldSpirePalette = MagiumPalette(
    id = "emerald-spire",
    displayName = "Emerald Spire",
    subtitle = "Varathian forest & jade",
    isDark = true,
    background = Color(0xFF081310),
    backgroundAccent = Color(0xFF0F221C),
    surface = Color(0xFF10201B),
    surfaceElevated = Color(0xFF172E27),
    border = Color(0xFF25453B),
    borderAccent = Color(0x665CD6AC),
    textPrimary = Color(0xFFE7F0EA),
    textSecondary = Color(0xFF94B0A4),
    gold = Color(0xFF64D8B0),
    goldSoft = Color(0x2464D8B0),
    success = Color(0xFF5CE69F),
    successContainer = Color(0x1F5CE69F),
    failure = Color(0xFFF07178),
    failureContainer = Color(0x22F07178),
    aura = Color(0xFFA799FF),
    auraContainer = Color(0x22A799FF),
    magicGold = Color(0xFFF0C96A),
    magicContainer = Color(0x24F0C96A),
)

val CrimsonDragonPalette = MagiumPalette(
    id = "crimson-dragon",
    displayName = "Crimson Dragon",
    subtitle = "Tyrath's embers & ruby ash",
    isDark = true,
    background = Color(0xFF140B0D),
    backgroundAccent = Color(0xFF221115),
    surface = Color(0xFF1D1014),
    surfaceElevated = Color(0xFF2A161C),
    border = Color(0xFF47252E),
    borderAccent = Color(0x70F4726A),
    textPrimary = Color(0xFFF7E9E6),
    textSecondary = Color(0xFFC49BA0),
    gold = Color(0xFFF4726A),
    goldSoft = Color(0x24F4726A),
    success = Color(0xFF4ADE80),
    successContainer = Color(0x1F4ADE80),
    failure = Color(0xFFFF5C77),
    failureContainer = Color(0x24FF5C77),
    aura = Color(0xFFE879F9),
    auraContainer = Color(0x22E879F9),
    magicGold = Color(0xFFFACC15),
    magicContainer = Color(0x24FACC15),
)

val RoyalSapphirePalette = MagiumPalette(
    id = "royal-sapphire",
    displayName = "Royal Sapphire",
    subtitle = "Starlit indigo & silver",
    isDark = true,
    background = Color(0xFF0B1024),
    backgroundAccent = Color(0xFF121B3D),
    surface = Color(0xFF141D3B),
    surfaceElevated = Color(0xFF1C274E),
    border = Color(0xFF2E3D70),
    borderAccent = Color(0x707AA2F7),
    textPrimary = Color(0xFFE8EEFF),
    textSecondary = Color(0xFF99A9D6),
    gold = Color(0xFF7AA2F7),
    goldSoft = Color(0x247AA2F7),
    success = Color(0xFF73DACA),
    successContainer = Color(0x1F73DACA),
    failure = Color(0xFFF7768E),
    failureContainer = Color(0x21F7768E),
    aura = Color(0xFFBB9AF7),
    auraContainer = Color(0x22BB9AF7),
    magicGold = Color(0xFFE0AF68),
    magicContainer = Color(0x24E0AF68),
)

val CatppuccinLattePalette = MagiumPalette(
    id = "catppuccin-latte",
    displayName = "Catppuccin Latte",
    subtitle = "Soft daylight cream & mauve",
    isDark = false,
    background = Color(0xFFEFF1F5),
    backgroundAccent = Color(0xFFE6E9EF),
    surface = Color(0xFFF8F9FC),
    surfaceElevated = Color(0xFFFFFFFF),
    border = Color(0xFFCCD0DA),
    borderAccent = Color(0x808839EF),
    textPrimary = Color(0xFF4C4F69),
    textSecondary = Color(0xFF6C6F85),
    gold = Color(0xFF8839EF),
    goldSoft = Color(0x1F8839EF),
    success = Color(0xFF40A02B),
    successContainer = Color(0x1C40A02B),
    failure = Color(0xFFD20F39),
    failureContainer = Color(0x1CD20F39),
    aura = Color(0xFF1E66F5),
    auraContainer = Color(0x1A1E66F5),
    magicGold = Color(0xFFDF8E1D),
    magicContainer = Color(0x20DF8E1D),
)

val CatppuccinMochaPalette = MagiumPalette(
    id = "catppuccin-mocha",
    displayName = "Catppuccin Mocha",
    subtitle = "Cozy lavender twilight",
    isDark = true,
    background = Color(0xFF1E1E2E),
    backgroundAccent = Color(0xFF242437),
    surface = Color(0xFF27273C),
    surfaceElevated = Color(0xFF313244),
    border = Color(0xFF45475A),
    borderAccent = Color(0x70CBA6F7),
    textPrimary = Color(0xFFCDD6F4),
    textSecondary = Color(0xFFA6ADC8),
    gold = Color(0xFFCBA6F7),
    goldSoft = Color(0x24CBA6F7),
    success = Color(0xFFA6E3A1),
    successContainer = Color(0x1FA6E3A1),
    failure = Color(0xFFF38BA8),
    failureContainer = Color(0x21F38BA8),
    aura = Color(0xFF89B4FA),
    auraContainer = Color(0x2289B4FA),
    magicGold = Color(0xFFF9E2AF),
    magicContainer = Color(0x24F9E2AF),
)

val MidnightOledPalette = MagiumPalette(
    id = "midnight-oled",
    displayName = "Midnight OLED",
    subtitle = "Pure pitch-black AMOLED",
    isDark = true,
    background = Color(0xFF000000),
    backgroundAccent = Color(0xFF06070A),
    surface = Color(0xFF0C0E14),
    surfaceElevated = Color(0xFF141822),
    border = Color(0xFF242834),
    borderAccent = Color(0x66E4B85E),
    textPrimary = Color(0xFFECE6DA),
    textSecondary = Color(0xFF96928A),
    gold = Color(0xFFE4B85E),
    goldSoft = Color(0x24E4B85E),
    success = Color(0xFF4DD9A0),
    successContainer = Color(0x1F4DD9A0),
    failure = Color(0xFFF46B7D),
    failureContainer = Color(0x22F46B7D),
    aura = Color(0xFFBB94FF),
    auraContainer = Color(0x22BB94FF),
    magicGold = Color(0xFFFFD875),
    magicContainer = Color(0x24FFD875),
)

val AllMagiumPalettes = listOf(
    ObsidianGrimoirePalette,
    OriginalDarkPalette,
    VarathiaParchmentPalette,
    OriginalLightPalette,
    EmeraldSpirePalette,
    CrimsonDragonPalette,
    RoyalSapphirePalette,
    CatppuccinLattePalette,
    CatppuccinMochaPalette,
    MidnightOledPalette,
)

fun paletteById(id: String): MagiumPalette =
    AllMagiumPalettes.firstOrNull { it.id == id } ?: ObsidianGrimoirePalette

val LocalMagiumPalette = staticCompositionLocalOf { ObsidianGrimoirePalette }

private val MagiumTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = ClassicVeraSerifFont,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.2.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = ClassicVeraSerifFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.2.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = ModernAdwaitaSansFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = ClassicVeraSerifFont,
        fontWeight = FontWeight.Normal,
        fontSize = 17.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.15.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = ModernAdwaitaSansFont,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = ModernAdwaitaSansFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        letterSpacing = 0.4.sp,
    ),
)

@Composable
fun MagiumTheme(
    themeId: String,
    content: @Composable () -> Unit,
) {
    val palette = paletteById(themeId)
    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.gold,
            onPrimary = palette.background,
            secondary = palette.aura,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.failure,
        )
    } else {
        lightColorScheme(
            primary = palette.gold,
            onPrimary = Color.White,
            secondary = palette.aura,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.failure,
        )
    }

    CompositionLocalProvider(LocalMagiumPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MagiumTypography,
            content = content,
        )
    }
}
