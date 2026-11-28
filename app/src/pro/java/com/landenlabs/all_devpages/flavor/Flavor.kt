package com.landenlabs.all_devpages.flavor

import com.landenlabs.all_devpages.model.RowSelection
import com.landenlabs.all_devpages.pro.UninstallRunner

/** Pro build: Packages page can select apps and uninstall them as a batch. */
object Flavor {
    const val PRO = true
    val packageSelection: RowSelection? = RowSelection(verb = "Uninstall", selectLabel = "Select apps to uninstall") { keys, onFinished ->
        UninstallRunner(keys, onFinished)
    }
}
