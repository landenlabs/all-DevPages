package com.landenlabs.all_devpages.flavor

import com.landenlabs.all_devpages.model.RowSelection

/** Free build: no batch actions. The pro flavor has its own Flavor with the same API. */
object Flavor {
    const val PRO = false
    val packageSelections: List<RowSelection> = emptyList()
}
