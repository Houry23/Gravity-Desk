package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddAlarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AgentReminder
import com.example.data.DEFAULT_ANTIGRAVITY_URL
import com.example.data.Workspace
import com.example.service.AntigravityLauncher
import com.example.service.ReminderNotificationHelper
import com.example.ui.theme.ApprovalAmber
import com.example.ui.theme.ApprovalAmberContainer
import com.example.ui.theme.ApprovalAmberOnContainer
import com.example.ui.theme.MonoTimerStyle
import com.example.ui.theme.TerminalGreen
import com.example.ui.theme.TerminalGreenContainer
import com.example.ui.theme.TerminalGreenOnContainer
import com.example.viewmodel.DataUiState
import kotlinx.coroutines.delay
import java.util.Locale

private val PresetMinutes = listOf(5, 15, 30, 60)

@Composable
fun TimersScreen(
    remindersState: DataUiState<List<AgentReminder>>,
    workspaces: List<Workspace>,
    prefilledWorkspace: Workspace?,
    onClearPrefilledWorkspace: () -> Unit,
    keepScreenAwake: Boolean,
    onKeepScreenAwakeChange: (Boolean) -> Unit,
    onCreateReminder: (
        title: String,
        workspaceName: String,
        sessionUrl: String,
        durationMinutes: Int,
        onScheduled: (reminderId: String, targetEpochMillis: Long) -> Unit
    ) -> Unit,
    onSetCompleted: (reminderId: String, completed: Boolean) -> Unit,
    onRescheduleReminder: (reminderId: String, durationMinutes: Int, onRescheduled: (Long) -> Unit) -> Unit,
    onDeleteReminder: (reminderId: String) -> Unit
) {
    val context = LocalContext.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    var hasNotifPermission by remember(context) {
        mutableStateOf(ReminderNotificationHelper.hasNotificationPermission(context))
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
    }

    var taskTitle by remember { mutableStateOf("") }
    var selectedWorkspaceId by remember { mutableStateOf<String?>(null) }
    var selectedMinutes by remember { mutableIntStateOf(15) }
    var customMinutesText by remember { mutableStateOf("") }

    LaunchedEffect(prefilledWorkspace) {
        if (prefilledWorkspace != null) {
            selectedWorkspaceId = prefilledWorkspace.id
            if (taskTitle.isBlank()) {
                taskTitle = "Revisar progreso en ${prefilledWorkspace.name}"
            }
            onClearPrefilledWorkspace()
        }
    }

    val chosenWorkspace = remember(workspaces, selectedWorkspaceId) {
        workspaces.firstOrNull { it.id == selectedWorkspaceId }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "timers_header") {
                Column {
                    Text(
                        text = "Recordatorios de Agentes",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Programa avisos para volver a revisar builds largos, tests o aprobaciones pendientes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                item(key = "notif_permission_banner") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = ApprovalAmberContainer,
                        border = BorderStroke(1.dp, ApprovalAmber.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Activa notificaciones para recibir alertas aunque salgas de la app.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ApprovalAmberOnContainer,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            TextButton(
                                onClick = {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            ) {
                                Text("Activar", color = ApprovalAmber)
                            }
                        }
                    }
                }
            }

            item(key = "keep_awake_card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ScreenLockPortrait,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Mantener pantalla encendida",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Útil mientras supervisas cuentas regresivas en tu escritorio.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = keepScreenAwake,
                            onCheckedChange = onKeepScreenAwakeChange,
                            modifier = Modifier.testTag("keep_awake_switch")
                        )
                    }
                }
            }

            item(key = "create_timer_card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Nuevo aviso de revisión",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        OutlinedTextField(
                            value = taskTitle,
                            onValueChange = { if (it.length <= 120) taskTitle = it },
                            label = { Text("Qué vas a revisar *") },
                            placeholder = { Text("ej. Aprobar plan de refactor en API") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reminder_title_input")
                        )

                        if (workspaces.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = selectedWorkspaceId == null,
                                    onClick = { selectedWorkspaceId = null },
                                    label = { Text("General") }
                                )
                                workspaces.forEach { ws ->
                                    FilterChip(
                                        selected = selectedWorkspaceId == ws.id,
                                        onClick = { selectedWorkspaceId = ws.id },
                                        label = { Text(ws.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PresetMinutes.forEach { mins ->
                                FilterChip(
                                    selected = customMinutesText.isBlank() && selectedMinutes == mins,
                                    onClick = {
                                        selectedMinutes = mins
                                        customMinutesText = ""
                                    },
                                    label = { Text("$mins min") }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = customMinutesText,
                            onValueChange = { input ->
                                val digits = input.filter { it.isDigit() }.take(4)
                                customMinutesText = digits
                                digits.toIntOrNull()?.let { parsed ->
                                    if (parsed in 1..1440) selectedMinutes = parsed
                                }
                            },
                            label = { Text("Minutos personalizados (opcional, 1-1440)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                val title = taskTitle.trim().ifBlank { "Revisar agente en Antigravity" }
                                val mins = (customMinutesText.toIntOrNull() ?: selectedMinutes).coerceIn(1, 1440)
                                val wsName = chosenWorkspace?.name.orEmpty()
                                val wsUrl = chosenWorkspace?.sessionUrl.orEmpty()

                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }

                                onCreateReminder(title, wsName, wsUrl, mins) { createdId, targetMillis ->
                                    ReminderNotificationHelper.scheduleReminderAlarm(
                                        context = context,
                                        reminderId = createdId,
                                        title = title,
                                        workspaceName = wsName,
                                        sessionUrl = wsUrl.ifBlank { DEFAULT_ANTIGRAVITY_URL },
                                        triggerAtMillis = targetMillis
                                    )
                                    taskTitle = ""
                                    customMinutesText = ""
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("create_reminder_button"),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(Icons.Filled.AddAlarm, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Programar aviso (${customMinutesText.toIntOrNull()?.coerceIn(1, 1440) ?: selectedMinutes} min)")
                        }
                    }
                }
            }

            when (remindersState) {
                is DataUiState.Loading -> {
                    item(key = "reminders_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                is DataUiState.Error -> {
                    item(key = "reminders_error") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = remindersState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                is DataUiState.Success -> {
                    val reminders = remindersState.data.sortedWith(
                        compareBy<AgentReminder> { it.completed }
                            .thenBy { it.targetEpochMillis }
                    )

                    if (reminders.isEmpty()) {
                        item(key = "reminders_empty") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.NotificationsActive,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Sin recordatorios activos",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Cuando lances una tarea larga en Antigravity, programa un aviso rápido arriba.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(reminders, key = { it.id }) { reminder ->
                            ReminderCard(
                                reminder = reminder,
                                nowMillis = nowMillis,
                                onOpenPortal = {
                                    AntigravityLauncher.launchPortal(context, reminder.effectiveUrl)
                                },
                                onToggleComplete = {
                                    val nextDone = !reminder.completed
                                    if (nextDone) {
                                        ReminderNotificationHelper.cancelReminderAlarm(context, reminder.id)
                                    }
                                    onSetCompleted(reminder.id, nextDone)
                                },
                                onSnoozeTenMinutes = {
                                    onRescheduleReminder(reminder.id, 10) { newTarget ->
                                        ReminderNotificationHelper.scheduleReminderAlarm(
                                            context = context,
                                            reminderId = reminder.id,
                                            title = reminder.title,
                                            workspaceName = reminder.workspaceName,
                                            sessionUrl = reminder.effectiveUrl,
                                            triggerAtMillis = newTarget
                                        )
                                    }
                                },
                                onDelete = {
                                    ReminderNotificationHelper.cancelReminderAlarm(context, reminder.id)
                                    onDeleteReminder(reminder.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReminderCard(
    reminder: AgentReminder,
    nowMillis: Long,
    onOpenPortal: () -> Unit,
    onToggleComplete: () -> Unit,
    onSnoozeTenMinutes: () -> Unit,
    onDelete: () -> Unit
) {
    val remainingMillis = (reminder.targetEpochMillis - nowMillis).coerceAtLeast(0L)
    val isDue = !reminder.completed && remainingMillis == 0L

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reminder_card_${reminder.id}"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            when {
                isDue -> ApprovalAmber
                reminder.completed -> TerminalGreen.copy(alpha = 0.4f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = reminder.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (reminder.workspaceName.isNotBlank()) {
                        Text(
                            text = reminder.workspaceName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = when {
                        reminder.completed -> TerminalGreenContainer
                        isDue -> ApprovalAmberContainer
                        else -> MaterialTheme.colorScheme.primaryContainer
                    }
                ) {
                    Text(
                        text = when {
                            reminder.completed -> "Revisado"
                            isDue -> "Listo para revisar"
                            else -> "${reminder.durationMinutes} min"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            reminder.completed -> TerminalGreenOnContainer
                            isDue -> ApprovalAmberOnContainer
                            else -> MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = when {
                    reminder.completed -> "00:00"
                    isDue -> "00:00 • Revisar ahora"
                    else -> formatRemainingTime(remainingMillis)
                },
                style = MonoTimerStyle,
                color = when {
                    reminder.completed -> MaterialTheme.colorScheme.onSurfaceVariant
                    isDue -> ApprovalAmber
                    else -> MaterialTheme.colorScheme.primary
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onOpenPortal,
                        modifier = Modifier.height(48.dp),
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Abrir")
                    }

                    OutlinedButton(
                        onClick = onSnoozeTenMinutes,
                        modifier = Modifier.height(48.dp),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("+10m")
                    }
                }

                Row {
                    IconButton(onClick = onToggleComplete) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Marcar como revisado",
                            tint = if (reminder.completed) TerminalGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.cd_delete_item),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

private fun formatRemainingTime(millis: Long): String {
    val totalSeconds = millis / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
