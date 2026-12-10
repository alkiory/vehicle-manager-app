package com.example.vehiclemanager.feature.maintenance

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.vehiclemanager.core.domain.MaintenanceSchedule
import com.example.vehiclemanager.core.ui.components.VehicleManagerAppBar
import com.example.vehiclemanager.core.ui.components.VehicleManagerScreen
import com.example.vehiclemanager.core.ui.theme.AppTheme
import java.text.DateFormat
import java.util.Date

private val ArrowBack = Icons.AutoMirrored.Filled.ArrowBack

@Composable
fun RemindersScreen(
    onNavigateBack: () -> Unit,
    onAddReminder: () -> Unit = {},
    onOpenEdit: (Long) -> Unit = {},
    viewModel: RemindersViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    VehicleManagerScreen(
        topBar = {
            VehicleManagerAppBar(
                title = "Recordatorios",
                navigationIcon = ArrowBack,
                navigationContentDescription = "Volver",
                onNavigationClick = onNavigateBack,
            )
        },
        floatingActionButton = {
            if (uiState.activeVehicle != null) {
                FloatingActionButton(
                    onClick = onAddReminder,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Añadir recordatorio")
                }
            }
        },
    ) {
        if (uiState.activeVehicle == null) {
            RemindersEmptyState(
                title = "Añade un vehículo para crear recordatorios.",
                message = null,
            )
        } else if (uiState.reminders.isEmpty()) {
            RemindersEmptyState(
                title = "Sin recordatorios",
                message = "Pulsa el botón + para crear tu primer recordatorio. Recibirás un aviso cuando se acerque la fecha o los km.",
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AppTheme.gradients.screenBackground),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(uiState.reminders, key = { it.schedule.id }) { item ->
                    ReminderItem(
                        item = item,
                        onClick = { onOpenEdit(item.schedule.id) },
                        onDelete = { viewModel.requestDelete(item.schedule) },
                    )
                }
            }
        }
    }

    uiState.reminderPendingDeletion?.let { schedule ->
        AlertDialog(
            onDismissRequest = { if (!uiState.isDeleting) viewModel.dismissDelete() },
            title = { Text(text = "¿Eliminar este recordatorio?") },
            text = {
                Text(
                    text = "Se eliminará \"${schedule.serviceTitle}\" de forma permanente. " +
                        "Dejarás de recibir sus avisos.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmDelete,
                    enabled = !uiState.isDeleting,
                ) {
                    Text(text = if (uiState.isDeleting) "Eliminando…" else "Eliminar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissDelete,
                    enabled = !uiState.isDeleting,
                ) {
                    Text(text = "Cancelar")
                }
            },
        )
    }

    uiState.error?.let { error ->
        AlertDialog(
            onDismissRequest = viewModel::consumeError,
            title = { Text(text = "No se pudo eliminar el recordatorio") },
            text = { Text(text = error) },
            confirmButton = {
                TextButton(onClick = viewModel::consumeError) { Text(text = "Cerrar") }
            },
        )
    }
}

@Composable
private fun RemindersEmptyState(title: String, message: String?) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.gradients.screenBackground)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.Notifications,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 12.dp),
            )
            if (message != null) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun ReminderItem(
    item: ReminderListItem,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val formatter = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
    val schedule = item.schedule

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(40.dp)
                    .background(AppTheme.gradients.maintenanceChip, CircleShape),
            )
            Spacer(modifier = Modifier.width(12.dp))

            Icon(
                imageVector = Icons.Default.Notifications,
                contentDescription = null,
                tint = AppTheme.semanticColors.maintenance,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = schedule.serviceTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = schedule.intervalSummary(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val dueText = item.dueSummary(formatter)
                if (dueText != null) {
                    Text(
                        text = dueText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (item.isOverdue) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Eliminar recordatorio",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

private fun MaintenanceSchedule.intervalSummary(): String {
    val parts = buildList {
        intervalKm?.let { add("Cada ${it} km") }
        intervalMonths?.let { add("Cada $it meses") }
    }
    return parts.joinToString(" · ").ifEmpty { "Sin intervalo" }
}

private fun ReminderListItem.dueSummary(formatter: DateFormat): String? {
    val parts = buildList {
        dueDateMs?.let { add(formatter.format(Date(it))) }
        dueOdometerKm?.let { add("$it km") }
    }
    if (parts.isEmpty()) return null
    val prefix = if (isOverdue) "Vencido:" else "Próximo:"
    return "$prefix ${parts.joinToString(" · ")}"
}
