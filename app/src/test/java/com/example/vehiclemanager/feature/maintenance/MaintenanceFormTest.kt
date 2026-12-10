package com.example.vehiclemanager.feature.maintenance

import com.example.vehiclemanager.core.domain.MaintenanceCategory
import com.example.vehiclemanager.core.domain.MaintenanceRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MaintenanceFormTest {
    private val validForm = MaintenanceFormData(
        title = "Oil change",
        category = MaintenanceCategory.OIL_CHANGE,
        cost = "125.00",
        odometerKm = "50000",
    )

    @Test
    fun validFormHasNoErrors() {
        assertFalse(validForm.validate(previousOdometerKm = 49_000).hasErrors)
        assertEquals(12_500L, maintenanceCostToCents(validForm.cost))
    }

    @Test
    fun requiredAndInvalidValuesAreReported() {
        val errors = MaintenanceFormData().validate(previousOdometerKm = null)

        assertTrue(errors.title != null)
        assertEquals("invalid", errors.cost)
        assertEquals("invalid", errors.odometer)
    }

    @Test
    fun odometerCannotMoveBackwards() {
        val errors = validForm.copy(odometerKm = "49999")
            .validate(previousOdometerKm = 50_000)

        assertEquals("lower_than_previous", errors.odometer)
    }

    @Test
    fun odometerCannotBeHigherThanNextService() {
        val errors = validForm.copy(odometerKm = "52000")
            .validate(previousOdometerKm = 50_000, nextOdometerKm = 51_000)

        assertEquals("higher_than_next", errors.odometer)
    }

    @Test
    fun decimalCostCommaIsAccepted() {
        assertFalse(validForm.copy(cost = "125,00").validate(previousOdometerKm = 49_000).hasErrors)
        assertEquals(12_500L, maintenanceCostToCents("125,00"))
        assertEquals(670L, maintenanceCostToCents("6,7"))
    }

    @Test
    fun odometerUpdateOnlyMovesForward() {
        assertEquals(50_000L, odometerAfterMaintenance(50_000, 49_000))
        assertEquals(52_000L, odometerAfterMaintenance(50_000, 52_000))
    }

    @Test
    fun malformedCostReturnsNull() {
        assertEquals(null, maintenanceCostToCents("not-a-cost"))
        assertEquals(null, maintenanceCostToCents("-1.00"))
    }

    @Test
    fun aPastDateIsNotBoundedByTheCurrentOdometer() {
        val now = epoch("2026-12-10")
        val august = epoch("2026-08-10")

        assertNull(previousOdometerBound(emptyList(), august, currentVehicleOdometerKm = 315_910, nowMs = now))
        assertNull(previousOdometerBound(emptyList(), august, currentVehicleOdometerKm = 300_000, nowMs = now))
    }

    @Test
    fun aPastDateUsesTheRecordBeforeIt() {
        val now = epoch("2026-12-10")
        val august = epoch("2026-08-10")
        val records = listOf(
            record(id = 1, odometerKm = 290_000, timestampMs = epoch("2026-03-01")),
            record(id = 2, odometerKm = 310_000, timestampMs = epoch("2026-10-01")),
        )

        assertEquals(
            290_000L,
            previousOdometerBound(records, august, currentVehicleOdometerKm = 315_910, nowMs = now),
        )
    }

    @Test
    fun theEditedRecordIsExcludedFromTheBound() {
        val now = epoch("2026-12-10")
        val target = record(id = 5, odometerKm = 310_000, timestampMs = epoch("2026-08-10"))
        val records = listOf(
            record(id = 1, odometerKm = 290_000, timestampMs = epoch("2026-03-01")),
            target,
        )

        assertEquals(
            290_000L,
            previousOdometerBound(
                records,
                target.timestampMs,
                excludeRecordId = 5,
                currentVehicleOdometerKm = 315_910,
                nowMs = now,
            ),
        )
    }

    @Test
    fun todayStillMovesForward() {
        val now = epoch("2026-12-10")

        assertEquals(
            315_910L,
            previousOdometerBound(emptyList(), now, currentVehicleOdometerKm = 315_910, nowMs = now),
        )
    }

    private fun record(id: Long, odometerKm: Long, timestampMs: Long) = MaintenanceRecord(
        id = id,
        vehicleId = 1,
        title = "Service",
        category = MaintenanceCategory.OTHER,
        costCents = 1_000,
        odometerKm = odometerKm,
        timestampMs = timestampMs,
        notes = null,
        performedBy = null,
    )

    private fun epoch(date: String): Long = java.time.LocalDate.parse(date)
        .atTime(12, 0)
        .atZone(java.time.ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
}
