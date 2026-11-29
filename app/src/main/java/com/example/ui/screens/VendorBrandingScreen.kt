package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.MeterDesignBackgroundBox
import com.example.ui.components.VendorLogoBadge
import com.example.ui.components.rememberMeterFontFamily
import com.example.ui.theme.LocalGetTaxiColors
import com.example.util.VendorLogoRenderer
import com.example.util.VendorLogoRenderer.MeterBackgroundDesign
import com.example.util.VendorLogoRenderer.MeterFontOption
import com.example.viewmodel.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VendorBrandingScreen(
    settingsViewModel: SettingsViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalGetTaxiColors.current

    LaunchedEffect(context) {
        VendorLogoRenderer.ensureInitialized(context)
    }

    val styleState by VendorLogoRenderer.logoStyleState.collectAsStateWithLifecycle()

    var brandNameInput by remember(styleState.activeVendorBrandName) {
        mutableStateOf(styleState.activeVendorBrandName)
    }
    var isEditingBrandName by remember { mutableStateOf(true) }
    var selectedFontOption by remember(styleState.meterFontOption) {
        mutableStateOf(styleState.meterFontOption)
    }
    var selectedBackgroundDesign by remember(styleState.meterBackgroundDesign) {
        mutableStateOf(styleState.meterBackgroundDesign)
    }
    var statusBannerText by remember { mutableStateOf<String?>(null) }

    val previewBrandName = brandNameInput.trim().ifBlank { VendorLogoRenderer.NEXUS_METER_BRAND_NAME }
    val previewMonogram = remember(previewBrandName) {
        VendorLogoRenderer.extractBrandMonogram(previewBrandName)
    }
    val previewColorTheme = remember(selectedBackgroundDesign) {
        VendorLogoRenderer.colorThemeForBackgroundDesign(selectedBackgroundDesign)
    }
    val previewLogoFont = remember(selectedFontOption) {
        VendorLogoRenderer.LogoFontStyle.fromMeterFontOption(selectedFontOption)
    }
    val activeMeterFontFamily = rememberMeterFontFamily(selectedFontOption)

    fun saveAllBrandingChanges(toastMessage: String = "Vendor Branding & Appearance saved") {
        val cleanBrand = brandNameInput.trim().ifBlank { VendorLogoRenderer.NEXUS_METER_BRAND_NAME }
        brandNameInput = cleanBrand
        VendorLogoRenderer.saveVendorBrandingAndAppearance(
            context = context,
            brandName = cleanBrand,
            meterFontOption = selectedFontOption,
            meterBackgroundDesign = selectedBackgroundDesign,
            tagline = VendorLogoRenderer.NEXUS_METER_TAGLINE
        )
        settingsViewModel.saveWhiteLabelBranding(
            brandName = cleanBrand,
            meterFontId = selectedFontOption.id,
            meterBackgroundId = selectedBackgroundDesign.id
        )
        statusBannerText = "$toastMessage ($cleanBrand • ${selectedFontOption.displayName} • ${selectedBackgroundDesign.displayName})"
        Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
    }

    fun resetToDefaultBranding() {
        brandNameInput = VendorLogoRenderer.NEXUS_METER_BRAND_NAME
        selectedFontOption = MeterFontOption.DIGITAL_METER
        selectedBackgroundDesign = MeterBackgroundDesign.DIGITAL_SPORT
        isEditingBrandName = true
        VendorLogoRenderer.resetVendorBrandingToDefault(context)
        settingsViewModel.resetWhiteLabelBrandingToDefault()
        statusBannerText = "Reset to default: NEXUS METER • Digital Meter • Digital Sport"
        Toast.makeText(context, "Reset to NEXUS METER defaults", Toast.LENGTH_SHORT).show()
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Vendor Branding & Appearance",
                            fontWeight = FontWeight.Black,
                            fontSize = 17.sp,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "White-Label Brand Identity • Fonts • Meter Themes",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.primaryAccent
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("vendor_branding_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.textPrimary
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = { resetToDefaultBranding() },
                        modifier = Modifier.testTag("vendor_branding_top_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Reset to Default",
                            tint = colors.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Reset",
                            color = colors.primaryAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            statusBannerText?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF064E3B),
                    border = BorderStroke(1.dp, Color(0xFF10B981)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF34D399),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = msg,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // =========================================================================
            // SECTION 1: DYNAMIC WHITE-LABEL VENDOR BRANDING & LIVE LOGO GENERATOR
            // =========================================================================
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = colors.surface),
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Storefront,
                                contentDescription = null,
                                tint = colors.primaryAccent,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "1. WHITE-LABEL VENDOR IDENTITY",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = colors.primaryAccent,
                                    letterSpacing = 0.8.sp
                                )
                                Text(
                                    text = "Offline auto-generated emblem & typographic logo",
                                    fontSize = 11.sp,
                                    color = colors.textSecondary
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.primaryAccent.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, colors.primaryAccent.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "Emblem: $previewMonogram",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.primaryAccent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Live Logo Preview Panel
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF040914),
                                        Color(0xFF0B1833)
                                    )
                                )
                            )
                            .border(
                                1.dp,
                                Color(selectedBackgroundDesign.primaryAccentInt).copy(alpha = 0.45f),
                                RoundedCornerShape(16.dp)
                            )
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = Color(selectedBackgroundDesign.primaryAccentInt),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "LIVE AUTO-GENERATED LOGO PREVIEW",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF93C5FD),
                                letterSpacing = 1.2.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        VendorLogoBadge(
                            vendorId = VendorLogoRenderer.slugForName(previewBrandName),
                            vendorName = previewBrandName,
                            height = 68.dp,
                            width = 210.dp,
                            overrideColorTheme = previewColorTheme,
                            overrideFontStyle = previewLogoFont,
                            testTag = "vendor_branding_live_logo_preview"
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "$previewBrandName • ${VendorLogoRenderer.NEXUS_METER_TAGLINE}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }

                    // Business / Vendor Name Input
                    OutlinedTextField(
                        value = brandNameInput,
                        onValueChange = { brandNameInput = it },
                        enabled = isEditingBrandName,
                        label = { Text("Business / Vendor Name") },
                        placeholder = { Text(VendorLogoRenderer.NEXUS_METER_BRAND_NAME) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_vendor_brand_name"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.primaryAccent,
                            unfocusedBorderColor = colors.border,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary,
                            disabledTextColor = colors.textPrimary.copy(alpha = 0.8f),
                            disabledBorderColor = colors.border
                        )
                    )

                    // Action Buttons: Save Branding, Edit Branding, Reset to Default
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                isEditingBrandName = false
                                saveAllBrandingChanges("Vendor Branding Saved")
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primaryAccent,
                                contentColor = colors.onPrimaryAccent
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.1f)
                                .testTag("button_save_vendor_branding")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Save,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Save Branding",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                isEditingBrandName = true
                                Toast.makeText(context, "Ready to edit Vendor Name", Toast.LENGTH_SHORT).show()
                            },
                            border = BorderStroke(1.dp, colors.primaryAccent),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(0.95f)
                                .testTag("button_edit_vendor_branding")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = colors.primaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Edit Branding",
                                color = colors.primaryAccent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { resetToDefaultBranding() },
                        border = BorderStroke(1.dp, colors.border),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("button_reset_vendor_branding")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Reset to Default (NEXUS METER • Digital Meter • Digital Sport)",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // =========================================================================
            // LIVE COMBINED METER DASHBOARD PREVIEW (FONT + BACKGROUND + BRAND)
            // =========================================================================
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = colors.surface),
                border = BorderStroke(1.5.dp, Color(selectedBackgroundDesign.primaryAccentInt).copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                MeterDesignBackgroundBox(
                    design = selectedBackgroundDesign,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("live_meter_combined_preview")
                ) {
                    val primaryTextCol = Color(selectedBackgroundDesign.primaryTextInt)
                    val secondaryTextCol = Color(selectedBackgroundDesign.secondaryTextInt)
                    val accentCol = Color(selectedBackgroundDesign.primaryAccentInt)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = previewBrandName.uppercase(),
                                fontFamily = activeMeterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = accentCol,
                                letterSpacing = 1.sp
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = accentCol.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, accentCol.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "${selectedBackgroundDesign.displayName} • ${selectedFontOption.displayName}",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = primaryTextCol,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "LIVE METER INTERFACE PREVIEW",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = secondaryTextCol,
                            letterSpacing = 1.4.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))

                        Row(verticalAlignment = Alignment.Top) {
                            Text(
                                text = "₹",
                                fontFamily = activeMeterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                color = accentCol,
                                modifier = Modifier.padding(top = 6.dp, end = 4.dp)
                            )
                            Text(
                                text = "485.00",
                                fontFamily = activeMeterFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 46.sp,
                                color = primaryTextCol,
                                letterSpacing = selectedFontOption.letterSpacingSp.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PreviewMetricPill(
                                label = "DISTANCE",
                                value = "14.80 km",
                                fontFamily = activeMeterFontFamily,
                                textColor = primaryTextCol,
                                labelColor = secondaryTextCol,
                                accentColor = accentCol,
                                surfaceColor = Color(selectedBackgroundDesign.cardSurfaceInt),
                                modifier = Modifier.weight(1f)
                            )
                            PreviewMetricPill(
                                label = "WAIT TIME",
                                value = "08m 20s",
                                fontFamily = activeMeterFontFamily,
                                textColor = primaryTextCol,
                                labelColor = secondaryTextCol,
                                accentColor = accentCol,
                                surfaceColor = Color(selectedBackgroundDesign.cardSurfaceInt),
                                modifier = Modifier.weight(1f)
                            )
                            PreviewMetricPill(
                                label = "DURATION",
                                value = "24m 10s",
                                fontFamily = activeMeterFontFamily,
                                textColor = primaryTextCol,
                                labelColor = secondaryTextCol,
                                accentColor = accentCol,
                                surfaceColor = Color(selectedBackgroundDesign.cardSurfaceInt),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // =========================================================================
            // SECTION 2: PREMIUM FONT CUSTOMIZATION (6 DISTINCT FONTS)
            // =========================================================================
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = colors.surface),
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.FontDownload,
                            contentDescription = null,
                            tint = colors.primaryAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "2. PREMIUM FONT CUSTOMIZATION (6 STYLES)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                color = colors.primaryAccent,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = "Applies directly to real meter fare amounts, distance & timers",
                                fontSize = 11.sp,
                                color = colors.textSecondary
                            )
                        }
                    }

                    MeterFontOption.entries.forEach { fontOption ->
                        val isSelected = fontOption == selectedFontOption
                        val optionFontFamily = rememberMeterFontFamily(fontOption)

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                colors.primaryAccent.copy(alpha = 0.14f)
                            } else {
                                colors.surfaceElevated
                            },
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) colors.primaryAccent else colors.border
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedFontOption = fontOption
                                    saveAllBrandingChanges("Font updated to ${fontOption.displayName}")
                                }
                                .testTag("meter_font_option_${fontOption.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = fontOption.displayName,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = colors.textPrimary
                                        )
                                        if (fontOption == MeterFontOption.DEFAULT) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = colors.primaryAccent.copy(alpha = 0.2f)
                                            ) {
                                                Text(
                                                    text = "DEFAULT",
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = colors.primaryAccent,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = fontOption.subtitle,
                                        fontSize = 11.sp,
                                        color = colors.textSecondary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "14.80 km • 24m 10s • $previewBrandName",
                                        fontFamily = optionFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textPrimary.copy(alpha = 0.85f)
                                    )
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "₹485.00",
                                        fontFamily = optionFontFamily,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 20.sp,
                                        color = if (isSelected) colors.primaryAccent else colors.textPrimary,
                                        letterSpacing = fontOption.letterSpacingSp.sp
                                    )
                                    if (isSelected) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected",
                                                tint = colors.primaryAccent,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = "Active",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.primaryAccent
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // SECTION 3: PREMIUM METER BACKGROUND CUSTOMIZATION (6 DESIGNS)
            // =========================================================================
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = colors.surface),
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Wallpaper,
                            contentDescription = null,
                            tint = colors.primaryAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "3. METER BACKGROUND DESIGNS (6 THEMES)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                color = colors.primaryAccent,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = "Select a dashboard appearance with live miniature preview",
                                fontSize = 11.sp,
                                color = colors.textSecondary
                            )
                        }
                    }

                    MeterBackgroundDesign.entries.forEach { bgDesign ->
                        val isSelected = bgDesign == selectedBackgroundDesign
                        val designPrimaryText = Color(bgDesign.primaryTextInt)
                        val designSecondaryText = Color(bgDesign.secondaryTextInt)
                        val designAccent = Color(bgDesign.primaryAccentInt)

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Transparent,
                            border = BorderStroke(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) designAccent else colors.border
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    selectedBackgroundDesign = bgDesign
                                    saveAllBrandingChanges("Background updated to ${bgDesign.displayName}")
                                }
                                .testTag("meter_bg_option_${bgDesign.id}")
                        ) {
                            MeterDesignBackgroundBox(
                                design = bgDesign,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = bgDesign.displayName,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Black,
                                                color = designPrimaryText
                                            )
                                            if (bgDesign == MeterBackgroundDesign.DEFAULT) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = designAccent.copy(alpha = 0.22f)
                                                ) {
                                                    Text(
                                                        text = "DEFAULT",
                                                        fontSize = 8.sp,
                                                        fontWeight = FontWeight.Black,
                                                        color = designAccent,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = bgDesign.subtitle,
                                            fontSize = 11.sp,
                                            color = designSecondaryText,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "₹485.00",
                                            fontFamily = activeMeterFontFamily,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 18.sp,
                                            color = designPrimaryText
                                        )
                                        Text(
                                            text = "14.80 km",
                                            fontFamily = activeMeterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = designAccent
                                        )
                                        if (isSelected) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Surface(
                                                shape = CircleShape,
                                                color = designAccent
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = "Selected Background",
                                                    tint = if (bgDesign.isLightAppearance) Color.White else Color(0xFF040814),
                                                    modifier = Modifier
                                                        .padding(3.dp)
                                                        .size(12.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewMetricPill(
    label: String,
    value: String,
    fontFamily: androidx.compose.ui.text.font.FontFamily,
    textColor: Color,
    labelColor: Color,
    accentColor: Color,
    surfaceColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(surfaceColor.copy(alpha = 0.78f))
            .border(1.dp, accentColor.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            color = labelColor,
            letterSpacing = 0.6.sp
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontFamily = fontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}
