package com.example.vehiclemanager.feature.maintenance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vehiclemanager.core.domain.ActiveVehicleRepository
import com.example.vehiclemanager.core.domain.GetDueServicesUseCase
import com.example.vehiclemanager.core.domain.MaintenanceSchedule
import com.example.vehiclemanager.core.domain.MaintenanceScheduleRepository
import com.example.vehiclemanager.core.domain.Vehicle
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RemindersViewModel @Inject constructor(
    activeVehicleRepository: ActiveVehicleRepository,
    private val scheduleRepository: MaintenanceScheduleRepository,
    private val getDueServicesUseCase: GetDueServicesUseCase,
) : ViewModel() {
    private val pendingDelete = MutableStateFlow<MaintenanceSchedule?>(null)
    private val isDeleting = MutableStateFlow(false)
    private val error = MutableStateFlow<String?>(null)

    val uiState: StateFlow<RemindersUiState> = activeVehicleRepository.activeVehicle
        .flatMapLatest { vehicle ->
            vehicle?.let { activeVehicle ->
                scheduleRepository.observeSchedules(activeVehicle.id)
                    .map { schedules -> activeVehicle to schedules }
            } ?: flowOf(null to emptyList())
        }
        .map { (vehicle, schedules) -> vehicle to schedules.map { it.toItem(vehicle) } }
        .combine(pendingDelete) { (vehicle, items), schedule ->
            RemindersUiState(
                isLoading = false,
                activeVehicle = vehicle,
                reminders = items,
                reminderPendingDeletion = schedule,
            )
        }
        .combine(isDeleting) { state, deleting -> state.copy(isDeleting = deleting) }
        .combine(error) { state, deleteError -> state.copy(error = deleteError) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = RemindersUiState(),
        )

    fun requestDelete(schedule: MaintenanceSchedule) {
        pendingDelete.value = schedule
    }

    fun dismissDelete() {
        pendingDelete.value = null
    }

    fun confirmDelete() {
        val schedule = pendingDelete.value ?: return
        if (isDeleting.value) return
        isDeleting.value = true
        error.value = null
        viewModelScope.launch {
            runCatching { scheduleRepository.deleteSchedule(schedule) }
                .onSuccess { pendingDelete.value = null }
                .onFailure { throwable ->
                    pendingDelete.value = null
                    error.value = throwable.message ?: "delete_failed"
                }
            isDeleting.value = false
        }
    }

    fun consumeError() {
        error.value = null
    }

    private fun MaintenanceSchedule.toItem(vehicle: Vehicle?): ReminderListItem {
        val currentOdometerKm = vehicle?.primaryOdometerKm ?: 0L
        val dueDateMs = if (intervalMonths != null) {
            getDueServicesUseCase.calculateNextDueDate(this, currentOdometerKm)
        } else {
            null
        }
        val dueOdometerKm = if (intervalKm != null) {
            getDueServicesUseCase.calculateNextDueOdometer(this, currentOdometerKm)
        } else {
            null
        }
        val now = System.currentTimeMillis()
        return ReminderListItem(
            schedule = this,
            dueDateMs = dueDateMs,
            dueOdometerKm = dueOdometerKm,
            isOverdue = (dueDateMs != null && dueDateMs < now) ||
                (dueOdometerKm != null && currentOdometerKm > dueOdometerKm),
        )
    }
}

data class RemindersUiState(
    val isLoading: Boolean = true,
    val activeVehicle: Vehicle? = null,
    val reminders: List<ReminderListItem> = emptyList(),
    val reminderPendingDeletion: MaintenanceSchedule? = null,
    val isDeleting: Boolean = false,
    val error: String? = null,
)

data class ReminderListItem(
    val schedule: MaintenanceSchedule,
    val dueDateMs: Long?,
    val dueOdometerKm: Long?,
    val isOverdue: Boolean,
)
