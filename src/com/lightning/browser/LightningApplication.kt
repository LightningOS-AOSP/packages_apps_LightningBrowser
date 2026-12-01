package com.lightning.browser

import android.app.Application
import android.content.ComponentCallbacks2
import com.lightning.browser.translate.BergamotEngine

class LightningApplication : Application() {
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN
        ) {
            BergamotEngine.releaseIfIdleOrLowMemory()
        }
    }
}
