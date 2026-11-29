package com.example

import com.example.data.database.TripEntity
import com.example.data.model.ExtraChargeItem
import com.example.util.FareCalculator
import com.example.util.PdfGenerator
import com.example.util.SangamTariffCalculator
import com.example.util.SangamTariffConfig
import com.example.util.SangamTariffConfig.DirectMeterCategory
import com.example.util.SangamTariffConfig.DirectMeterTariffSnapshot
import com.example.util.VoiceAnnouncementManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class CreateBillUnitTest {

    @Test
    fun `local bill calculates 100 base plus 10km at 30 per km equals 400 via existing tariff engine`() {
        val snapshot = DirectMeterTariffSnapshot(
            localBaseFare = 100.0,
            localPerKmRate = 30.0,
            waitingChargePerMin = 2.0
        )
        val input = SangamTariffCalculator.TripCalculationInput(
            tripType = SangamTariffConfig.SangamTripType.LOCAL_NORMAL,
            distanceKm = 10.0,
            waitingMinutes = 0.0,
            meterMode = SangamTariffConfig.METER_MODE_DIRECT,
            directCategory = DirectMeterCategory.LOCAL,
            directTariffSnapshot = snapshot
        )

        val breakdown = SangamTariffCalculator.calculateTripFareAndSettlement(input)

        assertEquals(0, BigDecimal("400.00").compareTo(breakdown.customerBillTotal))
        assertTrue(breakdown.isDirectMeter)
        assertEquals(DirectMeterCategory.LOCAL, breakdown.directCategory)
        assertTrue(breakdown.lineItems.any { it.label == "Base Fare" && it.amount.compareTo(BigDecimal("100.00")) == 0 })
        assertTrue(breakdown.lineItems.any { it.label == "Distance Charge" && it.amount.compareTo(BigDecimal("300.00")) == 0 })
    }

    @Test
    fun `local bill dynamically respects custom saved tariff snapshot rates`() {
        val customSnapshot = DirectMeterTariffSnapshot(
            localBaseFare = 120.0,
            localPerKmRate = 25.0,
            waitingChargePerMin = 3.0
        )
        // ₹120 + (8 km × ₹25 = ₹200) + (10 min × ₹3 = ₹30) + ₹40 Toll = ₹390
        val input = SangamTariffCalculator.TripCalculationInput(
            tripType = SangamTariffConfig.SangamTripType.LOCAL_NORMAL,
            distanceKm = 8.0,
            waitingMinutes = 10.0,
            extraChargeItems = listOf(ExtraChargeItem(label = "Toll", amount = 40.0)),
            meterMode = SangamTariffConfig.METER_MODE_DIRECT,
            directCategory = DirectMeterCategory.LOCAL,
            directTariffSnapshot = customSnapshot
        )
        val breakdown = SangamTariffCalculator.calculateTripFareAndSettlement(input)
        assertEquals(0, BigDecimal("390.00").compareTo(breakdown.customerBillTotal))
    }

    @Test
    fun `hourly rental bill applies 5 minute grace rule included km and extra km`() {
        val snapshot = DirectMeterTariffSnapshot(
            hourlyBaseFare = 375.0,
            hourlyIncludedKm = 10.0,
            hourlyExtraKmRate = 20.0
        )
        // 2h 04m -> within 5-min grace -> 2 billed hours (20 km included)
        val billedHoursWithinGrace = FareCalculator.calculateBillableHours((2 * 3600L) + (4 * 60L)).toInt()
        assertEquals(2, billedHoursWithinGrace)

        // 2h 06m -> past 5-min grace -> 3 billed hours (30 km included)
        val billedHoursPastGrace = FareCalculator.calculateBillableHours((2 * 3600L) + (6 * 60L)).toInt()
        assertEquals(3, billedHoursPastGrace)

        // 2 billed hours, 25 km run -> 2 × ₹375 = ₹750 + 5 extra km × ₹20 = ₹100 -> ₹850
        val input = SangamTariffCalculator.TripCalculationInput(
            tripType = SangamTariffConfig.SangamTripType.HOURLY_RENTAL,
            distanceKm = 25.0,
            packageHours = billedHoursWithinGrace,
            meterMode = SangamTariffConfig.METER_MODE_DIRECT,
            directCategory = DirectMeterCategory.HOURLY_RENTAL,
            directTariffSnapshot = snapshot
        )
        val breakdown = SangamTariffCalculator.calculateTripFareAndSettlement(input)
        assertEquals(0, BigDecimal("850.00").compareTo(breakdown.customerBillTotal))
    }

    @Test
    fun `outstation bill uses outstation tariff and manual additional charges without auto waiting`() {
        val snapshot = DirectMeterTariffSnapshot(
            outstationBaseFare = 300.0,
            outstationPerKmRate = 30.0,
            waitingChargePerMin = 5.0
        )
        val extras = listOf(
            ExtraChargeItem(label = "Toll", amount = 120.0),
            ExtraChargeItem(label = "Parking", amount = 50.0)
        )
        // ₹300 + (50 × ₹30 = ₹1500) + ₹170 = ₹1970; waitingMinutes must be ignored
        val input = SangamTariffCalculator.TripCalculationInput(
            tripType = SangamTariffConfig.SangamTripType.OUTSTATION_ONE_WAY,
            distanceKm = 50.0,
            waitingMinutes = 45.0,
            extraChargeItems = extras,
            meterMode = SangamTariffConfig.METER_MODE_DIRECT,
            directCategory = DirectMeterCategory.OUTSTATION,
            directTariffSnapshot = snapshot
        )
        val breakdown = SangamTariffCalculator.calculateTripFareAndSettlement(input)
        assertEquals(0, BigDecimal("1970.00").compareTo(breakdown.customerBillTotal))
        assertFalse(breakdown.lineItems.any { it.label.contains("Waiting", ignoreCase = true) })
    }

    @Test
    fun `manual bill payment status markers encode and decode cleanly without touching cc`() {
        val unpaidTrip = TripEntity(
            tripNumber = "GTM-20261122-0001",
            vendorInvoiceNumber = "GT-INV-20261122-0001",
            startTime = 1700000000000L,
            endTime = 1700003600000L,
            distanceKm = 10.0,
            durationSeconds = 3600L,
            waitingSeconds = 0L,
            totalFare = 400.0,
            startLatitude = 0.0,
            startLongitude = 0.0,
            endLatitude = 0.0,
            endLongitude = 0.0,
            passengerNotes = PdfGenerator.encodeManualBillMarker(isPaid = false)
        )
        assertTrue(PdfGenerator.isManualCreatedBill(unpaidTrip))
        assertFalse(PdfGenerator.isManualBillPaid(unpaidTrip))

        val paidTrip = unpaidTrip.copy(passengerNotes = PdfGenerator.encodeManualBillMarker(isPaid = true))
        assertTrue(PdfGenerator.isManualCreatedBill(paidTrip))
        assertTrue(PdfGenerator.isManualBillPaid(paidTrip))

        val normalMeterTrip = unpaidTrip.copy(passengerNotes = "")
        assertFalse(PdfGenerator.isManualCreatedBill(normalMeterTrip))
        assertFalse(PdfGenerator.isManualBillPaid(normalMeterTrip))
    }

    @Test
    fun `voice announcement manager maps tamil start and end raw audio resource names`() {
        assertEquals("trip_start_ta", VoiceAnnouncementManager.rawResourceNameForEvent(isTripStart = true))
        assertEquals("trip_end_ta", VoiceAnnouncementManager.rawResourceNameForEvent(isTripStart = false))
        assertEquals(VoiceAnnouncementManager.LANG_TA, VoiceAnnouncementManager.normalizeLanguageCode("TA"))
        assertEquals(VoiceAnnouncementManager.LANG_EN, VoiceAnnouncementManager.normalizeLanguageCode("en"))
    }
}
