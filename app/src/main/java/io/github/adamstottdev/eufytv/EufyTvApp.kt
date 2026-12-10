package io.github.adamstottdev.eufytv

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.PowerManager
import io.github.adamstottdev.eufytv.popup.PopupController
import io.github.adamstottdev.eufytv.settings.Settings
import io.github.adamstottdev.updater.AppUpdater
import io.github.adamstottdev.updater.BackgroundPrompt
import io.github.adamstottdev.updater.PromptGate
import io.github.adamstottdev.updater.UpdaterConfig

class EufyTvApp : Application() {
    override fun onCreate() {
        super.onCreate()
        if (!isMainProcess()) return // the Eufy connection's own process doesn't need it
        AppUpdater.init(
            this,
            UpdaterConfig(
                owner = "adam-stott-dev",
                repo = "eufy-tv-doorbell",
                assetPattern = Regex("""eufy-tv-doorbell-.*\.apk"""),
                backgroundPrompt = BackgroundPrompt.BANNER,
            ),
        )
        // Update messages never cover a doorbell pop-up, and respect quiet hours.
        AppUpdater.promptGate = PromptGate { canShowUpdates(this) }
    }

    private fun isMainProcess(): Boolean {
        val name = if (Build.VERSION.SDK_INT >= 28) getProcessName()
        else runCatching { java.io.File("/proc/self/cmdline").readText().trimEnd('\u0000') }.getOrNull()
        return name == null || name == packageName
    }

    private fun canShowUpdates(context: Context): Boolean =
        !PopupController.isActive &&
            !Settings(context).isQuietNow() &&
            (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive
}
