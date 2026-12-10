package com.example.vehiclemanager.feature.maintenance

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.example.vehiclemanager.core.domain.ActiveVehicleRepository
import com.example.vehiclemanager.core.domain.MaintenanceScheduleRepository
import com.example.vehiclemanager.core.domain.VehicleRepository
import com.example.vehiclemanager.core.ui.navigation.AddEditReminderRoute
import com.example.vehiclemanager.core.ui.navigation.FormDirtyStateHolder
import com.example.vehiclemanager.core.ui.navigation.FormGuardHandler
import com.example.vehiclemanager.core.ui.navigation.FormStateHolder
import com.example.vehiclemanager.core.ui.navigation.NavigationGuard
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class AddEditReminderViewModel @Inject constructor(
    private val activeVehicleRepository: ActiveVehicleRepository,
    private val scheduleRepository: MaintenanceScheduleRepository,
    private val vehicleRepository: VehicleRepository,
    private val formDirtyStateHolder: FormDirtyStateHolder,
    private val navigationGuard: NavigationGuard,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<AddEditReminderRoute>()
    private val dirtyToken = Any()
    private val formStateHolder = FormStateHolder(ReminderFormData())
    private var onCloseFormListener: (() -> Unit)? = null

    private val _uiState = MutableStateFlow(
        AddEditReminderUiState(isEditing = route.reminderId != null),
    )
    val uiState: StateFlow<AddEditReminderUiState> = _uiState.asStateFlow()

    private val guardHandler = object : FormGuardHandler {
        override fun isDirty(): Boolean = formStateHolder.isDirty

        override fun onSave(onSuccess: () -> Unit, onFailure: () -> Unit) {
            saveWithCallbacks(onSuccess, onFailure)
        }

        override fun onDiscard() {
            resetForm()
        }

        override fun onCloseForm() {
            onCloseFormListener?.invoke()
        }
    }

    init {
        navigationGuard.registerGuard(guardHandler)
        val reminderId = route.reminderId
        if (reminderId != null) loadReminder(reminderId) else startCreateMode()
    }

    fun setOnCloseFormListener(listener: (() -> Unit)?) {
        onCloseFormListener = listener
    }

    override fun onCleared() {
        navigationGuard.unregisterGuard(guardHandler)
        formDirtyStateHolder.setDirty(dirtyToken, false)
        super.onCleared()
    }

    fun updateTitle(value: String) = updateForm { copy(title = value) }

    fun updateIntervalKm(value: String) = updateForm { copy(intervalKm = value.filter(Char::isDigit)) }

    fun updateIntervalMonths(value: String) = updateForm { copy(intervalMonths = value.filter(Char::isDigit)) }

    fun updateLastPerformedKm(value: String) = updateForm { copy(lastPerformedKm = value.filter(Char::isDigit)) }

    fun updateLastPerformedDate(value: Long?) = updateForm { copy(lastPerformedDateMs = value) }

    fun save() = saveWithCallbacks()

    fun saveWithCallbacks(
        onSuccess: (() -> Unit)? = null,
        onFailure: (() -> Unit)? = null,
    ) {
        val state = _uiState.value
        if (state.isSaving || state.saveCompleted) return

        val errors = state.form.validate()
        if (errors.hasErrors) {
            _uiState.update { it.copy(errors = errors) }
            onFailure?.invoke()
            return
        }

        val vehicleId = state.vehicleId
        if (vehicleId == 0L) {
            _uiState.update { it.copy(noActiveVehicle = true, saveError = "no_active_vehicle") }
            onFailure?.invoke()
            return
        }

        val schedule = state.form.toSchedule(id = state.reminderId, vehicleId = vehicleId)
        _uiState.update { it.copy(isSaving = true, saveError = null) }
        viewModelScope.launch {
            runCatching {
                if (schedule.id == 0L) {
                    scheduleRepository.insertSchedule(schedule)
                } else {
                    scheduleRepository.updateSchedule(schedule)
                }
            }.onSuccess {
                formStateHolder.setInitial(state.form)
                formDirtyStateHolder.setDirty(dirtyToken, false)
                _uiState.update { it.copy(isSaving = false, isDirty = false, saveCompleted = true) }
                onSuccess?.invoke()
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(isSaving = false, saveError = throwable.message ?: "save_failed")
                }
                onFailure?.invoke()
            }
        }
    }

    fun resetForm() {
        formStateHolder.reset()
        formDirtyStateHolder.setDirty(dirtyToken, false)
        _uiState.update { state ->
            state.copy(
                form = formStateHolder.currentValue,
                isDirty = false,
                errors = ReminderValidationErrors(),
                saveError = null,
            )
        }
    }

    fun consumeSaveCompleted() = _uiState.update { it.copy(saveCompleted = false, isDirty = false) }

    private fun startCreateMode() {
        viewModelScope.launch {
            val vehicle = activeVehicleRepository.activeVehicle.first()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    vehicleId = vehicle?.id ?: 0L,
                    activeVehicleName = vehicle?.name,
                    noActiveVehicle = vehicle == null,
                )
            }
        }
    }

    private fun loadReminder(id: Long) {
        viewModelScope.launch {
            val schedule = scheduleRepository.getSchedule(id)
            if (schedule == null) {
                _uiState.update { it.copy(isLoading = false, loadError = "reminder_not_found") }
                return@launch
            }
            val vehicle = vehicleRepository.getVehicle(schedule.vehicleId)
            val initialForm = schedule.toFormData()
            formStateHolder.setInitial(initialForm, updateCurrent = true)
            formDirtyStateHolder.setDirty(dirtyToken, false)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isEditing = true,
                    reminderId = schedule.id,
                    vehicleId = schedule.vehicleId,
                    activeVehicleName = vehicle?.name,
                    form = initialForm,
                    noActiveVehicle = false,
                    isDirty = false,
                )
            }
        }
    }

    private fun updateForm(transform: ReminderFormData.() -> ReminderFormData) {
        val updated = formStateHolder.currentValue.transform()
        formStateHolder.update(updated)
        val isDirty = formStateHolder.isDirty
        formDirtyStateHolder.setDirty(dirtyToken, isDirty)
        _uiState.update { state ->
            state.copy(
                form = updated,
                errors = ReminderValidationErrors(),
                saveError = null,
                isDirty = isDirty,
            )
        }
    }
}

data class AddEditReminderUiState(
    val isEditing: Boolean = false,
    val isLoading: Boolean = true,
    val vehicleId: Long = 0L,
    val activeVehicleName: String? = null,
    val reminderId: Long = 0L,
    val form: ReminderFormData = ReminderFormData(),
    val errors: ReminderValidationErrors = ReminderValidationErrors(),
    val noActiveVehicle: Boolean = false,
    val isSaving: Boolean = false,
    val saveCompleted: Boolean = false,
    val loadError: String? = null,
    val saveError: String? = null,
    /** True once the user has modified the form (drives the unsaved-changes guard). */
    val isDirty: Boolean = false,
)
