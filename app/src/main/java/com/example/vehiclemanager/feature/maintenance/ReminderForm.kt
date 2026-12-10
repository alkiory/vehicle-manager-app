package com.example.vehiclemanager.feature.maintenance

import com.example.vehiclemanager.core.domain.MaintenanceSchedule

/** Raw text state for the maintenance reminder form. */
data class ReminderFormData(
    val title: String = "",
    val intervalKm: String = "",
    val intervalMonths: String = "",
    val lastPerformedKm: String = "",
    val lastPerformedDateMs: Long? = null,
)

data class ReminderValidationErrors(
    val title: String? = null,
    val intervalKm: String? = null,
    val intervalMonths: String? = null,
    val lastPerformedKm: String? = null,
    val lastPerformedDate: String? = null,
    val intervals: String? = null,
) {
    val hasErrors: Boolean
        get() = listOf(
            title,
            intervalKm,
            intervalMonths,
            lastPerformedKm,
            lastPerformedDate,
            intervals,
        ).any { it != null }
}

fun ReminderFormData.validate(): ReminderValidationErrors {
    val km = intervalKm.trim().toLongOrNull()
    val months = intervalMonths.trim().toIntOrNull()
    val lastKm = lastPerformedKm.trim().toLongOrNull()
    val hasKm = intervalKm.isNotBlank()
    val hasMonths = intervalMonths.isNotBlank()

    return ReminderValidationErrors(
        title = if (title.isBlank()) "required" else null,
        intervalKm = when {
            !hasKm -> null
            km == null -> "invalid"
            km <= 0 -> "positive"
            else -> null
        },
        intervalMonths = when {
            !hasMonths -> null
            months == null -> "invalid"
            months <= 0 -> "positive"
            else -> null
        },
        lastPerformedKm = when {
            lastPerformedKm.isBlank() -> null
            lastKm == null -> "invalid"
            lastKm <= 0 -> "positive"
            else -> null
        },
        // A time-based reminder needs a fixed start date. Without it,
        // the next due date would move forward on every daily check.
        lastPerformedDate = if (hasMonths && lastPerformedDateMs == null) "required_date" else null,
        intervals = if (!hasKm && !hasMonths) "required_interval" else null,
    )
}

fun ReminderFormData.toSchedule(id: Long, vehicleId: Long): MaintenanceSchedule = MaintenanceSchedule(
    id = id,
    vehicleId = vehicleId,
    serviceTitle = title.trim(),
    intervalKm = intervalKm.trim().toLongOrNull(),
    intervalMonths = intervalMonths.trim().toIntOrNull(),
    lastPerformedKm = lastPerformedKm.trim().toLongOrNull(),
    lastPerformedDateMs = lastPerformedDateMs,
)

fun MaintenanceSchedule.toFormData(): ReminderFormData = ReminderFormData(
    title = serviceTitle,
    intervalKm = intervalKm?.toString().orEmpty(),
    intervalMonths = intervalMonths?.toString().orEmpty(),
    lastPerformedKm = lastPerformedKm?.toString().orEmpty(),
    lastPerformedDateMs = lastPerformedDateMs,
)
