package com.v2ray.ang.ui.main

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.R
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.ui.compose.QRCodeDialog
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import android.os.SystemClock
import java.util.Locale

@Composable
fun MainScreen(
    mainViewModel: MainViewModel,
    onAction: (MainAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
) {
    MaterialTheme(colorScheme = JuniperColors) {
        JuniperMainScreen(mainViewModel, onAction, onNavigate)
    }
}

@Composable
private fun JuniperMainScreen(
    mainViewModel: MainViewModel,
    onAction: (MainAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
) {
    val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
    val groups = uiState.groups
    val isLoading by mainViewModel.isLoading.collectAsStateWithLifecycle()
    val isRunning = uiState.isRunning
    val displayText = mainViewModel.formatStatus(uiState.status)
    val selectedGuid = uiState.selectedGuid
    val doubleColumnDisplay = uiState.doubleColumnDisplay
    val confirmRemove = uiState.confirmRemove
    val shareQRCodeBitmap = uiState.shareQRCodeBitmap

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showDelAllConfirm by remember { mutableStateOf(false) }
    var showDelDuplicateConfirm by remember { mutableStateOf(false) }
    var showDelInvalidConfirm by remember { mutableStateOf(false) }
    var showRemoveConfirm by rememberSaveable(stateSaver = ServerDeleteTarget.Saver) {
        mutableStateOf<ServerDeleteTarget?>(null)
    }

    var shareTarget by remember { mutableStateOf<Triple<String, ProfileItem, Boolean>?>(null) }
    val removeServer: (String, String) -> Unit = { guid, profileName ->
        if (confirmRemove) {
            showRemoveConfirm = ServerDeleteTarget(guid, profileName)
        } else {
            onAction(MainAction.RemoveServer(guid))
        }
    }

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { groups.size.coerceAtLeast(1) }
    )

    val lazyListStates = remember { mutableStateMapOf<String, LazyListState>() }
    val lazyGridStates = remember { mutableStateMapOf<String, LazyGridState>() }

    LaunchedEffect(groups) {
        val validGroupIds = groups.map { it.id }.toSet()
        lazyListStates.keys.retainAll(validGroupIds)
        lazyGridStates.keys.retainAll(validGroupIds)
    }

    LaunchedEffect(groups, uiState.selectedGroupId) {
        if (groups.isEmpty()) return@LaunchedEffect
        val selectedIndex = groups.indexOfFirst { it.id == uiState.selectedGroupId }
            .takeIf { it >= 0 } ?: 0
        if (!pagerState.isScrollInProgress && pagerState.settledPage != selectedIndex) {
            pagerState.scrollToPage(selectedIndex)
        }
    }

    val latestGroups by rememberUpdatedState(groups)

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                val currentGroups = latestGroups
                if (page in currentGroups.indices) {
                    onAction(MainAction.SelectGroup(currentGroups[page].id))
                }
            }
    }

    var confirmClipboardImport by rememberSaveable { mutableStateOf(false) }
    if (confirmClipboardImport) {
        AlertDialog(
            onDismissRequest = { confirmClipboardImport = false },
            title = { Text(stringResource(R.string.zaizy_confirm_paste)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClipboardImport = false
                    onAction(MainAction.ImportClipboard)
                }) {
                    Text(stringResource(R.string.zaizy_paste))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClipboardImport = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    MainDialogs(
        showDelAllConfirm = showDelAllConfirm,
        onDismissDelAll = { showDelAllConfirm = false },
        onConfirmDelAll = { showDelAllConfirm = false; onAction(MainAction.RemoveAllServers) },
        showDelDuplicateConfirm = showDelDuplicateConfirm,
        onDismissDelDuplicate = { showDelDuplicateConfirm = false },
        onConfirmDelDuplicate = { showDelDuplicateConfirm = false; onAction(MainAction.RemoveDuplicateServers) },
        showDelInvalidConfirm = showDelInvalidConfirm,
        onDismissDelInvalid = { showDelInvalidConfirm = false },
        onConfirmDelInvalid = { showDelInvalidConfirm = false; onAction(MainAction.RemoveInvalidServers) },
        showRemoveConfirm = showRemoveConfirm,
        onDismissRemove = { showRemoveConfirm = null },
        onConfirmRemove = { guid -> showRemoveConfirm = null; onAction(MainAction.RemoveServer(guid)) }
    )

    if (shareTarget != null) {
        val (guid, profile, more) = shareTarget!!
        ShareMethodDialog(
            guid = guid,
            profile = profile,
            more = more,
            onDismiss = { shareTarget = null },
            onAction = onAction,
            onRemove = removeServer,
        )
    }
    if (shareQRCodeBitmap != null) {
        QRCodeDialog(bitmap = shareQRCodeBitmap, onDismiss = { onAction(MainAction.DismissQRCodeDialog) })
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            MainDrawerContent(
                drawerState = drawerState,
                onNavigate = { route ->
                    scope.launch { drawerState.close() }
                    onNavigate(route)
                },
                onSearch = {
                    scope.launch {
                        drawerState.close()
                        showSearch = true
                    }
                },
                onMoreMenuAction = { action ->
                    scope.launch { drawerState.close() }
                    when (action) {
                        MainMoreMenuAction.RestartService -> onAction(MainAction.RestartService)
                        MainMoreMenuAction.DeleteAll -> showDelAllConfirm = true
                        MainMoreMenuAction.DeleteDuplicate -> showDelDuplicateConfirm = true
                        MainMoreMenuAction.DeleteInvalid -> showDelInvalidConfirm = true
                        MainMoreMenuAction.ExportAll -> onAction(MainAction.ExportAll)
                        MainMoreMenuAction.LocateSelected -> onAction(MainAction.LocateSelectedServer)
                        MainMoreMenuAction.SortByTestResults -> onAction(MainAction.SortByTestResults)
                        MainMoreMenuAction.TestAll -> onAction(MainAction.TestAllServers)
                        MainMoreMenuAction.TestAllRealPing -> onAction(MainAction.TestRealAllServers)
                        MainMoreMenuAction.UpdateSubscriptions -> onAction(MainAction.UpdateSubscriptions)
                    }
                }
            )
        }
    ) {
        Scaffold(
            contentWindowInsets = ScaffoldDefaults.contentWindowInsets,
            topBar = {
                MainTopBar(
                    isLoading = isLoading,
                    showSearch = showSearch,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { query: String ->
                        searchQuery = query
                        onAction(MainAction.Search(query))
                    },
                    onSearchClose = {
                        searchQuery = ""
                        onAction(MainAction.Search(""))
                        showSearch = false
                    },
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onAction = onAction
                )
            },
            floatingActionButton = {},
        ) { innerPadding ->
            val compact = LocalConfiguration.current.screenHeightDp < 630
            val statusColor = if (isRunning) JuniperConnected else JuniperColors.onSurfaceVariant
            Column(
                modifier = Modifier.fillMaxSize().padding(innerPadding)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                JuniperPowerButton(
                    running = isRunning,
                    diameter = if (compact) 112.dp else 142.dp,
                    onClick = { onAction(MainAction.ToggleService) }
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(6.dp).background(statusColor, CircleShape))
                    Text(
                        text = if (uiState.status == MainStatus.Connected) {
                            connectedStatusText(uiState.sessionStartedAt)
                        } else {
                            displayText
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = statusColor
                    )
                }
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth()
                        .background(JuniperColors.surfaceContainerHigh, RoundedCornerShape(17.dp))
                        .padding(top = 10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.zaizy_servers),
                        style = MaterialTheme.typography.titleLarge.merge(ZaizyBrandTextStyle)
                            .copy(color = JuniperColors.onSurface),
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 7.dp)
                    )
                    if (groups.isNotEmpty()) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.weight(1f),
                            userScrollEnabled = true,
                            beyondViewportPageCount = 1,
                            key = { page -> groups.getOrNull(page)?.id ?: "group-page-$page" }
                        ) { page ->
                            val group = groups.getOrNull(page) ?: return@HorizontalPager

                            GroupPagerPage(
                                groupId = group.id,
                                mainViewModel = mainViewModel,
                                selectedGuid = selectedGuid,
                                locateTarget = uiState.locateTarget,
                                doubleColumnDisplay = doubleColumnDisplay,
                                searchQuery = searchQuery,
                                lazyListStates = lazyListStates,
                                lazyGridStates = lazyGridStates,
                                onSelectServer = { guid -> onAction(MainAction.SelectServer(guid)) },
                                onEditServer = { guid, profile -> onAction(MainAction.EditServer(guid, profile)) },
                                onShareServer = { guid, profile ->
                                    shareTarget = Triple(guid, profile, false)
                                },
                                onMoreServer = { guid, profile ->
                                    shareTarget = Triple(guid, profile, true)
                                },
                                onRemoveServer = removeServer,
                                usageInfo = group.usageInfo,
                                groupTitle = group.remarks,
                                onOpenLink = { url -> onAction(MainAction.OpenSubscriptionLink(url)) },
                                contentPadding = PaddingValues(bottom = 6.dp)
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.zaizy_no_servers),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            color = JuniperColors.onSurfaceVariant
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val border = BorderStroke(1.dp, JuniperColors.outlineVariant)
                    val colors = ButtonDefaults.outlinedButtonColors(contentColor = JuniperColors.onSurface)
                    val padding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                    OutlinedButton(
                        onClick = { confirmClipboardImport = true },
                        modifier = Modifier.weight(1f),
                        border = border,
                        colors = colors,
                        contentPadding = padding
                    ) {
                        Icon(painterResource(R.drawable.ic_copy), contentDescription = null, modifier = Modifier.size(15.dp))
                        Text(stringResource(R.string.zaizy_import_clipboard), modifier = Modifier.padding(start = 6.dp))
                    }
                    OutlinedButton(
                        onClick = { onAction(MainAction.ImportQRcode) },
                        modifier = Modifier.weight(1f),
                        border = border,
                        colors = colors,
                        contentPadding = padding
                    ) {
                        Icon(painterResource(R.drawable.ic_scan_24dp), contentDescription = null, modifier = Modifier.size(15.dp))
                        Text(stringResource(R.string.zaizy_import_qr), modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun connectedStatusText(startedAt: Long?): String {
    val label = androidx.compose.ui.res.stringResource(com.v2ray.ang.R.string.zaizy_connection_connected)
    if (startedAt == null) return label

    var now by remember(startedAt) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(startedAt) {
        while (true) {
            now = SystemClock.elapsedRealtime()
            val elapsedMillis = (now - startedAt).coerceAtLeast(0L)
            delay(1000L - elapsedMillis % 1000L)
        }
    }

    val seconds = (now - startedAt).coerceAtLeast(0L) / 1000L
    val duration = String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
    return "$label · $duration"
}
