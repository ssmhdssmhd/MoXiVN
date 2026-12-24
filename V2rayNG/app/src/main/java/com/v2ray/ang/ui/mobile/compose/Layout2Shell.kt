package com.v2ray.ang.ui.mobile.compose

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.handler.SettingsChangeManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Top-level destinations of "layout 2": the big page title plus the floating pill navigation that
 * replaces the single-screen top bar.
 */
internal enum class Layout2Tab { CONNECTION, SUBSCRIPTION, SETTINGS }

/**
 * Holds the selected UI layout for the whole process, so every screen and the running main screen
 * follow a change in Settings without a restart. Settings writes through [update]; the persisted
 * value is loaded once in [com.v2ray.ang.handler.SettingsManager.initApp].
 */
object Layout2State {
    private val _style = MutableStateFlow(AppConfig.LAYOUT_STYLE_GLASS)
    val style: StateFlow<String> = _style.asStateFlow()

    fun init(value: String) {
        _style.value = value
    }

    fun update(value: String) {
        _style.value = value
        SettingsChangeManager.makeSetupGroupTab()
    }
}

/** True while the card layout ("布局 2") is selected. */
@Composable
fun rememberLayout2(): Boolean =
    Layout2State.style.collectAsStateWithLifecycle().value == AppConfig.LAYOUT_STYLE_CARD

private data class Layout2TabSpec(
    @DrawableRes val iconRes: Int,
    @StringRes val labelRes: Int
)

private val layout2TabSpecs = mapOf(
    Layout2Tab.CONNECTION to Layout2TabSpec(R.drawable.ic_play_24dp, R.string.layout2_tab_connection),
    Layout2Tab.SUBSCRIPTION to Layout2TabSpec(R.drawable.ic_subscriptions_24dp, R.string.layout2_tab_subscription),
    Layout2Tab.SETTINGS to Layout2TabSpec(R.drawable.ic_settings_24dp, R.string.layout2_tab_settings)
)

/**
 * Floating pill navigation pinned to the bottom of every layout-2 screen.
 */
@Composable
internal fun Layout2BottomNav(current: Layout2Tab, onSelect: (Layout2Tab) -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f),
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Layout2Tab.entries.forEach { tab ->
                Layout2TabButton(
                    spec = layout2TabSpecs.getValue(tab),
                    selected = tab == current,
                    onClick = { onSelect(tab) }
                )
            }
        }
    }
}

@Composable
private fun RowScope.Layout2TabButton(
    spec: Layout2TabSpec,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tint = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(spec.iconRes),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = stringResource(spec.labelRes),
            color = tint,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Large page header for layout 2: a 28sp bold title with an optional row of actions on its end.
 */
@Composable
fun Layout2PageTitle(
    title: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        actions()
    }
}
