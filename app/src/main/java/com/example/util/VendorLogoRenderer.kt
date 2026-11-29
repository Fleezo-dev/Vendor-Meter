package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.database.VendorProfileEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/**
 * Reusable white-label vendor logo template engine, dynamic brand identity manager,
 * 6-font meter typography customizer, 6-design meter background manager,
 * and catalog for NEXUS METER and multi-vendor configurations.
 */
object VendorLogoRenderer {

    const val NEXUS_METER_VENDOR_ID = "nexus_meter"
    const val NEXUS_METER_BRAND_NAME = "NEXUS METER"
    const val NEXUS_METER_TAGLINE = "SMART TAXI METER"

    const val GET_TAXI_VENDOR_ID = "get_taxi"
    const val GET_TAXI_VENDOR_NAME = "GET TAXI"
    const val GET_TAXI_LOGO_ASSET = "res/drawable/get_taxi_header_logo.png"

    const val DEFAULT_VENDOR_ID = GET_TAXI_VENDOR_ID
    const val DEFAULT_VENDOR_NAME = NEXUS_METER_BRAND_NAME

    // Default Brand Colors
    const val BRAND_PRIMARY_BG_HEX = "#14171C"
    const val BRAND_SECONDARY_BG_HEX = "#090A0C"
    const val BRAND_WHITE_HEX = "#FFFFFF"
    const val BRAND_ACCENT_HEX = "#FFC107"

    // Legacy constants retained for backward compatibility
    const val BRAND_RED_HEX = BRAND_PRIMARY_BG_HEX
    const val BRAND_YELLOW_HEX = BRAND_ACCENT_HEX

    const val BRAND_RED_INT: Int = 0xFF14171C.toInt()
    const val BRAND_WHITE_INT: Int = 0xFFFFFFFF.toInt()
    const val BRAND_YELLOW_INT: Int = 0xFFFFC107.toInt()

    private const val PREFS_NAME = "get_taxi_logo_style_prefs"
    private const val KEY_GLOBAL_COLOR_THEME = "global_color_theme_id"
    private const val KEY_GLOBAL_FONT_STYLE = "global_font_style_id"
    private const val KEY_USE_Distinct_VENDOR_COLORS = "use_distinct_vendor_colors"
    private const val KEY_VENDOR_COLOR_PREFIX = "vendor_color_"
    private const val KEY_VENDOR_FONT_PREFIX = "vendor_font_"

    // White-label branding & meter appearance persistence keys
    private const val KEY_ACTIVE_VENDOR_BRAND_NAME = "active_vendor_brand_name"
    private const val KEY_ACTIVE_VENDOR_TAGLINE = "active_vendor_tagline"
    private const val KEY_METER_FONT_OPTION = "meter_font_option_id"
    private const val KEY_METER_BACKGROUND_DESIGN = "meter_background_design_id"

    /**
     * Six genuinely distinct premium font options for the meter display and branding preview.
     * Default: DIGITAL_METER.
     */
    enum class MeterFontOption(
        val id: String,
        val displayName: String,
        val subtitle: String,
        val fontResId: Int,
        val letterSpacingSp: Float = 0.5f,
        val isAllCaps: Boolean = false
    ) {
        MODERN_SANS(
            id = "modern_sans",
            displayName = "Modern Sans",
            subtitle = "Clean and professional",
            fontResId = R.font.plus_jakarta_sans,
            letterSpacingSp = 0.2f
        ),
        LUXURY_GEOMETRIC(
            id = "luxury_geometric",
            displayName = "Luxury Geometric",
            subtitle = "Elegant and premium",
            fontResId = R.font.cinzel,
            letterSpacingSp = 1.0f,
            isAllCaps = true
        ),
        DIGITAL_METER(
            id = "digital_meter",
            displayName = "Digital Meter",
            subtitle = "Digital instrument-style numerals",
            fontResId = R.font.orbitron,
            letterSpacingSp = 1.2f,
            isAllCaps = true
        ),
        BOLD_DISPLAY(
            id = "bold_display",
            displayName = "Bold Display",
            subtitle = "Strong and highly visible",
            fontResId = R.font.bebas_neue,
            letterSpacingSp = 1.4f,
            isAllCaps = true
        ),
        MINIMAL_ROUNDED(
            id = "minimal_rounded",
            displayName = "Minimal Rounded",
            subtitle = "Contemporary and smooth",
            fontResId = R.font.quicksand,
            letterSpacingSp = 0.3f
        ),
        CLASSIC_PROFESSIONAL(
            id = "classic_professional",
            displayName = "Classic Professional",
            subtitle = "Traditional business appearance",
            fontResId = R.font.playfair_display,
            letterSpacingSp = 0.4f
        );

        companion object {
            val DEFAULT = DIGITAL_METER

            fun fromId(id: String?): MeterFontOption {
                return entries.firstOrNull { it.id == id } ?: DEFAULT
            }
        }
    }

    /**
     * Six visually distinct meter-background designs.
     * Default: DIGITAL_SPORT (Deep navy, electric blue, and subtle cyan).
     */
    enum class MeterBackgroundDesign(
        val id: String,
        val displayName: String,
        val subtitle: String,
        val bgTopInt: Int,
        val bgMiddleInt: Int,
        val bgBottomInt: Int,
        val primaryAccentInt: Int,
        val secondaryAccentInt: Int,
        val primaryTextInt: Int,
        val secondaryTextInt: Int,
        val cardSurfaceInt: Int,
        val borderStrokeInt: Int,
        val isLightAppearance: Boolean = false
    ) {
        PREMIUM_CHARCOAL(
            id = "premium_charcoal",
            displayName = "Premium Charcoal",
            subtitle = "Dark geometric texture • Subtle yellow/gold highlights",
            bgTopInt = 0xFF171A21.toInt(),
            bgMiddleInt = 0xFF101318.toInt(),
            bgBottomInt = 0xFF0A0C10.toInt(),
            primaryAccentInt = 0xFFFFC107.toInt(),
            secondaryAccentInt = 0xFFFFD54F.toInt(),
            primaryTextInt = 0xFFFFFFFF.toInt(),
            secondaryTextInt = 0xFFB0B8C4.toInt(),
            cardSurfaceInt = 0xFF1D222B.toInt(),
            borderStrokeInt = 0xFFFFC107.toInt(),
            isLightAppearance = false
        ),
        GLASS_PREMIUM(
            id = "glass_premium",
            displayName = "Glass Premium",
            subtitle = "Layered translucent panels • Glassmorphism effects & reflections",
            bgTopInt = 0xFF132642.toInt(),
            bgMiddleInt = 0xFF0E1D34.toInt(),
            bgBottomInt = 0xFF091324.toInt(),
            primaryAccentInt = 0xFF7DD3FC.toInt(),
            secondaryAccentInt = 0xFF38BDF8.toInt(),
            primaryTextInt = 0xFFF8FAFC.toInt(),
            secondaryTextInt = 0xFFBAE6FD.toInt(),
            cardSurfaceInt = 0xFF1B3358.toInt(),
            borderStrokeInt = 0xFF7DD3FC.toInt(),
            isLightAppearance = false
        ),
        DIGITAL_SPORT(
            id = "digital_sport",
            displayName = "Digital Sport",
            subtitle = "Futuristic automotive dashboard • Deep navy, electric blue & cyan",
            bgTopInt = 0xFF07132B.toInt(),
            bgMiddleInt = 0xFF050C1E.toInt(),
            bgBottomInt = 0xFF020611.toInt(),
            primaryAccentInt = 0xFF00E5FF.toInt(),
            secondaryAccentInt = 0xFF2979FF.toInt(),
            primaryTextInt = 0xFFFFFFFF.toInt(),
            secondaryTextInt = 0xFF93C5FD.toInt(),
            cardSurfaceInt = 0xFF0B1C3D.toInt(),
            borderStrokeInt = 0xFF00E5FF.toInt(),
            isLightAppearance = false
        ),
        PLATINUM_MINIMAL(
            id = "platinum_minimal",
            displayName = "Platinum Minimal",
            subtitle = "Clean light silver appearance • Minimal layout & high contrast",
            bgTopInt = 0xFFF8FAFC.toInt(),
            bgMiddleInt = 0xFFEFF4F9.toInt(),
            bgBottomInt = 0xFFE2E8F0.toInt(),
            primaryAccentInt = 0xFF0F296B.toInt(),
            secondaryAccentInt = 0xFF0284C7.toInt(),
            primaryTextInt = 0xFF0F172A.toInt(),
            secondaryTextInt = 0xFF475569.toInt(),
            cardSurfaceInt = 0xFFFFFFFF.toInt(),
            borderStrokeInt = 0xFF94A3B8.toInt(),
            isLightAppearance = true
        ),
        MIDNIGHT_NEON(
            id = "midnight_neon",
            displayName = "Midnight Neon",
            subtitle = "Dark premium background • Subtle neon outlines & illuminated details",
            bgTopInt = 0xFF0D0722.toInt(),
            bgMiddleInt = 0xFF080417.toInt(),
            bgBottomInt = 0xFF04020C.toInt(),
            primaryAccentInt = 0xFF00F5D4.toInt(),
            secondaryAccentInt = 0xFFD946EF.toInt(),
            primaryTextInt = 0xFFFFFFFF.toInt(),
            secondaryTextInt = 0xFFC4B5FD.toInt(),
            cardSurfaceInt = 0xFF160D33.toInt(),
            borderStrokeInt = 0xFF00F5D4.toInt(),
            isLightAppearance = false
        ),
        EXECUTIVE_GOLD(
            id = "executive_gold",
            displayName = "Executive Gold",
            subtitle = "Premium black and gold combination • Elegant visual styling",
            bgTopInt = 0xFF14110C.toInt(),
            bgMiddleInt = 0xFF0C0A07.toInt(),
            bgBottomInt = 0xFF060504.toInt(),
            primaryAccentInt = 0xFFD4AF37.toInt(),
            secondaryAccentInt = 0xFFFFD700.toInt(),
            primaryTextInt = 0xFFFFFBEB.toInt(),
            secondaryTextInt = 0xFFE6C677.toInt(),
            cardSurfaceInt = 0xFF1C1710.toInt(),
            borderStrokeInt = 0xFFD4AF37.toInt(),
            isLightAppearance = false
        );

        companion object {
            val DEFAULT = DIGITAL_SPORT

            fun fromId(id: String?): MeterBackgroundDesign {
                return entries.firstOrNull { it.id == id } ?: DEFAULT
            }
        }
    }

    enum class LogoColorTheme(
        val id: String,
        val displayName: String,
        val bgStartHex: String,
        val bgEndHex: String,
        val bgStartInt: Int,
        val bgEndInt: Int,
        val primaryTextHex: String,
        val primaryTextInt: Int,
        val accentTextHex: String,
        val accentTextInt: Int
    ) {
        DIGITAL_SPORT_NAVY_CYAN(
            id = "digital_sport_navy_cyan",
            displayName = "Digital Sport Navy & Cyan",
            bgStartHex = "#07132B",
            bgEndHex = "#030917",
            bgStartInt = 0xFF07132B.toInt(),
            bgEndInt = 0xFF030917.toInt(),
            primaryTextHex = "#FFFFFF",
            primaryTextInt = 0xFFFFFFFF.toInt(),
            accentTextHex = "#00E5FF",
            accentTextInt = 0xFF00E5FF.toInt()
        ),
        TAXI_YELLOW_CHARCOAL(
            id = "taxi_yellow_charcoal",
            displayName = "Charcoal & Taxi Gold",
            bgStartHex = "#14171C",
            bgEndHex = "#090A0C",
            bgStartInt = 0xFF14171C.toInt(),
            bgEndInt = 0xFF090A0C.toInt(),
            primaryTextHex = "#FFFFFF",
            primaryTextInt = 0xFFFFFFFF.toInt(),
            accentTextHex = "#FFC107",
            accentTextInt = 0xFFFFC107.toInt()
        ),
        ROYAL_SAPPHIRE_GOLD(
            id = "royal_sapphire_gold",
            displayName = "Royal Sapphire & Gold",
            bgStartHex = "#0F296B",
            bgEndHex = "#1E40AF",
            bgStartInt = 0xFF0F296B.toInt(),
            bgEndInt = 0xFF1E40AF.toInt(),
            primaryTextHex = "#FFFFFF",
            primaryTextInt = 0xFFFFFFFF.toInt(),
            accentTextHex = "#FFD700",
            accentTextInt = 0xFFFFD700.toInt()
        ),
        EMERALD_LUXE_GOLD(
            id = "emerald_luxe_gold",
            displayName = "Emerald Luxe & Gold",
            bgStartHex = "#064E3B",
            bgEndHex = "#047857",
            bgStartInt = 0xFF064E3B.toInt(),
            bgEndInt = 0xFF047857.toInt(),
            primaryTextHex = "#FFFFFF",
            primaryTextInt = 0xFFFFFFFF.toInt(),
            accentTextHex = "#FBBF24",
            accentTextInt = 0xFFFBBF24.toInt()
        ),
        MIDNIGHT_NAVY_CYAN(
            id = "midnight_navy_cyan",
            displayName = "Midnight Navy & Cyan",
            bgStartHex = "#0F172A",
            bgEndHex = "#1E293B",
            bgStartInt = 0xFF0F172A.toInt(),
            bgEndInt = 0xFF1E293B.toInt(),
            primaryTextHex = "#FFFFFF",
            primaryTextInt = 0xFFFFFFFF.toInt(),
            accentTextHex = "#38BDF8",
            accentTextInt = 0xFF38BDF8.toInt()
        ),
        IMPERIAL_PURPLE_GOLD(
            id = "imperial_purple_gold",
            displayName = "Imperial Purple & Gold",
            bgStartHex = "#3B0764",
            bgEndHex = "#6B21A8",
            bgStartInt = 0xFF3B0764.toInt(),
            bgEndInt = 0xFF6B21A8.toInt(),
            primaryTextHex = "#FFFFFF",
            primaryTextInt = 0xFFFFFFFF.toInt(),
            accentTextHex = "#FACC15",
            accentTextInt = 0xFFFACC15.toInt()
        ),
        OBSIDIAN_BLACK_AMBER(
            id = "obsidian_black_amber",
            displayName = "Obsidian Black & Amber",
            bgStartHex = "#18181B",
            bgEndHex = "#27272A",
            bgStartInt = 0xFF18181B.toInt(),
            bgEndInt = 0xFF27272A.toInt(),
            primaryTextHex = "#FFFFFF",
            primaryTextInt = 0xFFFFFFFF.toInt(),
            accentTextHex = "#F59E0B",
            accentTextInt = 0xFFF59E0B.toInt()
        ),
        TEAL_OCEAN_SUNBURST(
            id = "teal_ocean_sunburst",
            displayName = "Ocean Teal & Sunburst",
            bgStartHex = "#115E59",
            bgEndHex = "#0F766E",
            bgStartInt = 0xFF115E59.toInt(),
            bgEndInt = 0xFF0F766E.toInt(),
            primaryTextHex = "#FFFFFF",
            primaryTextInt = 0xFFFFFFFF.toInt(),
            accentTextHex = "#FDE047",
            accentTextInt = 0xFFFDE047.toInt()
        ),
        BURGUNDY_CHAMPAGNE(
            id = "burgundy_champagne",
            displayName = "Burgundy & Champagne",
            bgStartHex = "#7F1D1D",
            bgEndHex = "#991B1B",
            bgStartInt = 0xFF7F1D1D.toInt(),
            bgEndInt = 0xFF991B1B.toInt(),
            primaryTextHex = "#FFFFFF",
            primaryTextInt = 0xFFFFFFFF.toInt(),
            accentTextHex = "#FDE68A",
            accentTextInt = 0xFFFDE68A.toInt()
        ),
        COBALT_ELECTRIC_GOLD(
            id = "cobalt_electric_gold",
            displayName = "Electric Cobalt & Gold",
            bgStartHex = "#1D4ED8",
            bgEndHex = "#2563EB",
            bgStartInt = 0xFF1D4ED8.toInt(),
            bgEndInt = 0xFF2563EB.toInt(),
            primaryTextHex = "#FFFFFF",
            primaryTextInt = 0xFFFFFFFF.toInt(),
            accentTextHex = "#FACC15",
            accentTextInt = 0xFFFACC15.toInt()
        ),
        CLASSIC_CRIMSON_YELLOW(
            id = "classic_crimson_yellow",
            displayName = "Classic Red & Yellow",
            bgStartHex = "#CA1F2F",
            bgEndHex = "#B91C1C",
            bgStartInt = 0xFFCA1F2F.toInt(),
            bgEndInt = 0xFFB91C1C.toInt(),
            primaryTextHex = "#FFFFFF",
            primaryTextInt = 0xFFFFFFFF.toInt(),
            accentTextHex = "#F8B814",
            accentTextInt = 0xFFF8B814.toInt()
        );

        companion object {
            fun fromId(id: String?): LogoColorTheme {
                return entries.firstOrNull { it.id == id } ?: DIGITAL_SPORT_NAVY_CYAN
            }
        }
    }

    enum class LogoFontStyle(
        val id: String,
        val displayName: String,
        val fontResId: Int,
        val svgFontFamily: String,
        val skewX: Float,
        val isAllCaps: Boolean = false
    ) {
        ORBITRON_DIGITAL(
            id = "orbitron_digital",
            displayName = "Digital Meter (Orbitron)",
            fontResId = R.font.orbitron,
            svgFontFamily = "'Orbitron', 'Montserrat', sans-serif",
            skewX = -0.05f,
            isAllCaps = true
        ),
        PLUS_JAKARTA_SANS(
            id = "plus_jakarta_sans",
            displayName = "Modern Sans (Jakarta)",
            fontResId = R.font.plus_jakarta_sans,
            svgFontFamily = "'Plus Jakarta Sans', 'Montserrat', sans-serif",
            skewX = -0.04f
        ),
        QUICKSAND_ROUNDED(
            id = "quicksand_rounded",
            displayName = "Minimal Rounded (Quicksand)",
            fontResId = R.font.quicksand,
            svgFontFamily = "'Quicksand', sans-serif",
            skewX = -0.02f
        ),
        RIGHTEOUS(
            id = "righteous",
            displayName = "Righteous Modern",
            fontResId = R.font.righteous,
            svgFontFamily = "'Righteous', 'Montserrat', sans-serif",
            skewX = -0.08f
        ),
        LOBSTER(
            id = "lobster",
            displayName = "Lobster Bold Script",
            fontResId = R.font.lobster,
            svgFontFamily = "'Lobster', 'Kaushan Script', cursive",
            skewX = -0.04f
        ),
        KAUSHAN_SCRIPT(
            id = "kaushan_script",
            displayName = "Kaushan Brush Script",
            fontResId = R.font.kaushan_script,
            svgFontFamily = "'Kaushan Script', cursive",
            skewX = -0.06f
        ),
        MONTSERRAT(
            id = "montserrat",
            displayName = "Montserrat Geometric",
            fontResId = R.font.montserrat,
            svgFontFamily = "'Montserrat', sans-serif",
            skewX = -0.10f
        ),
        BEBAS_NEUE(
            id = "bebas_neue",
            displayName = "Bebas Bold Display",
            fontResId = R.font.bebas_neue,
            svgFontFamily = "'Bebas Neue', sans-serif",
            skewX = -0.08f,
            isAllCaps = true
        ),
        CINZEL(
            id = "cinzel",
            displayName = "Cinzel Luxury Geometric",
            fontResId = R.font.cinzel,
            svgFontFamily = "'Cinzel', Georgia, serif",
            skewX = -0.05f
        ),
        PLAYFAIR(
            id = "playfair",
            displayName = "Playfair Classic Professional",
            fontResId = R.font.playfair_display,
            svgFontFamily = "'Playfair Display', Georgia, serif",
            skewX = -0.06f
        ),
        PACIFICO(
            id = "pacifico",
            displayName = "Pacifico Flowing Script",
            fontResId = R.font.pacifico,
            svgFontFamily = "'Pacifico', cursive",
            skewX = -0.04f
        );

        companion object {
            fun fromId(id: String?): LogoFontStyle {
                return entries.firstOrNull { it.id == id } ?: ORBITRON_DIGITAL
            }

            fun fromMeterFontOption(option: MeterFontOption): LogoFontStyle {
                return when (option) {
                    MeterFontOption.MODERN_SANS -> PLUS_JAKARTA_SANS
                    MeterFontOption.LUXURY_GEOMETRIC -> CINZEL
                    MeterFontOption.DIGITAL_METER -> ORBITRON_DIGITAL
                    MeterFontOption.BOLD_DISPLAY -> BEBAS_NEUE
                    MeterFontOption.MINIMAL_ROUNDED -> QUICKSAND_ROUNDED
                    MeterFontOption.CLASSIC_PROFESSIONAL -> PLAYFAIR
                }
            }
        }
    }

    data class LogoStyleState(
        val activeVendorBrandName: String = NEXUS_METER_BRAND_NAME,
        val activeVendorTagline: String = NEXUS_METER_TAGLINE,
        val meterFontOption: MeterFontOption = MeterFontOption.DEFAULT,
        val meterBackgroundDesign: MeterBackgroundDesign = MeterBackgroundDesign.DEFAULT,
        val globalColorTheme: LogoColorTheme = LogoColorTheme.DIGITAL_SPORT_NAVY_CYAN,
        val globalFontStyle: LogoFontStyle = LogoFontStyle.ORBITRON_DIGITAL,
        val useDistinctVendorColors: Boolean = false,
        val revision: Int = 0
    )

    private val _logoStyleState = MutableStateFlow(LogoStyleState())
    val logoStyleState: StateFlow<LogoStyleState> = _logoStyleState.asStateFlow()

    private val cachedTypefaces = mutableMapOf<Int, Typeface>()
    private val vendorColorOverrides = mutableMapOf<String, LogoColorTheme>()
    private val vendorFontOverrides = mutableMapOf<String, LogoFontStyle>()
    private var isInitialized = false

    fun ensureInitialized(context: Context?) {
        if (isInitialized || context == null) return
        synchronized(this) {
            if (isInitialized) return
            runCatching {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val brandName = prefs.getString(KEY_ACTIVE_VENDOR_BRAND_NAME, NEXUS_METER_BRAND_NAME)
                    ?.trim()
                    ?.ifBlank { NEXUS_METER_BRAND_NAME }
                    ?: NEXUS_METER_BRAND_NAME
                val tagline = prefs.getString(KEY_ACTIVE_VENDOR_TAGLINE, NEXUS_METER_TAGLINE)
                    ?.trim()
                    ?.ifBlank { NEXUS_METER_TAGLINE }
                    ?: NEXUS_METER_TAGLINE
                val meterFont = MeterFontOption.fromId(
                    prefs.getString(KEY_METER_FONT_OPTION, MeterFontOption.DEFAULT.id)
                )
                val meterBg = MeterBackgroundDesign.fromId(
                    prefs.getString(KEY_METER_BACKGROUND_DESIGN, MeterBackgroundDesign.DEFAULT.id)
                )
                val theme = LogoColorTheme.fromId(
                    prefs.getString(KEY_GLOBAL_COLOR_THEME, LogoColorTheme.DIGITAL_SPORT_NAVY_CYAN.id)
                )
                val font = LogoFontStyle.fromId(
                    prefs.getString(KEY_GLOBAL_FONT_STYLE, LogoFontStyle.fromMeterFontOption(meterFont).id)
                )
                val distinct = prefs.getBoolean(KEY_USE_Distinct_VENDOR_COLORS, false)
                prefs.all.forEach { (k, v) ->
                    if (k.startsWith(KEY_VENDOR_COLOR_PREFIX) && v is String) {
                        val vId = k.removePrefix(KEY_VENDOR_COLOR_PREFIX)
                        vendorColorOverrides[vId] = LogoColorTheme.fromId(v)
                    } else if (k.startsWith(KEY_VENDOR_FONT_PREFIX) && v is String) {
                        val vId = k.removePrefix(KEY_VENDOR_FONT_PREFIX)
                        vendorFontOverrides[vId] = LogoFontStyle.fromId(v)
                    }
                }
                _logoStyleState.value = LogoStyleState(
                    activeVendorBrandName = brandName,
                    activeVendorTagline = tagline,
                    meterFontOption = meterFont,
                    meterBackgroundDesign = meterBg,
                    globalColorTheme = theme,
                    globalFontStyle = font,
                    useDistinctVendorColors = distinct,
                    revision = _logoStyleState.value.revision + 1
                )
                isInitialized = true
            }
        }
    }

    fun getActiveVendorBrandName(context: Context? = null): String {
        if (context != null) ensureInitialized(context)
        return _logoStyleState.value.activeVendorBrandName.ifBlank { NEXUS_METER_BRAND_NAME }
    }

    fun getActiveVendorTagline(context: Context? = null): String {
        if (context != null) ensureInitialized(context)
        return _logoStyleState.value.activeVendorTagline.ifBlank { NEXUS_METER_TAGLINE }
    }

    fun getActiveMeterFontOption(context: Context? = null): MeterFontOption {
        if (context != null) ensureInitialized(context)
        return _logoStyleState.value.meterFontOption
    }

    fun getActiveMeterBackgroundDesign(context: Context? = null): MeterBackgroundDesign {
        if (context != null) ensureInitialized(context)
        return _logoStyleState.value.meterBackgroundDesign
    }

    /**
     * Resolves display brand name dynamically: if the passed name is blank, default "GET TAXI",
     * or "NEXUS METER", returns the currently saved white-label vendor brand name.
     */
    fun resolveDisplayBrandName(rawVendorName: String?, context: Context? = null): String {
        if (context != null) ensureInitialized(context)
        val activeBrand = _logoStyleState.value.activeVendorBrandName.ifBlank { NEXUS_METER_BRAND_NAME }
        val trimmed = rawVendorName?.trim().orEmpty()
        return if (
            trimmed.isBlank() ||
            trimmed.equals(GET_TAXI_VENDOR_NAME, ignoreCase = true) ||
            trimmed.equals(NEXUS_METER_BRAND_NAME, ignoreCase = true)
        ) {
            activeBrand
        } else {
            trimmed
        }
    }

    /**
     * Saves the complete white-label vendor branding, meter font option, and meter background design.
     */
    fun saveVendorBrandingAndAppearance(
        context: Context,
        brandName: String,
        meterFontOption: MeterFontOption = _logoStyleState.value.meterFontOption,
        meterBackgroundDesign: MeterBackgroundDesign = _logoStyleState.value.meterBackgroundDesign,
        tagline: String = NEXUS_METER_TAGLINE
    ) {
        ensureInitialized(context)
        val cleanBrand = brandName.trim().ifBlank { NEXUS_METER_BRAND_NAME }
        val cleanTagline = tagline.trim().ifBlank { NEXUS_METER_TAGLINE }
        val syncedColorTheme = colorThemeForBackgroundDesign(meterBackgroundDesign)
        val syncedLogoFont = LogoFontStyle.fromMeterFontOption(meterFontOption)

        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_ACTIVE_VENDOR_BRAND_NAME, cleanBrand)
            .putString(KEY_ACTIVE_VENDOR_TAGLINE, cleanTagline)
            .putString(KEY_METER_FONT_OPTION, meterFontOption.id)
            .putString(KEY_METER_BACKGROUND_DESIGN, meterBackgroundDesign.id)
            .putString(KEY_GLOBAL_COLOR_THEME, syncedColorTheme.id)
            .putString(KEY_GLOBAL_FONT_STYLE, syncedLogoFont.id)
            .apply()

        vendorColorOverrides.clear()
        vendorFontOverrides.clear()

        _logoStyleState.value = _logoStyleState.value.copy(
            activeVendorBrandName = cleanBrand,
            activeVendorTagline = cleanTagline,
            meterFontOption = meterFontOption,
            meterBackgroundDesign = meterBackgroundDesign,
            globalColorTheme = syncedColorTheme,
            globalFontStyle = syncedLogoFont,
            revision = _logoStyleState.value.revision + 1
        )
    }

    /**
     * Resets vendor branding, font, and meter background back to NEXUS METER defaults:
     * - Brand: NEXUS METER
     * - Tagline: SMART TAXI METER
     * - Font: Digital Meter
     * - Background: Digital Sport (Deep navy, electric blue, subtle cyan)
     */
    fun resetVendorBrandingToDefault(context: Context) {
        saveVendorBrandingAndAppearance(
            context = context,
            brandName = NEXUS_METER_BRAND_NAME,
            meterFontOption = MeterFontOption.DIGITAL_METER,
            meterBackgroundDesign = MeterBackgroundDesign.DIGITAL_SPORT,
            tagline = NEXUS_METER_TAGLINE
        )
    }

    fun colorThemeForBackgroundDesign(design: MeterBackgroundDesign): LogoColorTheme {
        return when (design) {
            MeterBackgroundDesign.PREMIUM_CHARCOAL -> LogoColorTheme.TAXI_YELLOW_CHARCOAL
            MeterBackgroundDesign.GLASS_PREMIUM -> LogoColorTheme.MIDNIGHT_NAVY_CYAN
            MeterBackgroundDesign.DIGITAL_SPORT -> LogoColorTheme.DIGITAL_SPORT_NAVY_CYAN
            MeterBackgroundDesign.PLATINUM_MINIMAL -> LogoColorTheme.ROYAL_SAPPHIRE_GOLD
            MeterBackgroundDesign.MIDNIGHT_NEON -> LogoColorTheme.IMPERIAL_PURPLE_GOLD
            MeterBackgroundDesign.EXECUTIVE_GOLD -> LogoColorTheme.OBSIDIAN_BLACK_AMBER
        }
    }

    fun updateGlobalLogoStyle(
        context: Context,
        colorTheme: LogoColorTheme,
        fontStyle: LogoFontStyle,
        useDistinctVendorColors: Boolean = _logoStyleState.value.useDistinctVendorColors,
        clearVendorOverrides: Boolean = true
    ) {
        ensureInitialized(context)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
            .putString(KEY_GLOBAL_COLOR_THEME, colorTheme.id)
            .putString(KEY_GLOBAL_FONT_STYLE, fontStyle.id)
            .putBoolean(KEY_USE_Distinct_VENDOR_COLORS, useDistinctVendorColors)

        if (clearVendorOverrides) {
            vendorColorOverrides.clear()
            vendorFontOverrides.clear()
            prefs.all.keys
                .filter { it.startsWith(KEY_VENDOR_COLOR_PREFIX) || it.startsWith(KEY_VENDOR_FONT_PREFIX) }
                .forEach { editor.remove(it) }
        }
        editor.apply()

        _logoStyleState.value = _logoStyleState.value.copy(
            globalColorTheme = colorTheme,
            globalFontStyle = fontStyle,
            useDistinctVendorColors = useDistinctVendorColors,
            revision = _logoStyleState.value.revision + 1
        )
    }

    fun setVendorLogoStyle(
        context: Context,
        vendorId: String,
        colorTheme: LogoColorTheme,
        fontStyle: LogoFontStyle
    ) {
        ensureInitialized(context)
        val cleanId = vendorId.ifBlank { DEFAULT_VENDOR_ID }
        vendorColorOverrides[cleanId] = colorTheme
        vendorFontOverrides[cleanId] = fontStyle

        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("$KEY_VENDOR_COLOR_PREFIX$cleanId", colorTheme.id)
            .putString("$KEY_VENDOR_FONT_PREFIX$cleanId", fontStyle.id)
            .apply()

        _logoStyleState.value = _logoStyleState.value.copy(
            revision = _logoStyleState.value.revision + 1
        )
    }

    fun resolveColorThemeForVendor(vendorId: String?, vendorName: String): LogoColorTheme {
        val cleanId = vendorId?.takeIf { it.isNotBlank() } ?: slugForName(vendorName)
        vendorColorOverrides[cleanId]?.let { return it }

        val currentState = _logoStyleState.value
        if (isGetTaxiVendor(cleanId, vendorName) || !currentState.useDistinctVendorColors) {
            return currentState.globalColorTheme
        }

        val palette = listOf(
            LogoColorTheme.DIGITAL_SPORT_NAVY_CYAN,
            LogoColorTheme.ROYAL_SAPPHIRE_GOLD,
            LogoColorTheme.EMERALD_LUXE_GOLD,
            LogoColorTheme.MIDNIGHT_NAVY_CYAN,
            LogoColorTheme.IMPERIAL_PURPLE_GOLD,
            LogoColorTheme.OBSIDIAN_BLACK_AMBER,
            LogoColorTheme.TEAL_OCEAN_SUNBURST,
            LogoColorTheme.BURGUNDY_CHAMPAGNE,
            LogoColorTheme.COBALT_ELECTRIC_GOLD
        )
        val idx = TWENTY_VENDOR_NAMES.indexOfFirst { it.equals(vendorName.trim(), ignoreCase = true) }
        val hashIndex = if (idx >= 0) idx else kotlin.math.abs(cleanId.hashCode())
        return palette[hashIndex % palette.size]
    }

    fun resolveFontStyleForVendor(vendorId: String?, vendorName: String): LogoFontStyle {
        val cleanId = vendorId?.takeIf { it.isNotBlank() } ?: slugForName(vendorName)
        vendorFontOverrides[cleanId]?.let { return it }
        return _logoStyleState.value.globalFontStyle
    }

    private fun resolveTypeface(context: Context?, fontStyle: LogoFontStyle): Typeface {
        cachedTypefaces[fontStyle.fontResId]?.let { return it }
        if (context != null) {
            val loaded = runCatching {
                ResourcesCompat.getFont(context, fontStyle.fontResId)
            }.getOrNull()
            if (loaded != null) {
                val boldStyled = Typeface.create(loaded, Typeface.BOLD)
                cachedTypefaces[fontStyle.fontResId] = boldStyled
                return boldStyled
            }
        }
        return Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
    }

    /**
     * Extracts a 1-2 letter monogram initial from any vendor/business name for the geometric emblem.
     */
    fun extractBrandMonogram(vendorName: String): String {
        val clean = vendorName.trim().ifBlank { NEXUS_METER_BRAND_NAME }
        val words = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            words.size >= 2 -> {
                val c1 = words.first().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar() ?: 'N'
                val c2 = words.last().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar() ?: 'M'
                "$c1$c2"
            }
            words.size == 1 -> {
                val w = words[0].filter { it.isLetterOrDigit() }.uppercase(Locale.US)
                when {
                    w.length >= 2 -> w.substring(0, 2)
                    w.length == 1 -> w
                    else -> "NM"
                }
            }
            else -> "NM"
        }
    }

    data class BuiltInVendorSpec(
        val vendorId: String,
        val vendorName: String,
        val logoAsset: String,
        val sortOrder: Int
    )

    data class SplitVendorParts(
        val firstPartWhite: String,
        val secondPartYellow: String
    )

    /**
     * Exact 20 vendor names in Title Case as specified by the user.
     * No suffixes are added or removed.
     */
    val TWENTY_VENDOR_NAMES: List<String> = listOf(
        "Hello City",
        "Sri Vaari",
        "Quick Taxi",
        "SGS Travels",
        "Yellow Go Taxi",
        "Get Cabs",
        "Sandhya Cabs",
        "Shobi Travels",
        "Sivam Taxi",
        "C Taxi",
        "B Taxi",
        "Nashita Cabs",
        "Kovai Holidays",
        "Covai Call Taxi",
        "Surya Cabs",
        "Om Muruga Taxi",
        "Helen Cabs",
        "I Taxi",
        "Anandhaa Cabs",
        "Sai Cabs"
    )

    fun slugForName(name: String): String {
        return name.trim()
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
    }

    fun slugForVendorName(name: String): String = slugForName(name)

    fun assetPathForVendorName(name: String): String {
        if (name.equals(GET_TAXI_VENDOR_NAME, ignoreCase = true) || name.equals(NEXUS_METER_BRAND_NAME, ignoreCase = true)) {
            return GET_TAXI_LOGO_ASSET
        }
        val slug = slugForName(name)
        return "assets/vendor_logos/vendor_logo_${slug}.svg"
    }

    fun assetPathForVendor(vendorId: String?, vendorName: String): String {
        return if (isGetTaxiVendor(vendorId, vendorName)) {
            GET_TAXI_LOGO_ASSET
        } else {
            assetPathForVendorName(vendorName)
        }
    }

    val BUILT_IN_TWENTY_VENDORS: List<BuiltInVendorSpec> = TWENTY_VENDOR_NAMES.mapIndexed { index, name ->
        val slug = slugForName(name)
        BuiltInVendorSpec(
            vendorId = slug,
            vendorName = name,
            logoAsset = "assets/vendor_logos/vendor_logo_${slug}.svg",
            sortOrder = index + 1
        )
    }

    fun defaultGetTaxiProfile(): VendorProfileEntity {
        val activeBrand = _logoStyleState.value.activeVendorBrandName.ifBlank { NEXUS_METER_BRAND_NAME }
        return VendorProfileEntity(
            vendorId = GET_TAXI_VENDOR_ID,
            vendorName = activeBrand,
            logoAsset = GET_TAXI_LOGO_ASSET,
            contactNumber = "",
            businessAddress = "No. 286, Diwan Bahadur Road, R.S. Puram, Coimbatore",
            email = "",
            gstin = "",
            invoiceDisplayDetails = "",
            isActive = true,
            isOriginalGetTaxi = true,
            sortOrder = 0
        )
    }

    /**
     * Returns the complete initial seed list: Default primary vendor (sortOrder 0) + all 20 vendors (sortOrder 1..20).
     * Does not fabricate contact numbers, addresses, emails, or GSTINs.
     */
    fun buildInitialSeedVendors(): List<VendorProfileEntity> {
        val getTaxiDefault = defaultGetTaxiProfile()

        val twentyEntities = BUILT_IN_TWENTY_VENDORS.map { spec ->
            VendorProfileEntity(
                vendorId = spec.vendorId,
                vendorName = spec.vendorName,
                logoAsset = spec.logoAsset,
                contactNumber = "",
                businessAddress = "",
                email = "",
                gstin = "",
                invoiceDisplayDetails = "",
                isActive = true,
                isOriginalGetTaxi = false,
                sortOrder = spec.sortOrder
            )
        }

        return listOf(getTaxiDefault) + twentyEntities
    }

    fun buildInitialVendorEntities(): List<VendorProfileEntity> = buildInitialSeedVendors()

    fun isGetTaxiVendor(vendorId: String?, vendorName: String?): Boolean {
        if (vendorId == GET_TAXI_VENDOR_ID || vendorId == NEXUS_METER_VENDOR_ID) return true
        val cleaned = vendorName?.trim() ?: ""
        return cleaned.equals(GET_TAXI_VENDOR_NAME, ignoreCase = true) ||
            cleaned.equals(NEXUS_METER_BRAND_NAME, ignoreCase = true) ||
            cleaned.equals(_logoStyleState.value.activeVendorBrandName, ignoreCase = true)
    }

    fun buildVendorInvoiceNumber(vendorName: String, tripNumber: String): String {
        val initials = vendorName.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "NM" }
        val suffix = tripNumber.removePrefix("GTM-").removePrefix("NXM-").ifBlank { "0001" }
        return "$initials-$suffix"
    }

    /**
     * Splits a vendor name into (primaryPart, accentPart) for the unified badge logo.
     */
    fun splitBrandWords(vendorName: String): Pair<String, String> {
        val trimmed = vendorName.trim().ifBlank { NEXUS_METER_BRAND_NAME }
        val words = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            words.size >= 2 -> {
                val firstPart = words.dropLast(1).joinToString(" ")
                val lastPart = words.last()
                Pair(firstPart, lastPart)
            }
            words.size == 1 -> {
                val word = words[0]
                if (word.length <= 2) {
                    Pair(word, "")
                } else {
                    val mid = (word.length + 1) / 2
                    Pair(word.substring(0, mid), word.substring(mid))
                }
            }
            else -> Pair("NEXUS", "METER")
        }
    }

    fun splitVendorNameParts(vendorName: String): SplitVendorParts {
        val (first, second) = splitBrandWords(vendorName)
        return SplitVendorParts(first, second)
    }

    fun generateSvgMarkup(vendorName: String): String = generateVendorSvgXml(vendorName)

    /**
     * Creates the horizontal rounded-rectangle badge path for the logo.
     */
    fun createBadgeTrapezoidPath(width: Float, height: Float): Path {
        val path = Path()
        val cornerRadius = height * 0.22f
        val rectF = RectF(
            width * 0.02f,
            height * 0.04f,
            width * 0.98f,
            height * 0.96f
        )
        path.addRoundRect(rectF, cornerRadius, cornerRadius, Path.Direction.CW)
        return path
    }

    /**
     * Renders a Bitmap for PDF invoices or image export using the active color theme and font style.
     */
    fun renderVendorLogoBitmap(
        context: Context,
        vendorId: String?,
        vendorName: String,
        widthPx: Int = 440,
        heightPx: Int = 180
    ): Bitmap {
        ensureInitialized(context)
        val effectiveName = resolveDisplayBrandName(vendorName, context)
        val bmp = Bitmap.createBitmap(widthPx.coerceAtLeast(120), heightPx.coerceAtLeast(50), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawTemplatedVendorLogoOnCanvas(
            canvas = canvas,
            vendorName = effectiveName,
            width = bmp.width.toFloat(),
            height = bmp.height.toFloat(),
            context = context,
            vendorId = vendorId
        )
        return bmp
    }

    /**
     * Draws the auto-generated logo-style brand identity onto an Android Canvas.
     * Combines a geometric emblem + monogram initial on the left with a dual-tone typographic
     * brand wordmark and dynamic accent sweep on the right. Works 100% offline.
     */
    fun drawTemplatedVendorLogoOnCanvas(
        canvas: Canvas,
        vendorName: String,
        width: Float,
        height: Float,
        context: Context? = null,
        vendorId: String? = null,
        overrideColorTheme: LogoColorTheme? = null,
        overrideFontStyle: LogoFontStyle? = null
    ) {
        if (context != null) {
            ensureInitialized(context)
        }
        val effectiveBrandName = vendorName.trim().ifBlank { getActiveVendorBrandName(context) }
        val colorTheme = overrideColorTheme ?: resolveColorThemeForVendor(vendorId, effectiveBrandName)
        val fontStyle = overrideFontStyle ?: resolveFontStyleForVendor(vendorId, effectiveBrandName)

        val badgePath = createBadgeTrapezoidPath(width, height)

        // 1. Rich gradient fill for the badge container
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                0f,
                0f,
                width,
                height,
                colorTheme.bgStartInt,
                colorTheme.bgEndInt,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(badgePath, badgePaint)

        // 2. Metallic/neon accent border around the badge
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTheme.accentTextInt
            alpha = 115
            style = Paint.Style.STROKE
            strokeWidth = (height * 0.026f).coerceAtLeast(1.5f)
        }
        canvas.drawPath(badgePath, borderPaint)

        // 3. Geometric Emblem Crest on the Left (Hexagon/Diamond Shield + Monogram Initials)
        val emblemCenterX = width * 0.175f
        val emblemCenterY = height * 0.50f
        val emblemRadius = (height * 0.31f).coerceAtMost(width * 0.115f)

        val hexPath = Path()
        val innerHexPath = Path()
        val sides = 6
        for (i in 0 until sides) {
            val angleRad = Math.toRadians((60.0 * i) - 30.0)
            val ox = emblemCenterX + (emblemRadius * cos(angleRad)).toFloat()
            val oy = emblemCenterY + (emblemRadius * sin(angleRad)).toFloat()
            val ix = emblemCenterX + (emblemRadius * 0.80f * cos(angleRad)).toFloat()
            val iy = emblemCenterY + (emblemRadius * 0.80f * sin(angleRad)).toFloat()
            if (i == 0) {
                hexPath.moveTo(ox, oy)
                innerHexPath.moveTo(ix, iy)
            } else {
                hexPath.lineTo(ox, oy)
                innerHexPath.lineTo(ix, iy)
            }
        }
        hexPath.close()
        innerHexPath.close()

        val emblemFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTheme.bgEndInt
            alpha = 235
            style = Paint.Style.FILL
        }
        canvas.drawPath(hexPath, emblemFillPaint)

        val emblemOuterStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTheme.accentTextInt
            style = Paint.Style.STROKE
            strokeWidth = (height * 0.032f).coerceAtLeast(1.5f)
        }
        canvas.drawPath(hexPath, emblemOuterStroke)

        val emblemInnerStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTheme.primaryTextInt
            alpha = 110
            style = Paint.Style.STROKE
            strokeWidth = (height * 0.015f).coerceAtLeast(1.0f)
        }
        canvas.drawPath(innerHexPath, emblemInnerStroke)

        val resolvedTypeface = resolveTypeface(context, fontStyle)
        val monogram = extractBrandMonogram(effectiveBrandName)
        val monogramPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = resolvedTypeface
            color = colorTheme.accentTextInt
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
            textSize = emblemRadius * (if (monogram.length == 1) 1.05f else 0.78f)
        }
        val monoMetrics = monogramPaint.fontMetrics
        val monoBaselineY = emblemCenterY - (monoMetrics.ascent + monoMetrics.descent) / 2f
        canvas.drawText(monogram, emblemCenterX, monoBaselineY, monogramPaint)

        // 4. Dual-tone Typographic Brand Wordmark on the Right
        val (rawWhitePart, rawYellowPart) = splitBrandWords(effectiveBrandName)
        val whitePart = if (fontStyle.isAllCaps) rawWhitePart.uppercase(Locale.US) else rawWhitePart
        val yellowPart = if (fontStyle.isAllCaps) rawYellowPart.uppercase(Locale.US) else rawYellowPart

        val textAreaLeft = width * 0.31f
        val textAreaRight = width * 0.93f
        val maxUsableWidth = (textAreaRight - textAreaLeft).coerceAtLeast(width * 0.55f)
        val spaceGap = if (yellowPart.isNotEmpty()) width * 0.025f else 0f

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = resolvedTypeface
            textSkewX = fontStyle.skewX
            style = Paint.Style.FILL
            isFakeBoldText = true
        }

        var fontSize = height * 0.34f
        val minFontSize = height * 0.14f

        while (fontSize > minFontSize) {
            textPaint.textSize = fontSize
            val w1 = textPaint.measureText(whitePart)
            val w2 = if (yellowPart.isNotEmpty()) textPaint.measureText(yellowPart) else 0f
            if (w1 + spaceGap + w2 <= maxUsableWidth) {
                break
            }
            fontSize -= 1.2f
        }
        textPaint.textSize = fontSize

        val w1 = textPaint.measureText(whitePart)
        val w2 = if (yellowPart.isNotEmpty()) textPaint.measureText(yellowPart) else 0f
        val totalTextWidth = w1 + spaceGap + w2

        val startX = textAreaLeft + ((maxUsableWidth - totalTextWidth).coerceAtLeast(0f) / 2f)
        val baselineY = height * 0.54f

        // Primary wordmark part
        textPaint.color = colorTheme.primaryTextInt
        canvas.drawText(whitePart, startX, baselineY, textPaint)

        // Accent wordmark part
        if (yellowPart.isNotEmpty()) {
            textPaint.color = colorTheme.accentTextInt
            canvas.drawText(yellowPart, startX + w1 + spaceGap, baselineY, textPaint)
        }

        // 5. Sleek accent underline + SMART TAXI METER micro-tagline
        val underlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTheme.accentTextInt
            style = Paint.Style.STROKE
            strokeWidth = (height * 0.038f).coerceAtLeast(2.0f)
            strokeCap = Paint.Cap.ROUND
        }

        val lineStartX = startX
        val lineEndX = (startX + totalTextWidth).coerceAtMost(textAreaRight)
        val lineY = height * 0.67f
        val curvePeakY = height * 0.64f

        val underlinePath = Path().apply {
            moveTo(lineStartX, lineY)
            quadTo((lineStartX + lineEndX) / 2f, curvePeakY, lineEndX, lineY)
        }
        canvas.drawPath(underlinePath, underlinePaint)

        if (height >= 40f) {
            val taglineText = _logoStyleState.value.activeVendorTagline.ifBlank { NEXUS_METER_TAGLINE }.uppercase(Locale.US)
            val taglinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                color = colorTheme.primaryTextInt
                alpha = 185
                textAlign = Paint.Align.CENTER
                textSize = (height * 0.135f).coerceIn(7f, 18f)
                letterSpacing = 0.14f
            }
            canvas.drawText(taglineText, (lineStartX + lineEndX) / 2f, height * 0.855f, taglinePaint)
        }
    }

    /**
     * Generates a standalone SVG string for a vendor logo using its color theme, monogram emblem, and font family.
     */
    fun generateVendorSvgXml(
        vendorName: String,
        colorTheme: LogoColorTheme = resolveColorThemeForVendor(null, vendorName),
        fontStyle: LogoFontStyle = resolveFontStyleForVendor(null, vendorName)
    ): String {
        val (whitePart, yellowPart) = splitBrandWords(vendorName)
        val monogram = extractBrandMonogram(vendorName)
        val charCount = vendorName.trim().length
        val fontSize = when {
            charCount <= 7 -> 64
            charCount <= 10 -> 54
            charCount <= 13 -> 46
            else -> 38
        }
        val escapedWhite = whitePart
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        val escapedYellow = yellowPart
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")

        return """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 600 260" width="600" height="260">
              <defs>
                <linearGradient id="badgeGrad" x1="0%" y1="0%" x2="100%" y2="100%">
                  <stop offset="0%" stop-color="${colorTheme.bgStartHex}"/>
                  <stop offset="100%" stop-color="${colorTheme.bgEndHex}"/>
                </linearGradient>
              </defs>
              <rect x="15" y="10" width="570" height="240" rx="48" ry="48" fill="url(#badgeGrad)" stroke="${colorTheme.accentTextHex}" stroke-opacity="0.45" stroke-width="4"/>
              <polygon points="105,58 165,93 165,163 105,198 45,163 45,93" fill="${colorTheme.bgEndHex}" stroke="${colorTheme.accentTextHex}" stroke-width="5"/>
              <text x="105" y="143" text-anchor="middle" font-family="${fontStyle.svgFontFamily}" font-weight="bold" font-size="44" fill="${colorTheme.accentTextHex}">$monogram</text>
              <text x="370" y="138" text-anchor="middle" font-family="${fontStyle.svgFontFamily}" font-weight="bold" font-style="italic" font-size="$fontSize">
                <tspan fill="${colorTheme.primaryTextHex}">$escapedWhite</tspan><tspan fill="${colorTheme.accentTextHex}"> $escapedYellow</tspan>
              </text>
              <path d="M 205 174 Q 370 162 535 172" fill="none" stroke="${colorTheme.accentTextHex}" stroke-width="8" stroke-linecap="round"/>
              <text x="370" y="212" text-anchor="middle" font-family="sans-serif" font-weight="bold" font-size="18" letter-spacing="3" fill="${colorTheme.primaryTextHex}" fill-opacity="0.75">$NEXUS_METER_TAGLINE</text>
            </svg>
        """.trimIndent()
    }
}
