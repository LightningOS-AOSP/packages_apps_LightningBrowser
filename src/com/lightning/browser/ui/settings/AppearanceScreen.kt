package com.lightning.browser.ui.settings

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightning.browser.R
import com.lightning.browser.ui.components.GroupedColumn
import com.lightning.browser.ui.home.HomeWallpaper
import com.lightning.browser.ui.theme.LightningMotion
import com.lightning.browser.ui.theme.LightningTheme
import com.lightning.browser.ui.theme.ThemeMode
import com.lightning.browser.ui.theme.lightningColorsFor
import com.lightning.browser.ui.theme.lightningGlass
import com.lightning.browser.ui.theme.rememberLightningHaptics
import kotlinx.coroutines.launch

@Composable
fun AppearanceScreen(
    themeMode: ThemeMode,
    onThemeModeSelect: (ThemeMode) -> Unit,
    tabPreviewsEnabled: Boolean,
    onTabPreviewsChange: (Boolean) -> Unit,
    readingTimeEnabled: Boolean,
    onReadingTimeChange: (Boolean) -> Unit,
    frostedGlassEnabled: Boolean = false,
    onFrostedGlassChange: (Boolean) -> Unit = {},
    homeWallpaperEnabled: Boolean = true,
    onHomeWallpaperEnabledChange: (Boolean) -> Unit = {},
    homeWallpaperSource: String = "",
    onHomeWallpaperSourceChange: (String) -> Unit = {},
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
        SettingsHeader(stringResource(R.string.appearance_title), onBack)

        SettingsSection(
            title = stringResource(R.string.appearance_section_theme),
            topSpacing = false,
        ) {
            SegmentedThemePicker(themeMode, onThemeModeSelect)
        }

        SettingsSection(title = stringResource(R.string.appearance_section_display)) {
            GroupedColumn(3) { i, shape ->
                when (i) {
                    0 -> SettingsSwitchRow(
                        title = stringResource(R.string.appearance_tab_previews),
                        summary = stringResource(R.string.appearance_tab_previews_summary),
                        checked = tabPreviewsEnabled,
                        onCheckedChange = onTabPreviewsChange,
                        shape = shape,
                    )
                    1 -> SettingsSwitchRow(
                        title = stringResource(R.string.appearance_reading_time),
                        summary = stringResource(R.string.appearance_reading_time_summary),
                        checked = readingTimeEnabled,
                        onCheckedChange = onReadingTimeChange,
                        shape = shape,
                    )
                    else -> SettingsSwitchRow(
                        title = stringResource(R.string.appearance_frosted_glass),
                        summary = stringResource(R.string.appearance_frosted_glass_summary),
                        checked = frostedGlassEnabled,
                        onCheckedChange = onFrostedGlassChange,
                        shape = shape,
                    )
                }
            }
        }

        SettingsSection(title = stringResource(R.string.appearance_section_home_bg)) {
            GroupedColumn(1) { _, shape ->
                SettingsSwitchRow(
                    title = stringResource(R.string.appearance_home_bg_enable),
                    summary = stringResource(R.string.appearance_home_bg_enable_summary),
                    checked = homeWallpaperEnabled,
                    onCheckedChange = onHomeWallpaperEnabledChange,
                    shape = shape,
                )
            }
            AnimatedVisibility(visible = homeWallpaperEnabled) {
                HomeWallpaperPicker(
                    selectedSource = homeWallpaperSource,
                    onSelectSource = onHomeWallpaperSourceChange,
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        ThemePreview(themeMode, frostedGlassEnabled)
    }
}

@Composable
private fun HomeWallpaperPicker(
    selectedSource: String,
    onSelectSource: (String) -> Unit,
) {
    val context = LocalContext.current
    val colors = LightningTheme.colors
    val haptics = rememberLightningHaptics()
    val scope = rememberCoroutineScope()
    val isDark = LightningTheme.isDark
    val isTablet = LocalConfiguration.current.smallestScreenWidthDp >= 600
    var customRevision by remember { mutableIntStateOf(0) }

    val assets = remember(isTablet, isDark) {
        HomeWallpaper.listAssets(context, isTablet, isDark)
    }
    val customWallpapers = remember(customRevision) {
        HomeWallpaper.listCustom(context)
    }
    val pickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = HomeWallpaper.saveCustomWallpaper(context, uri)
                if (saved != null) {
                    customRevision++
                    onSelectSource(saved)
                }
            }
        }
    }

    Column(modifier = Modifier.padding(top = 10.dp)) {
        Surface(
            color = colors.surfaceContainerHigh,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    WallpaperOptionTile(
                        label = stringResource(R.string.appearance_home_bg_auto),
                        selected = selectedSource.isBlank(),
                        onClick = {
                            haptics.confirm()
                            onSelectSource(HomeWallpaper.SOURCE_AUTO)
                        },
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(colors.primaryContainer.copy(alpha = 0.55f)),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = colors.onPrimaryContainer,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }
                item {
                    WallpaperOptionTile(
                        label = stringResource(R.string.appearance_home_bg_custom),
                        selected = false,
                        onClick = {
                            haptics.confirm()
                            pickerLauncher.launch("image/*")
                        },
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(colors.surfaceContainer),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddPhotoAlternate,
                                contentDescription = null,
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }
                items(customWallpapers, key = { it }) { customSource ->
                    val thumb by produceState<Bitmap?>(null, customSource) {
                        value = HomeWallpaper.loadBitmap(context, customSource, 180, 240)
                    }
                    WallpaperOptionTile(
                        label = null,
                        selected = selectedSource == customSource,
                        onClick = {
                            haptics.confirm()
                            onSelectSource(customSource)
                        },
                        onDelete = {
                            HomeWallpaper.deleteCustom(context, customSource)
                            if (selectedSource == customSource) {
                                onSelectSource(HomeWallpaper.SOURCE_AUTO)
                            }
                            customRevision++
                        },
                    ) {
                        val bmp = thumb
                        if (bmp != null) {
                            Image(
                                bitmap = remember(bmp) { bmp.asImageBitmap() },
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(colors.surfaceContainer),
                            )
                        }
                    }
                }
                items(assets, key = { it }) { assetPath ->
                    val thumb by produceState<Bitmap?>(null, assetPath) {
                        value = HomeWallpaper.loadBitmap(context, assetPath, 180, 240)
                    }
                    WallpaperOptionTile(
                        label = null,
                        selected = selectedSource == assetPath,
                        onClick = {
                            haptics.confirm()
                            onSelectSource(assetPath)
                        },
                    ) {
                        val bmp = thumb
                        if (bmp != null) {
                            Image(
                                bitmap = remember(bmp) { bmp.asImageBitmap() },
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(colors.surfaceContainer),
                            )
                        }
                    }
                }
            }
        }
        Text(
            text = stringResource(R.string.appearance_home_bg_ai_note),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = colors.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.padding(start = 12.dp, top = 6.dp),
        )
    }
}

@Composable
private fun WallpaperOptionTile(
    label: String?,
    selected: Boolean,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val colors = LightningTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (selected) 2.5.dp else 1.dp,
            color = if (selected) colors.primary else colors.outline.copy(alpha = 0.25f),
        ),
        modifier = Modifier
            .width(72.dp)
            .height(98.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            content()
            if (label != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(colors.surface.copy(alpha = 0.78f))
                        .padding(vertical = 3.dp),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = colors.onSurface,
                        maxLines = 1,
                    )
                }
            }
            if (onDelete != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(5.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(colors.surface.copy(alpha = 0.78f))
                        .clickable(onClick = onDelete),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        tint = colors.onSurface,
                        modifier = Modifier.size(11.dp),
                    )
                }
            }
            if (selected) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(colors.primary),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = colors.onPrimary,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SegmentedThemePicker(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    val colors = LightningTheme.colors
    val haptics = rememberLightningHaptics()
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
    ) {
        ThemeMode.entries.forEachIndexed { i, mode ->
            val isSelected = mode == selected
            val inner by animateDpAsState(
                if (isSelected) 26.dp else 12.dp,
                LightningMotion.defaultSpatial(),
                label = "seg",
            )
            val last = ThemeMode.entries.lastIndex
            val shape = RoundedCornerShape(
                topStart = if (i == 0) 26.dp else inner,
                bottomStart = if (i == 0) 26.dp else inner,
                topEnd = if (i == last) 26.dp else inner,
                bottomEnd = if (i == last) 26.dp else inner,
            )
            Surface(
                onClick = {
                    haptics.tick()
                    onSelect(mode)
                },
                shape = shape,
                color = if (isSelected) colors.primary else colors.surfaceContainerHigh,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 4.dp),
                ) {
                    Text(
                        text = mode.label(),
                        style = MaterialTheme.typography.labelLarge.copy(lineHeight = 16.sp),
                        color = if (isSelected) colors.onPrimary else colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.ThemePreview(themeMode: ThemeMode, frostedGlassEnabled: Boolean) {
    // The phone mock renders with the picked mode's token set so the choice
    // is felt before it is applied.
    val systemDark = isSystemInDarkTheme()
    val preview = lightningColorsFor(themeMode, systemDark)
    val previewDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
        ThemeMode.SYSTEM -> systemDark
    }
    Surface(
        color = preview.surface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, preview.outline),
        modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .width(220.dp)
            .height(340.dp),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .background(preview.primary, CircleShape),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.appearance_preview_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = preview.onSurface,
                )
            }
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .lightningGlass(
                        shape = CircleShape,
                        colors = preview,
                        isDark = previewDark,
                        enabled = frostedGlassEnabled,
                        fallbackColor = preview.surfaceContainerHigh,
                    ),
            )
            Spacer(Modifier.height(16.dp))
            PreviewTile(preview, previewDark, frostedGlassEnabled, preview.primary)
            Spacer(Modifier.height(8.dp))
            PreviewTile(preview, previewDark, frostedGlassEnabled, preview.primaryContainer)
            Spacer(Modifier.height(8.dp))
            PreviewTile(preview, previewDark, frostedGlassEnabled, preview.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            PreviewTile(preview, previewDark, frostedGlassEnabled, preview.tertiaryContainer)
        }
    }
}

@Composable
private fun PreviewTile(
    colors: com.lightning.browser.ui.theme.LightningColors,
    isDark: Boolean,
    frostedGlassEnabled: Boolean,
    dotColor: Color,
) {
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .lightningGlass(
                shape = MaterialTheme.shapes.extraSmall,
                colors = colors,
                isDark = isDark,
                enabled = frostedGlassEnabled,
                fallbackColor = colors.surfaceContainer,
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(dotColor, CircleShape),
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
                    .background(dotColor.copy(alpha = 0.4f), CircleShape),
            )
        }
    }
}