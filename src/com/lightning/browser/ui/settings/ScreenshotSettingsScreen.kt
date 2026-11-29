package com.lightning.browser.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lightning.browser.R
import com.lightning.browser.ui.BrowserStore.ScreenshotTrigger
import com.lightning.browser.ui.components.GroupedColumn

private data class TriggerOptionRow(
    val trigger: ScreenshotTrigger,
    val titleRes: Int,
    val descRes: Int,
)

@Composable
fun ScreenshotSettingsScreen(
    scrollingScreenshotEnabled: Boolean,
    screenshotTrigger: ScreenshotTrigger,
    onScrollingScreenshotEnabledChange: (Boolean) -> Unit,
    onScreenshotTriggerChange: (ScreenshotTrigger) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val triggerRows = listOf(
        TriggerOptionRow(
            trigger = ScreenshotTrigger.THREE_FINGER_DOWN,
            titleRes = R.string.screenshot_trigger_three_down,
            descRes = R.string.screenshot_trigger_three_down_desc,
        ),
        TriggerOptionRow(
            trigger = ScreenshotTrigger.THREE_FINGER_UP,
            titleRes = R.string.screenshot_trigger_three_up,
            descRes = R.string.screenshot_trigger_three_up_desc,
        ),
        TriggerOptionRow(
            trigger = ScreenshotTrigger.TWO_FINGER_DOUBLE_TAP,
            titleRes = R.string.screenshot_trigger_two_double_tap,
            descRes = R.string.screenshot_trigger_two_double_tap_desc,
        ),
        TriggerOptionRow(
            trigger = ScreenshotTrigger.TILE,
            titleRes = R.string.screenshot_trigger_tile,
            descRes = R.string.screenshot_trigger_tile_desc,
        ),
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 24.dp),
    ) {
        SettingsHeader(stringResource(R.string.screenshot_settings_title), onBack)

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
            SettingsSection(
                title = stringResource(R.string.controls_screenshot_trigger_title),
                subtitle = stringResource(R.string.controls_screenshot_trigger_summary),
            ) {
                GroupedColumn(triggerRows.size) { i, shape ->
                    val option = triggerRows[i]
                    SettingsRadioRow(
                        title = stringResource(option.titleRes),
                        summary = stringResource(option.descRes),
                        selected = screenshotTrigger == option.trigger,
                        onClick = { onScreenshotTriggerChange(option.trigger) },
                        shape = shape,
                    )
                }
            }
        }
    }
}
