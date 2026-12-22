package de.foody.core.testing

import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getAllSemanticsNodes

/**
 * Was TalkBack an diesem Knoten vorliest, in Lesereihenfolge: Beschreibung oder Text, Zustand und Fehler des Knotens,
 * danach dasselbe der Kinder ohne eigenen Halt. Gelesen aus dem echten [AccessibilityNodeInfo], nicht aus dem
 * Semantikbaum: Compose lässt auf dem Weg dorthin manches weg, etwa den Zustand (`stateDescription`) eines Textfelds.
 * Der Knoten muss sichtbar sein (`performScrollTo()`).
 */
fun SemanticsNode.ansage(): List<String> {
    val wurzel = root as ViewRootForTest
    // Der zusammengefasste Knoten kennt seine Kinder nicht mehr
    val knoten = wurzel.semanticsOwner.getAllSemanticsNodes(mergingEnabled = false).first { it.id == id }
    val info = requireNotNull(knoten.info(wurzel)) { "Knoten $id ist nicht sichtbar" }
    return info.texte() + knoten.children.flatMap { it.mitgelesen(wurzel) }
}

private fun SemanticsNode.mitgelesen(wurzel: ViewRootForTest): List<String> {
    val info = info(wurzel)
    if (info?.isScreenReaderFocusable == true) return emptyList()
    return info?.texte().orEmpty() + children.flatMap { it.mitgelesen(wurzel) }
}

private fun SemanticsNode.info(wurzel: ViewRootForTest): AccessibilityNodeInfo? =
    wurzel.view.accessibilityNodeProvider.createAccessibilityNodeInfo(id)

private fun AccessibilityNodeInfo.texte(): List<String> =
    listOfNotNull(contentDescription ?: text, stateDescription, error).map { it.toString() }.filter { it.isNotEmpty() }
