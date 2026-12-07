package de.foody.app.navigation

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Diagnose-Log in einer Datei: Zeilen anhängen, bei voller Datei auf die Vorgängerdatei wechseln. */
class ProtokollDateiTest {
    @get:Rule val ordner = TemporaryFolder()

    private fun lesen(name: String) = File(ordner.root, name).readText()

    @Test
    fun haengtZeilenAn() {
        val datei = ProtokollDatei(ordner.root, maxBytes = 1_000)
        datei.anhaengen("eins")
        datei.anhaengen("zwei")
        assertEquals("eins\nzwei\n", lesen(ProtokollDatei.NAME))
        assertFalse(File(ordner.root, ProtokollDatei.VORHER).exists())
    }

    @Test
    fun volleDateiWirdZurVorgaengerin() {
        val datei = ProtokollDatei(ordner.root, maxBytes = 12)
        datei.anhaengen("aaaa") // 5 Bytes
        datei.anhaengen("bbbb") // 10 Bytes
        datei.anhaengen("cccc") // wären 15: vorher wechseln
        assertEquals("aaaa\nbbbb\n", lesen(ProtokollDatei.VORHER))
        assertEquals("cccc\n", lesen(ProtokollDatei.NAME))
        datei.anhaengen("dddd")
        datei.anhaengen("eeee") // wieder voll: die alte Vorgängerin fällt weg
        assertEquals("cccc\ndddd\n", lesen(ProtokollDatei.VORHER))
        assertEquals("eeee\n", lesen(ProtokollDatei.NAME))
    }

    @Test
    fun legtFehlendenOrdnerAn() {
        val weg = File(ordner.root, "fehlt/tief")
        ProtokollDatei(weg, maxBytes = 100).anhaengen("x")
        assertEquals("x\n", File(weg, ProtokollDatei.NAME).readText())
    }
}
