package com.example.vehiclemanager.feature.maintenance

import com.example.vehiclemanager.core.domain.parseDecimalOrNull
import java.math.BigDecimal
import java.math.RoundingMode

/** Raw text state for the maintenance entry form. */
data class MaintenanceFormData(
    val title: String = "",
    val category: com.example.vehiclemanager.core.domain.MaintenanceCategory =
        com.example.vehiclemanager.core.domain.MaintenanceCategory.OTHER,
    val cost: String = "",
    val odometerKm: String = "",
    val timestampMs: Long = System.currentTimeMillis(),
    val notes: String = "",
    val performedBy: String = "",
)

data class MaintenanceValidationErrors(
    val title: String? = null,
    val cost: String? = null,
    val odometer: String? = null,
) {
    val hasErrors: Boolean
        get() = listOf(title, cost, odometer).any { it != null }
}

fun MaintenanceFormData.validate(
    previousOdometerKm: Long?,
    nextOdometerKm: Long? = null,
): MaintenanceValidationErrors {
    val costValue = parseDecimalOrNull(cost)
    val odometer = odometerKm.trim().toLongOrNull()

    return MaintenanceValidationErrors(
        title = if (title.isBlank()) "required" else null,
        cost = when {
            costValue == null -> "invalid"
            costValue < BigDecimal.ZERO -> "positive"
            else -> null
        },
        odometer = when {
            odometer == null -> "invalid"
            odometer <= 0 -> "positive"
            previousOdometerKm != null && odometer < previousOdometerKm -> "lower_than_previous"
            nextOdometerKm != null && odometer > nextOdometerKm -> "higher_than_next"
            else -> null
        },
    )
}

fun maintenanceCostToCents(cost: String): Long? {
    val value = parseDecimalOrNull(cost) ?: return null
    if (value < BigDecimal.ZERO) return null
    return value.movePointRight(2)
        .setScale(0, RoundingMode.HALF_UP)
        .longValueExact()
}

fun odometerAfterMaintenance(currentOdometerKm: Long, serviceOdometerKm: Long): Long =
    maxOf(currentOdometerKm, serviceOdometerKm)

/**
 * Lower odometer bound for a service saved at [timestampMs].
 *
 * The bound is the odometer of the latest record before that date, so an old
 * service can be entered without comparing it to newer services. The vehicle's
 * current odometer is a reading of today, so it only bounds entries dated today
 * or later; a past date is bounded by its previous record only.
 */
fun previousOdometerBound(
    records: List<com.example.vehiclemanager.core.domain.MaintenanceRecord>,
    timestampMs: Long,
    excludeRecordId: Long = 0L,
    currentVehicleOdometerKm: Long? = null,
    nowMs: Long = System.currentTimeMillis(),
): Long? {
    val others = records.filter { it.id != excludeRecordId }
    val maxBeforeDate = others
        .filter { it.timestampMs <= timestampMs }
        .maxOfOrNull { it.odometerKm }
    val hasLaterRecord = others.any { it.timestampMs > timestampMs }
    if (hasLaterRecord) return maxBeforeDate

    val zone = java.time.ZoneId.systemDefault()
    val chosenDate = java.time.Instant.ofEpochMilli(timestampMs).atZone(zone).toLocalDate()
    val today = java.time.Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
    if (chosenDate.isBefore(today)) return maxBeforeDate

    return listOfNotNull(maxBeforeDate, currentVehicleOdometerKm).maxOrNull()
}
