package com.lightning.browser.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lightning.browser.R
import com.lightning.browser.ui.BrowserStore
import com.lightning.browser.ui.browser.BrowserDownloads
import com.lightning.browser.ui.components.GroupedColumn
import com.lightning.browser.ui.components.ShapedIcon
import com.lightning.browser.ui.theme.ExpressiveShapes
import com.lightning.browser.ui.theme.LightningTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadSettingsScreen(
    saveFolder: BrowserStore.DownloadFolder,
    customDownloadPath: String = "Download",
    askBeforeDownload: Boolean,
    deletePrivateOnClose: Boolean,
    contentPreferences: Map<String, BrowserStore.ContentPreference>,
    onSaveFolderChange: (BrowserStore.DownloadFolder) -> Unit,
    onCustomDownloadPathChange: (String) -> Unit = {},
    onAskBeforeDownloadChange: (Boolean) -> Unit,
    onDeletePrivateOnCloseChange: (Boolean) -> Unit,
    onOpenContentTypeRules: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LightningTheme.colors
    val context = LocalContext.current
    var pickingFolder by remember { mutableStateOf(false) }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            val rel = BrowserDownloads.extractAllowedRelativePath(uri)
            if (rel != null) {
                onCustomDownloadPathChange(rel)
                onSaveFolderChange(BrowserStore.DownloadFolder.CUSTOM)
                pickingFolder = false
            } else {
                onShowMessage(context.getString(R.string.dl_folder_invalid))
            }
        }
    }

    val customizedCount = BrowserStore.defaultContentTypeRules.count { rule ->
        contentPreferences.containsKey(rule.key)
    }
    val rulesSummary = if (customizedCount == 0) {
        stringResource(R.string.dl_rules_summary_none)
    } else {
        stringResource(R.string.dl_rules_summary_custom, customizedCount)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 24.dp),
    ) {
        SettingsHeader(stringResource(R.string.dl_settings_title), onBack)

        SettingsSection(
            title = stringResource(R.string.dl_section_general),
            topSpacing = false,
        ) {
            GroupedColumn(3) { i, shape ->
                when (i) {
                    0 -> SettingsRow(
                        icon = Icons.Filled.FolderOpen,
                        title = stringResource(R.string.dl_save_to_title),
                        summary = if (saveFolder == BrowserStore.DownloadFolder.CUSTOM) {
                            customDownloadPath
                        } else {
                            stringResource(saveFolder.labelRes)
                        },
                        onClick = { pickingFolder = true },
                        shape = shape,
                        index = i,
                    )
                    1 -> SettingsSwitchRow(
                        title = stringResource(R.string.dl_ask_before),
                        summary = stringResource(R.string.dl_ask_before_summary),
                        checked = askBeforeDownload,
                        onCheckedChange = onAskBeforeDownloadChange,
                        shape = shape,
                    )
                    else -> SettingsSwitchRow(
                        title = stringResource(R.string.dl_delete_private),
                        summary = stringResource(R.string.dl_delete_private_summary),
                        checked = deletePrivateOnClose,
                        onCheckedChange = onDeletePrivateOnCloseChange,
                        shape = shape,
                    )
                }
            }
        }

        SettingsSection(title = stringResource(R.string.dl_files_apps_link_title)) {
            GroupedColumn(1) { _, shape ->
                SettingsRow(
                    icon = Icons.Outlined.Tune,
                    title = stringResource(R.string.dl_files_apps_link_title),
                    summary = rulesSummary,
                    onClick = onOpenContentTypeRules,
                    shape = shape,
                    index = 0,
                )
            }
        }
    }

    if (pickingFolder) {
        val folderSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { pickingFolder = false },
            sheetState = folderSheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = colors.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
                    .navigationBarsPadding(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ShapedIcon(
                        icon = Icons.Filled.FolderOpen,
                        shape = ExpressiveShapes.Cookie9,
                        container = colors.primaryContainer,
                        content = colors.onPrimaryContainer,
                        size = 44.dp,
                        iconSize = 22.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.dl_save_to_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { pickingFolder = false }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.dns_custom_cancel),
                            tint = colors.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                GroupedColumn(BrowserStore.DownloadFolder.entries.size) { i, shape ->
                    val folder = BrowserStore.DownloadFolder.entries[i]
                    val summary = if (folder == BrowserStore.DownloadFolder.CUSTOM) {
                        if (saveFolder == BrowserStore.DownloadFolder.CUSTOM) customDownloadPath
                        else stringResource(R.string.dl_folder_browse)
                    } else {
                        folder.relativePath
                    }
                    SettingsRadioRow(
                        title = stringResource(folder.labelRes),
                        summary = summary,
                        selected = folder == saveFolder,
                        onClick = {
                            if (folder == BrowserStore.DownloadFolder.CUSTOM) {
                                folderPickerLauncher.launch(null)
                            } else {
                                onSaveFolderChange(folder)
                                pickingFolder = false
                            }
                        },
                        shape = shape,
                    )
                }
            }
        }
    }
}
