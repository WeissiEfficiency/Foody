package de.foody.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Keine Dubletten (V9): gleicher Strichcode oder sehr ähnlicher Name. */
class DublettenTest {
    private data class Z(val name: String, val code: String? = null)

    private fun finden(name: String, code: String?, vararg z: Z) = Dubletten.finden(name, code, z.toList(), { Dubletten.Name(it.name) }, Z::code)

    @Test fun aehnlicheNamen() {
        assertEquals(Dubletten.Naehe.GLEICH, Dubletten.naehe("Skyr Natur", "skyr  natur"))
        assertEquals(Dubletten.Naehe.GLEICH, Dubletten.naehe("Natur Skyr", "Skyr, natur"), "Reihenfolge der Wörter egal")
        assertEquals(Dubletten.Naehe.ANFANG, Dubletten.naehe("Skyr Natur", "Skyr natur 0,2 %"))
        assertEquals(Dubletten.Naehe.TIPPFEHLER, Dubletten.naehe("Haferflocken", "Haferflocke"))
        assertEquals(Dubletten.Naehe.GLEICH, Dubletten.naehe("Müsli Kölln", "Musli Kolln"), "Umlautpunkte zählen nicht")
        assertNull(Dubletten.naehe("Milch", "Milchreis"))
        assertNull(Dubletten.naehe("Reis", "Reis mit Hähnchen"), "ein einzelnes Wort ist kein Anfang")
        assertNull(Dubletten.naehe("Butter Kerrygold", "Butter"))
        assertNull(Dubletten.naehe("Milch 1,5 %", "Milch 3,5 %"), "andere Zahl, kein Tippfehler")
        assertNull(Dubletten.naehe("Reis", "Eis"), "zu kurz für einen Tippfehler")
        assertNull(Dubletten.naehe("", "Eis"))
    }

    @Test fun strichcodeVorName() {
        val gleich = Z("Skyr natur")
        val code = Z("Irgendwas", "4001234567890")
        assertEquals(code, finden("Skyr natur", "4001234567890", gleich, code))
        assertEquals(gleich, finden("Skyr natur", "4009999999999", gleich, code))
    }

    @Test fun naechsterNameGewinnt() {
        val anfang = Z("Skyr natur 0,2 %")
        val gleich = Z("Natur Skyr")
        val tipp = Z("Skir Natur")
        assertEquals(gleich, finden("Skyr Natur", null, anfang, tipp, gleich))
        assertEquals(anfang, finden("Skyr Natur", null, tipp, anfang))
        assertNull(finden("Quark", null, anfang, gleich, tipp))
        assertNull(finden("", null, anfang, gleich, tipp), "ohne Namen und Strichcode nichts")
    }
}
