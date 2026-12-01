package com.lightning.browser.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lightning.browser.R
import com.lightning.browser.ui.BrowserStore.HistoryAutoClean
import com.lightning.browser.ui.components.GroupedColumn
import com.lightning.browser.ui.theme.LightningMotion
import com.lightning.browser.ui.theme.LightningTheme
import com.lightning.browser.ui.theme.rememberLightningHaptics

private sealed interface PrivacyRowItem {
    data class SwitchItem(
        val title: String,
        val summary: String,
        val checked: Boolean,
        val onCheckedChange: (Boolean) -> Unit,
    ) : PrivacyRowItem

    data class NavItem(
        val icon: androidx.compose.ui.graphics.vector.ImageVector,
        val title: String,
        val summary: String,
        val onClick: () -> Unit,
        val danger: Boolean = false,
    ) : PrivacyRowItem
}

@Composable
fun PrivacyScreen(
    provider: DnsProvider,
    adBlocking: Boolean,
    blockedCount: Int,
    fingerprintLock: Boolean,
    privateTabsEnabled: Boolean,
    privateTabLockImmediate: Boolean,
    clipboardPromptEnabled: Boolean,
    historyAutoClean: HistoryAutoClean,
    onAdBlockingChange: (Boolean) -> Unit,
    onFingerprintChange: (Boolean) -> Unit,
    onPrivateTabsEnabledChange: (Boolean) -> Unit,
    onPrivateTabLockImmediateChange: (Boolean) -> Unit,
    onClipboardPromptChange: (Boolean) -> Unit,
    onHistoryAutoCleanChange: (HistoryAutoClean) -> Unit,
    onOpenDns: () -> Unit,
    onOpenSitePermissions: () -> Unit,
    onOpenProtectedSites: () -> Unit = {},
    protectedCount: Int = 0,
    onClearData: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LightningTheme.colors
    val haptics = rememberLightningHaptics()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 24.dp),
    ) {
        SettingsHeader(stringResource(R.string.privacy_title), onBack)

        val protectionRows = listOf(
            PrivacyRowItem.SwitchItem(
                title = stringResource(R.string.privacy_ad_blocking),
                summary = stringResource(R.string.privacy_ad_blocking_summary, blockedCount),
                checked = adBlocking,
                onCheckedChange = onAdBlockingChange,
            ),
            PrivacyRowItem.NavItem(
                icon = Icons.Filled.Public,
                title = stringResource(R.string.privacy_dns),
                summary = stringResource(provider.labelRes),
                onClick = onOpenDns,
            ),
            PrivacyRowItem.SwitchItem(
                title = stringResource(R.string.privacy_clipboard_prompt),
                summary = stringResource(R.string.privacy_clipboard_prompt_summary),
                checked = clipboardPromptEnabled,
                onCheckedChange = onClipboardPromptChange,
            ),
        )

        val privateBrowsingRows = buildList {
            add(
                PrivacyRowItem.SwitchItem(
                    title = stringResource(R.string.privacy_fingerprint),
                    summary = stringResource(R.string.privacy_fingerprint_summary),
                    checked = fingerprintLock,
                    onCheckedChange = onFingerprintChange,
                ),
            )
            add(
                PrivacyRowItem.SwitchItem(
                    title = stringResource(R.string.privacy_private_tabs),
                    summary = stringResource(R.string.privacy_private_tabs_summary),
                    checked = privateTabsEnabled,
                    onCheckedChange = onPrivateTabsEnabledChange,
                ),
            )
            if (privateTabsEnabled) {
                add(
                    PrivacyRowItem.SwitchItem(
                        title = stringResource(R.string.privacy_private_lock_immediate),
                        summary = stringResource(
                            if (privateTabLockImmediate) R.string.privacy_private_lock_immediate_summary_on
                            else R.string.privacy_private_lock_immediate_summary_off,
                        ),
                        checked = privateTabLockImmediate,
                        onCheckedChange = onPrivateTabLockImmediateChange,
                    ),
                )
            }
        }

        val manageDataRows = listOf(
            PrivacyRowItem.NavItem(
                icon = Icons.Filled.Apps,
                title = stringResource(R.string.privacy_site_permissions),
                summary = stringResource(R.string.privacy_site_permissions_summary),
                onClick = onOpenSitePermissions,
            ),
            PrivacyRowItem.NavItem(
                icon = Icons.Filled.Shield,
                title = stringResource(R.string.privacy_protected_sites),
                summary = when (protectedCount) {
                    0 -> stringResource(R.string.privacy_protected_sites_empty_summary)
                    1 -> stringResource(R.string.privacy_protected_sites_one)
                    else -> stringResource(R.string.privacy_protected_sites_summary, protectedCount)
                },
                onClick = onOpenProtectedSites,
            ),
            PrivacyRowItem.NavItem(
                icon = Icons.Filled.Delete,
                title = stringResource(R.string.privacy_clear_data),
                summary = stringResource(R.string.privacy_clear_data_summary),
                onClick = onClearData,
                danger = true,
            ),
        )

        SettingsSection(
            title = stringResource(R.string.privacy_section_protection),
            topSpacing = false,
        ) {
            GroupedColumn(protectionRows.size) { i, shape ->
                when (val item = protectionRows[i]) {
                    is PrivacyRowItem.SwitchItem -> SettingsSwitchRow(
                        title = item.title,
                        summary = item.summary,
                        checked = item.checked,
                        onCheckedChange = item.onCheckedChange,
                        shape = shape,
                    )
                    is PrivacyRowItem.NavItem -> SettingsRow(
                        icon = item.icon,
                        title = item.title,
                        summary = item.summary,
                        onClick = item.onClick,
                        shape = shape,
                        index = i,
                        danger = item.danger,
                    )
                }
            }
        }

        SettingsSection(title = stringResource(R.string.privacy_section_private_browsing)) {
            GroupedColumn(privateBrowsingRows.size) { i, shape ->
                val item = privateBrowsingRows[i]
                SettingsSwitchRow(
                    title = item.title,
                    summary = item.summary,
                    checked = item.checked,
                    onCheckedChange = item.onCheckedChange,
                    shape = shape,
                )
            }
        }

        SettingsSection(
            title = stringResource(R.string.privacy_section_history),
            subtitle = stringResource(R.string.privacy_auto_clean_history_summary),
        ) {
            HistoryAutoCleanRow(
                options = listOf(
                    HistoryAutoClean.NEVER to stringResource(R.string.history_clean_never),
                    HistoryAutoClean.ONE_HOUR to stringResource(R.string.history_clean_1h),
                    HistoryAutoClean.ONE_DAY to stringResource(R.string.history_clean_24h),
                ),
                selected = historyAutoClean,
                onSelect = {
                    haptics.tick()
                    onHistoryAutoCleanChange(it)
                },
            )
            Spacer(Modifier.height(6.dp))
            HistoryAutoCleanRow(
                options = listOf(
                    HistoryAutoClean.SEVEN_DAYS to stringResource(R.string.history_clean_7d),
                    HistoryAutoClean.THIRTY_DAYS to stringResource(R.string.history_clean_30d),
                    HistoryAutoClean.ON_CLOSE to stringResource(R.string.history_clean_on_close),
                ),
                selected = historyAutoClean,
                onSelect = {
                    haptics.tick()
                    onHistoryAutoCleanChange(it)
                },
            )
            val activeDescRes = when (historyAutoClean) {
                HistoryAutoClean.NEVER -> R.string.history_clean_never_desc
                HistoryAutoClean.ONE_HOUR -> R.string.history_clean_1h_desc
                HistoryAutoClean.ONE_DAY -> R.string.history_clean_24h_desc
                HistoryAutoClean.SEVEN_DAYS -> R.string.history_clean_7d_desc
                HistoryAutoClean.THIRTY_DAYS -> R.string.history_clean_30d_desc
                HistoryAutoClean.ON_CLOSE -> R.string.history_clean_on_close_desc
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(activeDescRes),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        SettingsSection(title = stringResource(R.string.privacy_section_manage_data)) {
            GroupedColumn(manageDataRows.size) { i, shape ->
                val item = manageDataRows[i]
                SettingsRow(
                    icon = item.icon,
                    title = item.title,
                    summary = item.summary,
                    onClick = item.onClick,
                    shape = shape,
                    index = i,
                    danger = item.danger,
                )
            }
        }
    }
}

@Composable
private fun HistoryAutoCleanRow(
    options: List<Pair<HistoryAutoClean, String>>,
    selected: HistoryAutoClean,
    onSelect: (HistoryAutoClean) -> Unit,
) {
    val colors = LightningTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
    ) {
        options.forEachIndexed { index, (value, label) ->
            val isSelected = value == selected
            val inner by animateDpAsState(
                if (isSelected) 24.dp else 12.dp,
                LightningMotion.defaultSpatial(),
                label = "historyCleanRadius",
            )
            val container by animateColorAsState(
                if (isSelected) colors.primary else colors.surfaceContainerHigh,
                LightningMotion.defaultEffects(),
                label = "historyCleanBg",
            )
            val content by animateColorAsState(
                if (isSelected) colors.onPrimary else colors.onSurfaceVariant,
                LightningMotion.defaultEffects(),
                label = "historyCleanFg",
            )
            val last = options.lastIndex
            val shape = RoundedCornerShape(
                topStart = if (index == 0) 24.dp else inner,
                bottomStart = if (index == 0) 24.dp else inner,
                topEnd = if (index == last) 24.dp else inner,
                bottomEnd = if (index == last) 24.dp else inner,
            )
            Surface(
                onClick = { onSelect(value) },
                shape = shape,
                color = container,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = content,
                    )
                }
            }
        }
    }
}
