package com.example.vehiclemanager.feature.maintenance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderFormTest {
    private val validForm = ReminderFormData(
        title = "Cambio de aceite",
        intervalKm = "10000",
        intervalMonths = "12",
        lastPerformedKm = "50000",
        lastPerformedDateMs = 1_700_000_000_000,
    )

    @Test
    fun validFormHasNoErrors() {
        assertFalse(validForm.validate().hasErrors)
    }

    @Test
    fun titleIsRequired() {
        assertEquals("required", validForm.copy(title = " ").validate().title)
    }

    @Test
    fun atLeastOneIntervalIsRequired() {
        assertEquals(
            "required_interval",
            validForm.copy(intervalKm = "", intervalMonths = "").validate().intervals,
        )
    }

    @Test
    fun oneIntervalIsEnough() {
        assertFalse(validForm.copy(intervalMonths = "").validate().hasErrors)
        assertFalse(validForm.copy(intervalKm = "").validate().hasErrors)
    }

    @Test
    fun monthsIntervalRequiresADate() {
        assertEquals(
            "required_date",
            validForm.copy(lastPerformedDateMs = null).validate().lastPerformedDate,
        )
        // Only km: no date needed.
        assertNull(
            validForm.copy(intervalMonths = "", lastPerformedDateMs = null).validate().lastPerformedDate,
        )
    }

    @Test
    fun nonPositiveIntervalsAreRejected() {
        assertEquals("positive", validForm.copy(intervalKm = "0").validate().intervalKm)
        assertEquals("positive", validForm.copy(intervalMonths = "0").validate().intervalMonths)
    }

    @Test
    fun optimisticFieldsAreOptional() {
        val errors = ReminderFormData(title = "Revisión", intervalKm = "15000").validate()
        assertFalse(errors.hasErrors)
        assertNull(errors.lastPerformedKm)
    }

    @Test
    fun formMapsToScheduleAndBack() {
        val schedule = validForm.toSchedule(id = 3, vehicleId = 7)

        assertEquals(3L, schedule.id)
        assertEquals(7L, schedule.vehicleId)
        assertEquals("Cambio de aceite", schedule.serviceTitle)
        assertEquals(10_000L, schedule.intervalKm)
        assertEquals(12, schedule.intervalMonths)
        assertEquals(50_000L, schedule.lastPerformedKm)
        assertEquals(validForm.lastPerformedDateMs, schedule.lastPerformedDateMs)
        assertEquals(validForm, schedule.toFormData())
    }

    @Test
    fun emptyOptionalFieldsMapToNull() {
        val schedule = ReminderFormData(title = "ITV", intervalMonths = "24").toSchedule(0, 1)

        assertNull(schedule.intervalKm)
        assertNull(schedule.lastPerformedKm)
        assertNull(schedule.lastPerformedDateMs)
        assertTrue(schedule.intervalMonths == 24)
    }
}
