package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DEFAULT_ANTIGRAVITY_URL
import com.example.data.Workspace
import com.example.data.WorkspaceMode
import com.example.data.WorkspaceStatus
import com.example.service.AntigravityLauncher
import com.example.ui.theme.ApprovalAmber
import com.example.ui.theme.ApprovalAmberContainer
import com.example.ui.theme.ApprovalAmberOnContainer
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.TerminalGreen
import com.example.ui.theme.TerminalGreenContainer
import com.example.ui.theme.TerminalGreenOnContainer
import com.example.viewmodel.DataUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConsoleScreen(
    workspacesState: DataUiState<List<Workspace>>,
    onOpenComposer: () -> Unit,
    onCreateQuickReminder: (Workspace) -> Unit,
    onSaveWorkspace: (
        existingId: String?,
        name: String,
        machineLabel: String,
        mode: WorkspaceMode,
        sessionUrl: String,
        branchOrNotes: String,
        status: WorkspaceStatus,
        onDone: () -> Unit
    ) -> Unit,
    onUpdateStatus: (String, WorkspaceStatus) -> Unit,
    onDeleteWorkspace: (String) -> Unit
) {
    val context = LocalContext.current
    var showEditor by remember { mutableStateOf(false) }
    var editingWorkspace by remember { mutableStateOf<Workspace?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "hero_launcher") {
                AntigravityHeroCard(
                    onLaunchDefault = {
                        AntigravityLauncher.launchPortal(context, DEFAULT_ANTIGRAVITY_URL)
                    },
                    onQuickDictate = onOpenComposer
                )
            }

            when (workspacesState) {
                is DataUiState.Loading -> {
                    item(key = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                is DataUiState.Error -> {
                    item(key = "error") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = workspacesState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                is DataUiState.Success -> {
                    val workspaces = workspacesState.data
                    item(key = "metrics_header") {
                        WorkspaceMetricsStrip(
                            workspaces = workspaces,
                            onAddClick = {
                                editingWorkspace = null
                                showEditor = true
                            }
                        )
                    }

                    if (workspaces.isEmpty()) {
                        item(key = "empty_workspaces") {
                            EmptyWorkspacesCard(
                                onAddWorkspace = {
                                    editingWorkspace = null
                                    showEditor = true
                                }
                            )
                        }
                    } else {
                        items(workspaces, key = { it.id }) { workspace ->
                            WorkspaceCard(
                                workspace = workspace,
                                onOpenSession = {
                                    AntigravityLauncher.launchPortal(context, workspace.effectiveUrl)
                                },
                                onStatusChange = { newStatus ->
                                    onUpdateStatus(workspace.id, newStatus)
                                },
                                onQuickReminder = { onCreateQuickReminder(workspace) },
                                onEdit = {
                                    editingWorkspace = workspace
                                    showEditor = true
                                },
                                onDelete = { onDeleteWorkspace(workspace.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showEditor = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            WorkspaceEditorContent(
                initial = editingWorkspace,
                onCancel = { showEditor = false },
                onSave = { name, machine, mode, url, notes, status ->
                    onSaveWorkspace(
                        editingWorkspace?.id,
                        name,
                        machine,
                        mode,
                        url,
                        notes,
                        status
                    ) {
                        showEditor = false
                    }
                }
            )
        }
    }
}

@Composable
private fun AntigravityHeroCard(
    onLaunchDefault: () -> Unit,
    onQuickDictate: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_console_hero_1797449790115),
                contentDescription = stringResource(R.string.cd_hero_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .clip(MaterialTheme.shapes.large)
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(TerminalGreen)
                    )
                    Text(
                        text = "antigravity.google",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Portal Remoto Especializado",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Revisa planes, aprueba pasos y controla tus agentes desde el celular sin perder tu sesión.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onLaunchDefault,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("launch_antigravity_button"),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RocketLaunch,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.open_antigravity),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = onQuickDictate,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("quick_dictate_button"),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = stringResource(R.string.cd_voice_dictation),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Dictar",
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkspaceMetricsStrip(
    workspaces: List<Workspace>,
    onAddClick: () -> Unit
) {
    val runningCount = workspaces.count { it.parsedStatus == WorkspaceStatus.RUNNING }
    val waitingCount = workspaces.count { it.parsedStatus == WorkspaceStatus.WAITING_APPROVAL }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Workspaces y Máquinas",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "${workspaces.size} registrados • $runningCount ejecutando • $waitingCount esperando",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        OutlinedButton(
            onClick = onAddClick,
            modifier = Modifier
                .height(48.dp)
                .testTag("add_workspace_button"),
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(R.string.cd_add_workspace),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Nuevo")
        }
    }
}

@Composable
private fun EmptyWorkspacesCard(
    onAddWorkspace: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(
                    imageVector = Icons.Filled.Terminal,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(14.dp)
                        .size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Registra tu primera estación o agente",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Guarda tu PC con Remote Control (ej. workstation-primary) o tus Remote Agents en la nube para abrir sesiones en un toque.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onAddWorkspace,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_add_workspace_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Agregar workspace")
            }
        }
    }
}

@Composable
private fun WorkspaceCard(
    workspace: Workspace,
    onOpenSession: () -> Unit,
    onStatusChange: (WorkspaceStatus) -> Unit,
    onQuickReminder: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val status = workspace.parsedStatus
    val statusColors = statusColorPair(status)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("workspace_card_${workspace.id}"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (status == WorkspaceStatus.WAITING_APPROVAL) {
                ApprovalAmber.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Icon(
                        imageVector = if (workspace.parsedMode == WorkspaceMode.REMOTE_CONTROL) {
                            Icons.Filled.Computer
                        } else {
                            Icons.Filled.Cloud
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(10.dp)
                            .size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = workspace.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = buildString {
                        append(workspace.parsedMode.label)
                        if (workspace.machineLabel.isNotBlank()) {
                            append(" • ")
                            append(workspace.machineLabel)
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusColors.first
                ) {
                    Text(
                        text = status.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColors.second,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (workspace.branchOrNotes.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = workspace.branchOrNotes,
                        style = MonoCodeStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Quick status chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WorkspaceStatus.entries.forEach { option ->
                    val selected = option == status
                    val chipContainer by animateColorAsState(
                        targetValue = if (selected) {
                            statusColorPair(option).first
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        label = "statusChip"
                    )
                    FilterChip(
                        selected = selected,
                        onClick = { if (!selected) onStatusChange(option) },
                        label = {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = chipContainer,
                            selectedLabelColor = statusColorPair(option).second
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Button(
                    onClick = onOpenSession,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("open_workspace_button_${workspace.id}"),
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
                    Text("Abrir sesión")
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onQuickReminder) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = stringResource(R.string.cd_add_reminder),
                            tint = ApprovalAmber,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = stringResource(R.string.cd_edit_item),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.cd_delete_item),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun statusColorPair(status: WorkspaceStatus): Pair<Color, Color> = when (status) {
    WorkspaceStatus.ACTIVE -> TerminalGreenContainer to TerminalGreenOnContainer
    WorkspaceStatus.RUNNING -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    WorkspaceStatus.WAITING_APPROVAL -> ApprovalAmberContainer to ApprovalAmberOnContainer
    WorkspaceStatus.PAUSED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
private fun WorkspaceEditorContent(
    initial: Workspace?,
    onCancel: () -> Unit,
    onSave: (
        name: String,
        machineLabel: String,
        mode: WorkspaceMode,
        sessionUrl: String,
        branchOrNotes: String,
        status: WorkspaceStatus
    ) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var machineLabel by remember(initial) { mutableStateOf(initial?.machineLabel.orEmpty()) }
    var mode by remember(initial) { mutableStateOf(initial?.parsedMode ?: WorkspaceMode.REMOTE_CONTROL) }
    var sessionUrl by remember(initial) { mutableStateOf(initial?.sessionUrl.orEmpty()) }
    var notes by remember(initial) { mutableStateOf(initial?.branchOrNotes.orEmpty()) }
    var status by remember(initial) { mutableStateOf(initial?.parsedStatus ?: WorkspaceStatus.ACTIVE) }
    var validationError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (initial == null) "Nuevo workspace" else "Editar workspace",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= 80) name = it },
            label = { Text("Nombre del proyecto o workspace *") },
            placeholder = { Text("ej. Payments API") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("workspace_name_input")
        )

        OutlinedTextField(
            value = machineLabel,
            onValueChange = { if (it.length <= 80) machineLabel = it },
            label = { Text("Etiqueta de máquina / dispositivo") },
            placeholder = { Text("ej. workstation-primary o cloud-agent") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = "Modo de ejecución",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            WorkspaceMode.entries.forEach { option ->
                val selected = mode == option
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { mode = option },
                    shape = MaterialTheme.shapes.medium,
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = option.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = sessionUrl,
            onValueChange = { if (it.length <= 500) sessionUrl = it },
            label = { Text("URL directa de sesión (opcional)") },
            placeholder = { Text(DEFAULT_ANTIGRAVITY_URL) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = notes,
            onValueChange = { if (it.length <= 300) notes = it },
            label = { Text("Rama Git o notas activas") },
            placeholder = { Text("ej. feat/checkout-v2 • revisar migraciones") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )

        if (validationError != null) {
            Text(
                text = validationError.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Text("Cancelar")
            }
            Button(
                onClick = {
                    val cleanName = name.trim()
                    val cleanUrl = sessionUrl.trim()
                    if (cleanName.isEmpty()) {
                        validationError = "Ingresa un nombre para el workspace."
                        return@Button
                    }
                    if (cleanUrl.isNotEmpty() && !cleanUrl.startsWith("https://")) {
                        validationError = "La URL opcional debe comenzar con https://"
                        return@Button
                    }
                    validationError = null
                    onSave(cleanName, machineLabel, mode, cleanUrl, notes, status)
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("save_workspace_button")
            ) {
                Text("Guardar")
            }
        }
    }
}
