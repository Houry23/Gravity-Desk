package com.example.ui

import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.DEFAULT_ANTIGRAVITY_URL
import com.example.data.GravityDeskRepository
import com.example.data.Workspace
import com.example.firebase.findActivity
import com.example.firebase.signOutGoogle
import com.example.service.AntigravityLauncher
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ComposerScreen
import com.example.ui.screens.ConsoleScreen
import com.example.ui.screens.TimersScreen
import com.example.ui.screens.VaultScreen
import com.example.viewmodel.CompanionViewModel
import com.example.viewmodel.DataUiState
import com.example.viewmodel.PromptAiViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private enum class DeckDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    CONSOLE("console", R.string.nav_console, Icons.Filled.Terminal, Icons.Outlined.Terminal, "nav_console"),
    COMPOSER("composer", R.string.nav_composer, Icons.Filled.EditNote, Icons.Outlined.EditNote, "nav_composer"),
    VAULT("vault", R.string.nav_vault, Icons.Filled.Bookmarks, Icons.Outlined.Bookmarks, "nav_vault"),
    TIMERS("timers", R.string.nav_timers, Icons.Filled.Alarm, Icons.Outlined.Alarm, "nav_timers")
}

@Composable
fun GravityDeskApp(
    launchPortalUrlFromNotification: String? = null,
    onConsumedLaunchPortalUrl: () -> Unit = {}
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        val displayLabel = user.displayName?.takeIf { it.isNotBlank() } ?: user.email.orEmpty()
        key(uid) {
            AuthenticatedDeckShell(
                currentUserId = uid,
                userDisplayLabel = displayLabel,
                launchPortalUrlFromNotification = launchPortalUrlFromNotification,
                onConsumedLaunchPortalUrl = onConsumedLaunchPortalUrl
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedDeckShell(
    currentUserId: String,
    userDisplayLabel: String,
    launchPortalUrlFromNotification: String?,
    onConsumedLaunchPortalUrl: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val companionViewModel: CompanionViewModel = viewModel(
        key = "companion_$currentUserId",
        factory = viewModelFactory {
            initializer {
                CompanionViewModel(GravityDeskRepository(context.applicationContext))
            }
        }
    )

    val aiViewModel: PromptAiViewModel = viewModel(
        key = "ai_$currentUserId",
        factory = viewModelFactory {
            initializer { PromptAiViewModel() }
        }
    )

    val workspacesState by companionViewModel.workspacesState.collectAsStateWithLifecycle()
    val templatesState by companionViewModel.templatesState.collectAsStateWithLifecycle()
    val historyState by companionViewModel.promptHistoryState.collectAsStateWithLifecycle()
    val remindersState by companionViewModel.remindersState.collectAsStateWithLifecycle()
    val selectedWorkspaceId by companionViewModel.selectedWorkspaceId.collectAsStateWithLifecycle()
    val keepScreenAwake by companionViewModel.keepScreenAwake.collectAsStateWithLifecycle()
    val aiState by aiViewModel.aiState.collectAsStateWithLifecycle()

    var composerDraft by rememberSaveable(currentUserId) { mutableStateOf("") }
    var prefilledReminderWorkspace by remember { mutableStateOf<Workspace?>(null) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: DeckDestination.CONSOLE.route

    // Keep-screen-awake window flag while enabled in Timers
    DisposableEffect(keepScreenAwake) {
        val activity = context.findActivity()
        if (keepScreenAwake) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(launchPortalUrlFromNotification) {
        if (!launchPortalUrlFromNotification.isNullOrBlank()) {
            AntigravityLauncher.launchPortal(context, launchPortalUrlFromNotification)
            onConsumedLaunchPortalUrl()
        }
    }

    LaunchedEffect(companionViewModel) {
        companionViewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val loadedWorkspaces = (workspacesState as? DataUiState.Success)?.data.orEmpty()
    val targetSessionUrl = remember(loadedWorkspaces, selectedWorkspaceId) {
        loadedWorkspaces.firstOrNull { it.id == selectedWorkspaceId }?.effectiveUrl
            ?: DEFAULT_ANTIGRAVITY_URL
    }

    fun navigateTo(destination: DeckDestination) {
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.img_launcher_mark_1797449804974),
                                contentDescription = stringResource(R.string.app_name),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        if (userDisplayLabel.isNotBlank()) {
                            Text(
                                text = userDisplayLabel.substringBefore("@"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(end = 4.dp)
                            )
                        }
                        IconButton(
                            onClick = { showSignOutConfirm = true },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = stringResource(R.string.cd_sign_out),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        DeckDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                modifier = Modifier.testTag(dest.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        DeckDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                modifier = Modifier.testTag(dest.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = DeckDestination.CONSOLE.route,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(DeckDestination.CONSOLE.route) {
                            ConsoleScreen(
                                workspacesState = workspacesState,
                                onOpenComposer = { navigateTo(DeckDestination.COMPOSER) },
                                onCreateQuickReminder = { ws ->
                                    prefilledReminderWorkspace = ws
                                    navigateTo(DeckDestination.TIMERS)
                                },
                                onSaveWorkspace = { id, name, machine, mode, url, notes, status, onDone ->
                                    companionViewModel.saveWorkspace(
                                        existingId = id,
                                        name = name,
                                        machineLabel = machine,
                                        mode = mode,
                                        sessionUrl = url,
                                        branchOrNotes = notes,
                                        status = status,
                                        onComplete = onDone
                                    )
                                },
                                onUpdateStatus = { id, status ->
                                    companionViewModel.updateWorkspaceStatus(id, status)
                                },
                                onDeleteWorkspace = { id ->
                                    companionViewModel.deleteWorkspace(id)
                                }
                            )
                        }

                        composable(DeckDestination.COMPOSER.route) {
                            ComposerScreen(
                                draftText = composerDraft,
                                onDraftChange = { composerDraft = it },
                                workspaces = loadedWorkspaces,
                                selectedWorkspaceId = selectedWorkspaceId,
                                onSelectWorkspace = companionViewModel::selectWorkspace,
                                aiState = aiState,
                                historyState = historyState,
                                onEnhancePrompt = { raw, mode, wsContext ->
                                    aiViewModel.enhancePrompt(raw, mode, wsContext) { enhanced ->
                                        companionViewModel.savePromptHistory(
                                            rawInput = raw,
                                            enhancedPrompt = enhanced,
                                            mode = mode,
                                            workspaceName = wsContext.take(80)
                                        )
                                    }
                                },
                                onResetAiState = aiViewModel::resetState,
                                onSaveAsTemplate = { title, category, slash, body ->
                                    companionViewModel.saveTemplate(
                                        existingId = null,
                                        title = title,
                                        category = category,
                                        slashCommand = slash,
                                        body = body,
                                        favorite = false
                                    )
                                },
                                onDeleteHistory = companionViewModel::deletePromptHistory,
                                onShowSnackbar = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }

                        composable(DeckDestination.VAULT.route) {
                            VaultScreen(
                                templatesState = templatesState,
                                targetSessionUrl = targetSessionUrl,
                                onLoadIntoComposer = { text ->
                                    composerDraft = text
                                    navigateTo(DeckDestination.COMPOSER)
                                },
                                onSaveTemplate = { id, title, cat, slash, body, fav, onDone ->
                                    companionViewModel.saveTemplate(
                                        existingId = id,
                                        title = title,
                                        category = cat,
                                        slashCommand = slash,
                                        body = body,
                                        favorite = fav,
                                        onComplete = onDone
                                    )
                                },
                                onToggleFavorite = companionViewModel::toggleTemplateFavorite,
                                onRecordUse = companionViewModel::recordTemplateUse,
                                onDeleteTemplate = companionViewModel::deleteTemplate,
                                onSeedStarterPack = companionViewModel::seedStarterTemplates,
                                onShowSnackbar = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }

                        composable(DeckDestination.TIMERS.route) {
                            TimersScreen(
                                remindersState = remindersState,
                                workspaces = loadedWorkspaces,
                                prefilledWorkspace = prefilledReminderWorkspace,
                                onClearPrefilledWorkspace = { prefilledReminderWorkspace = null },
                                keepScreenAwake = keepScreenAwake,
                                onKeepScreenAwakeChange = companionViewModel::setKeepScreenAwake,
                                onCreateReminder = { title, wsName, wsUrl, mins, onScheduled ->
                                    companionViewModel.createReminder(
                                        title = title,
                                        workspaceName = wsName,
                                        sessionUrl = wsUrl,
                                        durationMinutes = mins,
                                        onScheduled = onScheduled
                                    )
                                },
                                onSetCompleted = { id, done ->
                                    companionViewModel.setReminderCompleted(id, done)
                                },
                                onRescheduleReminder = { id, mins, onRescheduled ->
                                    companionViewModel.rescheduleReminder(id, mins, onRescheduled)
                                },
                                onDeleteReminder = { id ->
                                    companionViewModel.deleteReminder(id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.sign_out)) },
            text = { Text("Se cerrará tu sesión de Google en GravityDesk. Tus workspaces y plantillas seguirán seguros en la nube.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutConfirm = false
                        signOutGoogle(credentialManager, scope)
                    }
                ) {
                    Text("Cerrar sesión", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}
