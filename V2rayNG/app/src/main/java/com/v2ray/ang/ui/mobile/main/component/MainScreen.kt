package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.ui.mobile.compose.AppDivider
import com.v2ray.ang.ui.mobile.compose.GlassBackground
import com.v2ray.ang.ui.mobile.compose.Layout2BottomNav
import com.v2ray.ang.ui.mobile.compose.rememberLayout2
import com.v2ray.ang.ui.mobile.compose.Layout2PageTitle
import com.v2ray.ang.ui.mobile.compose.Layout2Tab
import com.v2ray.ang.ui.mobile.compose.LocalDarkTheme
import com.v2ray.ang.ui.mobile.compose.QRCodeDialog
import com.v2ray.ang.ui.mobile.compose.SubscriptionUpdateDialog
import com.v2ray.ang.ui.mobile.UpdateAvailableDialog
import com.v2ray.ang.vm.CheckUpdateViewModel
import com.v2ray.ang.ui.mobile.compose.verticalScrollbar
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.vm.MainViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
    mainViewModel: MainViewModel,
    onAction: (MainAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
) {
    val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
    // Opening the app checks for a newer build once and offers it, so a release is not missed just
    // because the check-update screen was never opened.
    val updateViewModel: CheckUpdateViewModel = viewModel()
    LaunchedEffect(Unit) { updateViewModel.checkForUpdatesOnLaunch() }
    UpdateAvailableDialog(viewModel = updateViewModel)
    val groups = uiState.groups
    val isLoading by mainViewModel.isLoading.collectAsStateWithLifecycle()
    val isRunning = uiState.isRunning
    val displayText = mainViewModel.formatStatus(uiState.status)
    val selectedGuid = uiState.selectedGuid
    val doubleColumnDisplay = uiState.doubleColumnDisplay
    val confirmRemove = uiState.confirmRemove
    val shareQRCodeBitmap = uiState.shareQRCodeBitmap

    // "Layout 2" turns this screen into the shell's connection tab: a large page header plus the
    // pill navigation pinned to the bottom.
    val isLayout2 = rememberLayout2()
    val isDarkTheme = LocalDarkTheme.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var showSearch by rememberSaveable { mutableStateOf(false) }
    val searchQuery = uiState.searchQuery
    var showDelAllConfirm by remember { mutableStateOf(false) }
    var showDelDuplicateConfirm by remember { mutableStateOf(false) }
    var showDelInvalidConfirm by remember { mutableStateOf(false) }
    var showSubscriptionUpdateDialog by remember { mutableStateOf(false) }
    var showCountryMenu by remember { mutableStateOf(false) }
    var showProtocolMenu by remember { mutableStateOf(false) }
    val selectedGroupStateFlow = remember(uiState.selectedGroupId) {
        mainViewModel.serverGroupState(uiState.selectedGroupId)
    }
    val selectedGroupState by selectedGroupStateFlow.collectAsStateWithLifecycle()
    val availableProtocols = remember(selectedGroupState.servers) {
        selectedGroupState.servers.map { it.profile.configType.name }.distinct().sorted()
    }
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

    // Shared by the layout 1 top bar and the layout 2 overflow menu, so both keep every action.
    val onMoreMenuAction: (MainMoreMenuAction) -> Unit = { action ->
        when (action) {
            MainMoreMenuAction.RestartService -> onAction(MainAction.RestartService)
            MainMoreMenuAction.DeleteAll -> showDelAllConfirm = true
            MainMoreMenuAction.DeleteDuplicate -> showDelDuplicateConfirm = true
            MainMoreMenuAction.DeleteInvalid -> showDelInvalidConfirm = true
            MainMoreMenuAction.ExportAll -> onAction(MainAction.ExportAll)
            MainMoreMenuAction.LocateSelected -> onAction(MainAction.LocateSelectedServer)
            MainMoreMenuAction.TestLatency -> onAction(MainAction.TestRealAllServers)
            MainMoreMenuAction.TestSpeed -> onAction(MainAction.TestSpeed)
            MainMoreMenuAction.UpdateSubscriptions -> onAction(MainAction.UpdateSubscriptions)
            MainMoreMenuAction.UpdateSubscriptionsMore -> showSubscriptionUpdateDialog = true
        }
    }

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { groups.size.coerceAtLeast(1) }
    )

    LaunchedEffect(groups, uiState.selectedGroupId) {
        if (groups.isEmpty()) return@LaunchedEffect
        val selectedIndex = groups.indexOfFirst { it.id == uiState.selectedGroupId }
            .takeIf { it >= 0 } ?: 0
        if (!pagerState.isScrollInProgress && pagerState.settledPage != selectedIndex) {
            pagerState.scrollToPage(selectedIndex)
        }
    }

    val latestGroups by rememberUpdatedState(groups)
    // Height of the floating connection bar, so the server lists can scroll clear of it.
    var bottomBarHeightPx by remember { mutableIntStateOf(0) }
    // Height of the layout 2 pill navigation, so the connection bar can be lifted above it.
    var layout2NavHeightPx by remember { mutableIntStateOf(0) }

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
    if (showSubscriptionUpdateDialog) {
        SubscriptionUpdateDialog(
            onLoadingStateChanged = { loading -> mainViewModel.setLoading(loading) },
            onUpdated = {
                onAction(MainAction.RefreshGroups)
                mainViewModel.refreshSelectedGuid()
            },
            onDismiss = { showSubscriptionUpdateDialog = false }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        GlassBackground()
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                MainDrawerContent(
                    drawerState = drawerState,
                    onNavigate = { route ->
                        scope.launch { drawerState.close() }
                        onNavigate(route)
                    }
                )
            }
        ) {
            Scaffold(
                contentWindowInsets = ScaffoldDefaults.contentWindowInsets,
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
                topBar = {
                // Layout 2 renders its own page title at the top of the content column.
                if (!isLayout2) MainTopBar(
                    isLoading = isLoading,
                    showSearch = showSearch,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { onAction(MainAction.Search(it)) },
                    onSearchClose = {
                        onAction(MainAction.Search(""))
                        showSearch = false
                    },
                    onSearchToggle = { show: Boolean -> showSearch = show },
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onAction = onAction,
                    onMoreMenuAction = onMoreMenuAction
                )
                },
                floatingActionButton = {},
            ) { innerPadding ->
            val layoutDirection = LocalLayoutDirection.current
            val density = LocalDensity.current
            // Includes the room kept free for the layout 2 pill navigation, so the lists stay clear
            // of the connection bar and the navigation alike.
            val bottomBarHeight = with(density) { bottomBarHeightPx.toDp() }
            val navigationBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            // The connection bar already reserves its own navigation-bar inset; removing that from the
            // pill height keeps an even gap between the two in every inset mode.
            val connectionBarBottomPadding = if (isLayout2) {
                (with(density) { layout2NavHeightPx.toDp() } - navigationBarInset).coerceAtLeast(0.dp)
            } else {
                0.dp
            }

            Box(Modifier.fillMaxSize()) {
                if (groups.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            // No bottom padding: the lists run behind the floating connection bar.
                            .padding(
                                start = innerPadding.calculateStartPadding(layoutDirection),
                                top = innerPadding.calculateTopPadding(),
                                end = innerPadding.calculateEndPadding(layoutDirection)
                            )
                    ) {
                        if (isLayout2) {
                            Layout2PageTitle(
                                title = stringResource(R.string.app_name),
                                actions = {
                                    IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_menu_24dp),
                                            contentDescription = stringResource(R.string.acc_open_menu)
                                        )
                                    }
                                    IconButton(onClick = { showSearch = true }) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_search_24dp),
                                            contentDescription = stringResource(R.string.acc_search)
                                        )
                                    }
                                    Layout2OverflowMenu(
                                        onAction = onAction,
                                        onMoreMenuAction = onMoreMenuAction
                                    )
                                }
                            )
                            if (showSearch) {
                                Layout2SearchField(
                                    query = searchQuery,
                                    onQueryChange = { onAction(MainAction.Search(it)) },
                                    onClose = {
                                        onAction(MainAction.Search(""))
                                        showSearch = false
                                    }
                                )
                            }
                        }
                        if (groups.size > 1 && searchQuery.isBlank()) {
                            GroupTabBar(
                                groups = groups,
                                selectedTabIndex = pagerState.currentPage.coerceIn(0, groups.lastIndex),
                                mainViewModel = mainViewModel,
                                onTabClick = { targetIndex ->
                                    scope.launch {
                                        pagerState.navigateToPageOptimized(
                                            targetPage = targetIndex,
                                            animateAdjacentPage = true
                                        )
                                    }
                                }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (searchQuery.isBlank() &&
                                uiState.selectedGroupId in uiState.cloudGroupIds &&
                                uiState.cloudCountries.isNotEmpty()
                            ) {
                                Box {
                                    val selectedCountry = uiState.cloudCountries
                                        .firstOrNull { it.code == uiState.selectedCloudCountryCode }
                                    TextButton(onClick = { showCountryMenu = true }) {
                                        Text(
                                            "${stringResource(R.string.cloud_country_filter)}: " +
                                                (selectedCountry?.name ?: stringResource(R.string.cloud_country_all))
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showCountryMenu,
                                        onDismissRequest = { showCountryMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.cloud_country_all)) },
                                            onClick = {
                                                showCountryMenu = false
                                                mainViewModel.selectCloudCountry("")
                                            }
                                        )
                                        uiState.cloudCountries.forEach { country ->
                                            DropdownMenuItem(
                                                text = { Text(country.name) },
                                                onClick = {
                                                    showCountryMenu = false
                                                    mainViewModel.selectCloudCountry(country.code)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            if (availableProtocols.size > 1 || uiState.selectedProtocolFilter.isNotEmpty()) {
                                val protocolLabel = if (uiState.selectedProtocolFilter.isEmpty()) {
                                    stringResource(R.string.filter_config_all)
                                } else {
                                    uiState.selectedProtocolFilter
                                }
                                Box {
                                    TextButton(onClick = { showProtocolMenu = true }) {
                                        Text("${stringResource(R.string.title_filter_protocol)}: $protocolLabel")
                                    }
                                    DropdownMenu(
                                        expanded = showProtocolMenu,
                                        onDismissRequest = { showProtocolMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.filter_config_all)) },
                                            onClick = {
                                                showProtocolMenu = false
                                                onAction(MainAction.SelectProtocol(""))
                                            }
                                        )
                                        availableProtocols.forEach { protocol ->
                                            DropdownMenuItem(
                                                text = { Text(protocol) },
                                                onClick = {
                                                    showProtocolMenu = false
                                                    onAction(MainAction.SelectProtocol(protocol))
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (searchQuery.isBlank()) {
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.fillMaxSize(),
                                userScrollEnabled = true,
                                beyondViewportPageCount = 1,
                                key = { page -> groups.getOrNull(page)?.id ?: "group-page-$page" }
                            ) { page ->
                                val group = groups.getOrNull(page) ?: return@HorizontalPager

                                if (group.id == AppConfig.HOME_GROUP_ID) {
                                    HomePage(
                                        statusText = displayText,
                                        isRunning = isRunning,
                                        groups = groups.filter { it.id != AppConfig.HOME_GROUP_ID },
                                        targetGroupId = uiState.homeTargetGroupId,
                                        onSelectTarget = { mainViewModel.selectHomeTargetGroup(it) },
                                        onAction = onAction,
                                        onBrowseNodes = {
                                            // Open the cloud picked on the home page so its node
                                            // list is ready for a manual choice.
                                            val targetId = uiState.homeTargetGroupId
                                                .takeIf { id -> groups.any { it.id == id } }
                                                ?: groups.firstOrNull { it.id != AppConfig.HOME_GROUP_ID }?.id
                                            targetId?.let { onAction(MainAction.SelectGroup(it)) }
                                        },
                                        onRefreshAndTest = { onAction(MainAction.RefreshAndTest) },
                                        contentPadding = PaddingValues(bottom = bottomBarHeight + 8.dp)
                                    )
                                    return@HorizontalPager
                                }

                                GroupPagerPage(
                                    groupId = group.id,
                                    mainViewModel = mainViewModel,
                                    selectedGuid = selectedGuid,
                                    locateTarget = uiState.locateTarget,
                                    doubleColumnDisplay = doubleColumnDisplay,
                                    searchQuery = searchQuery,
                                    onSelectServer = { guid -> onAction(MainAction.SelectServer(guid)) },
                                    onEditServer = { guid, profile -> onAction(MainAction.EditServer(guid, profile)) },
                                    onShareServer = { guid, profile ->
                                        shareTarget = Triple(guid, profile, false)
                                    },
                                    onMoreServer = { guid, profile ->
                                        shareTarget = Triple(guid, profile, true)
                                    },
                                    onRemoveServer = removeServer,
                                    contentPadding = PaddingValues(
                                        start = 0.dp,
                                        top = 0.dp,
                                        end = 0.dp,
                                        bottom = bottomBarHeight + 8.dp
                                    )
                                )
                            }
                        } else {
                            GroupPagerPage(
                                groupId = SEARCH_RESULTS_GROUP_ID,
                                mainViewModel = mainViewModel,
                                selectedGuid = selectedGuid,
                                locateTarget = null,
                                doubleColumnDisplay = doubleColumnDisplay,
                                searchQuery = searchQuery,
                                onSelectServer = { guid -> onAction(MainAction.SelectServer(guid)) },
                                onEditServer = { guid, profile -> onAction(MainAction.EditServer(guid, profile)) },
                                onShareServer = { guid, profile ->
                                    shareTarget = Triple(guid, profile, false)
                                },
                                onMoreServer = { guid, profile ->
                                    shareTarget = Triple(guid, profile, true)
                                },
                                onRemoveServer = removeServer,
                                contentPadding = PaddingValues(
                                    start = 0.dp,
                                    top = 0.dp,
                                    end = 0.dp,
                                    bottom = bottomBarHeight + 8.dp
                                )
                            )
                        }
                    }
                }
                if (isLayout2) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .onSizeChanged { layout2NavHeightPx = it.height }
                    ) {
                        Layout2BottomNav(
                            current = Layout2Tab.CONNECTION,
                            onSelect = { tab ->
                                when (tab) {
                                    Layout2Tab.CONNECTION -> Unit
                                    Layout2Tab.SUBSCRIPTION -> onNavigate(MainDestination.Subscriptions)
                                    Layout2Tab.SETTINGS -> onNavigate(MainDestination.Settings)
                                }
                            }
                        )
                    }
                }
                MainBottomBar(
                    displayText = displayText,
                    isRunning = isRunning,
                    isDarkTheme = isDarkTheme,
                    onAction = onAction,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .onSizeChanged { bottomBarHeightPx = it.height }
                        .padding(bottom = connectionBarBottomPadding)
                )
            }
        }
        }
    }
}

/**
 * Search entry of the layout 2 header. The default top bar holds the search field, so the same
 * query state is bound to this field instead.
 */
@Composable
private fun Layout2SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            placeholder = { Text(stringResource(R.string.menu_item_search)) },
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onClose) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_back_24dp),
                contentDescription = stringResource(R.string.acc_back)
            )
        }
    }
}

/**
 * Overflow menu of the layout 2 header: the import actions and the more-menu actions of the default
 * top bar, so none of them is lost when that bar is replaced by the page title.
 */
@Composable
private fun Layout2OverflowMenu(
    onAction: (MainAction) -> Unit,
    onMoreMenuAction: (MainMoreMenuAction) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarHeight = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val maxMenuHeight = LocalConfiguration.current.screenHeightDp.dp - statusBarHeight - navBarHeight - 20.dp

    Box(modifier = Modifier.wrapContentSize(Alignment.TopEnd)) {
        IconButton(onClick = { expanded = true }) {
            Icon(
                painter = painterResource(R.drawable.ic_more_vert_24dp),
                contentDescription = stringResource(R.string.acc_more)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            scrollState = scrollState,
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .heightIn(max = maxMenuHeight)
                .verticalScrollbar(scrollState)
        ) {
            ImportMenuContent { action ->
                expanded = false
                onAction(action)
            }
            AppDivider()
            MoreMenuContent { action ->
                expanded = false
                onMoreMenuAction(action)
            }
        }
    }
}
