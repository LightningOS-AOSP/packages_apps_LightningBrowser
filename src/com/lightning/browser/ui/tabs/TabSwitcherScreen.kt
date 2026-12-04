package com.lightning.browser.ui.tabs

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TabUnselected
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import com.lightning.browser.R
import com.lightning.browser.ui.BrowserStore
import com.lightning.browser.ui.components.GroupedColumn
import com.lightning.browser.ui.components.ShapedIcon
import com.lightning.browser.ui.theme.EyebrowTextStyle
import com.lightning.browser.ui.theme.ExpressiveShapes
import com.lightning.browser.ui.theme.GlassTier
import com.lightning.browser.ui.theme.LightningTheme
import com.lightning.browser.ui.theme.glassBorderBrush
import com.lightning.browser.ui.theme.glassFillColor
import com.lightning.browser.ui.theme.glassSheenBrush
import com.lightning.browser.ui.theme.lightningGlass
import com.lightning.browser.ui.theme.rememberLightningHaptics
import com.lightning.browser.ui.theme.tone

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TabSwitcherScreen(
    tabs: SnapshotStateList<BrowserTab>,
    thumbnails: Map<String, Bitmap> = emptyMap(),
    showPrivateOnly: Boolean? = null,
    onCloseTab: (Int) -> Unit = {},
    onCloseAll: () -> Unit = {},
    onPurge: () -> Unit = {},
    onNewTab: () -> Unit = {},
    onOpenTab: (Int) -> Unit = {},
) {
    val colors = LightningTheme.colors
    val haptics = rememberLightningHaptics()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val imeVisible = WindowInsets.isImeVisible
    var wasImeVisible by remember { mutableStateOf(false) }
    var searchFocused by remember { mutableStateOf(false) }
    var showCloseAllConfirm by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(imeVisible) {
        if (wasImeVisible && !imeVisible) {
            focusManager.clearFocus()
        }
        wasImeVisible = imeVisible
    }

    BackHandler(enabled = searchFocused || searchQuery.isNotEmpty()) {
        searchQuery = ""
        focusManager.clearFocus()
        keyboard?.hide()
    }

    if (showCloseAllConfirm) {
        CloseAllTabsConfirmDialog(
            onDismiss = { showCloseAllConfirm = false },
            onConfirm = {
                haptics.reject()
                showCloseAllConfirm = false
                onCloseAll()
            },
        )
    }

    val queryTrimmed = searchQuery.trim()
    val modeTabs = remember(tabs.toList(), showPrivateOnly) {
        tabs.mapIndexed { idx, tab -> idx to tab }
            .filter { (_, tab) ->
                when (showPrivateOnly) {
                    null -> true
                    true -> tab.private
                    false -> !tab.private
                }
            }
            .sortedByDescending { (_, tab) -> tab.lastActiveAt }
    }
    val filteredTabs = remember(modeTabs, queryTrimmed) {
        modeTabs.filter { (_, tab) ->
            queryTrimmed.isEmpty() ||
                tab.title.contains(queryTrimmed, ignoreCase = true) ||
                tab.domain.contains(queryTrimmed, ignoreCase = true) ||
                tab.url.contains(queryTrimmed, ignoreCase = true)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = stringResource(if (showPrivateOnly == true) R.string.private_tabs_title else R.string.tabs_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(10.dp))
                    Surface(
                        shape = CircleShape,
                        color = colors.primaryContainer,
                    ) {
                        Text(
                            text = modeTabs.size.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onPrimaryContainer,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = onPurge,
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteSweep,
                        contentDescription = stringResource(R.string.purge_title),
                        tint = colors.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                TextButton(
                    onClick = { showCloseAllConfirm = true },
                    enabled = modeTabs.isNotEmpty(),
                ) {
                    Text(
                        text = stringResource(R.string.tabs_close_all),
                        style = EyebrowTextStyle,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            TabsSearchBar(
                query = searchQuery,
                placeholder = stringResource(R.string.tabs_search_hint),
                onQueryChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 6.dp)
                    .onFocusChanged { searchFocused = it.isFocused },
            )

            Crossfade(
                targetState = filteredTabs.isEmpty(),
                animationSpec = tween(220),
                label = "tabsEmptyCrossfade",
                modifier = Modifier.fillMaxSize(),
            ) { isEmpty ->
                if (isEmpty) {
                    EmptyTabs(
                        message = stringResource(
                            when {
                                modeTabs.isNotEmpty() -> R.string.tabs_search_empty
                                showPrivateOnly == true -> R.string.private_tabs_empty
                                else -> R.string.tabs_empty
                            },
                        ),
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(
                            start = 20.dp, top = 8.dp, end = 20.dp, bottom = 96.dp,
                        ),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(filteredTabs, key = { (_, tab) -> tab.id }) { (originalIndex, tab) ->
                            TabCard(
                                tab = tab,
                                index = originalIndex,
                                thumbnail = thumbnails[tab.id],
                                onClose = { onCloseTab(originalIndex) },
                                onOpen = { onOpenTab(originalIndex) },
                                modifier = Modifier.animateItem(
                                    fadeInSpec = tween(220),
                                    fadeOutSpec = tween(180),
                                    placementSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                ),
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !searchFocused && !imeVisible && searchQuery.isEmpty(),
            enter = fadeIn(tween(150)) + scaleIn(tween(150), initialScale = 0.85f),
            exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.85f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 24.dp),
        ) {
            LargeFloatingActionButton(
                onClick = onNewTab,
                shape = ExpressiveShapes.Cookie9,
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = stringResource(R.string.bar_new_tab),
                    modifier = Modifier.size(36.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TabsSearchBar(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LightningTheme.colors
    val isDark = LightningTheme.isDark
    val frosted = LightningTheme.frostedGlass
    val searchShape = RoundedCornerShape(28.dp)
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val imeVisible = WindowInsets.isImeVisible
    var wasImeVisible by remember { mutableStateOf(false) }
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(imeVisible) {
        if (wasImeVisible && !imeVisible) {
            focusManager.clearFocus()
        }
        wasImeVisible = imeVisible
    }

    TextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        placeholder = {
            Text(
                text = placeholder,
                color = colors.onSurfaceVariant,
            )
        },
        leadingIcon = {
            Icon(Icons.Filled.Search, contentDescription = null, tint = colors.onSurfaceVariant)
        },
        trailingIcon = {
            if (query.isNotEmpty() || isFocused) {
                IconButton(onClick = {
                    onQueryChange("")
                    focusManager.clearFocus()
                    keyboard?.hide()
                }) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.browser_clear_query),
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        },
        textStyle = MaterialTheme.typography.bodyMedium.copy(
            color = colors.onSurface,
            fontWeight = FontWeight.Medium,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = {
            focusManager.clearFocus()
            keyboard?.hide()
        }),
        shape = searchShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = colors.primary,
        ),
        modifier = modifier
            .lightningGlass(
                shape = searchShape,
                colors = colors,
                isDark = isDark,
                enabled = frosted,
                fallbackColor = colors.surfaceContainerHigh,
                tier = GlassTier.CARD,
            )
            .onFocusChanged { isFocused = it.isFocused },
    )
}

@Composable
private fun EmptyTabs(message: String) {
    val colors = LightningTheme.colors
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun TabCard(
    tab: BrowserTab,
    index: Int,
    thumbnail: Bitmap? = null,
    onClose: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LightningTheme.colors
    // Private tabs get the violet secondary wash so they stand out from the
    // normal surface ones.
    val isDark = LightningTheme.isDark
    val frosted = LightningTheme.frostedGlass
    val cardColor = when {
        tab.private -> colors.secondaryContainer
        frosted -> glassFillColor(colors, isDark)
        else -> colors.surfaceContainerHigh
    }
    val onCardColor = if (tab.private) colors.onSecondaryContainer else colors.onSurface

    var appeared by remember(tab.id) { mutableStateOf(false) }
    var closing by remember(tab.id) { mutableStateOf(false) }
    LaunchedEffect(tab.id) { appeared = true }
    LaunchedEffect(closing) {
        if (closing) {
            delay(180L)
            onClose()
        }
    }
    val scale by animateFloatAsState(
        targetValue = when {
            closing -> 0.82f
            appeared -> 1f
            else -> 0.88f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tabCardScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (closing || !appeared) 0f else 1f,
        animationSpec = tween(180),
        label = "tabCardAlpha",
    )

    Surface(
        onClick = onOpen,
        shape = ExpressiveShapes.diagonal(index, big = 32, small = 10),
        color = cardColor,
        contentColor = onCardColor,
        border = if (frosted) BorderStroke(1.dp, glassBorderBrush(isDark, 0.8f)) else null,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
            this.alpha = alpha
        },
    ) {
        Column(
            modifier = if (frosted && !tab.private) {
                Modifier.background(glassSheenBrush(isDark))
            } else {
                Modifier
            },
        ) {
            // Thumbnail placeholder until real WebView captures land.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .background(
                        when {
                            frosted && tab.private -> colors.secondaryContainer.copy(alpha = 0.45f)
                            frosted -> glassFillColor(colors, isDark, tier = GlassTier.SUBTLE)
                            else -> colors.surfaceContainerHighest
                        },
                    ),
            ) {
                if (tab.url.isNotEmpty() && thumbnail != null) {
                    val imageBitmap = remember(thumbnail) { thumbnail.asImageBitmap() }
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.FlashOn,
                        contentDescription = null,
                        tint = if (tab.private) colors.primary else colors.onSurfaceVariant,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(32.dp),
                    )
                }
                Surface(
                    onClick = { closing = true },
                    color = if (frosted) {
                        glassFillColor(colors, isDark, tier = GlassTier.OVERLAY)
                    } else {
                        colors.surface.copy(alpha = 0.85f)
                    },
                    border = if (frosted) BorderStroke(0.75.dp, glassBorderBrush(isDark, 0.7f)) else null,
                    shape = ExpressiveShapes.Burst8,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(30.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.tabs_close_tab),
                            tint = colors.onSurface,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                ShapedIcon(
                    Icons.Filled.FlashOn,
                    ExpressiveShapes.Cookie9,
                    colors.primaryContainer,
                    colors.onPrimaryContainer,
                    size = 28.dp,
                    iconSize = 14.dp,
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = tab.title,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (tab.domain.isNotEmpty()) {
                        Text(
                            text = tab.domain,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CloseAllTabsConfirmDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = LightningTheme.colors
    val isDark = LightningTheme.isDark
    val frosted = LightningTheme.frostedGlass
    val errorColor = MaterialTheme.colorScheme.error
    val onErrorColor = MaterialTheme.colorScheme.onError
    val errorContainer = MaterialTheme.colorScheme.errorContainer
    val onErrorContainer = MaterialTheme.colorScheme.onErrorContainer

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = if (frosted) {
                glassFillColor(colors, isDark, tier = GlassTier.OVERLAY)
            } else {
                colors.surfaceContainerHigh
            },
            border = if (frosted) BorderStroke(1.dp, glassBorderBrush(isDark, 1f)) else null,
            tonalElevation = if (frosted) 0.dp else 6.dp,
            shadowElevation = if (frosted) 12.dp else 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .then(if (frosted) Modifier.background(glassSheenBrush(isDark)) else Modifier)
                    .padding(24.dp),
            ) {
                ShapedIcon(
                    icon = Icons.Filled.TabUnselected,
                    shape = ExpressiveShapes.Burst8,
                    container = errorContainer,
                    content = onErrorContainer,
                    size = 52.dp,
                    iconSize = 26.dp,
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.tabs_close_all_confirm_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onSurface,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.tabs_close_all_confirm_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = CircleShape,
                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.outline),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.tabs_close_all_cancel_action),
                            color = colors.onSurface,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Button(
                        onClick = onConfirm,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = errorColor,
                            contentColor = onErrorColor,
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.tabs_close_all_confirm_action),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}