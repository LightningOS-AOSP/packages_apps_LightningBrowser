package com.lightning.browser.ui.browser

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.SurfaceView
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.session.MediaSession
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.lightning.browser.R

data class Media3Request(
    val url: String,
    val title: String,
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(UnstableApi::class)
@Composable
fun Media3PlayerOverlay(
    request: Media3Request,
    hdrEnabled: Boolean = true,
    inPictureInPicture: Boolean = false,
    onHdrToggle: (Boolean) -> Unit = {},
    onEnterPip: () -> Unit = {},
    onPlaybackStateChange: (isPlaying: Boolean, aspectWidth: Int, aspectHeight: Int) -> Unit = { _, _, _ -> },
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    val trackSelector = remember(hdrEnabled) {
        DefaultTrackSelector(context).apply {
            setParameters(
                buildUponParameters()
                    .setAllowVideoMixedMimeTypeAdaptiveness(true)
                    .setAllowVideoMixedDecoderSupportAdaptiveness(true)
                    .setAllowVideoNonSeamlessAdaptiveness(true)
                    .setAllowAudioMixedMimeTypeAdaptiveness(true),
            )
        }
    }

    val player = remember(request.url) {
        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true,
            )
            .build()
            .apply {
                setMediaItem(
                    MediaItem.Builder()
                        .setUri(request.url)
                        .setMediaMetadata(
                            MediaMetadata.Builder()
                                .setTitle(request.title.ifBlank { request.url })
                                .build(),
                        )
                        .build(),
                )
                prepare()
                playWhenReady = true
            }
    }

    val mediaSession = remember(player) {
        MediaSession.Builder(context, player).build()
    }

    DisposableEffect(player, mediaSession) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                val vs = player.videoSize
                onPlaybackStateChange(isPlaying, vs.width, vs.height)
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                onPlaybackStateChange(player.isPlaying, videoSize.width, videoSize.height)
            }
        }
        player.addListener(listener)
        onDispose {
            onPlaybackStateChange(false, 0, 0)
            player.removeListener(listener)
            mediaSession.release()
            player.release()
        }
    }

    LaunchedEffect(inPictureInPicture) {
        if (inPictureInPicture && !player.isPlaying && player.playbackState == Player.STATE_READY) {
            player.play()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    useController = !inPictureInPicture
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    this.player = player
                    (videoSurfaceView as? SurfaceView)?.setZOrderMediaOverlay(false)
                }
            },
            update = { view ->
                view.player = player
                view.useController = !inPictureInPicture
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (!inPictureInPicture) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.media3_close),
                            tint = Color.White,
                        )
                    }
                }
                Spacer(Modifier.size(12.dp))
                Text(
                    text = request.title.ifBlank { request.url },
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.size(8.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (hdrEnabled) Color.White.copy(alpha = 0.88f) else Color.Black.copy(alpha = 0.55f),
                    onClick = { onHdrToggle(!hdrEnabled) },
                ) {
                    Text(
                        text = stringResource(R.string.media_hdr),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (hdrEnabled) Color.Black else Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                Spacer(Modifier.size(8.dp))
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                ) {
                    IconButton(
                        onClick = onEnterPip,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PictureInPictureAlt,
                            contentDescription = stringResource(R.string.media_pip),
                            tint = Color.White,
                        )
                    }
                }
            }
        }
    }
}
