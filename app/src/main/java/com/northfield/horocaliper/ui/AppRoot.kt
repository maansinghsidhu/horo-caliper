package com.northfield.horocaliper.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.northfield.horocaliper.data.export.PdfDossierGenerator
import com.northfield.horocaliper.domain.CaliperEngine
import com.northfield.horocaliper.domain.ReferenceObject
import com.northfield.horocaliper.ui.screens.CaliperScreen
import com.northfield.horocaliper.ui.screens.HallmarksScreen
import com.northfield.horocaliper.ui.screens.ProSyncScreen
import com.northfield.horocaliper.ui.screens.WatchBoxScreen
import com.northfield.horocaliper.ui.state.HoroViewModel
import com.northfield.horocaliper.ui.state.StudioDestination
import com.northfield.horocaliper.ui.state.WatchBoxUiState
import com.northfield.horocaliper.ui.theme.HoroCaliperTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun HoroCaliperRoot(
    viewModel: HoroViewModel,
    modifier: Modifier = Modifier,
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val destination by viewModel.destination.collectAsStateWithLifecycle()
    val caliperState by viewModel.caliperState.collectAsStateWithLifecycle()
    val referenceState by viewModel.referenceState.collectAsStateWithLifecycle()
    val watchBoxState by viewModel.watchBoxState.collectAsStateWithLifecycle()
    val recentMeasurements by viewModel.recentMeasurements.collectAsStateWithLifecycle()
    val entitlementState by viewModel.entitlementState.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val pendingWatchDraft by viewModel.pendingWatchDraft.collectAsStateWithLifecycle()
    val openDriftWatchId by viewModel.openDriftDialogWatchId.collectAsStateWithLifecycle()
    val snackEvent by viewModel.snackEvent.collectAsStateWithLifecycle()
    val shareRequest by viewModel.shareRequest.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(snackEvent?.id) {
        val event = snackEvent ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(event.message)
        viewModel.consumeSnackEvent()
    }

    LaunchedEffect(shareRequest) {
        val req = shareRequest ?: return@LaunchedEffect
        PdfDossierGenerator.launchShareIntent(context, req.file, req.mimeType, req.title)
        viewModel.consumeShareRequest()
    }

    HoroCaliperTheme(
        themeMode = prefs.themeMode,
        useDynamicColor = prefs.useDynamicColor,
    ) {
        Box(
            modifier =
                modifier
                    .fillMaxSize()
                    .semantics { testTagsAsResourceId = true }
                    .imePadding(),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isExpanded = maxWidth >= 600.dp
                if (isExpanded) {
                    PermanentNavigationDrawer(
                        drawerContent = {
                            PermanentDrawerSheet(modifier = Modifier.width(276.dp)) {
                                VaultDrawerContent(
                                    destination = destination,
                                    watchBoxState = watchBoxState,
                                    onSelectDestination = viewModel::navigateTo,
                                    onSelectReference = {
                                        viewModel.selectReferenceObject(it)
                                        viewModel.navigateTo(StudioDestination.CALIPER)
                                    },
                                    onLoadWatch = { watch -> viewModel.loadWatchIntoCaliper(watch) },
                                )
                            }
                        },
                    ) {
                        StudioScaffold(
                            isExpanded = true,
                            destination = destination,
                            isPro = entitlementState.isPro,
                            snackbarHostState = snackbarHostState,
                            onOpenDrawer = {},
                            onNavigate = viewModel::navigateTo,
                        ) { innerPadding ->
                            ActiveStudioPane(
                                destination = destination,
                                viewModel = viewModel,
                                caliperState = caliperState,
                                referenceState = referenceState,
                                watchBoxState = watchBoxState,
                                recentMeasurements = recentMeasurements,
                                entitlementState = entitlementState,
                                cloudSyncState = cloudSyncState,
                                prefs = prefs,
                                pendingWatchDraft = pendingWatchDraft,
                                openDriftWatchId = openDriftWatchId,
                                modifier = Modifier.padding(innerPadding),
                            )
                        }
                    }
                } else {
                    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
                    val scope = rememberCoroutineScope()
                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        drawerContent = {
                            ModalDrawerSheet(modifier = Modifier.width(292.dp)) {
                                VaultDrawerContent(
                                    destination = destination,
                                    watchBoxState = watchBoxState,
                                    onSelectDestination = {
                                        viewModel.navigateTo(it)
                                        scope.launch { drawerState.close() }
                                    },
                                    onSelectReference = {
                                        viewModel.selectReferenceObject(it)
                                        viewModel.navigateTo(StudioDestination.CALIPER)
                                        scope.launch { drawerState.close() }
                                    },
                                    onLoadWatch = { watch ->
                                        viewModel.loadWatchIntoCaliper(watch)
                                        scope.launch { drawerState.close() }
                                    },
                                )
                            }
                        },
                    ) {
                        StudioScaffold(
                            isExpanded = false,
                            destination = destination,
                            isPro = entitlementState.isPro,
                            snackbarHostState = snackbarHostState,
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                            onNavigate = viewModel::navigateTo,
                        ) { innerPadding ->
                            ActiveStudioPane(
                                destination = destination,
                                viewModel = viewModel,
                                caliperState = caliperState,
                                referenceState = referenceState,
                                watchBoxState = watchBoxState,
                                recentMeasurements = recentMeasurements,
                                entitlementState = entitlementState,
                                cloudSyncState = cloudSyncState,
                                prefs = prefs,
                                pendingWatchDraft = pendingWatchDraft,
                                openDriftWatchId = openDriftWatchId,
                                modifier = Modifier.padding(innerPadding),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudioScaffold(
    isExpanded: Boolean,
    destination: StudioDestination,
    isPro: Boolean,
    snackbarHostState: SnackbarHostState,
    onOpenDrawer: () -> Unit,
    onNavigate: (StudioDestination) -> Unit,
    content: @Composable (androidx.compose.foundation.layout.PaddingValues) -> Unit,
) {
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                navigationIcon = {
                    if (!isExpanded) {
                        IconButton(
                            onClick = onOpenDrawer,
                            modifier = Modifier.testTag("vault_drawer_button"),
                        ) {
                            Icon(Icons.Outlined.Menu, contentDescription = "Open Watch Box drawer")
                        }
                    }
                },
                title = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("HoroCaliper", style = MaterialTheme.typography.headlineSmall)
                        if (isPro) {
                            Text(
                                text = "PRO",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (!isExpanded) {
                NavigationBar {
                    StudioDestination.entries.forEach { dest ->
                        NavigationBarItem(
                            selected = destination == dest,
                            onClick = { onNavigate(dest) },
                            icon = { Icon(destinationIcon(dest), contentDescription = null) },
                            label = { Text(dest.label, maxLines = 1) },
                            modifier = Modifier.testTag("nav_${dest.route}"),
                        )
                    }
                }
            }
        },
        content = content,
    )
}

@Composable
private fun VaultDrawerContent(
    destination: StudioDestination,
    watchBoxState: WatchBoxUiState,
    onSelectDestination: (StudioDestination) -> Unit,
    onSelectReference: (ReferenceObject) -> Unit,
    onLoadWatch: (com.northfield.horocaliper.data.local.TimepieceEntity) -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "HOROCALIPER VAULT",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        StudioDestination.entries.forEach { dest ->
            NavigationDrawerItem(
                label = { Text(dest.label) },
                selected = destination == dest,
                onClick = { onSelectDestination(dest) },
                icon = { Icon(destinationIcon(dest), contentDescription = null) },
            )
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
        Text(
            text = "QUICK CALIBRATION",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
        )
        listOf(ReferenceObject.ISO_CARD, ReferenceObject.US_QUARTER, ReferenceObject.EURO_ONE).forEach { ref ->
            NavigationDrawerItem(
                label = { Text(ref.displayName) },
                selected = false,
                onClick = { onSelectReference(ref) },
            )
        }
        if (watchBoxState is WatchBoxUiState.Ready && watchBoxState.watches.isNotEmpty()) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
            Text("WATCH BOX", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            watchBoxState.watches.take(8).forEach { item ->
                val w = item.timepiece
                NavigationDrawerItem(
                    label = {
                        Text("${w.brand} ${w.model} (${CaliperEngine.formatMm(w.lugWidthMm)}mm)")
                    },
                    selected = false,
                    onClick = { onLoadWatch(w) },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun ActiveStudioPane(
    destination: StudioDestination,
    viewModel: HoroViewModel,
    caliperState: com.northfield.horocaliper.ui.state.CaliperStudioState,
    referenceState: com.northfield.horocaliper.ui.state.ReferenceStudioState,
    watchBoxState: WatchBoxUiState,
    recentMeasurements: List<com.northfield.horocaliper.data.local.CaliperMeasurementEntity>,
    entitlementState: com.northfield.horocaliper.data.billing.EntitlementState,
    cloudSyncState: com.northfield.horocaliper.data.cloud.CloudSyncState,
    prefs: com.northfield.horocaliper.data.local.UserPreferences,
    pendingWatchDraft: com.northfield.horocaliper.data.local.TimepieceEntity?,
    openDriftWatchId: String?,
    modifier: Modifier = Modifier,
) {
    when (destination) {
        StudioDestination.CALIPER ->
            CaliperScreen(
                state = caliperState,
                recentMeasurements = recentMeasurements,
                viewModel = viewModel,
                modifier = modifier,
            )
        StudioDestination.HALLMARKS ->
            HallmarksScreen(
                state = referenceState,
                isPro = entitlementState.isPro,
                viewModel = viewModel,
                modifier = modifier,
            )
        StudioDestination.WATCH_BOX ->
            WatchBoxScreen(
                uiState = watchBoxState,
                isPro = entitlementState.isPro,
                pendingWatchDraft = pendingWatchDraft,
                openDriftWatchId = openDriftWatchId,
                viewModel = viewModel,
                modifier = modifier,
            )
        StudioDestination.PRO_SYNC ->
            ProSyncScreen(
                entitlementState = entitlementState,
                cloudSyncState = cloudSyncState,
                preferences = prefs,
                viewModel = viewModel,
                modifier = modifier,
            )
    }
}

private fun destinationIcon(dest: StudioDestination) =
    when (dest) {
        StudioDestination.CALIPER -> Icons.Outlined.Straighten
        StudioDestination.HALLMARKS -> Icons.Outlined.Search
        StudioDestination.WATCH_BOX -> Icons.Outlined.Watch
        StudioDestination.PRO_SYNC -> Icons.Outlined.Verified
    }
