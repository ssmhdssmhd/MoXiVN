package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.v2ray.ang.R
import com.v2ray.ang.dto.GroupMapItem
import com.v2ray.ang.ui.mobile.main.MainAction

/**
 * Landing tab: one tap starts or stops the service, with the two actions users need most often.
 */
@Composable
fun HomePage(
    statusText: String,
    isRunning: Boolean,
    groups: List<GroupMapItem>,
    targetGroupId: String,
    onSelectTarget: (String) -> Unit,
    onAction: (MainAction) -> Unit,
    onBrowseNodes: () -> Unit,
    contentPadding: PaddingValues,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        var showCloudMenu by remember { mutableStateOf(false) }
        val targetName = groups.firstOrNull { it.id == targetGroupId }?.remarks
            ?: stringResource(R.string.home_cloud_not_selected)
        Box {
            Surface(
                onClick = { showCloudMenu = true },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 18.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${stringResource(R.string.home_cloud_label)}: $targetName",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "▾", style = MaterialTheme.typography.labelLarge)
                }
            }
            DropdownMenu(
                expanded = showCloudMenu,
                onDismissRequest = { showCloudMenu = false },
            ) {
                groups.forEach { group ->
                    DropdownMenuItem(
                        text = { Text(group.remarks) },
                        onClick = {
                            showCloudMenu = false
                            onSelectTarget(group.id)
                        },
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.title_home),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Medium,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(26.dp))
        Surface(
            onClick = { onAction(MainAction.ToggleService) },
            shape = CircleShape,
            color = if (isRunning) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.primaryContainer
            },
            contentColor = if (isRunning) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onPrimaryContainer
            },
            modifier = Modifier.size(152.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(
                        if (isRunning) R.string.home_stop else R.string.home_connect
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Spacer(modifier = Modifier.height(26.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(onClick = { onAction(MainAction.TestCurrentServer) }) {
                Text(stringResource(R.string.title_test_latency))
            }
            FilledTonalButton(onClick = { onAction(MainAction.TestSpeed) }) {
                Text(stringResource(R.string.title_test_speed))
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Surface(
            onClick = onBrowseNodes,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_browse_nodes),
                    style = MaterialTheme.typography.labelLarge,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "›", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
