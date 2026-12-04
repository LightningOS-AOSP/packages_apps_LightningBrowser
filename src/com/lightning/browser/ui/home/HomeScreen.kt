package com.lightning.browser.ui.home

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightning.browser.R
import com.lightning.browser.ui.components.GroupedColumn
import com.lightning.browser.ui.components.ShapedIcon
import com.lightning.browser.ui.theme.EyebrowTextStyle
import com.lightning.browser.ui.theme.ExpressiveShapes
import com.lightning.browser.ui.theme.GlassTier
import com.lightning.browser.ui.theme.LightningColors
import com.lightning.browser.ui.theme.LightningTheme
import com.lightning.browser.ui.theme.glassBorderBrush
import com.lightning.browser.ui.theme.glassFillColor
import com.lightning.browser.ui.theme.glassSheenBrush
import com.lightning.browser.ui.theme.rememberLightningHaptics
import com.lightning.browser.ui.theme.tone
import com.lightning.browser.ui.theme.WordmarkTextStyle

@Composable
fun HomeScreen(
    recentPages: List<RecentPage> = emptyList(),
    pinnedSites: List<PinnedSite> = emptyList(),
    onOpenSearch: () -> Unit = {},
    onOpenSite: (String) -> Unit = {},
    showClipboardBanner: Boolean = false,
    onOpenClipboardBanner: () -> Unit = {},
    onDismissClipboardBanner: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onAddPinned: () -> Unit = {},
    onRemovePinned: (PinnedSite) -> Unit = {},
    incognito: Boolean = false,
    homeWallpaperEnabled: Boolean = true,
    homeWallpaperSource: String = "",
    frostedGlassEnabled: Boolean = false,
    bottomContentPadding: androidx.compose.ui.unit.Dp = 12.dp,
    modifier: Modifier = Modifier,
) {
    val colors = LightningTheme.colors
    val isDark = LightningTheme.isDark
    val context = LocalContext.current
    val isTablet = LocalConfiguration.current.smallestScreenWidthDp >= 600
    val resolvedWallpaper = remember(homeWallpaperEnabled, homeWallpaperSource, isTablet, isDark, incognito) {
        if (homeWallpaperEnabled && !incognito) {
            HomeWallpaper.resolveSource(context, homeWallpaperSource, isTablet, isDark)
        } else {
            null
        }
    }
    val wallpaperBitmap by produceState<Bitmap?>(null, resolvedWallpaper) {
        val path = resolvedWallpaper
        value = if (path != null) HomeWallpaper.loadBitmap(context, path, 1440, 2400) else null
    }
    val hasWallpaper = wallpaperBitmap != null
    val scrollState = rememberScrollState()
    val scrollFactor = (scrollState.value / 160f).coerceIn(0f, 1f)

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = wallpaperBitmap != null,
            enter = fadeIn(tween(260)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.fillMaxSize(),
        ) {
            val bmp = wallpaperBitmap
            if (bmp != null) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        bitmap = remember(bmp) { bmp.asImageBitmap() },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to colors.surface.copy(alpha = if (isDark) 0.34f else 0.40f),
                                    0.42f to colors.surface.copy(alpha = if (isDark) 0.54f else 0.60f),
                                    1f to colors.surface.copy(alpha = if (isDark) 0.82f else 0.86f),
                                ),
                            ),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp)
                .padding(top = 24.dp, bottom = bottomContentPadding),
        ) {
            HomeHeader(onOpenProfile = onOpenProfile)
            Spacer(Modifier.height(20.dp))
            SearchBar(
                onOpenSearch = onOpenSearch,
                hasWallpaper = hasWallpaper,
                frostedGlassEnabled = frostedGlassEnabled,
                scrollFactor = scrollFactor,
            )
            Spacer(Modifier.height(16.dp))
            AnimatedVisibility(
                visible = showClipboardBanner,
                enter = expandVertically(tween(220)) + fadeIn(tween(220)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(180)),
            ) {
                Column {
                    ClipboardUrlHomeBanner(
                        onOpen = onOpenClipboardBanner,
                        onDismiss = onDismissClipboardBanner,
                        hasWallpaper = hasWallpaper,
                        frostedGlassEnabled = frostedGlassEnabled,
                        scrollFactor = scrollFactor,
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
            if (!showClipboardBanner) {
                Spacer(Modifier.height(4.dp))
            }
            if (incognito) {
                IncognitoNotice()
                Spacer(Modifier.height(20.dp))
            }
            QuickAccessRow(pinnedSites, onOpenSite, onAddPinned, onRemovePinned, hasWallpaper, frostedGlassEnabled)
            Spacer(Modifier.height(28.dp))
            Text(
                text = stringResource(R.string.home_recent_header),
                style = EyebrowTextStyle,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            RecentList(recentPages, onOpenSite, hasWallpaper, frostedGlassEnabled, scrollFactor)
        }
    }
}

@Composable
private fun HomeHeader(onOpenProfile: () -> Unit) {
    val colors = LightningTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
    ) {
        ShapedIcon(
            Icons.Filled.FlashOn,
            ExpressiveShapes.Cookie9,
            colors.primary,
            colors.onPrimary,
            size = 48.dp,
            iconSize = 24.dp,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = "LIGHTNING",
            style = WordmarkTextStyle.copy(fontSize = 26.sp),
            color = colors.onSurface,
            modifier = Modifier.weight(1f),
        )
        Surface(
            onClick = onOpenProfile,
            shape = ExpressiveShapes.Burst8,
            color = colors.secondaryContainer,
            modifier = Modifier.size(44.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = stringResource(R.string.home_profile_avatar),
                    tint = colors.onSecondaryContainer,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun SearchBar(
    onOpenSearch: () -> Unit,
    hasWallpaper: Boolean = false,
    frostedGlassEnabled: Boolean = false,
    scrollFactor: Float = 0f,
) {
    val colors = LightningTheme.colors
    val isDark = LightningTheme.isDark
    val targetColor = when {
        frostedGlassEnabled -> glassFillColor(colors, isDark, scrollFactor)
        hasWallpaper -> colors.surfaceContainerHigh.copy(alpha = 0.82f)
        else -> colors.surfaceContainerHigh
    }
    val containerColor by animateColorAsState(targetColor, tween(220), label = "homeSearchGlass")
    val border = when {
        frostedGlassEnabled -> BorderStroke(1.dp, glassBorderBrush(isDark, 1f + 0.15f * scrollFactor))
        hasWallpaper -> BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.28f))
        else -> null
    }
    Surface(
        color = containerColor,
        border = border,
        shape = CircleShape,
        onClick = onOpenSearch,
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .then(if (frostedGlassEnabled) Modifier.background(glassSheenBrush(isDark)) else Modifier)
                .padding(start = 20.dp, end = 10.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(14.dp))
            Text(
                text = stringResource(R.string.home_search_placeholder),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            Surface(
                color = colors.surfaceContainer,
                shape = CircleShape,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Mic,
                        contentDescription = stringResource(R.string.home_search_mic),
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ClipboardUrlHomeBanner(
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    hasWallpaper: Boolean = false,
    frostedGlassEnabled: Boolean = false,
    scrollFactor: Float = 0f,
) {
    val colors = LightningTheme.colors
    val isDark = LightningTheme.isDark
    val haptics = rememberLightningHaptics()
    val bannerColor by animateColorAsState(
        targetValue = when {
            frostedGlassEnabled -> glassFillColor(colors, isDark, scrollFactor)
            hasWallpaper -> colors.surfaceContainerHigh.copy(alpha = 0.86f)
            else -> colors.surfaceContainerHigh
        },
        animationSpec = tween(220),
        label = "clipBannerGlass",
    )
    Surface(
        onClick = {
            haptics.confirm()
            onOpen()
        },
        shape = RoundedCornerShape(24.dp),
        color = bannerColor,
        border = if (frostedGlassEnabled) BorderStroke(1.dp, glassBorderBrush(isDark)) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
        ) {
            ShapedIcon(
                icon = Icons.Filled.Link,
                shape = ExpressiveShapes.Cookie9,
                container = colors.primaryContainer,
                content = colors.onPrimaryContainer,
                size = 40.dp,
                iconSize = 20.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.clipboard_url_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.clipboard_url_home_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(6.dp))
            Button(
                onClick = {
                    haptics.confirm()
                    onOpen()
                },
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
                modifier = Modifier.height(36.dp),
            ) {
                Text(
                    text = stringResource(R.string.clipboard_url_open),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.clipboard_url_dismiss),
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun QuickAccessRow(
    pinnedSites: List<PinnedSite>,
    onOpenSite: (String) -> Unit,
    onAddPinned: () -> Unit,
    onRemovePinned: (PinnedSite) -> Unit,
    hasWallpaper: Boolean = false,
    frostedGlassEnabled: Boolean = false,
) {
    val colors = LightningTheme.colors
    val isDark = LightningTheme.isDark
    val haptics = rememberLightningHaptics()
    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        itemsIndexed(pinnedSites) { i, site ->
            val (container, onContainer) = colors.chipColors(site.tone)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(72.dp)
                    .pointerInput(site) {
                        detectTapGestures(
                            onTap = { onOpenSite(site.domain) },
                            onLongPress = {
                                haptics.longPress()
                                onRemovePinned(site)
                            },
                        )
                    },
            ) {
                ShapedIcon(
                    site.icon,
                    ExpressiveShapes.cycle(i),
                    container,
                    onContainer,
                    size = 64.dp,
                    iconSize = 28.dp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = site.title,
                    style = if (hasWallpaper) {
                        MaterialTheme.typography.labelMedium.copy(
                            shadow = Shadow(color = colors.surface.copy(alpha = 0.75f), blurRadius = 6f),
                        )
                    } else {
                        MaterialTheme.typography.labelMedium
                    },
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(72.dp),
            ) {
                Surface(
                    onClick = onAddPinned,
                    shape = RoundedCornerShape(20.dp),
                    color = when {
                        frostedGlassEnabled -> glassFillColor(colors, isDark)
                        hasWallpaper -> colors.surfaceContainerHigh.copy(alpha = 0.82f)
                        else -> colors.surfaceContainerHigh
                    },
                    border = if (frostedGlassEnabled) BorderStroke(1.dp, glassBorderBrush(isDark)) else null,
                    modifier = Modifier.size(64.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.home_pinned_add),
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun RecentList(
    pages: List<RecentPage>,
    onOpenSite: (String) -> Unit,
    hasWallpaper: Boolean = false,
    frostedGlassEnabled: Boolean = false,
    scrollFactor: Float = 0f,
) {
    GroupedColumn(pages.size) { i, shape ->
        RecentRow(pages[i], shape, i, onOpenSite, hasWallpaper, frostedGlassEnabled, scrollFactor)
    }
}

@Composable
private fun RecentRow(
    page: RecentPage,
    shape: androidx.compose.ui.graphics.Shape,
    index: Int,
    onOpenSite: (String) -> Unit,
    hasWallpaper: Boolean = false,
    frostedGlassEnabled: Boolean = false,
    scrollFactor: Float = 0f,
) {
    val colors = LightningTheme.colors
    val isDark = LightningTheme.isDark
    val tone = colors.tone(index)
    val rowColor by animateColorAsState(
        targetValue = when {
            frostedGlassEnabled -> glassFillColor(colors, isDark, scrollFactor, tier = GlassTier.SUBTLE)
            hasWallpaper -> colors.surfaceContainerHigh.copy(alpha = 0.82f)
            else -> colors.surfaceContainerHigh
        },
        animationSpec = tween(220),
        label = "recentRowGlass",
    )
    Surface(
        onClick = { onOpenSite(page.url.ifBlank { page.domain }) },
        shape = shape,
        color = rowColor,
        border = if (frostedGlassEnabled) BorderStroke(1.dp, glassBorderBrush(isDark, 0.7f)) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            ShapedIcon(
                page.icon,
                ExpressiveShapes.cycle(index),
                tone.container,
                tone.content,
                size = 44.dp,
                iconSize = 22.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = page.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = page.domain,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun LightningColors.chipColors(tone: ChipTone): Pair<Color, Color> =
    when (tone) {
        ChipTone.PRIMARY -> primaryContainer to onPrimaryContainer
        ChipTone.SECONDARY -> secondaryContainer to onSecondaryContainer
        ChipTone.TERTIARY -> tertiaryContainer to onTertiaryContainer
    }

@Composable
private fun IncognitoNotice() {
    val colors = LightningTheme.colors
    Surface(
        shape = ExpressiveShapes.diagonal(0, 32, 10),
        color = colors.secondaryContainer,
        contentColor = colors.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp),
        ) {
            ShapedIcon(
                Icons.Filled.VisibilityOff,
                ExpressiveShapes.Cookie9,
                colors.surface.copy(alpha = 0.6f),
                colors.onSecondaryContainer,
                size = 44.dp,
                iconSize = 22.dp,
            )
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    text = stringResource(R.string.incognito_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.incognito_summary),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
