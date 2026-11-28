package com.lightning.browser.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.lightning.browser.R
import com.lightning.browser.ui.components.GroupedColumn
import com.lightning.browser.ui.components.ShapedIcon
import com.lightning.browser.ui.theme.ExpressiveShapes
import com.lightning.browser.ui.theme.LightningTheme
import com.lightning.browser.ui.theme.rememberLightningHaptics

@Composable
fun BrowsingScreen(
    duplicateTabWarningEnabled: Boolean,
    recentlyClosedEnabled: Boolean,
    waybackEnabled: Boolean,
    hdrPlaybackEnabled: Boolean,
    autoCloseInactiveEnabled: Boolean,
    autoCloseInactiveDays: Int,
    onDuplicateTabWarningChange: (Boolean) -> Unit,
    onRecentlyClosedChange: (Boolean) -> Unit,
    onWaybackChange: (Boolean) -> Unit,
    onHdrPlaybackChange: (Boolean) -> Unit,
    onAutoCloseInactiveChange: (Boolean) -> Unit,
    onAutoCloseInactiveDaysChange: (Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LightningTheme.colors
    val haptics = rememberLightningHaptics()
    var showDaysDialog by remember { mutableStateOf(false) }
    var daysDraft by remember(autoCloseInactiveDays) { mutableStateOf(autoCloseInactiveDays.toString()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 24.dp),
    ) {
        SettingsHeader(stringResource(R.string.browsing_title), onBack)
        Spacer(Modifier.height(16.dp))
        GroupedColumn(if (autoCloseInactiveEnabled) 6 else 5) { i, shape ->
            when (i) {
                0 -> SettingsSwitchRow(
                    title = stringResource(R.string.browsing_duplicate_warning),
                    summary = stringResource(R.string.browsing_duplicate_warning_summary),
                    checked = duplicateTabWarningEnabled,
                    onCheckedChange = onDuplicateTabWarningChange,
                    shape = shape,
                )
                1 -> SettingsSwitchRow(
                    title = stringResource(R.string.browsing_recently_closed),
                    summary = stringResource(R.string.browsing_recently_closed_summary),
                    checked = recentlyClosedEnabled,
                    onCheckedChange = onRecentlyClosedChange,
                    shape = shape,
                )
                2 -> SettingsSwitchRow(
                    title = stringResource(R.string.privacy_wayback_fallback),
                    summary = stringResource(R.string.privacy_wayback_fallback_summary),
                    checked = waybackEnabled,
                    onCheckedChange = onWaybackChange,
                    shape = shape,
                )
                3 -> SettingsSwitchRow(
                    title = stringResource(R.string.browsing_hdr_playback),
                    summary = stringResource(R.string.browsing_hdr_playback_summary),
                    checked = hdrPlaybackEnabled,
                    onCheckedChange = onHdrPlaybackChange,
                    shape = shape,
                )
                4 -> SettingsSwitchRow(
                    title = stringResource(R.string.browsing_auto_close_inactive),
                    summary = stringResource(R.string.browsing_auto_close_inactive_summary),
                    checked = autoCloseInactiveEnabled,
                    onCheckedChange = onAutoCloseInactiveChange,
                    shape = shape,
                )
                else -> SettingsRow(
                    icon = Icons.Filled.Schedule,
                    title = stringResource(R.string.browsing_auto_close_days_title),
                    summary = if (autoCloseInactiveDays == 1) {
                        stringResource(R.string.browsing_auto_close_days_one)
                    } else {
                        stringResource(R.string.browsing_auto_close_days_many, autoCloseInactiveDays)
                    },
                    onClick = {
                        daysDraft = autoCloseInactiveDays.toString()
                        showDaysDialog = true
                    },
                    shape = shape,
                    index = i,
                )
            }
        }
    }

    if (showDaysDialog) {
        val parsedDays = daysDraft.trim().toIntOrNull()?.takeIf { it in 1..365 }
        Dialog(onDismissRequest = { showDaysDialog = false }) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = colors.surfaceContainerHigh,
                tonalElevation = 6.dp,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    ShapedIcon(
                        icon = Icons.Filled.Schedule,
                        shape = ExpressiveShapes.Cookie9,
                        container = colors.primaryContainer,
                        content = colors.onPrimaryContainer,
                        size = 52.dp,
                        iconSize = 26.dp,
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.browsing_auto_close_dialog_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.browsing_auto_close_dialog_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(18.dp))
                    TextField(
                        value = daysDraft,
                        onValueChange = { input ->
                            if (input.length <= 3 && input.all(Char::isDigit)) {
                                daysDraft = input
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.browsing_auto_close_dialog_hint),
                                color = colors.onSurfaceVariant,
                            )
                        },
                        suffix = {
                            Text(
                                text = stringResource(R.string.browsing_auto_close_days_unit),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant,
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = colors.surfaceContainer,
                            unfocusedContainerColor = colors.surfaceContainer,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            cursorColor = colors.primary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(24.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = { showDaysDialog = false }) {
                            Text(
                                text = stringResource(R.string.dns_custom_cancel),
                                color = colors.primary,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                parsedDays?.let {
                                    haptics.confirm()
                                    onAutoCloseInactiveDaysChange(it)
                                }
                                showDaysDialog = false
                            },
                            enabled = parsedDays != null,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary,
                            ),
                        ) {
                            Text(stringResource(R.string.dns_custom_save))
                        }
                    }
                }
            }
        }
    }
}
