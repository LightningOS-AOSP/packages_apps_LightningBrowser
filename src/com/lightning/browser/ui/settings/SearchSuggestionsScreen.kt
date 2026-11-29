package com.lightning.browser.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.lightning.browser.R
import com.lightning.browser.ui.BrowserStore.SearchSuggestionSettings
import com.lightning.browser.ui.components.GroupedColumn
import com.lightning.browser.ui.theme.LightningTheme

private data class SuggestionToggleRow(
    val titleRes: Int,
    val summaryRes: Int? = null,
    val checked: Boolean,
    val enabled: Boolean = true,
    val onCheckedChange: (Boolean) -> Unit,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchSuggestionsScreen(
    suggestionSettings: SearchSuggestionSettings,
    onSuggestionSettingsChange: (SearchSuggestionSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LightningTheme.colors
    var showLearnMoreDialog by remember { mutableStateOf(false) }

    val suggestionRows = listOf(
        SuggestionToggleRow(
            titleRes = R.string.search_suggestions_show,
            summaryRes = R.string.search_suggestions_show_summary,
            checked = suggestionSettings.showSearchSuggestions,
            onCheckedChange = {
                onSuggestionSettingsChange(suggestionSettings.copy(showSearchSuggestions = it))
            },
        ),
        SuggestionToggleRow(
            titleRes = R.string.search_suggestions_before_history,
            summaryRes = R.string.search_suggestions_before_history_summary,
            checked = suggestionSettings.searchSuggestionsBeforeHistory,
            enabled = suggestionSettings.showSearchSuggestions,
            onCheckedChange = {
                onSuggestionSettingsChange(suggestionSettings.copy(searchSuggestionsBeforeHistory = it))
            },
        ),
        SuggestionToggleRow(
            titleRes = R.string.search_suggestions_private,
            summaryRes = R.string.search_suggestions_private_summary,
            checked = suggestionSettings.searchSuggestionsInPrivate,
            enabled = suggestionSettings.showSearchSuggestions,
            onCheckedChange = {
                onSuggestionSettingsChange(suggestionSettings.copy(searchSuggestionsInPrivate = it))
            },
        ),
    )

    val deviceRows = listOf(
        SuggestionToggleRow(
            titleRes = R.string.address_bar_suggest_history,
            checked = suggestionSettings.suggestHistory,
            onCheckedChange = {
                onSuggestionSettingsChange(suggestionSettings.copy(suggestHistory = it))
            },
        ),
        SuggestionToggleRow(
            titleRes = R.string.address_bar_suggest_bookmarks,
            checked = suggestionSettings.suggestBookmarks,
            onCheckedChange = {
                onSuggestionSettingsChange(suggestionSettings.copy(suggestBookmarks = it))
            },
        ),
        SuggestionToggleRow(
            titleRes = R.string.address_bar_suggest_open_tabs,
            checked = suggestionSettings.suggestOpenTabs,
            onCheckedChange = {
                onSuggestionSettingsChange(suggestionSettings.copy(suggestOpenTabs = it))
            },
        ),
        SuggestionToggleRow(
            titleRes = R.string.address_bar_suggest_shortcuts,
            checked = suggestionSettings.suggestShortcuts,
            onCheckedChange = {
                onSuggestionSettingsChange(suggestionSettings.copy(suggestShortcuts = it))
            },
        ),
    )

    val webRows = listOf(
        SuggestionToggleRow(
            titleRes = R.string.address_bar_suggest_clipboard,
            checked = suggestionSettings.suggestClipboard,
            onCheckedChange = {
                onSuggestionSettingsChange(suggestionSettings.copy(suggestClipboard = it))
            },
        ),
        SuggestionToggleRow(
            titleRes = R.string.address_bar_suggest_recent_searches,
            checked = suggestionSettings.suggestRecentSearches,
            onCheckedChange = {
                onSuggestionSettingsChange(suggestionSettings.copy(suggestRecentSearches = it))
            },
        ),
        SuggestionToggleRow(
            titleRes = R.string.address_bar_suggest_search_engines,
            checked = suggestionSettings.suggestSearchEngines,
            onCheckedChange = {
                onSuggestionSettingsChange(suggestionSettings.copy(suggestSearchEngines = it))
            },
        ),
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 24.dp),
    ) {
        SettingsHeader(stringResource(R.string.search_suggestions_link_title), onBack)

        SettingsSection(
            title = stringResource(R.string.search_suggestions_header),
            topSpacing = false,
        ) {
            GroupedColumn(suggestionRows.size) { i, shape ->
                val row = suggestionRows[i]
                SettingsSwitchRow(
                    title = stringResource(row.titleRes),
                    summary = row.summaryRes?.let { stringResource(it) } ?: "",
                    checked = row.checked,
                    enabled = row.enabled,
                    onCheckedChange = row.onCheckedChange,
                    shape = shape,
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        SettingsSectionHeader(title = stringResource(R.string.address_bar_header))
        Spacer(Modifier.height(4.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            Text(
                text = stringResource(R.string.address_bar_subtitle),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.address_bar_learn_more),
                style = MaterialTheme.typography.labelMedium.copy(
                    textDecoration = TextDecoration.Underline,
                ),
                color = colors.primary,
                modifier = Modifier.clickable { showLearnMoreDialog = true },
            )
        }

        SettingsSection(
            title = stringResource(R.string.search_suggestions_device_header),
            topSpacing = true,
        ) {
            GroupedColumn(deviceRows.size) { i, shape ->
                val row = deviceRows[i]
                SettingsSwitchRow(
                    title = stringResource(row.titleRes),
                    checked = row.checked,
                    onCheckedChange = row.onCheckedChange,
                    shape = shape,
                )
            }
        }

        SettingsSection(
            title = stringResource(R.string.search_suggestions_web_header),
            topSpacing = true,
        ) {
            GroupedColumn(webRows.size) { i, shape ->
                val row = webRows[i]
                SettingsSwitchRow(
                    title = stringResource(row.titleRes),
                    checked = row.checked,
                    onCheckedChange = row.onCheckedChange,
                    shape = shape,
                )
            }
        }
    }

    if (showLearnMoreDialog) {
        AlertDialog(
            onDismissRequest = { showLearnMoreDialog = false },
            title = { Text(stringResource(R.string.address_bar_header)) },
            text = { Text(stringResource(R.string.address_bar_learn_more_body)) },
            confirmButton = {
                TextButton(onClick = { showLearnMoreDialog = false }) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        )
    }
}
