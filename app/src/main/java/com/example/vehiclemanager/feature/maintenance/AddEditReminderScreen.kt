package com.example.vehiclemanager.feature.maintenance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.vehiclemanager.core.ui.components.UnsavedChangesGuard
import com.example.vehiclemanager.core.ui.components.VehicleManagerAppBar
import com.example.vehiclemanager.core.ui.components.VehicleManagerPrimaryButton
import com.example.vehiclemanager.core.ui.components.VehicleManagerScreen
import com.example.vehiclemanager.core.ui.components.rememberUnsavedChangesState
import java.text.DateFormat
import java.util.Date

@Composable
fun AddEditReminderScreen(
    onNavigateBack: () -> Unit,
    viewModel: AddEditReminderViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val unsavedChangesState = rememberUnsavedChangesState()

    DisposableEffect(viewModel) {
        viewModel.setOnCloseFormListener(onNavigateBack)
        onDispose {
            viewModel.setOnCloseFormListener(null)
        }
    }

    LaunchedEffect(uiState.saveCompleted) {
        if (uiState.saveCompleted) {
            viewModel.consumeSaveCompleted()
            onNavigateBack()
        }
    }

    UnsavedChangesGuard(
        state = unsavedChangesState,
        isDirty = uiState.isDirty && !uiState.isSaving,
        onSave = viewModel::save,
        onDiscard = {
            viewModel.resetForm()
            onNavigateBack()
        },
    )

    VehicleManagerScreen(
        topBar = {
            VehicleManagerAppBar(
                title = if (uiState.isEditing) "Editar recordatorio" else "Nuevo recordatorio",
                actions = {
                    TextButton(onClick = {
                        if (uiState.isDirty) {
                            unsavedChangesState.requestConfirmation()
                        } else {
                            viewModel.resetForm()
                            onNavigateBack()
                        }
                    }) { Text(text = "Cancelar") }
                },
            )
        },
    ) {
        when {
            uiState.isLoading -> Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) { CircularProgressIndicator() }
            uiState.loadError != null -> ReminderErrorContent(
                message = "No se pudo cargar el recordatorio.",
                onNavigateBack = onNavigateBack,
            )
            uiState.noActiveVehicle -> ReminderErrorContent(
                message = "Añade un vehículo antes de crear un recordatorio.",
                onNavigateBack = onNavigateBack,
            )
            else -> ReminderFormContent(
                uiState = uiState,
                onTitleChanged = viewModel::updateTitle,
                onIntervalKmChanged = viewModel::updateIntervalKm,
                onIntervalMonthsChanged = viewModel::updateIntervalMonths,
                onLastPerformedKmChanged = viewModel::updateLastPerformedKm,
                onLastPerformedDateChanged = viewModel::updateLastPerformedDate,
                onSave = viewModel::save,
            )
        }
    }
}

@Composable
private fun ReminderErrorContent(message: String, onNavigateBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text = message, style = MaterialTheme.typography.bodyLarge)
        TextButton(onClick = onNavigateBack) { Text(text = "Volver") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderFormContent(
    uiState: AddEditReminderUiState,
    onTitleChanged: (String) -> Unit,
    onIntervalKmChanged: (String) -> Unit,
    onIntervalMonthsChanged: (String) -> Unit,
    onLastPerformedKmChanged: (String) -> Unit,
    onLastPerformedDateChanged: (Long?) -> Unit,
    onSave: () -> Unit,
) {
    val form = uiState.form
    val errors = uiState.errors
    var datePickerVisible by remember { mutableStateOf(false) }
    val dateFormatter = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = uiState.activeVehicleName?.let { "Para $it" } ?: "Vehículo activo",
            style = MaterialTheme.typography.titleMedium,
        )
        OutlinedTextField(
            value = form.title,
            onValueChange = onTitleChanged,
            label = { Text(text = "Título del recordatorio") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            isError = errors.title != null,
            supportingText = errors.title?.let { { Text(text = "Introduce un título.") } },
        )
        OutlinedTextField(
            value = form.intervalKm,
            onValueChange = onIntervalKmChanged,
            label = { Text(text = "Cada cuántos km (opcional)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            isError = errors.intervalKm != null,
            supportingText = errors.intervalKm?.let { { Text(text = "Introduce un número de km mayor que cero.") } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        OutlinedTextField(
            value = form.intervalMonths,
            onValueChange = onIntervalMonthsChanged,
            label = { Text(text = "Cada cuántos meses (opcional)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            isError = errors.intervalMonths != null,
            supportingText = errors.intervalMonths?.let { { Text(text = "Introduce un número de meses mayor que cero.") } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        if (errors.intervals != null) {
            Text(
                text = "Indica un intervalo en km, en meses o los dos.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Text(text = "Último servicio", style = MaterialTheme.typography.titleSmall)
        Text(
            text = "La fecha es necesaria para contar los meses.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = form.lastPerformedKm,
            onValueChange = onLastPerformedKmChanged,
            label = { Text(text = "Odómetro (km)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            isError = errors.lastPerformedKm != null,
            supportingText = errors.lastPerformedKm?.let { { Text(text = "Introduce un odómetro mayor que cero.") } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = { datePickerVisible = true },
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = form.lastPerformedDateMs?.let { dateFormatter.format(Date(it)) }
                        ?: "Fecha del último servicio",
                )
            }
            if (form.lastPerformedDateMs != null) {
                TextButton(onClick = { onLastPerformedDateChanged(null) }) {
                    Text(text = "Quitar")
                }
            }
        }
        if (errors.lastPerformedDate != null) {
            Text(
                text = "Indica la fecha del último servicio para contar los meses.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        uiState.saveError?.let { Text(text = it, color = MaterialTheme.colorScheme.error) }
        VehicleManagerPrimaryButton(
            text = if (uiState.isSaving) "Guardando…" else "Guardar recordatorio",
            onClick = onSave,
            enabled = !uiState.isSaving,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    if (datePickerVisible) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = form.lastPerformedDateMs)
        DatePickerDialog(
            onDismissRequest = { datePickerVisible = false },
            confirmButton = {
                Button(onClick = {
                    pickerState.selectedDateMillis?.let(onLastPerformedDateChanged)
                    datePickerVisible = false
                }) { Text(text = "Seleccionar") }
            },
            dismissButton = {
                TextButton(onClick = { datePickerVisible = false }) { Text(text = "Cancelar") }
            },
        ) { DatePicker(state = pickerState) }
    }
}
