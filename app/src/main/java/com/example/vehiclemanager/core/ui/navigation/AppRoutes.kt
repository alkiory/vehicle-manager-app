package com.example.vehiclemanager.core.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object DashboardRoute

@Serializable
data object VehiclesRoute

@Serializable
data class AddEditVehicleRoute(
    val vehicleId: Long? = null,
)

@Serializable
data object FuelRoute

@Serializable
data class AddFuelRoute(
    val fuelRecordId: Long? = null,
)

@Serializable
data class FuelDetailRoute(
    val fuelRecordId: Long,
)

@Serializable
data object MaintenanceRoute

@Serializable
data class AddEditMaintenanceRoute(
    val recordId: Long? = null,
)

@Serializable
data object RemindersRoute

@Serializable
data class AddEditReminderRoute(
    val reminderId: Long? = null,
)

@Serializable
data object StatsRoute

@Serializable
data object SettingsRoute
