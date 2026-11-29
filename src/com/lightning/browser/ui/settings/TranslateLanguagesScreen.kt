package com.lightning.browser.ui.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightning.browser.R
import com.lightning.browser.translate.DownloadProgress
import com.lightning.browser.translate.LanguageInfo
import com.lightning.browser.translate.ModelRepository
import com.lightning.browser.ui.components.GroupedColumn
import com.lightning.browser.ui.components.ShapedIcon
import com.lightning.browser.ui.theme.ExpressiveShapes
import com.lightning.browser.ui.theme.LightningTheme
import com.lightning.browser.ui.theme.rememberLightningHaptics
import kotlinx.coroutines.launch

@Composable
fun TranslateLanguagesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = LightningTheme.colors
    val haptics = rememberLightningHaptics()

    var searchQuery by remember { mutableStateOf("") }
    var refreshTrigger by remember { mutableStateOf(0) }
    val downloadingLang by ModelRepository.activeDownloadLang.collectAsState()
    val downloadingAll by ModelRepository.downloadingAll.collectAsState()
    var pendingDeleteLang by remember { mutableStateOf<LanguageInfo?>(null) }
    var showDeleteAllConfirm by remember { mutableStateOf(false) }
    var showDownloadAllConfirm by remember { mutableStateOf(false) }
    var estimatedAllBytes by remember { mutableStateOf<Long?>(null) }

    val downloadProgress by ModelRepository.downloadProgress.collectAsState()
    var pendingDownloadAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        val action = pendingDownloadAction
        pendingDownloadAction = null
        action?.invoke()
    }
    fun runWithNotificationPermission(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingDownloadAction = action
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            action()
        }
    }

    val totalStorage = remember(refreshTrigger, downloadingLang, downloadingAll) {
        ModelRepository.getTotalStorageSize(context)
    }

    val allLanguages = remember {
        ModelRepository.supportedLanguages.filter { it.code != "en" }
    }

    val downloadedLanguages = remember(refreshTrigger, downloadingLang, downloadingAll) {
        allLanguages.filter { it.code != downloadingLang && ModelRepository.isLanguageDownloaded(context, it.code) }
    }

    val availableLanguages = remember(refreshTrigger, downloadingLang, downloadingAll) {
        allLanguages.filter { it.code == downloadingLang || !ModelRepository.isLanguageDownloaded(context, it.code) }
    }

    LaunchedEffect(showDownloadAllConfirm, availableLanguages) {
        if (showDownloadAllConfirm) {
            val missingCount = availableLanguages
                .flatMap { ModelRepository.pairsForLanguage(it.code) }
                .distinct()
                .count { !ModelRepository.isPairDownloaded(context, it) }
            estimatedAllBytes = missingCount * 20L * 1024L * 1024L
            estimatedAllBytes = ModelRepository.estimateMissingDownloadBytes(
                context,
                availableLanguages.map { it.code },
            )
        }
    }

    val filteredDownloaded = remember(downloadedLanguages, searchQuery) {
        if (searchQuery.isBlank()) downloadedLanguages
        else downloadedLanguages.filter {
            it.displayName.contains(searchQuery, ignoreCase = true) ||
                it.code.contains(searchQuery, ignoreCase = true)
        }
    }

    val filteredAvailable = remember(availableLanguages, searchQuery) {
        if (searchQuery.isBlank()) availableLanguages
        else availableLanguages.filter {
            it.displayName.contains(searchQuery, ignoreCase = true) ||
                it.code.contains(searchQuery, ignoreCase = true)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 24.dp),
    ) {
        SettingsHeader(stringResource(R.string.translate_languages_title), onBack)

        // Storage & Info Header Card
        Surface(
            color = colors.surfaceContainerHigh,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ShapedIcon(
                        icon = Icons.Filled.Translate,
                        shape = ExpressiveShapes.Cookie9,
                        container = colors.primaryContainer,
                        content = colors.onPrimaryContainer,
                        size = 44.dp,
                        iconSize = 22.dp,
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (totalStorage > 0L) {
                                stringResource(R.string.translate_storage_used, formatSize(totalStorage))
                            } else {
                                stringResource(R.string.translate_storage_empty)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.translate_privacy_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            lineHeight = 16.sp,
                        )
                    }
                }
                if (downloadingAll) {
                    val allProgress = (downloadProgress as? DownloadProgress.Downloading)?.progress ?: 0f
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.translate_downloading_all, (allProgress * 100).toInt()),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.primary,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { allProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp),
                        color = colors.primary,
                        trackColor = colors.surfaceContainerHighest,
                    )
                } else if (downloadedLanguages.isNotEmpty() || availableLanguages.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Row(
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (availableLanguages.isNotEmpty() && downloadingLang == null) {
                            TextButton(
                                onClick = {
                                    haptics.confirm()
                                    showDownloadAllConfirm = true
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Download,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.translate_download_all),
                                    color = colors.primary,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                        if (downloadedLanguages.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    haptics.confirm()
                                    showDeleteAllConfirm = true
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.translate_delete_all),
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Search bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(
                    text = stringResource(R.string.translate_search_placeholder),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(
                            imageVector = Icons.Filled.Clear,
                            contentDescription = "Clear",
                            tint = colors.onSurfaceVariant,
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.primary,
                unfocusedBorderColor = colors.surfaceContainerHighest,
                focusedContainerColor = colors.surfaceContainerLow,
                unfocusedContainerColor = colors.surfaceContainerLow,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(8.dp))

        if (downloadProgress is DownloadProgress.Error) {
            val errorMsg = (downloadProgress as DownloadProgress.Error).message
            Surface(
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
            ) {
                Text(
                    text = errorMsg,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }

        // Downloaded Languages Section
        if (filteredDownloaded.isNotEmpty()) {
            SettingsSection(
                title = stringResource(R.string.translate_downloaded_header),
            ) {
                GroupedColumn(filteredDownloaded.size) { i, shape ->
                    val lang = filteredDownloaded[i]
                    val size = remember(refreshTrigger, lang) {
                        ModelRepository.getLanguageStorageSize(context, lang.code)
                    }
                    DownloadedLanguageRow(
                        language = lang,
                        sizeBytes = size,
                        shape = shape,
                        onDelete = {
                            haptics.confirm()
                            pendingDeleteLang = lang
                        },
                    )
                }
            }
        }

        // Available Languages Section
        if (filteredAvailable.isNotEmpty()) {
            SettingsSection(
                title = stringResource(R.string.translate_available_header),
            ) {
                GroupedColumn(filteredAvailable.size) { i, shape ->
                    val lang = filteredAvailable[i]
                    val isDownloading = downloadingLang == lang.code
                    val progress = if (isDownloading) {
                        (downloadProgress as? DownloadProgress.Downloading)?.progress ?: 0f
                    } else 0f

                    AvailableLanguageRow(
                        language = lang,
                        isDownloading = isDownloading,
                        downloadEnabled = downloadingLang == null && !downloadingAll,
                        progress = progress,
                        shape = shape,
                        onDownload = {
                            if (downloadingLang != null || downloadingAll) return@AvailableLanguageRow
                            haptics.confirm()
                            runWithNotificationPermission {
                                ModelRepository.startDownloadLanguage(context, lang.code)
                            }
                        },
                    )
                }
            }
        }
    }

    // Delete single language confirmation dialog
    pendingDeleteLang?.let { lang ->
        AlertDialog(
            onDismissRequest = { pendingDeleteLang = null },
            title = { Text(stringResource(R.string.translate_delete_confirm_title)) },
            text = { Text(stringResource(R.string.translate_delete_confirm_msg, lang.displayName)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        ModelRepository.deleteLanguage(context, lang.code)
                        pendingDeleteLang = null
                        refreshTrigger++
                    },
                ) {
                    Text(stringResource(R.string.translate_delete_action), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteLang = null }) {
                    Text(stringResource(R.string.dns_custom_cancel), color = colors.primary)
                }
            },
        )
    }

    // Download all languages confirmation dialog
    if (showDownloadAllConfirm) {
        val sizeText = formatSize(estimatedAllBytes ?: (availableLanguages.size * 40L * 1024L * 1024L))
        AlertDialog(
            onDismissRequest = { showDownloadAllConfirm = false },
            title = { Text(stringResource(R.string.translate_download_all_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.translate_download_all_confirm_msg,
                        availableLanguages.size,
                        sizeText,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDownloadAllConfirm = false
                        val targets = availableLanguages.map { it.code }
                        runWithNotificationPermission {
                            ModelRepository.startDownloadAll(context, targets)
                        }
                    },
                ) {
                    Text(stringResource(R.string.translate_download_all), color = colors.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDownloadAllConfirm = false }) {
                    Text(stringResource(R.string.dns_custom_cancel), color = colors.primary)
                }
            },
        )
    }

    // Delete all languages confirmation dialog
    if (showDeleteAllConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteAllConfirm = false },
            title = { Text(stringResource(R.string.translate_delete_all_confirm_title)) },
            text = { Text(stringResource(R.string.translate_delete_all_confirm_msg)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        ModelRepository.deleteAllLanguages(context)
                        showDeleteAllConfirm = false
                        refreshTrigger++
                    },
                ) {
                    Text(stringResource(R.string.translate_delete_all), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllConfirm = false }) {
                    Text(stringResource(R.string.dns_custom_cancel), color = colors.primary)
                }
            },
        )
    }
}

@Composable
private fun DownloadedLanguageRow(
    language: LanguageInfo,
    sizeBytes: Long,
    shape: androidx.compose.ui.graphics.Shape,
    onDelete: () -> Unit,
) {
    val colors = LightningTheme.colors
    Surface(
        shape = shape,
        color = colors.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .background(colors.primaryContainer, CircleShape),
            ) {
                Text(
                    text = language.code.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onPrimaryContainer,
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = language.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                )
                if (sizeBytes > 0L) {
                    Text(
                        text = formatSize(sizeBytes),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(24.dp)
                    .background(colors.primary.copy(alpha = 0.15f), CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(14.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.translate_delete_action),
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun AvailableLanguageRow(
    language: LanguageInfo,
    isDownloading: Boolean,
    downloadEnabled: Boolean,
    progress: Float,
    shape: androidx.compose.ui.graphics.Shape,
    onDownload: () -> Unit,
) {
    val colors = LightningTheme.colors
    Surface(
        shape = shape,
        color = colors.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .background(colors.surfaceContainerHighest, CircleShape),
                ) {
                    Text(
                        text = language.code.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = language.displayName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurface,
                    )
                    if (isDownloading) {
                        Text(
                            text = stringResource(
                                R.string.translate_downloading_progress,
                                (progress * 100).toInt(),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.primary,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                if (isDownloading) {
                    CircularProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp,
                        color = colors.primary,
                        trackColor = colors.surfaceContainerHighest,
                    )
                } else {
                    IconButton(
                        onClick = onDownload,
                        enabled = downloadEnabled,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = stringResource(R.string.translate_download_action),
                            tint = if (downloadEnabled) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.38f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            if (isDownloading) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = colors.primary,
                    trackColor = colors.surfaceContainerHighest,
                )
            }
        }
    }
}

private fun formatSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> "%.2f GB".format(gb)
        mb >= 1.0 -> "%.1f MB".format(mb)
        kb >= 1.0 -> "%.1f KB".format(kb)
        else -> "$bytes B"
    }
}
