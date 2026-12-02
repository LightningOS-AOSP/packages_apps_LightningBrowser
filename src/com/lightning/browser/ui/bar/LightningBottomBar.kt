package com.lightning.browser.ui.bar

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.core.graphics.ColorUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightning.browser.R
import com.lightning.browser.translate.TabTranslationState
import com.lightning.browser.ui.components.MorphButton
import com.lightning.browser.ui.components.TonalIconButton
import com.lightning.browser.ui.theme.ExpressiveShapes
import com.lightning.browser.ui.theme.LightningTheme
import com.lightning.browser.ui.theme.glassBorderBrush
import com.lightning.browser.ui.theme.glassFillColor
import com.lightning.browser.ui.theme.glassSheenBrush

@Composable
fun LightningBottomBar(
    modifier: Modifier = Modifier,
    floating: Boolean = false,
    translucent: Boolean = floating,
    frostedGlassEnabled: Boolean = false,
    unified: Boolean = false,
    address: String = "",
    favicon: Bitmap? = null,
    readingMinutes: Int? = null,
    progress: Int = 100,
    onSearchClick: () -> Unit = {},
    onRefresh: () -> Unit = {},
    onSwipeDown: () -> Unit = {},
    onBack: () -> Unit = {},
    onForward: () -> Unit = {},
    onBookmark: () -> Unit = {},
    onMenu: () -> Unit = {},
    onNewTab: () -> Unit = {},
    onLightningLongClick: (() -> Unit)? = null,
    backEnabled: Boolean = false,
    forwardEnabled: Boolean = false,
    bookmarked: Boolean = false,
    translateState: TabTranslationState = TabTranslationState.Idle,
    onTranslateClick: () -> Unit = {},
) {
    val colors = LightningTheme.colors
    val cornerRadius by animateDpAsState(
        targetValue = if (unified) 28.dp else 36.dp,
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "pillRadius",
    )
    val actionRowHeight by animateDpAsState(
        targetValue = if (unified) 52.dp else 72.dp,
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "actionRowHeight",
    )
    val morphSize by animateDpAsState(
        targetValue = if (unified) 40.dp else 60.dp,
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "morphSize",
    )
    val actionButtonSize by animateDpAsState(
        targetValue = if (unified) 36.dp else 44.dp,
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "actionButtonSize",
    )
    val actionIconSize by animateDpAsState(
        targetValue = if (unified) 18.dp else 22.dp,
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "actionIconSize",
    )
    val rowHorizontalPadding by animateDpAsState(
        targetValue = if (unified) 12.dp else 8.dp,
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "rowHorizontalPadding",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .then(
                if (floating) {
                    Modifier.pointerInput(onSwipeDown) {
                        var dragX = 0f
                        var dragY = 0f
                        val thresholdPx = 24.dp.toPx()
                        detectDragGestures(
                            onDragStart = {
                                dragX = 0f
                                dragY = 0f
                            },
                            onDrag = { _, dragAmount ->
                                dragX += dragAmount.x
                                dragY += dragAmount.y
                                if (dragY > thresholdPx && kotlin.math.abs(dragY) > kotlin.math.abs(dragX)) {
                                    onSwipeDown()
                                    dragX = 0f
                                    dragY = 0f
                                }
                            },
                        )
                    }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        val isDark = LightningTheme.isDark
        val isWebAddress = address.startsWith("http://", ignoreCase = true) ||
            address.startsWith("https://", ignoreCase = true)
        val ambientTint = remember(frostedGlassEnabled, isWebAddress, favicon, colors.surfaceContainer) {
            if (frostedGlassEnabled && isWebAddress && favicon != null) {
                extractFaviconContainerColor(favicon, colors.surfaceContainer)
            } else {
                null
            }
        }
        val targetPillColor = when {
            frostedGlassEnabled -> glassFillColor(colors, isDark, accentHint = ambientTint, elevated = true)
            translucent -> colors.surfaceContainerHighest.copy(alpha = 0.88f)
            else -> colors.surfaceContainerHighest
        }
        val pillColor by animateColorAsState(
            targetValue = targetPillColor,
            animationSpec = tween(220),
            label = "bottomBarGlassFill",
        )
        val pillElevation = if (frostedGlassEnabled) 0.dp else if (translucent) 12.dp else 10.dp
        val pillBorder = if (frostedGlassEnabled) {
            androidx.compose.foundation.BorderStroke(1.dp, glassBorderBrush(isDark))
        } else {
            null
        }

        Surface(
            color = pillColor,
            shape = RoundedCornerShape(cornerRadius),
            border = pillBorder,
            shadowElevation = pillElevation,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (frostedGlassEnabled) {
                            Modifier.background(glassSheenBrush(isDark))
                        } else {
                            Modifier
                        },
                    ),
            ) {
                if (unified && progress < 100) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        color = colors.primary,
                        trackColor = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = 4.dp)
                            .height(2.dp),
                    )
                }
                AnimatedVisibility(
                    visible = unified,
                    enter = expandVertically(tween(240, easing = FastOutSlowInEasing)) + fadeIn(tween(200)),
                    exit = shrinkVertically(tween(240, easing = FastOutSlowInEasing)) + fadeOut(tween(150)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .clickable(onClick = onSearchClick)
                                .padding(horizontal = 12.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(36.dp),
                            ) {
                                val isWebAddress = address.startsWith("http://", ignoreCase = true) ||
                                    address.startsWith("https://", ignoreCase = true)
                                val activeFavicon = if (isWebAddress) favicon else null
                                val targetContainerColor = remember(activeFavicon, colors.primaryContainer, colors.surfaceContainer) {
                                    if (activeFavicon != null) {
                                        extractFaviconContainerColor(activeFavicon, colors.surfaceContainer)
                                    } else {
                                        colors.primaryContainer
                                    }
                                }
                                val animatedContainerColor by animateColorAsState(
                                    targetValue = targetContainerColor,
                                    animationSpec = tween(250, easing = FastOutSlowInEasing),
                                    label = "faviconBg",
                                )
                                Surface(
                                    color = animatedContainerColor,
                                    shape = ExpressiveShapes.Cookie9,
                                    modifier = Modifier.size(26.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        AnimatedContent(
                                            targetState = activeFavicon,
                                            transitionSpec = {
                                                (fadeIn(tween(220)) + scaleIn(initialScale = 0.82f, animationSpec = tween(220)))
                                                    .togetherWith(fadeOut(tween(150)) + scaleOut(targetScale = 0.82f, animationSpec = tween(150)))
                                            },
                                            label = "faviconContent",
                                        ) { bmp ->
                                            if (bmp != null) {
                                                val imageBitmap = remember(bmp) { bmp.asImageBitmap() }
                                                Image(
                                                    bitmap = imageBitmap,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(18.dp)
                                                        .clip(ExpressiveShapes.Cookie9),
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Filled.Search,
                                                    contentDescription = null,
                                                    tint = colors.onPrimaryContainer,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                    .drawWithContent {
                                        drawContent()
                                        drawRect(
                                            brush = Brush.horizontalGradient(
                                                0.84f to Color.Black,
                                                1f to Color.Transparent,
                                            ),
                                            blendMode = BlendMode.DstIn,
                                        )
                                    },
                            ) {
                                Text(
                                    text = address.ifEmpty { stringResource(R.string.home_search_placeholder) },
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = if (address.isNotEmpty()) colors.onSurface else colors.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Clip,
                                )
                            }
                            if (readingMinutes != null) {
                                Text(
                                    text = stringResource(R.string.browser_reading_time, readingMinutes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.primary,
                                    maxLines = 1,
                                )
                                Spacer(Modifier.width(4.dp))
                            }
                            // Translate indicator — compact icon left of the refresh button
                            val showTranslateIcon = translateState !is TabTranslationState.Idle &&
                                address.isNotEmpty()
                            AnimatedVisibility(visible = showTranslateIcon) {
                                val isLoading = translateState is TabTranslationState.Translating ||
                                    translateState is TabTranslationState.Downloading
                                val isTranslated = translateState is TabTranslationState.Translated
                                val iconTint by animateColorAsState(
                                    targetValue = when {
                                        isTranslated -> colors.primary
                                        isLoading -> colors.primary.copy(alpha = 0.7f)
                                        else -> colors.onSurfaceVariant
                                    },
                                    animationSpec = tween(200),
                                    label = "translateTint",
                                )
                                val pulse = rememberInfiniteTransition(label = "translatePulse")
                                val pulseAlpha by pulse.animateFloat(
                                    initialValue = 1f,
                                    targetValue = if (isLoading) 0.35f else 1f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(700, easing = LinearEasing),
                                        repeatMode = RepeatMode.Reverse,
                                    ),
                                    label = "pulseAlpha",
                                )
                                IconButton(
                                    onClick = onTranslateClick,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .alpha(if (isLoading) pulseAlpha else 1f),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Translate,
                                        contentDescription = "Translate",
                                        tint = iconTint,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            if (address.isNotEmpty()) {
                                TonalIconButton(
                                    icon = Icons.Filled.Refresh,
                                    contentDescription = stringResource(R.string.browser_refresh),
                                    onClick = onRefresh,
                                    size = 36.dp,
                                    iconSize = 18.dp,
                                    tint = colors.onSurfaceVariant,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .height(0.5.dp)
                                .background(colors.outline.copy(alpha = 0.2f)),
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(actionRowHeight)
                        .padding(horizontal = rowHorizontalPadding)
                        .padding(bottom = if (unified) 2.dp else 0.dp),
                ) {
                    TonalIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.bar_back),
                        onClick = onBack,
                        enabled = backEnabled,
                        size = actionButtonSize,
                        iconSize = actionIconSize,
                    )
                    TonalIconButton(
                        icon = if (bookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                        contentDescription = stringResource(R.string.bar_bookmark),
                        onClick = onBookmark,
                        tint = if (bookmarked) colors.primary else colors.onSurface,
                        size = actionButtonSize,
                        iconSize = actionIconSize,
                    )
                    MorphButton(
                        onClick = onNewTab,
                        contentDescription = stringResource(R.string.bar_new_tab),
                        size = morphSize,
                        onLongClick = onLightningLongClick,
                    )
                    TonalIconButton(
                        icon = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.bar_menu),
                        onClick = onMenu,
                        size = actionButtonSize,
                        iconSize = actionIconSize,
                    )
                    TonalIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = stringResource(R.string.bar_forward),
                        onClick = onForward,
                        enabled = forwardEnabled,
                        size = actionButtonSize,
                        iconSize = actionIconSize,
                    )
                }
            }
        }
    }
}

private fun extractFaviconContainerColor(bitmap: Bitmap, fallback: Color): Color {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return fallback
    val stepX = (w / 12).coerceAtLeast(1)
    val stepY = (h / 12).coerceAtLeast(1)
    var rSum = 0L
    var gSum = 0L
    var bSum = 0L
    var count = 0L
    var lumSum = 0.0
    var transparentCount = 0L
    var totalSamples = 0L

    var y = 0
    while (y < h) {
        var x = 0
        while (x < w) {
            totalSamples++
            val px = bitmap.getPixel(x, y)
            val alpha = (px ushr 24) and 0xFF
            if (alpha < 128) {
                transparentCount++
            } else {
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                val lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
                lumSum += lum
                rSum += r
                gSum += g
                bSum += b
                count++
            }
            x += stepX
        }
        y += stepY
    }
    if (count == 0L) return fallback
    val avgR = (rSum / count).toInt()
    val avgG = (gSum / count).toInt()
    val avgB = (bSum / count).toInt()
    val avgLum = lumSum / count
    val hasTransparentBg = transparentCount * 4 > totalSamples
    val avgColor = android.graphics.Color.rgb(avgR, avgG, avgB)

    return if (hasTransparentBg && avgLum < 0.28) {
        Color.White.copy(alpha = 0.92f)
    } else if (hasTransparentBg && avgLum > 0.78) {
        Color(0xFF1F1F1F).copy(alpha = 0.88f)
    } else {
        Color(ColorUtils.blendARGB(fallback.toArgb(), avgColor, 0.24f))
    }
}
