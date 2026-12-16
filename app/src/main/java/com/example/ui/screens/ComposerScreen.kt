package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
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
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.DEFAULT_ANTIGRAVITY_URL
import com.example.data.PromptEnhanceMode
import com.example.data.PromptHistoryEntry
import com.example.data.QuickSlashCommands
import com.example.data.TemplateCategory
import com.example.data.Workspace
import com.example.service.AntigravityLauncher
import com.example.service.VoiceDictationController
import com.example.service.VoiceDictationState
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.TerminalGreen
import com.example.ui.theme.TerminalGreenContainer
import com.example.viewmodel.DataUiState
import com.example.viewmodel.PromptAiState

@Composable
fun ComposerScreen(
    draftText: String,
    onDraftChange: (String) -> Unit,
    workspaces: List<Workspace>,
    selectedWorkspaceId: String?,
    onSelectWorkspace: (String?) -> Unit,
    aiState: PromptAiState,
    historyState: DataUiState<List<PromptHistoryEntry>>,
    onEnhancePrompt: (rawDraft: String, mode: PromptEnhanceMode, workspaceContext: String) -> Unit,
    onResetAiState: () -> Unit,
    onSaveAsTemplate: (title: String, category: TemplateCategory, slashCommand: String, body: String) -> Unit,
    onDeleteHistory: (String) -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    val context = LocalContext.current
    var enhanceMode by remember { mutableStateOf(PromptEnhanceMode.STRUCTURED_TASK) }
    var dictationState by remember { mutableStateOf<VoiceDictationState>(VoiceDictationState.Idle) }
    var showSaveTemplateDialog by remember { mutableStateOf(false) }

    val selectedWorkspace = remember(workspaces, selectedWorkspaceId) {
        workspaces.firstOrNull { it.id == selectedWorkspaceId }
    }
    val targetUrl = selectedWorkspace?.effectiveUrl ?: DEFAULT_ANTIGRAVITY_URL

    val voiceController = remember(context) {
        VoiceDictationController(
            context = context,
            onStateChanged = { dictationState = it },
            onFinalResult = { spoken ->
                val updated = if (draftText.isBlank()) spoken else "${draftText.trimEnd()} $spoken"
                onDraftChange(updated)
            }
        )
    }

    DisposableEffect(voiceController) {
        onDispose { voiceController.stopAndRelease() }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceController.startListening()
        } else {
            dictationState = VoiceDictationState.Error(
                "Permiso de micrófono denegado. Puedes escribir manualmente o habilitarlo en Ajustes."
            )
        }
    }

    val displayedAiPrompt = when (aiState) {
        is PromptAiState.Streaming -> aiState.text
        is PromptAiState.Success -> aiState.text
        else -> null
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
            item(key = "composer_header") {
                Column {
                    Text(
                        text = "Compositor de Prompts",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Dicta por voz, agrega comandos slash y pule con IA antes de enviar a Antigravity.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (workspaces.isNotEmpty()) {
                item(key = "workspace_target_strip") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Destino al abrir Antigravity",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedWorkspaceId == null,
                                onClick = { onSelectWorkspace(null) },
                                label = { Text("antigravity.google") }
                            )
                            workspaces.forEach { ws ->
                                FilterChip(
                                    selected = selectedWorkspaceId == ws.id,
                                    onClick = { onSelectWorkspace(ws.id) },
                                    label = { Text(ws.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                    }
                }
            }

            item(key = "slash_commands_bar") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Comandos rápidos",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickSlashCommands.forEach { (cmd, _) ->
                            AssistChip(
                                onClick = {
                                    val trimmed = draftText.trimStart()
                                    val next = if (trimmed.startsWith(cmd)) {
                                        draftText
                                    } else if (trimmed.isEmpty()) {
                                        "$cmd "
                                    } else {
                                        "$cmd $trimmed"
                                    }
                                    onDraftChange(next)
                                },
                                label = {
                                    Text(
                                        text = cmd,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    labelColor = MaterialTheme.colorScheme.primary
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            )
                        }
                    }
                }
            }

            item(key = "editor_panel") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PROMPT.MD",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (draftText.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            onDraftChange("")
                                            onResetAiState()
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Clear,
                                            contentDescription = stringResource(R.string.cd_clear_text),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                val isListening = dictationState is VoiceDictationState.Listening
                                Button(
                                    onClick = {
                                        if (isListening) {
                                            voiceController.stopListening()
                                        } else {
                                            val hasPermission = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (hasPermission) {
                                                voiceController.startListening()
                                            } else {
                                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("voice_dictation_button"),
                                    shape = MaterialTheme.shapes.small,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isListening) MaterialTheme.colorScheme.error else TerminalGreenContainer,
                                        contentColor = if (isListening) MaterialTheme.colorScheme.onError else TerminalGreen
                                    )
                                ) {
                                    Icon(
                                        imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                                        contentDescription = stringResource(R.string.cd_voice_dictation),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (isListening) "Detener" else "Dictar")
                                }
                            }
                        }

                        AnimatedVisibility(visible = dictationState is VoiceDictationState.Listening) {
                            val partial = (dictationState as? VoiceDictationState.Listening)?.partialText.orEmpty()
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.small,
                                color = TerminalGreenContainer
                            ) {
                                Text(
                                    text = if (partial.isNotBlank()) "Escuchando: $partial" else "Escuchando tu instrucción...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TerminalGreen,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        AnimatedVisibility(visible = dictationState is VoiceDictationState.Error) {
                            val err = (dictationState as? VoiceDictationState.Error)?.message.orEmpty()
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = draftText,
                            onValueChange = { if (it.length <= 4000) onDraftChange(it) },
                            placeholder = {
                                Text(
                                    text = "Ej. /fix revisa por qué falla la paginación en el endpoint de órdenes y agrega una prueba unitaria...",
                                    style = MonoCodeStyle
                                )
                            },
                            textStyle = MonoCodeStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                            minLines = 5,
                            maxLines = 10,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.background,
                                unfocusedContainerColor = MaterialTheme.colorScheme.background
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("prompt_composer_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val textToSend = displayedAiPrompt?.ifBlank { draftText } ?: draftText
                                    if (textToSend.isBlank()) {
                                        onShowSnackbar("Escribe o dicta un prompt primero.")
                                    } else {
                                        AntigravityLauncher.copyPromptAndLaunch(context, textToSend, targetUrl)
                                        onShowSnackbar("Prompt copiado — abriendo Antigravity")
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("composer_copy_open_button"),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Copiar y abrir")
                            }

                            IconButton(
                                onClick = {
                                    val textToCopy = displayedAiPrompt?.ifBlank { draftText } ?: draftText
                                    if (textToCopy.isBlank()) {
                                        onShowSnackbar("Nada que copiar todavía.")
                                    } else {
                                        AntigravityLauncher.copyToClipboard(context, "GravityDesk Prompt", textToCopy)
                                        onShowSnackbar("Prompt copiado al portapapeles")
                                    }
                                },
                                modifier = Modifier.testTag("composer_copy_only_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = stringResource(R.string.copy_only),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }

                            IconButton(
                                onClick = {
                                    val body = displayedAiPrompt?.ifBlank { draftText } ?: draftText
                                    if (body.isBlank()) {
                                        onShowSnackbar("Escribe un prompt antes de guardarlo.")
                                    } else {
                                        showSaveTemplateDialog = true
                                    }
                                },
                                modifier = Modifier.testTag("composer_save_template_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.BookmarkAdd,
                                    contentDescription = stringResource(R.string.cd_add_template),
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }
            }

            item(key = "ai_refiner_card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Pulir prompt técnico con IA",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = enhanceMode.hint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PromptEnhanceMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = enhanceMode == mode,
                                    onClick = { enhanceMode = mode },
                                    label = { Text(mode.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                )
                            }
                        }

                        val isGenerating = aiState is PromptAiState.Loading || aiState is PromptAiState.Streaming
                        Button(
                            onClick = {
                                onEnhancePrompt(
                                    draftText,
                                    enhanceMode,
                                    selectedWorkspace?.let { "${it.name} (${it.branchOrNotes})" }.orEmpty()
                                )
                            },
                            enabled = !isGenerating && draftText.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("enhance_prompt_ai_button"),
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            )
                        ) {
                            if (isGenerating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onSecondary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Estructurando prompt...")
                            } else {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Pulir con IA")
                            }
                        }

                        when (aiState) {
                            is PromptAiState.Idle -> Unit
                            is PromptAiState.Loading -> {
                                Text(
                                    text = "Analizando borrador técnico...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            is PromptAiState.Streaming,
                            is PromptAiState.Success -> {
                                val text = if (aiState is PromptAiState.Streaming) aiState.text else (aiState as PromptAiState.Success).text
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.background,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f))
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = if (aiState is PromptAiState.Streaming) "GENERANDO..." else "PROMPT LISTO PARA ANTIGRAVITY",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = text,
                                            style = MonoCodeStyle,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (aiState is PromptAiState.Success) {
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedButton(
                                                    onClick = {
                                                        onDraftChange(text)
                                                        onShowSnackbar("Prompt aplicado al editor")
                                                    },
                                                    modifier = Modifier.height(48.dp)
                                                ) {
                                                    Text("Usar en editor")
                                                }
                                                Button(
                                                    onClick = {
                                                        AntigravityLauncher.copyPromptAndLaunch(context, text, targetUrl)
                                                        onShowSnackbar("Prompt IA copiado — abriendo Antigravity")
                                                    },
                                                    modifier = Modifier.height(48.dp)
                                                ) {
                                                    Text("Enviar ahora")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            is PromptAiState.Error -> {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.errorContainer
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = aiState.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        TextButton(
                                            onClick = {
                                                onEnhancePrompt(
                                                    draftText,
                                                    enhanceMode,
                                                    selectedWorkspace?.name.orEmpty()
                                                )
                                            }
                                        ) {
                                            Text("Reintentar")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "history_title") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Historial reciente sincronizado",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            when (historyState) {
                is DataUiState.Loading -> {
                    item(key = "history_loading") {
                        Text(
                            text = "Cargando historial...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                is DataUiState.Error -> {
                    item(key = "history_error") {
                        Text(
                            text = historyState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                is DataUiState.Success -> {
                    val entries = historyState.data
                    if (entries.isEmpty()) {
                        item(key = "history_empty") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Text(
                                    text = "Los prompts que pulas con IA se guardarán aquí automáticamente para reutilizarlos.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    } else {
                        items(entries, key = { it.id }) { entry ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Text(
                                                text = entry.parsedMode.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                        Row {
                                            TextButton(
                                                onClick = {
                                                    onDraftChange(entry.enhancedPrompt)
                                                    onShowSnackbar("Prompt cargado en el compositor")
                                                }
                                            ) {
                                                Text("Cargar")
                                            }
                                            IconButton(onClick = { onDeleteHistory(entry.id) }) {
                                                Icon(
                                                    imageVector = Icons.Filled.Delete,
                                                    contentDescription = stringResource(R.string.cd_delete_item),
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = entry.enhancedPrompt,
                                        style = MonoCodeStyle,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSaveTemplateDialog) {
        val bodyToSave = (displayedAiPrompt?.ifBlank { draftText } ?: draftText).trim()
        QuickSaveTemplateDialog(
            initialBody = bodyToSave,
            onDismiss = { showSaveTemplateDialog = false },
            onConfirm = { title, category, slash ->
                onSaveAsTemplate(title, category, slash, bodyToSave)
                showSaveTemplateDialog = false
            }
        )
    }
}

@Composable
private fun QuickSaveTemplateDialog(
    initialBody: String,
    onDismiss: () -> Unit,
    onConfirm: (title: String, category: TemplateCategory, slashCommand: String) -> Unit
) {
    val detectedSlash = remember(initialBody) {
        val firstToken = initialBody.trim().substringBefore(" ")
        if (firstToken.startsWith("/") && firstToken.length <= 24) firstToken else ""
    }
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(TemplateCategory.GENERAL) }
    var slash by remember { mutableStateOf(detectedSlash) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Guardar en Vault") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 80) title = it },
                    label = { Text("Título de la plantilla *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = slash,
                    onValueChange = { if (it.length <= 32) slash = it },
                    label = { Text("Comando slash (opcional)") },
                    placeholder = { Text("/plan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TemplateCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().isNotEmpty()) {
                        onConfirm(title.trim(), category, slash.trim())
                    }
                },
                enabled = title.trim().isNotEmpty()
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
