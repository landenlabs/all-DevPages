package com.landenlabs.all_devpages.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ValueChoiceTest {
    private val tree = listOf(
        InfoNode("User apps", children = listOf(
            InfoNode("Maps", "26.4", alt = mapOf("Apk size" to "331.0 MB", "Target SDK" to "API 36"),
                children = listOf(InfoNode("Package", "com.google.android.apps.maps"))),
            InfoNode("NoAlt", "1.0"),
        )),
    )

    @Test fun nullChoiceKeepsValues() = assertEquals(tree, tree.withValueChoice(null))

    @Test fun choiceSwapsValueAndKeepsChildren() {
        val maps = tree.withValueChoice("Apk size")[0].children[0]
        assertEquals("331.0 MB", maps.value)
        assertEquals("com.google.android.apps.maps", maps.children[0].value)
    }

    @Test fun missingAltFallsBackToValue() {
        assertEquals("1.0", tree.withValueChoice("Apk size")[0].children[1].value)
    }

    @Test fun actionsSurviveValueChoice() {
        val a = NodeAction("App info", ActionKind.APP_INFO, "com.example")
        val n = listOf(InfoNode("Example", "1.0", alt = mapOf("Apk size" to "2 MB"), actions = listOf(a)))
        assertEquals(listOf(a), n.withValueChoice("Apk size")[0].actions)
    }
}
