/*
 * Copyright (C) 2026 The LightningOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.lightning.browser.ui.browser

import android.net.Uri
import android.webkit.WebView
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

object YoutubeAdBlock {

    private val AD_PATH_PREFIXES = listOf(
        "/api/stats/ads",
        "/pagead/",
        "/ptracking",
        "/pcs/activeview",
    )

    private val AD_HOST_SUFFIXES = listOf(
        "doubleclick.net",
        "2mdn.net",
        "googlesyndication.com",
        "googleadservices.com",
    )

    private val YOUTUBE_ORIGINS = setOf(
        "https://youtube.com",
        "https://*.youtube.com",
    )

    fun isYoutubeHost(host: String): Boolean =
        host == "youtube.com" || host.endsWith(".youtube.com")

    fun isAdRequest(url: Uri): Boolean {
        val host = url.host ?: return false
        if (AD_HOST_SUFFIXES.any { host == it || host.endsWith(".$it") }) return true
        if (!isYoutubeHost(host)) return false
        val path = url.path ?: return false
        return AD_PATH_PREFIXES.any { path.startsWith(it) }
    }

    fun syncScript(
        webView: WebView,
        enabled: Boolean,
        current: ScriptHandler?,
    ): ScriptHandler? {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            return null
        }
        return if (enabled) {
            current ?: runCatching {
                WebViewCompat.addDocumentStartJavaScript(webView, SCRIPT, YOUTUBE_ORIGINS)
            }.getOrNull()
        } else {
            runCatching { current?.remove() }
            null
        }
    }

    const val SCRIPT = """(function(){
if(window.__lightningAds)return;
window.__lightningAds=true;
var KEYS=['adPlacements','playerAds','adSlots'];
function strip(o){
if(!o||typeof o!=='object')return o;
for(var i=0;i<KEYS.length;i++){if(KEYS[i] in o)delete o[KEYS[i]];}
if(o.playerResponse)strip(o.playerResponse);
if(o.response)strip(o.response);
return o;
}
var held;
try{Object.defineProperty(window,'ytInitialPlayerResponse',{configurable:true,get:function(){return held;},set:function(v){held=strip(v);}});}catch(e){}
var parse=JSON.parse;
JSON.parse=function(){return strip(parse.apply(this,arguments));};
var json=Response.prototype.json;
Response.prototype.json=function(){return json.apply(this,arguments).then(strip);};
var style=document.createElement('style');
style.textContent='ytd-ad-slot-renderer,ytd-promoted-sparkles-web-renderer,ytd-display-ad-renderer,ytd-banner-promo-renderer,ytd-statement-banner-renderer,ytd-in-feed-ad-layout-renderer,ytm-promoted-sparkles-web-renderer,ytm-promoted-video-renderer,ytm-ad-slot-renderer,ytm-companion-slot,ad-slot-renderer,#masthead-ad,.ytp-ad-overlay-container,.ytp-ad-image-overlay,.video-ads{display:none!important}';
(document.head||document.documentElement).appendChild(style);
var restore=null;
setInterval(function(){
var player=document.querySelector('.html5-video-player');
if(!player)return;
var video=player.querySelector('video');
if(player.classList.contains('ad-showing')){
if(video){
if(restore===null)restore=video.muted;
video.muted=true;
if(isFinite(video.duration)&&video.duration>0)video.currentTime=video.duration;
}
}else if(restore!==null){
if(video)video.muted=restore;
restore=null;
}
var skip=document.querySelector('.ytp-ad-skip-button,.ytp-ad-skip-button-modern,.ytp-skip-ad-button,.ytp-ad-skip-button-container button');
if(skip)skip.click();
},250);
})();"""
}
