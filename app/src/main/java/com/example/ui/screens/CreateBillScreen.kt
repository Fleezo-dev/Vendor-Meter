package com.example.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.database.TripEntity
import com.example.data.model.ExtraChargeItem
import com.example.data.model.ServiceType
import com.example.ui.theme.LocalGetTaxiColors
import com.example.util.FareCalculator
import com.example.util.PdfGenerator
import com.example.util.SangamTariffCalculator
import com.example.util.SangamTariffConfig
import com.example.util.SangamTariffConfig.DirectMeterCategory
import com.example.util.ShareUtils
import com.example.viewmodel.MeterViewModel
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateBillScreen(
    viewModel: MeterViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalGetTaxiColors.current
    val coroutineScope = rememberCoroutineScope()

    val driverProfile by viewModel.driverProfile.collectAsStateWithLifecycle()
    val selectedVendor by viewModel.selectedVendor.collectAsStateWithLifecycle()
    val tariffSnapshot by viewModel.directMeterTariffSnapshot.collectAsStateWithLifecycle()

    // Unique Trip ID & Invoice Number reserved from ViewModel/Room
    var tripNumber by remember { mutableStateOf("") }
    var invoiceNumber by remember { mutableStateOf("") }
    var isReservingIds by remember { mutableStateOf(true) }

    // Trip Info state
    var selectedCategory by remember { mutableStateOf(DirectMeterCategory.LOCAL) }
    var pickupTimeMs by remember { mutableLongStateOf(System.currentTimeMillis() - 3600_000L) }
    var dropTimeMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var pickupLocation by remember { mutableStateOf("") }
    var dropLocation by remember { mutableStateOf("") }
    var distanceInput by remember { mutableStateOf("") }
    var waitingMinutesInput by remember { mutableStateOf("") }

    // Customer Info state
    var customerName by remember { mutableStateOf("") }
    var customerMobile by remember { mutableStateOf("") }
    var customerAddress by remember { mutableStateOf("") }

    // Itemized Additional Charges state
    var extraCharges by remember { mutableStateOf<List<ExtraChargeItem>>(emptyList()) }
    var newExtraLabel by remember { mutableStateOf("") }
    var newExtraAmount by remember { mutableStateOf("") }

    // Payment Status (defaults to UNPAID; PAID stamp only when user explicitly selects PAID)
    var isPaid by remember { mutableStateOf(false) }

    // Generated PDF state
    var generatedPdfFile by remember { mutableStateOf<File?>(null) }
    var isGenerating by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.loadDriverProfile()
        isReservingIds = true
        val (reservedTripNo, reservedInvNo) = viewModel.reserveUniqueBillIdentifiers()
        tripNumber = reservedTripNo
        invoiceNumber = reservedInvNo
        isReservingIds = false
    }

    BackHandler(onBack = onNavigateBack)

    val dateTimeFormatter = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }
    val dateOnlyFormatter = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }
    val timeOnlyFormatter = remember { SimpleDateFormat("hh:mm a", Locale.US) }

    val parsedDistanceKm = remember(distanceInput) {
        distanceInput.trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    }
    val parsedWaitingMinutes = remember(waitingMinutesInput, selectedCategory) {
        if (selectedCategory == DirectMeterCategory.LOCAL) {
            waitingMinutesInput.trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        } else {
            0.0
        }
    }
    val durationSeconds = remember(pickupTimeMs, dropTimeMs) {
        ((dropTimeMs - pickupTimeMs) / 1000L).coerceAtLeast(0L)
    }
    val billedHours = remember(durationSeconds) {
        FareCalculator.calculateBillableHours(durationSeconds).toInt().coerceAtLeast(1)
    }

    // Authoritative fare calculation using existing SangamTariffCalculator + SettingsRepository tariff snapshot
    val calculationInput = remember(
        selectedCategory,
        parsedDistanceKm,
        billedHours,
        parsedWaitingMinutes,
        extraCharges,
        tariffSnapshot
    ) {
        val mappedTripType = when (selectedCategory) {
            DirectMeterCategory.LOCAL -> SangamTariffConfig.SangamTripType.LOCAL_NORMAL
            DirectMeterCategory.HOURLY_RENTAL -> SangamTariffConfig.SangamTripType.HOURLY_RENTAL
            DirectMeterCategory.OUTSTATION -> SangamTariffConfig.SangamTripType.OUTSTATION_ONE_WAY
        }
        SangamTariffCalculator.TripCalculationInput(
            tripType = mappedTripType,
            distanceKm = parsedDistanceKm,
            packageHours = billedHours,
            waitingMinutes = parsedWaitingMinutes,
            extraChargeItems = extraCharges,
            meterMode = SangamTariffConfig.METER_MODE_DIRECT,
            directCategory = selectedCategory,
            directTariffSnapshot = tariffSnapshot
        )
    }

    val breakdown = remember(calculationInput) {
        SangamTariffCalculator.calculateTripFareAndSettlement(calculationInput)
    }

    // Invalidate previous PDF preview badge if key inputs change so user knows to regenerate
    LaunchedEffect(
        selectedCategory,
        pickupTimeMs,
        dropTimeMs,
        pickupLocation,
        dropLocation,
        distanceInput,
        waitingMinutesInput,
        customerName,
        customerMobile,
        customerAddress,
        extraCharges,
        isPaid
    ) {
        generatedPdfFile = null
    }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.primaryAccent,
        unfocusedBorderColor = colors.border,
        focusedLabelColor = colors.primaryAccent,
        unfocusedLabelColor = colors.textSecondary,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        cursorColor = colors.primaryAccent
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "CREATE BILL",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = if (invoiceNumber.isNotBlank()) "INVOICE $invoiceNumber" else "${com.example.util.VendorLogoRenderer.getActiveVendorBrandName(context)} A4 INVOICE",
                            color = colors.textSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("create_bill_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.primaryAccent
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        },
        containerColor = colors.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. UNIQUE IDENTIFIERS CARD
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.surface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bill_identifiers_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "INVOICE NUMBER",
                                color = colors.textSecondary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = if (isReservingIds) "Generating..." else invoiceNumber,
                                color = colors.primaryAccent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.testTag("bill_invoice_number_text")
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "TRIP ID",
                                color = colors.textSecondary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = if (isReservingIds) "Generating..." else tripNumber,
                                color = colors.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.testTag("bill_trip_id_text")
                            )
                        }
                    }
                }

                // 2. TRIP TYPE SELECTOR
                BillSectionCard(title = "TRIP TYPE") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DirectMeterCategory.entries.forEach { category ->
                            val isSelected = selectedCategory == category
                            Surface(
                                color = if (isSelected) colors.primaryAccent else colors.surfaceElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isSelected) colors.primaryAccent else colors.border
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clickable { selectedCategory = category }
                                    .testTag("create_bill_type_${category.id.lowercase(Locale.US)}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = category.displayName,
                                        color = if (isSelected) colors.onPrimaryAccent else colors.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Active Tariff Summary from SettingsRepository (never hardcoded)
                    Surface(
                        color = colors.surfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "APPLICABLE ${selectedCategory.displayName.uppercase(Locale.US)} TARIFF",
                                color = colors.yellowText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.7.sp
                            )
                            when (selectedCategory) {
                                DirectMeterCategory.LOCAL -> {
                                    TariffInfoRow("Base Fare", formatCurrency(tariffSnapshot.localBaseFare))
                                    TariffInfoRow("Per-Kilometer Rate", "${formatCurrency(tariffSnapshot.localPerKmRate)} / km")
                                    if (tariffSnapshot.waitingChargePerMin > 0.0) {
                                        TariffInfoRow("Waiting Rate (Optional)", "${formatCurrency(tariffSnapshot.waitingChargePerMin)} / min")
                                    }
                                }
                                DirectMeterCategory.HOURLY_RENTAL -> {
                                    TariffInfoRow("Hourly Base Rate", "${formatCurrency(tariffSnapshot.hourlyBaseFare)} / hr")
                                    TariffInfoRow("Included Distance", "${formatKmNumber(tariffSnapshot.hourlyIncludedKm)} km / hr")
                                    TariffInfoRow("Extra Distance Rate", "${formatCurrency(tariffSnapshot.hourlyExtraKmRate)} / km")
                                    TariffInfoRow(
                                        "Billed Slab (5-min grace)",
                                        "$billedHours hr (${formatKmNumber(billedHours * tariffSnapshot.hourlyIncludedKm)} km included)"
                                    )
                                }
                                DirectMeterCategory.OUTSTATION -> {
                                    TariffInfoRow("Outstation Base Fare", formatCurrency(tariffSnapshot.outstationBaseFare))
                                    TariffInfoRow("Per-Kilometer Rate", "${formatCurrency(tariffSnapshot.outstationPerKmRate)} / km")
                                }
                            }
                        }
                    }
                }

                // 3. JOURNEY & SCHEDULE
                BillSectionCard(title = "JOURNEY & SCHEDULE") {
                    DateTimePickerRow(
                        label = "Pickup Date & Time",
                        formattedValue = dateTimeFormatter.format(Date(pickupTimeMs)),
                        onClick = {
                            showDateTimePicker(context, pickupTimeMs) { updatedMs ->
                                pickupTimeMs = updatedMs
                                if (dropTimeMs < updatedMs) {
                                    dropTimeMs = updatedMs
                                }
                            }
                        },
                        testTag = "pickup_datetime_button"
                    )

                    OutlinedTextField(
                        value = pickupLocation,
                        onValueChange = { pickupLocation = it },
                        label = { Text("Pickup Location") },
                        placeholder = { Text("Enter pickup address or landmark") },
                        leadingIcon = {
                            Icon(Icons.Default.MyLocation, contentDescription = null, tint = colors.greenSuccess)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        colors = textFieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pickup_location_input")
                    )

                    DateTimePickerRow(
                        label = "Drop Date & Time",
                        formattedValue = dateTimeFormatter.format(Date(dropTimeMs)),
                        onClick = {
                            showDateTimePicker(context, dropTimeMs) { updatedMs ->
                                dropTimeMs = updatedMs
                            }
                        },
                        testTag = "drop_datetime_button"
                    )

                    if (dropTimeMs < pickupTimeMs) {
                        Text(
                            text = "Drop time should be equal to or after Pickup time.",
                            color = colors.redDanger,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    OutlinedTextField(
                        value = dropLocation,
                        onValueChange = { dropLocation = it },
                        label = { Text("Drop Location") },
                        placeholder = { Text("Enter drop address or destination") },
                        leadingIcon = {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = colors.redDanger)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        colors = textFieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("drop_location_input")
                    )

                    OutlinedTextField(
                        value = distanceInput,
                        onValueChange = { input ->
                            if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                                distanceInput = input
                            }
                        },
                        label = { Text("Kilometers Run (km)") },
                        placeholder = { Text("0.0") },
                        leadingIcon = {
                            Icon(Icons.Default.Route, contentDescription = null, tint = colors.primaryAccent)
                        },
                        suffix = { Text("km", color = colors.textSecondary, fontWeight = FontWeight.Bold) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = textFieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("distance_input")
                    )

                    if (selectedCategory == DirectMeterCategory.LOCAL && tariffSnapshot.waitingChargePerMin > 0.0) {
                        OutlinedTextField(
                            value = waitingMinutesInput,
                            onValueChange = { input ->
                                if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                                    waitingMinutesInput = input
                                }
                            },
                            label = { Text("Waiting Time (Optional, mins)") },
                            placeholder = { Text("0") },
                            leadingIcon = {
                                Icon(Icons.Default.Timer, contentDescription = null, tint = colors.textSecondary)
                            },
                            suffix = { Text("min", color = colors.textSecondary, fontWeight = FontWeight.Bold) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = textFieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("waiting_minutes_input")
                        )
                    }

                    if (selectedCategory == DirectMeterCategory.HOURLY_RENTAL) {
                        val durMins = durationSeconds / 60L
                        val hrsPart = durMins / 60L
                        val minsPart = durMins % 60L
                        Text(
                            text = "Trip Duration: ${hrsPart}h ${minsPart}m • Billed Hours: $billedHours hr (includes ${formatKmNumber(billedHours * tariffSnapshot.hourlyIncludedKm)} km)",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // 4. CUSTOMER INFORMATION
                BillSectionCard(title = "CUSTOMER INFORMATION") {
                    OutlinedTextField(
                        value = customerName,
                        onValueChange = { customerName = it },
                        label = { Text("Customer Name") },
                        placeholder = { Text("Enter customer full name") },
                        leadingIcon = {
                            Icon(Icons.Default.Person, contentDescription = null, tint = colors.primaryAccent)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        colors = textFieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customer_name_input")
                    )

                    OutlinedTextField(
                        value = customerMobile,
                        onValueChange = { input ->
                            if (input.length <= 15) customerMobile = input
                        },
                        label = { Text("Customer Mobile Number") },
                        placeholder = { Text("Enter phone number") },
                        leadingIcon = {
                            Icon(Icons.Default.Phone, contentDescription = null, tint = colors.primaryAccent)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        colors = textFieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customer_mobile_input")
                    )

                    OutlinedTextField(
                        value = customerAddress,
                        onValueChange = { customerAddress = it },
                        label = { Text("Customer Address") },
                        placeholder = { Text("Enter customer address") },
                        leadingIcon = {
                            Icon(Icons.Default.Home, contentDescription = null, tint = colors.primaryAccent)
                        },
                        minLines = 2,
                        maxLines = 3,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        colors = textFieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customer_address_input")
                    )
                }

                // 5. DRIVER & VEHICLE INFORMATION (AUTO-LOADED FROM DRIVER PROFILE)
                BillSectionCard(title = "DRIVER & VEHICLE PROFILE (AUTO-FILLED)") {
                    val profile = driverProfile
                    val hasAnyDriverInfo = profile != null && (
                        profile.driverName.isNotBlank() ||
                            profile.driverMobile.isNotBlank() ||
                            profile.vehicleNumber.isNotBlank() ||
                            profile.vehicleModel.isNotBlank()
                        )
                    TariffInfoRow("Company / Vendor", selectedVendor.vendorName.ifBlank { SangamTariffConfig.VENDOR_NAME })
                    if (selectedVendor.contactNumber.isNotBlank()) {
                        TariffInfoRow("Company Contact", selectedVendor.contactNumber)
                    }
                    if (hasAnyDriverInfo && profile != null) {
                        if (profile.driverName.isNotBlank()) {
                            TariffInfoRow("Driver Name", profile.driverName)
                        }
                        if (profile.driverMobile.isNotBlank()) {
                            TariffInfoRow("Driver Mobile", profile.driverMobile)
                        }
                        if (profile.vehicleNumber.isNotBlank()) {
                            TariffInfoRow("Vehicle Reg. No.", profile.vehicleNumber)
                        }
                        val modelAndType = listOf(profile.vehicleModel.trim(), profile.vehicleType.trim())
                            .filter { it.isNotBlank() }
                            .joinToString(" • ")
                        if (modelAndType.isNotBlank()) {
                            TariffInfoRow("Vehicle Model / Type", modelAndType)
                        }
                    } else {
                        Text(
                            text = "No Driver Profile saved yet. Update Driver Profile from the home bar to auto-fill driver name, phone, and vehicle details on bills.",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        )
                    }
                }

                // 6. ADDITIONAL CHARGES (OPTIONAL, ITEMIZED)
                BillSectionCard(title = "ADDITIONAL CHARGES (OPTIONAL)") {
                    val quickChargePresets = remember {
                        listOf(
                            "Toll",
                            "Parking",
                            "Permit",
                            SangamTariffConfig.EXTRA_LABEL_OUTSIDE_CITY,
                            SangamTariffConfig.EXTRA_LABEL_NIGHT_ALLOWANCE,
                            "Additional Waiting"
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        quickChargePresets.forEach { preset ->
                            SuggestionChip(
                                onClick = { newExtraLabel = preset },
                                label = {
                                    Text(
                                        text = preset,
                                        fontSize = 11.sp,
                                        color = colors.textPrimary
                                    )
                                },
                                border = BorderStroke(1.dp, colors.border),
                                colors = SuggestionChipDefaults.suggestionChipColors(
                                    containerColor = colors.surfaceElevated
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newExtraLabel,
                            onValueChange = { newExtraLabel = it },
                            label = { Text("Charge Label") },
                            placeholder = { Text("e.g. Toll") },
                            singleLine = true,
                            colors = textFieldColors,
                            modifier = Modifier
                                .weight(1.35f)
                                .testTag("extra_charge_label_input")
                        )
                        OutlinedTextField(
                            value = newExtraAmount,
                            onValueChange = { input ->
                                if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                                    newExtraAmount = input
                                }
                            },
                            label = { Text("₹ Amount") },
                            placeholder = { Text("0") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = textFieldColors,
                            modifier = Modifier
                                .weight(0.9f)
                                .testTag("extra_charge_amount_input")
                        )
                        FilledIconButton(
                            onClick = {
                                val amt = newExtraAmount.trim().toDoubleOrNull() ?: 0.0
                                if (amt <= 0.0) {
                                    Toast.makeText(context, "Enter an amount greater than ₹0", Toast.LENGTH_SHORT).show()
                                    return@FilledIconButton
                                }
                                val label = newExtraLabel.trim().ifBlank { "Additional Charge" }
                                extraCharges = extraCharges + ExtraChargeItem(label = label, amount = amt)
                                newExtraLabel = ""
                                newExtraAmount = ""
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = colors.primaryAccent,
                                contentColor = colors.onPrimaryAccent
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("add_extra_charge_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add Additional Charge")
                        }
                    }

                    if (extraCharges.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            extraCharges.forEach { item ->
                                Surface(
                                    color = colors.surfaceElevated,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, colors.border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = item.label,
                                            color = colors.textPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = formatCurrency(item.amount),
                                            color = colors.primaryAccent,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                        IconButton(
                                            onClick = { extraCharges = extraCharges.filterNot { it.id == item.id } },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remove ${item.label}",
                                                tint = colors.redDanger,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 7. FARE CALCULATION BREAKDOWN & LIVE TOTAL
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.meterDisplayBg),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.5.dp, colors.primaryAccent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "FARE CALCULATION BREAKDOWN",
                            color = colors.yellowText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        )
                        HorizontalDivider(color = colors.border)
                        breakdown.lineItems.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.label,
                                        color = colors.textPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (item.detail.isNotBlank()) {
                                        Text(
                                            text = item.detail,
                                            color = colors.textSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                                Text(
                                    text = SangamTariffCalculator.formatRupees(item.amount),
                                    color = colors.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                        HorizontalDivider(color = colors.border)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "FINAL BILL AMOUNT",
                                    color = colors.textSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = if (isPaid) "PAID (Green Stamp on PDF)" else "UNPAID",
                                    color = if (isPaid) colors.greenSuccess else colors.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = SangamTariffCalculator.formatRupees(breakdown.customerBillTotal),
                                color = if (colors.isDark) colors.yellowHighlight else colors.primaryAccent,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.testTag("total_fare_display")
                            )
                        }
                    }
                }

                // 8. PAYMENT STATUS SELECTION (EXPLICIT PAID STAMP CONTROL)
                BillSectionCard(title = "PAYMENT STATUS") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val unpaidSelected = !isPaid
                        Surface(
                            color = if (unpaidSelected) colors.surfaceElevated else colors.background,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (unpaidSelected) 2.dp else 1.dp,
                                color = if (unpaidSelected) colors.primaryAccent else colors.border
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clickable { isPaid = false }
                                .testTag("payment_status_unpaid")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = if (unpaidSelected) colors.primaryAccent else colors.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "UNPAID",
                                    color = if (unpaidSelected) colors.textPrimary else colors.textSecondary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        Surface(
                            color = if (isPaid) colors.greenSuccess.copy(alpha = 0.16f) else colors.background,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (isPaid) 2.dp else 1.dp,
                                color = if (isPaid) colors.greenSuccess else colors.border
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clickable { isPaid = true }
                                .testTag("payment_status_paid")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = if (isPaid) colors.greenSuccess else colors.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "MARK PAID",
                                    color = if (isPaid) colors.greenSuccess else colors.textSecondary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                    Text(
                        text = if (isPaid) {
                            "A green circular PAID rubber stamp will appear clearly on the generated A4 PDF invoice."
                        } else {
                            "Default status is UNPAID. Select MARK PAID only after payment is received to add the green PAID stamp to the PDF."
                        },
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }

                // 9. SAVE & GENERATE A4 PDF ACTION
                Button(
                    onClick = {
                        if (isReservingIds || isGenerating) return@Button
                        if (dropTimeMs < pickupTimeMs) {
                            Toast.makeText(context, "Drop Date & Time cannot be earlier than Pickup Date & Time", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (distanceInput.isNotBlank() && distanceInput.trim().toDoubleOrNull() == null) {
                            Toast.makeText(context, "Please enter a valid kilometer value", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        isGenerating = true
                        coroutineScope.launch {
                            try {
                                val finalTripNo = tripNumber.ifBlank {
                                    viewModel.reserveUniqueBillIdentifiers().also {
                                        tripNumber = it.first
                                        invoiceNumber = it.second
                                    }.first
                                }
                                val finalInvoiceNo = invoiceNumber.ifBlank {
                                    "GT-INV-${SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())}-0001"
                                }
                                val nowMs = System.currentTimeMillis()
                                val profile = driverProfile
                                val vendor = selectedVendor
                                val serviceType = when (selectedCategory) {
                                    DirectMeterCategory.LOCAL -> ServiceType.LOCAL
                                    DirectMeterCategory.HOURLY_RENTAL -> ServiceType.RENTAL
                                    DirectMeterCategory.OUTSTATION -> ServiceType.OUTSTATION
                                }
                                val serializedExtras = ExtraChargeItem.serialize(extraCharges)
                                val extrasSum = ExtraChargeItem.totalAmount(extraCharges)
                                val waitSeconds = (parsedWaitingMinutes * 60.0).toLong()

                                val baseEntity = TripEntity(
                                    tripNumber = finalTripNo,
                                    startTime = pickupTimeMs,
                                    endTime = dropTimeMs,
                                    distanceKm = parsedDistanceKm,
                                    durationSeconds = durationSeconds,
                                    waitingSeconds = waitSeconds,
                                    totalFare = breakdown.customerBillTotal.toDouble(),
                                    startLatitude = 0.0,
                                    startLongitude = 0.0,
                                    endLatitude = 0.0,
                                    endLongitude = 0.0,
                                    customerName = customerName.trim(),
                                    customerMobile = customerMobile.trim(),
                                    customerAddress = customerAddress.trim(),
                                    driverName = profile?.driverName?.trim().orEmpty(),
                                    driverMobile = profile?.driverMobile?.trim().orEmpty(),
                                    vehicleNumber = profile?.vehicleNumber?.trim().orEmpty(),
                                    vehicleModel = profile?.vehicleModel?.trim().orEmpty(),
                                    vehicleType = profile?.vehicleType?.trim().orEmpty(),
                                    passengerNotes = PdfGenerator.encodeManualBillMarker(isPaid),
                                    pickupAddress = pickupLocation.trim(),
                                    dropAddress = dropLocation.trim(),
                                    baseFare = when (selectedCategory) {
                                        DirectMeterCategory.LOCAL -> tariffSnapshot.localBaseFare
                                        DirectMeterCategory.HOURLY_RENTAL -> tariffSnapshot.hourlyBaseFare
                                        DirectMeterCategory.OUTSTATION -> tariffSnapshot.outstationBaseFare
                                    },
                                    farePerKm = when (selectedCategory) {
                                        DirectMeterCategory.LOCAL -> tariffSnapshot.localPerKmRate
                                        DirectMeterCategory.HOURLY_RENTAL -> tariffSnapshot.hourlyExtraKmRate
                                        DirectMeterCategory.OUTSTATION -> tariffSnapshot.outstationPerKmRate
                                    },
                                    waitFarePerMin = if (selectedCategory == DirectMeterCategory.LOCAL) tariffSnapshot.waitingChargePerMin else 0.0,
                                    currency = SangamTariffConfig.CURRENCY_SYMBOL,
                                    serviceType = serviceType.id,
                                    rentalBaseHours = billedHours.toDouble(),
                                    rentalBaseKm = tariffSnapshot.hourlyIncludedKm,
                                    rentalBaseFare = tariffSnapshot.hourlyBaseFare,
                                    rentalExtraKmRate = tariffSnapshot.hourlyExtraKmRate,
                                    billableHours = billedHours.toLong(),
                                    outstationRatePerKm = tariffSnapshot.outstationPerKmRate,
                                    outstationAdditionalCharges = extrasSum,
                                    extraChargesJson = serializedExtras,
                                    invoiceTimestamp = nowMs,
                                    invoiceDateText = dateOnlyFormatter.format(Date(nowMs)),
                                    invoiceTimeText = timeOnlyFormatter.format(Date(nowMs)),
                                    vendorId = vendor.vendorId.ifBlank { SangamTariffConfig.VENDOR_ID },
                                    vendorName = vendor.vendorName.ifBlank { SangamTariffConfig.VENDOR_NAME },
                                    vendorLogoAsset = vendor.logoAsset.ifBlank { "drawable/get_taxi_header_logo" },
                                    vendorContactNumber = vendor.contactNumber,
                                    vendorBusinessAddress = vendor.businessAddress,
                                    vendorEmail = vendor.email,
                                    vendorGstin = vendor.gstin,
                                    vendorInvoiceDetails = vendor.invoiceDisplayDetails,
                                    vendorInvoiceNumber = finalInvoiceNo,
                                    meterMode = SangamTariffConfig.METER_MODE_DIRECT,
                                    directCategoryId = selectedCategory.id,
                                    directTariffSnapshotJson = tariffSnapshot.toJson()
                                )

                                val savedTrip = viewModel.saveCreatedBill(
                                    tripEntity = baseEntity,
                                    input = calculationInput,
                                    breakdown = breakdown,
                                    isPaid = isPaid
                                )
                                val pdfFile = PdfGenerator.generateCustomBillPdf(
                                    context = context,
                                    trip = savedTrip,
                                    breakdown = breakdown,
                                    isPaid = isPaid
                                )
                                generatedPdfFile = pdfFile
                                Toast.makeText(
                                    context,
                                    "A4 PDF Invoice $finalInvoiceNo generated & saved",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } catch (e: Exception) {
                                Toast.makeText(
                                    context,
                                    "Failed to generate PDF: ${e.message ?: "Unknown error"}",
                                    Toast.LENGTH_LONG
                                ).show()
                            } finally {
                                isGenerating = false
                            }
                        }
                    },
                    enabled = !isReservingIds && !isGenerating,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primaryAccent,
                        contentColor = colors.onPrimaryAccent
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("generate_pdf_button")
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = colors.onPrimaryAccent
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("GENERATING A4 PDF...", fontWeight = FontWeight.Black, fontSize = 14.sp)
                    } else {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("SAVE & GENERATE A4 PDF INVOICE", fontWeight = FontWeight.Black, fontSize = 14.sp)
                    }
                }

                // 10. PDF READY ACTIONS (VIEW / SHARE / CREATE NEW BILL)
                val readyPdf = generatedPdfFile
                if (readyPdf != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = colors.surface),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, colors.greenSuccess),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pdf_ready_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .background(colors.greenSuccess.copy(alpha = 0.16f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = colors.greenSuccess,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "A4 PDF Invoice Ready",
                                        color = colors.textPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                    Text(
                                        text = "${readyPdf.name} • ${if (isPaid) "PAID Stamp Included" else "UNPAID"}",
                                        color = colors.textSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { openPdfFile(context, readyPdf) },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, colors.primaryAccent),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("view_pdf_button")
                                ) {
                                    Icon(Icons.Default.Visibility, contentDescription = null, tint = colors.primaryAccent, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("VIEW PDF", color = colors.primaryAccent, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                }

                                Button(
                                    onClick = {
                                        ShareUtils.sharePdf(
                                            context = context,
                                            file = readyPdf,
                                            title = "GET TAXI Invoice $invoiceNumber"
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.greenSuccess,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("share_pdf_button")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("SHARE PDF", fontWeight = FontWeight.Black, fontSize = 12.sp)
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    coroutineScope.launch {
                                        isReservingIds = true
                                        val (newTripNo, newInvNo) = viewModel.reserveUniqueBillIdentifiers()
                                        tripNumber = newTripNo
                                        invoiceNumber = newInvNo
                                        isReservingIds = false
                                        val now = System.currentTimeMillis()
                                        pickupTimeMs = now - 3600_000L
                                        dropTimeMs = now
                                        pickupLocation = ""
                                        dropLocation = ""
                                        distanceInput = ""
                                        waitingMinutesInput = ""
                                        customerName = ""
                                        customerMobile = ""
                                        customerAddress = ""
                                        extraCharges = emptyList()
                                        newExtraLabel = ""
                                        newExtraAmount = ""
                                        isPaid = false
                                        generatedPdfFile = null
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, colors.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("create_new_bill_button")
                            ) {
                                Icon(Icons.Default.AddCircleOutline, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("CREATE ANOTHER NEW BILL", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun BillSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalGetTaxiColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                color = colors.yellowText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.8.sp
            )
            content()
        }
    }
}

@Composable
private fun TariffInfoRow(label: String, value: String) {
    val colors = LocalGetTaxiColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            color = colors.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun DateTimePickerRow(
    label: String,
    formattedValue: String,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = LocalGetTaxiColors.current
    Surface(
        color = colors.surfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.Event,
                    contentDescription = null,
                    tint = colors.primaryAccent,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = label,
                        color = colors.textSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = formattedValue,
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Text(
                text = "CHANGE",
                color = colors.primaryAccent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}

private fun showDateTimePicker(
    context: Context,
    initialTimeMs: Long,
    onSelected: (Long) -> Unit
) {
    val cal = Calendar.getInstance().apply { timeInMillis = initialTimeMs }
    DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            TimePickerDialog(
                context,
                { _, hourOfDay, minute ->
                    val updated = Calendar.getInstance().apply {
                        set(Calendar.YEAR, year)
                        set(Calendar.MONTH, month)
                        set(Calendar.DAY_OF_MONTH, dayOfMonth)
                        set(Calendar.HOUR_OF_DAY, hourOfDay)
                        set(Calendar.MINUTE, minute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    onSelected(updated.timeInMillis)
                },
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE),
                false
            ).show()
        },
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH),
        cal.get(Calendar.DAY_OF_MONTH)
    ).show()
}

private fun openPdfFile(context: Context, file: File) {
    try {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(viewIntent, "Open PDF Invoice"))
    } catch (_: Exception) {
        Toast.makeText(context, "No PDF viewer found. Use Share PDF to send or open.", Toast.LENGTH_SHORT).show()
    }
}

private fun formatCurrency(value: Double): String {
    return String.format(Locale.US, "₹%.2f", value.coerceAtLeast(0.0))
}

private fun formatKmNumber(value: Double): String {
    return if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.2f", value)
}
