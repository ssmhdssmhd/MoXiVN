package com.v2ray.ang.ui.mobile

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.extension.toTrafficString
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.MmkvManager.rememberMmkvBool
import com.v2ray.ang.handler.MmkvManager.rememberMmkvString
import com.v2ray.ang.ui.mobile.base.BaseComponentActivity
import com.v2ray.ang.ui.mobile.compose.AppTopBar
import com.v2ray.ang.ui.mobile.compose.DeleteConfirmDialog
import com.v2ray.ang.ui.mobile.compose.ItemDivider
import com.v2ray.ang.ui.mobile.compose.Layout2BottomNav
import com.v2ray.ang.ui.mobile.compose.Layout2PageTitle
import com.v2ray.ang.ui.mobile.compose.Layout2Tab
import com.v2ray.ang.ui.mobile.compose.rememberLayout2
import com.v2ray.ang.ui.mobile.compose.NavigationBarsBottomPadding
import com.v2ray.ang.ui.mobile.compose.QRCodeDialog
import com.v2ray.ang.ui.mobile.compose.ReorderableListItem
import com.v2ray.ang.ui.mobile.compose.SelectListDialog
import com.v2ray.ang.ui.mobile.compose.SubscriptionUpdateDialog
import com.v2ray.ang.ui.mobile.compose.verticalScrollbar
import com.v2ray.ang.ui.mobile.main.MainActivity
import com.v2ray.ang.util.Utils
import com.v2ray.ang.vm.SubscriptionsViewModel
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private enum class SubscriptionShareAction(@StringRes val labelRes: Int) {
    QRCode(R.string.share_subscription_qrcode),
    Clipboard(R.string.share_subscription_clipboard)
}

private data class SubscriptionDeleteTarget(val guid: String, val name: String)

class SubSettingActivity : BaseComponentActivity() {
    private val viewModel: SubscriptionsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    @Composable
    override fun ScreenContent() {
        val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
        SubSettingScreen(
            viewModel = viewModel,
            isLoading = isLoading,
            onBackClick = { finish() },
            onAddClick = { startActivity(Intent(this, SubEditActivity::class.java)) },
            onCloudSyncAll = { viewModel.syncAllCloudSubscriptions() },
            onCloudSync = { viewModel.syncCloudSubscription() },
            onCloudSync2 = { viewModel.syncCloudSubscription2() },
            onCloudSync3 = { viewModel.syncCloudSubscription3() },
            onCloudSync4 = { viewModel.syncCloudSubscription4() },
            onCloudSync5 = { viewModel.syncCloudSubscription5() },
            onCloudSync6 = { viewModel.syncCloudSubscription6() },
            onCloudSync7 = { viewModel.syncCloudSubscription7() },
            onCloudSync8 = { viewModel.syncCloudSubscription8() },
            onCloudSync9 = { viewModel.syncCloudSubscription9() },
            onCloudSync10 = { viewModel.syncCloudSubscription10() },
            onCloudSync11 = { viewModel.syncCloudSubscription11() },
            onCloudSync12 = { viewModel.syncCloudSubscription12() },
            onCloudSync13 = { viewModel.syncCloudSubscription13() },
            onCloudSync14 = { viewModel.syncCloudSubscription14() },
            onSubUpdate = { subId -> viewModel.updateSubscriptionsOnly(subId) },
            onEditSub = { subId ->
                startActivity(Intent(this, SubEditActivity::class.java).putExtra("subId", subId))
            },
            onRemoveSub = { subId -> removeSub(subId) },
            onShareQRCode = viewModel::shareQRCode,
            onShareClipboard = { url -> viewModel.shareClipboard(url) }
        )
    }

    override fun onResume() {
        super.onResume()
        viewModel.reload()
    }

    private fun removeSub(subId: String) {
        viewModel.remove(subId)
    }
}

@Composable
fun SubSettingScreen(
    viewModel: SubscriptionsViewModel,
    isLoading: Boolean,
    onBackClick: () -> Unit,
    onAddClick: () -> Unit,
    onCloudSyncAll: () -> Unit,
    onCloudSync: () -> Unit,
    onCloudSync2: () -> Unit,
    onCloudSync3: () -> Unit,
    onCloudSync4: () -> Unit,
    onCloudSync5: () -> Unit,
    onCloudSync6: () -> Unit,
    onCloudSync7: () -> Unit,
    onCloudSync8: () -> Unit,
    onCloudSync9: () -> Unit,
    onCloudSync10: () -> Unit,
    onCloudSync11: () -> Unit,
    onCloudSync12: () -> Unit,
    onCloudSync13: () -> Unit,
    onCloudSync14: () -> Unit,
    onSubUpdate: (String?) -> Unit,
    onEditSub: (String) -> Unit,
    onRemoveSub: (String) -> Unit,
    onShareQRCode: (String) -> Unit,
    onShareClipboard: (String) -> Unit
) {
    val subscriptions by viewModel.subsFlow.collectAsStateWithLifecycle()
    val builtinCloudEnabled by rememberMmkvBool(AppConfig.PREF_ENABLE_BUILTIN_CLOUD, false)
    val visibleSubscriptions = subscriptions.filter { subCache ->
        AppConfig.shouldShowCloudSubscription(subCache.subscription.url, builtinCloudEnabled)
    }
    var showMenu by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var removeTarget by remember { mutableStateOf<SubscriptionDeleteTarget?>(null) }
    val confirmRemove = MmkvManager.decodeSettingsBool(AppConfig.PREF_CONFIRM_REMOVE, false)

    var shareTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    val qrCodeBitmap by viewModel.qrCode.collectAsStateWithLifecycle()

    val lazyListState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(lazyListState) { from, to ->
        val fromId = visibleSubscriptions.getOrNull(from.index)?.guid ?: return@rememberReorderableLazyListState
        val toId = visibleSubscriptions.getOrNull(to.index)?.guid ?: return@rememberReorderableLazyListState
        viewModel.moveById(fromId, toId)
    }

    // "Layout 2" swaps the top app bar for the large page header and adds the pill navigation.
    val isLayout2 = rememberLayout2()
    val context = LocalContext.current

    val topBarActions: @Composable RowScope.() -> Unit = {
        IconButton(onClick = onAddClick) {
            Icon(painterResource(R.drawable.ic_add_24dp), contentDescription = stringResource(R.string.acc_add_subscription))
        }
        Box {
            IconButton(onClick = { showMenu = true }) {
                Icon(
                    painterResource(R.drawable.ic_more_vert_24dp),
                    contentDescription = stringResource(R.string.acc_more)
                )
            }
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.cloud_sync_all)) },
                    onClick = {
                        showMenu = false
                        onCloudSyncAll()
                    }
                )
                if (builtinCloudEnabled) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.cloud_sync_1)) },
                        onClick = {
                            showMenu = false
                            onCloudSync()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.cloud_sync_2)) },
                        onClick = {
                            showMenu = false
                            onCloudSync2()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.cloud_sync_3)) },
                        onClick = {
                            showMenu = false
                            onCloudSync3()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.cloud_sync_4)) },
                        onClick = {
                            showMenu = false
                            onCloudSync4()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.cloud_sync_5)) },
                        onClick = {
                            showMenu = false
                            onCloudSync5()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.cloud_sync_6)) },
                        onClick = {
                            showMenu = false
                            onCloudSync6()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.cloud_sync_7)) },
                        onClick = {
                            showMenu = false
                            onCloudSync7()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.cloud_sync_8)) },
                        onClick = {
                            showMenu = false
                            onCloudSync8()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.cloud_sync_9)) },
                        onClick = {
                            showMenu = false
                            onCloudSync9()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.cloud_sync_10)) },
                        onClick = {
                            showMenu = false
                            onCloudSync10()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.cloud_sync_11)) },
                        onClick = {
                            showMenu = false
                            onCloudSync11()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.cloud_sync_12)) },
                        onClick = {
                            showMenu = false
                            onCloudSync12()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.cloud_sync_13)) },
                        onClick = {
                            showMenu = false
                            onCloudSync13()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.cloud_sync_14)) },
                        onClick = {
                            showMenu = false
                            onCloudSync14()
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.title_sub_update)) },
                    onClick = {
                        showMenu = false
                        onSubUpdate(null)
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.title_sub_update_more)) },
                    onClick = {
                        showMenu = false
                        showUpdateDialog = true
                    }
                )
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            if (isLayout2) {
                Row(
                    modifier = Modifier.statusBarsPadding(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            painterResource(R.drawable.ic_arrow_back_24dp),
                            contentDescription = stringResource(R.string.acc_back)
                        )
                    }
                    Layout2PageTitle(
                        title = stringResource(R.string.title_sub_setting),
                        modifier = Modifier.weight(1f),
                        actions = topBarActions
                    )
                }
            } else {
                AppTopBar(
                    title = stringResource(R.string.title_sub_setting),
                    onBackClick = onBackClick,
                    isLoading = isLoading,
                    actions = topBarActions
                )
            }
        },
        bottomBar = {
            if (isLayout2) {
                Layout2BottomNav(
                    current = Layout2Tab.SUBSCRIPTION,
                    onSelect = { tab ->
                        when (tab) {
                            Layout2Tab.CONNECTION -> context.startActivity(
                                Intent(context, MainActivity::class.java)
                                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            )
                            Layout2Tab.SUBSCRIPTION -> Unit
                            Layout2Tab.SETTINGS -> context.startActivity(
                                Intent(context, SettingsActivity::class.java)
                                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            )
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            state = lazyListState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScrollbar(lazyListState),
            // The pill navigation sits in the bottom bar, so its height is already part of
            // innerPadding and only a small gap is added here.
            contentPadding = if (isLayout2) PaddingValues(bottom = 8.dp) else NavigationBarsBottomPadding()
        ) {
            itemsIndexed(
                items = visibleSubscriptions,
                key = { _, item -> item.guid }
            ) { _, subCache ->
                ReorderableItem(reorderableState, key = subCache.guid) { isDragging ->
                    ReorderableListItem(
                        scope = this,
                        isDragging = isDragging
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = subCache.subscription.remarks,
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (subCache.subscription.url.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = subCache.subscription.url,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Column(
                                    horizontalAlignment = Alignment.End,
                                    modifier = Modifier.padding(start = 8.dp)
                                ) {
                                    Row {
                                        if (subCache.subscription.url.isNotEmpty()) {
                                            IconButton(onClick = { onSubUpdate(subCache.guid) }) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_refresh_24dp),
                                                    contentDescription = stringResource(R.string.title_sub_update)
                                                )
                                            }
                                            IconButton(onClick = {
                                                shareTarget = Pair(subCache.guid, subCache.subscription.url)
                                            }) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_share_24dp),
                                                    contentDescription = stringResource(R.string.acc_share_subscription)
                                                )
                                            }
                                        }
                                        IconButton(onClick = { onEditSub(subCache.guid) }) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_edit_24dp),
                                                contentDescription = stringResource(R.string.acc_edit)
                                            )
                                        }
                                        IconButton(onClick = {
                                            if (confirmRemove) removeTarget = SubscriptionDeleteTarget(subCache.guid, subCache.subscription.remarks)
                                            else onRemoveSub(subCache.guid)
                                        }) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_delete_24dp),
                                                contentDescription = stringResource(R.string.acc_delete)
                                            )
                                        }
                                    }
                                    if (subCache.subscription.url.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Switch(
                                            checked = subCache.subscription.enabled,
                                            onCheckedChange = { checked ->
                                                val updated = subCache.subscription.copy()
                                                updated.enabled = checked
                                                viewModel.update(subCache.guid, updated)
                                            },
                                            modifier = Modifier.scale(0.7f),
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = MaterialTheme.colorScheme.onSecondary,
                                                checkedTrackColor = MaterialTheme.colorScheme.secondary
                                            )
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val usageInfo = subCache.subscription.usageInfo
                                if (usageInfo != null) {
                                    val totalText = if (usageInfo.total > 0L) {
                                        usageInfo.total.toTrafficString()
                                    } else {
                                        stringResource(R.string.sub_info_unlimited)
                                    }
                                    Text(
                                        text = stringResource(R.string.sub_info_traffic, usageInfo.used.toTrafficString(), totalText),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                                val subscription = subCache.subscription
                                val healthText = when {
                                    subscription.lastUpdateDurationMs <= 0L -> ""
                                    subscription.lastUpdateSucceeded -> stringResource(
                                        R.string.sub_health_ok,
                                        subscription.lastUpdateConfigCount,
                                        subscription.lastUpdateDurationMs
                                    )

                                    else -> stringResource(R.string.sub_health_failed)
                                }
                                if (healthText.isNotEmpty()) {
                                    Text(
                                        text = healthText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (subscription.lastUpdateSucceeded) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        },
                                        maxLines = 1
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text(
                                    text = Utils.formatTimestamp(subCache.subscription.lastUpdated),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    ItemDivider()
                }
            }
        }
    }

    if (shareTarget != null) {
        val (_, url) = shareTarget!!
        SelectListDialog(
            options = SubscriptionShareAction.entries,
            optionText = { stringResource(it.labelRes) },
            onSelected = { action ->
                shareTarget = null
                when (action) {
                    SubscriptionShareAction.QRCode -> onShareQRCode(url)
                    SubscriptionShareAction.Clipboard -> onShareClipboard(url)
                }
            },
            onDismiss = { shareTarget = null }
        )
    }

    // QR Code Dialog
    if (qrCodeBitmap != null) {
        QRCodeDialog(
            bitmap = qrCodeBitmap,
            onDismiss = viewModel::dismissQRCode
        )
    }

    removeTarget?.let { target ->
        DeleteConfirmDialog(
            message = stringResource(R.string.confirm_delete_subscription_group),
            itemName = target.name,
            onConfirm = {
                removeTarget = null
                onRemoveSub(target.guid)
            },
            onDismiss = { removeTarget = null }
        )
    }

    if (showUpdateDialog) {
        SubscriptionUpdateDialog(
            onLoadingStateChanged = { loading -> viewModel.setLoading(loading) },
            onUpdated = { viewModel.reload() },
            onDismiss = { showUpdateDialog = false }
        )
    }
}
