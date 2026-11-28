package com.lightning.browser.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lightning.browser.R
import com.lightning.browser.ui.BrowserStore.BarScrollBehavior
import com.lightning.browser.ui.BrowserStore.ScreenshotTrigger
import com.lightning.browser.ui.BrowserStore.ToolbarLayout
import com.lightning.browser.ui.components.GroupedColumn

@Composable
fun ControlsScreen(
    hapticsEnabled: Boolean,
    quickArcSummary: String,
    barScrollBehavior: BarScrollBehavior,
    floatingToolbarsEnabled: Boolean,
    toolbarLayout: ToolbarLayout,
    scrollingScreenshotEnabled: Boolean,
    screenshotTrigger: ScreenshotTrigger,
    onHapticsChange: (Boolean) -> Unit,
    onOpenQuickArc: () -> Unit,
    onBarScrollBehaviorChange: (BarScrollBehavior) -> Unit,
    onFloatingToolbarsEnabledChange: (Boolean) -> Unit,
    onToolbarLayoutChange: (ToolbarLayout) -> Unit,
    onScrollingScreenshotEnabledChange: (Boolean) -> Unit,
    onScreenshotTriggerChange: (ScreenshotTrigger) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 24.dp),
    ) {
        SettingsHeader(stringResource(R.string.controls_title), onBack)
        Spacer(Modifier.height(16.dp))
        GroupedColumn(2) { i, shape ->
            when (i) {
                0 -> SettingsSwitchRow(
                    title = stringResource(R.string.appearance_haptics),
                    summary = stringResource(R.string.appearance_haptics_summary),
                    checked = hapticsEnabled,
                    onCheckedChange = onHapticsChange,
                    shape = shape,
                )
                else -> SettingsRow(
                    icon = Icons.Filled.FlashOn,
                    title = stringResource(R.string.appearance_quick_arc),
                    summary = quickArcSummary,
                    onClick = onOpenQuickArc,
                    shape = shape,
                    index = i,
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        SettingsSectionHeader(
            title = stringResource(R.string.settings_toolbar_behavior_title),
            subtitle = stringResource(R.string.settings_toolbar_behavior_summary),
        )
        Spacer(Modifier.height(10.dp))
        GroupedColumn(4) { i, shape ->
            val (behavior, titleRes, descRes) = when (i) {
                0 -> Triple(
                    BarScrollBehavior.HIDE_BOTH,
                    R.string.toolbar_behavior_hide_both,
                    R.string.toolbar_behavior_hide_both_desc,
                )
                1 -> Triple(
                    BarScrollBehavior.ALWAYS_VISIBLE,
                    R.string.toolbar_behavior_always_visible,
                    R.string.toolbar_behavior_always_visible_desc,
                )
                2 -> Triple(
                    BarScrollBehavior.TOP_ALWAYS,
                    R.string.toolbar_behavior_top_always,
                    R.string.toolbar_behavior_top_always_desc,
                )
                else -> Triple(
                    BarScrollBehavior.BOTTOM_ALWAYS,
                    R.string.toolbar_behavior_bottom_always,
                    R.string.toolbar_behavior_bottom_always_desc,
                )
            }
            SettingsRadioRow(
                title = stringResource(titleRes),
                summary = stringResource(descRes),
                selected = barScrollBehavior == behavior,
                onClick = { onBarScrollBehaviorChange(behavior) },
                shape = shape,
            )
        }

        Spacer(Modifier.height(24.dp))
        GroupedColumn(1) { _, shape ->
            SettingsSwitchRow(
                title = stringResource(R.string.controls_floating_toolbars),
                summary = stringResource(R.string.controls_floating_toolbars_summary),
                checked = floatingToolbarsEnabled,
                onCheckedChange = onFloatingToolbarsEnabledChange,
                shape = shape,
            )
        }

        Spacer(Modifier.height(24.dp))
        SettingsSectionHeader(
            title = stringResource(R.string.controls_toolbar_layout_title),
            subtitle = stringResource(R.string.controls_toolbar_layout_summary),
        )
        Spacer(Modifier.height(10.dp))
        GroupedColumn(2) { i, shape ->
            val (layout, titleRes, descRes) = when (i) {
                0 -> Triple(
                    ToolbarLayout.TOP_AND_BOTTOM,
                    R.string.toolbar_layout_top_bottom,
                    R.string.toolbar_layout_top_bottom_desc,
                )
                else -> Triple(
                    ToolbarLayout.UNIFIED_BOTTOM,
                    R.string.toolbar_layout_unified_bottom,
                    R.string.toolbar_layout_unified_bottom_desc,
                )
            }
            SettingsRadioRow(
                title = stringResource(titleRes),
                summary = stringResource(descRes),
                selected = toolbarLayout == layout,
                onClick = { onToolbarLayoutChange(layout) },
                shape = shape,
            )
        }

        Spacer(Modifier.height(24.dp))
        GroupedColumn(1) { _, shape ->
            SettingsSwitchRow(
                title = stringResource(R.string.controls_scrolling_screenshot),
                summary = stringResource(R.string.controls_scrolling_screenshot_summary),
                checked = scrollingScreenshotEnabled,
                onCheckedChange = onScrollingScreenshotEnabledChange,
                shape = shape,
            )
        }

        if (scrollingScreenshotEnabled) {
            Spacer(Modifier.height(16.dp))
            SettingsSectionHeader(
                title = stringResource(R.string.controls_screenshot_trigger_title),
                subtitle = stringResource(R.string.controls_screenshot_trigger_summary),
            )
            Spacer(Modifier.height(10.dp))
            GroupedColumn(4) { i, shape ->
                val (trigger, titleRes, descRes) = when (i) {
                    0 -> Triple(
                        ScreenshotTrigger.THREE_FINGER_DOWN,
                        R.string.screenshot_trigger_three_down,
                        R.string.screenshot_trigger_three_down_desc,
                    )
                    1 -> Triple(
                        ScreenshotTrigger.THREE_FINGER_UP,
                        R.string.screenshot_trigger_three_up,
                        R.string.screenshot_trigger_three_up_desc,
                    )
                    2 -> Triple(
                        ScreenshotTrigger.TWO_FINGER_DOUBLE_TAP,
                        R.string.screenshot_trigger_two_double_tap,
                        R.string.screenshot_trigger_two_double_tap_desc,
                    )
                    else -> Triple(
                        ScreenshotTrigger.TILE,
                        R.string.screenshot_trigger_tile,
                        R.string.screenshot_trigger_tile_desc,
                    )
                }
                SettingsRadioRow(
                    title = stringResource(titleRes),
                    summary = stringResource(descRes),
                    selected = screenshotTrigger == trigger,
                    onClick = { onScreenshotTriggerChange(trigger) },
                    shape = shape,
                )
            }
        }
    }
}
