package com.landenlabs.all_devpages.flavor

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.StopCircle
import com.landenlabs.all_devpages.model.RowSelection
import com.landenlabs.all_devpages.pro.BatchOp
import com.landenlabs.all_devpages.pro.BatchRunner

/** Pro build: Packages page can select apps and uninstall or force stop them as a batch. */
object Flavor {
    const val PRO = true
    val packageSelections: List<RowSelection> = listOf(
        RowSelection(verb = "Uninstall", selectLabel = "Select apps to uninstall", icon = Icons.Rounded.DeleteSweep) { keys, onFinished ->
            BatchRunner(BatchOp.UNINSTALL, keys, onFinished)
        },
        RowSelection(verb = "Force stop", selectLabel = "Select apps to force stop", icon = Icons.Rounded.StopCircle) { keys, onFinished ->
            BatchRunner(BatchOp.FORCE_STOP, keys, onFinished)
        },
    )
}
