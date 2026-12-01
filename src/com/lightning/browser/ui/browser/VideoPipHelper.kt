package com.lightning.browser.ui.browser

import android.webkit.JavascriptInterface
import android.webkit.WebView

class VideoBridge(
    private val onState: (playing: Boolean, width: Int, height: Int) -> Unit,
) {
    @JavascriptInterface
    fun onVideoState(playing: Boolean, width: Int, height: Int) {
        onState(playing, width, height)
    }
}

data class VideoViewportRect(
    val leftFrac: Float,
    val topFrac: Float,
    val widthFrac: Float,
    val heightFrac: Float,
)

object VideoPipHelper {

    const val JS_VIDEO_OBSERVER = """
        (function() {
            if (window.__lbVideoObserved) return;
            window.__lbVideoObserved = true;
            var lastPlaying = null;
            var lastW = 0;
            var lastH = 0;
            function isEligible(v) {
                if (v.paused || v.ended || v.readyState < 2) return false;
                if (v.muted || v.volume === 0) return false;
                var host = (window.location && window.location.hostname) || '';
                var path = (window.location && window.location.pathname) || '';
                if (/(^|\.)youtube\.com$/.test(host) || /(^|\.)youtu\.be$/.test(host)) {
                    if (path.indexOf('/watch') !== 0 &&
                        path.indexOf('/shorts/') !== 0 &&
                        path.indexOf('/live/') !== 0 &&
                        path.indexOf('/embed/') !== 0) {
                        return false;
                    }
                }
                return true;
            }
            function report() {
                if (!window.LightningVideoBridge) return;
                var videos = document.querySelectorAll('video');
                var active = null;
                for (var i = 0; i < videos.length; i++) {
                    if (isEligible(videos[i])) {
                        active = videos[i];
                        break;
                    }
                }
                var playing = active !== null;
                var w = active ? (active.videoWidth || 16) : 0;
                var h = active ? (active.videoHeight || 9) : 0;
                if (playing !== lastPlaying || w !== lastW || h !== lastH) {
                    lastPlaying = playing;
                    lastW = w;
                    lastH = h;
                    window.LightningVideoBridge.onVideoState(playing, w, h);
                }
            }
            ['play', 'playing', 'pause', 'ended', 'emptied', 'loadedmetadata', 'resize', 'volumechange'].forEach(function(evt) {
                document.addEventListener(evt, report, true);
            });
            setInterval(report, 1000);
            report();
        })();
    """

    private const val JS_GET_VIDEO_RECT = """
        (function() {
            var videos = document.querySelectorAll('video');
            var target = null;
            for (var i = 0; i < videos.length; i++) {
                if (!videos[i].paused && !videos[i].ended && videos[i].readyState >= 2) {
                    target = videos[i];
                    break;
                }
            }
            if (!target && videos.length > 0) target = videos[0];
            if (!target) return '';
            var r = target.getBoundingClientRect();
            var iw = window.innerWidth || 0;
            var ih = window.innerHeight || 0;
            if (iw <= 0 || ih <= 0 || r.width <= 0 || r.height <= 0) return '';
            return (r.left / iw) + ',' + (r.top / ih) + ',' + (r.width / iw) + ',' + (r.height / ih);
        })();
    """

    const val JS_PLAY_VIDEO = """
        (function() {
            var videos = document.querySelectorAll('video');
            var target = null;
            for (var i = 0; i < videos.length; i++) {
                if (!videos[i].ended && videos[i].readyState >= 1) {
                    target = videos[i];
                    break;
                }
            }
            if (!target && videos.length > 0) target = videos[0];
            if (target && target.paused) {
                try {
                    var p = target.play();
                    if (p && p.catch) p.catch(function(){});
                } catch (e) {}
            }
        })();
    """

    const val JS_TOGGLE_PLAY_PAUSE = """
        (function() {
            var videos = document.querySelectorAll('video');
            var target = null;
            for (var i = 0; i < videos.length; i++) {
                if (!videos[i].paused && !videos[i].ended && videos[i].readyState >= 2) {
                    target = videos[i];
                    break;
                }
            }
            if (!target && videos.length > 0) target = videos[0];
            if (!target) return;
            try {
                if (target.paused) {
                    var p = target.play();
                    if (p && p.catch) p.catch(function(){});
                    if (window.LightningVideoBridge) {
                        window.LightningVideoBridge.onVideoState(true, target.videoWidth || 16, target.videoHeight || 9);
                    }
                } else {
                    target.pause();
                    if (window.LightningVideoBridge) {
                        window.LightningVideoBridge.onVideoState(false, target.videoWidth || 16, target.videoHeight || 9);
                    }
                }
            } catch (e) {}
        })();
    """

    fun captureVideoRect(webView: WebView?, onResult: (VideoViewportRect?) -> Unit) {
        if (webView == null) {
            onResult(null)
            return
        }
        webView.evaluateJavascript(JS_GET_VIDEO_RECT) { raw ->
            val cleaned = raw?.trim()?.removeSurrounding("\"")?.trim().orEmpty()
            val parts = cleaned.split(',')
            if (parts.size == 4) {
                val l = parts[0].toFloatOrNull()
                val t = parts[1].toFloatOrNull()
                val w = parts[2].toFloatOrNull()
                val h = parts[3].toFloatOrNull()
                if (l != null && t != null && w != null && h != null && w > 0f && h > 0f) {
                    onResult(VideoViewportRect(l, t, w, h))
                    return@evaluateJavascript
                }
            }
            onResult(null)
        }
    }

    fun play(webView: WebView?) {
        webView?.evaluateJavascript(JS_PLAY_VIDEO, null)
    }

    fun togglePlayPause(webView: WebView?) {
        webView?.evaluateJavascript(JS_TOGGLE_PLAY_PAUSE, null)
    }
}
