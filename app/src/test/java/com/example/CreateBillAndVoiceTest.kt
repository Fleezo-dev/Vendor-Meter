package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.DriverProfileEntity
import com.example.data.database.TripDatabase
import com.example.data.database.TripEntity
import com.example.data.model.ExtraChargeItem
import com.example.data.model.ServiceType
import com.example.util.FareCalculator
import com.example.util.PdfGenerator
import com.example.util.SangamTariffCalculator
import com.example.util.SangamTariffConfig
import com.example.util.SangamTariffConfig.DirectMeterCategory
import com.example.util.SangamTariffConfig.DirectMeterTariffSnapshot
import com.example.util.VoiceAnnouncementManager
import com.example.viewmodel.MeterViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CreateBillAndVoiceTest {

    @Test
    fun `local create bill fare matches tariff engine example 100 base plus 10km at 30 per km equals 400`() {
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
    fun `hourly rental create bill applies 5 minute grace rule included km and extra km`() {
        val snapshot = DirectMeterTariffSnapshot(
            hourlyBaseFare = 375.0,
            hourlyIncludedKm = 10.0,
            hourlyExtraKmRate = 20.0
        )
        // 2 hours 4 minutes (within 5-min grace) -> 2 billed hours -> 20 km included
        val durationSecWithinGrace = (2 * 3600L) + (4 * 60L)
        val billedHours = FareCalculator.calculateBillableHours(durationSecWithinGrace).toInt()
        assertEquals(2, billedHours)

        // 25 km run -> 5 extra km × ₹20 = ₹100; 2 × ₹375 = ₹750; total = ₹850
        val input = SangamTariffCalculator.TripCalculationInput(
            tripType = SangamTariffConfig.SangamTripType.HOURLY_RENTAL,
            distanceKm = 25.0,
            packageHours = billedHours,
            meterMode = SangamTariffConfig.METER_MODE_DIRECT,
            directCategory = DirectMeterCategory.HOURLY_RENTAL,
            directTariffSnapshot = snapshot
        )
        val breakdown = SangamTariffCalculator.calculateTripFareAndSettlement(input)
        assertEquals(0, BigDecimal("850.00").compareTo(breakdown.customerBillTotal))
    }

    @Test
    fun `outstation create bill uses outstation tariff and manual additional charges without auto waiting`() {
        val snapshot = DirectMeterTariffSnapshot(
            outstationBaseFare = 300.0,
            outstationPerKmRate = 30.0,
            waitingChargePerMin = 5.0 // Must NOT be auto-applied to Outstation
        )
        val extras = listOf(
            ExtraChargeItem(label = "Toll", amount = 120.0),
            ExtraChargeItem(label = "Parking", amount = 50.0)
        )
        // ₹300 + (50 km × ₹30 = ₹1500) + ₹170 extras = ₹1970
        val input = SangamTariffCalculator.TripCalculationInput(
            tripType = SangamTariffConfig.SangamTripType.OUTSTATION_ONE_WAY,
            distanceKm = 50.0,
            waitingMinutes = 45.0, // Should be ignored for Outstation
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
    fun `unique trip id and invoice number never duplicate and are preserved on save and reload`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = TripDatabase.getDatabase(app)
        db.tripDao().saveDriverProfile(
            DriverProfileEntity(
                driverName = "Arun Kumar",
                driverMobile = "9876543210",
                vehicleNumber = "TN 37 AB 1234",
                vehicleModel = "Swift Dzire",
                vehicleType = "Sedan"
            )
        )

        val viewModel = MeterViewModel(app)
        val (trip1, inv1) = viewModel.reserveUniqueBillIdentifiers()
        val (trip2, inv2) = viewModel.reserveUniqueBillIdentifiers()

        assertTrue(trip1.startsWith("GTM-"))
        assertTrue(inv1.startsWith("NM-INV-") || inv1.startsWith("GT-INV-"))
        assertNotEquals("Consecutive Trip IDs must be unique", trip1, trip2)
        assertNotEquals("Consecutive Invoice Numbers must be unique", inv1, inv2)

        val snapshot = DirectMeterTariffSnapshot(localBaseFare = 100.0, localPerKmRate = 30.0)
        val input = SangamTariffCalculator.TripCalculationInput(
            tripType = SangamTariffConfig.SangamTripType.LOCAL_NORMAL,
            distanceKm = 10.0,
            meterMode = SangamTariffConfig.METER_MODE_DIRECT,
            directCategory = DirectMeterCategory.LOCAL,
            directTariffSnapshot = snapshot
        )
        val breakdown = SangamTariffCalculator.calculateTripFareAndSettlement(input)

        val now = System.currentTimeMillis()
        val tripEntity = TripEntity(
            tripNumber = trip1,
            startTime = now - 1800_000L,
            endTime = now,
            distanceKm = 10.0,
            durationSeconds = 1800L,
            waitingSeconds = 0L,
            totalFare = breakdown.customerBillTotal.toDouble(),
            startLatitude = 0.0,
            startLongitude = 0.0,
            endLatitude = 0.0,
            endLongitude = 0.0,
            customerName = "Meera Nair",
            customerMobile = "9123456789",
            customerAddress = "RS Puram, Coimbatore",
            driverName = "Arun Kumar",
            driverMobile = "9876543210",
            vehicleNumber = "TN 37 AB 1234",
            vehicleModel = "Swift Dzire",
            vehicleType = "Sedan",
            pickupAddress = "Gandhipuram",
            dropAddress = "Airport",
            serviceType = ServiceType.LOCAL.id,
            vendorInvoiceNumber = inv1,
            meterMode = SangamTariffConfig.METER_MODE_DIRECT,
            directCategoryId = DirectMeterCategory.LOCAL.id,
            directTariffSnapshotJson = snapshot.toJson()
        )

        val saved = viewModel.saveCreatedBill(tripEntity, input, breakdown, isPaid = true)
        assertTrue(saved.id > 0)

        val reloaded = viewModel.getHistoricalTripById(saved.id)
        assertNotNull(reloaded)
        assertEquals(trip1, reloaded!!.tripNumber)
        assertEquals(inv1, reloaded.vendorInvoiceNumber)
        assertEquals("Meera Nair", reloaded.customerName)
        assertEquals("Arun Kumar", reloaded.driverName)
        assertEquals("TN 37 AB 1234", reloaded.vehicleNumber)
        assertEquals(400.0, reloaded.totalFare, 0.01)
        assertTrue(PdfGenerator.isManualCreatedBill(reloaded))
        assertTrue(PdfGenerator.isManualBillPaid(reloaded))

        // Updating payment status to UNPAID preserves the same Trip ID, Invoice Number, and DB row
        val updatedUnpaid = viewModel.saveCreatedBill(reloaded, input, breakdown, isPaid = false)
        assertEquals(saved.id, updatedUnpaid.id)
        assertEquals(trip1, updatedUnpaid.tripNumber)
        assertEquals(inv1, updatedUnpaid.vendorInvoiceNumber)
        assertTrue(PdfGenerator.isManualCreatedBill(updatedUnpaid))
        assertFalse(PdfGenerator.isManualBillPaid(updatedUnpaid))
    }

    @Test
    fun `custom a4 bill pdf generates cleanly for both unpaid and paid statuses`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val snapshot = DirectMeterTariffSnapshot(localBaseFare = 100.0, localPerKmRate = 30.0)
        val input = SangamTariffCalculator.TripCalculationInput(
            tripType = SangamTariffConfig.SangamTripType.LOCAL_NORMAL,
            distanceKm = 10.0,
            extraChargeItems = listOf(ExtraChargeItem(label = "Toll", amount = 50.0)),
            meterMode = SangamTariffConfig.METER_MODE_DIRECT,
            directCategory = DirectMeterCategory.LOCAL,
            directTariffSnapshot = snapshot
        )
        val breakdown = SangamTariffCalculator.calculateTripFareAndSettlement(input)
        assertEquals(0, BigDecimal("450.00").compareTo(breakdown.customerBillTotal))

        val now = System.currentTimeMillis()
        val trip = TripEntity(
            tripNumber = "GTM-20261122-0042",
            vendorInvoiceNumber = "GT-INV-20261122-0042",
            startTime = now - 2400_000L,
            endTime = now,
            distanceKm = 10.0,
            durationSeconds = 2400L,
            waitingSeconds = 0L,
            totalFare = breakdown.customerBillTotal.toDouble(),
            startLatitude = 0.0,
            startLongitude = 0.0,
            endLatitude = 0.0,
            endLongitude = 0.0,
            customerName = "Karthik R",
            customerMobile = "9988776655",
            customerAddress = "Race Course Road",
            driverName = "Senthil",
            driverMobile = "9000011111",
            vehicleNumber = "TN 38 CD 5678",
            vehicleModel = "Etios",
            vehicleType = "Sedan",
            pickupAddress = "Railway Junction",
            dropAddress = "Peelamedu",
            serviceType = ServiceType.LOCAL.id,
            meterMode = SangamTariffConfig.METER_MODE_DIRECT,
            directCategoryId = DirectMeterCategory.LOCAL.id
        )

        val unpaidPdf = PdfGenerator.generateCustomBillPdf(context, trip, breakdown, isPaid = false)
        assertTrue("Unpaid A4 PDF should exist", unpaidPdf.exists())
        assertTrue("Unpaid A4 PDF should be non-empty", unpaidPdf.length() > 0L)

        val paidPdf = PdfGenerator.generateCustomBillPdf(context, trip, breakdown, isPaid = true)
        assertTrue("Paid A4 PDF should exist", paidPdf.exists())
        assertTrue("Paid A4 PDF should be non-empty", paidPdf.length() > 0L)
    }

    @Test
    fun `voice announcement manager maps tamil raw resources and safely handles missing audio files`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("trip_start_ta", VoiceAnnouncementManager.rawResourceNameForEvent(isTripStart = true))
        assertEquals("trip_end_ta", VoiceAnnouncementManager.rawResourceNameForEvent(isTripStart = false))
        assertEquals(VoiceAnnouncementManager.LANG_TA, VoiceAnnouncementManager.normalizeLanguageCode("TA"))
        assertEquals(VoiceAnnouncementManager.LANG_EN, VoiceAnnouncementManager.normalizeLanguageCode("en"))

        // Safe invocation even when trip_start_ta.mp3 / trip_end_ta.mp3 are not yet bundled
        VoiceAnnouncementManager.resetDeduplication()
        VoiceAnnouncementManager.setLanguageCode(VoiceAnnouncementManager.LANG_TA)
        VoiceAnnouncementManager.announceTripStart(context, "test_trip_key_1")
        VoiceAnnouncementManager.announceTripEnd(context, "test_trip_key_1")
        VoiceAnnouncementManager.stopActiveAudio()
    }
}
