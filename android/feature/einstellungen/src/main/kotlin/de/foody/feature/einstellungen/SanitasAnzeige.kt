package de.foody.feature.einstellungen

import de.foody.core.data.sanitas.SanitasLage
import de.foody.core.data.sanitas.SanitasStand
import de.foody.core.designsystem.komponenten.ganzzahlDeutsch
import de.foody.domain.Tagesziele
import java.time.LocalDate

/** Texte zum Schalter „Tagesziel aus Sanitas“ (Regel 61, ADR 0032). */
internal object SanitasTexte {
    const val SCHALTER = "Tagesziel aus Sanitas"
    const val INFO = "Je Woche das Ziel aus der Sport-App; nur für dieses Gerät"
    const val AM_FELD = "aus Sanitas"
    const val AENDERN = "Ändern kannst du es in Sanitas."
    const val FRAGT = "Foody fragt Sanitas nach dem Tagesziel."
    const val OHNE_ZIEL = "Sanitas hat für heute noch kein Tagesziel. Bis dahin gilt dein eigenes Ziel."
    const val NICHT_INSTALLIERT = "Sanitas ist auf diesem Gerät nicht installiert. Es gilt dein eigenes Ziel."
    const val FREMD = "Die App unter dem Namen von Sanitas trägt nicht dessen Schlüssel, Foody liest nichts daraus. Es gilt dein eigenes Ziel."
    const val VERALTET = "Sanitas gibt noch kein Tagesziel weiter, dafür braucht es eine neuere Version von Sanitas. Bis dahin gilt dein eigenes Ziel."
    const val NICHT_LESBAR = "Sanitas ließ sich gerade nicht lesen. Es gilt dein eigenes Ziel."
    const val ZULETZT_GELESEN = "Sanitas ließ sich gerade nicht lesen. Es gilt das zuletzt gelesene Ziel."
}

/**
 * Der Schalter „Tagesziel aus Sanitas“ in den Einstellungen: [kcal] ist das Ziel, das heute wirklich aus Sanitas kommt
 * (`null` = es gilt das eigene), [text] erklärt den Stand (`null` bei ausgeschaltetem Schalter).
 */
data class SanitasAnzeige(val an: Boolean = false, val kcal: Int? = null, val text: String? = null)

/** Die [SanitasAnzeige] am Tag [heute]; [eigenes] ist Foodys eigenes Ziel. */
internal fun sanitasAnzeige(stand: SanitasStand, eigenes: Int?, heute: LocalDate): SanitasAnzeige {
    if (!stand.an) return SanitasAnzeige()
    val kcal = Tagesziele(eigenes, stand.ziele).ausSanitas(heute)
    return SanitasAnzeige(an = true, kcal = kcal, text = if (kcal != null) mitZiel(stand.lage, eigenes) else ohneZiel(stand.lage))
}

private fun mitZiel(lage: SanitasLage?, eigenes: Int?): String {
    val stand = if (lage == null || lage == SanitasLage.GELESEN) SanitasTexte.AENDERN else SanitasTexte.ZULETZT_GELESEN
    return listOfNotNull(stand, eigenes?.let { "Dein eigenes Ziel (${ganzzahlDeutsch(it)} kcal) bleibt gespeichert." }).joinToString(" ")
}

private fun ohneZiel(lage: SanitasLage?): String = when (lage) {
    null -> SanitasTexte.FRAGT
    SanitasLage.GELESEN -> SanitasTexte.OHNE_ZIEL
    SanitasLage.NICHT_INSTALLIERT -> SanitasTexte.NICHT_INSTALLIERT
    SanitasLage.FREMD -> SanitasTexte.FREMD
    SanitasLage.VERALTET -> SanitasTexte.VERALTET
    SanitasLage.NICHT_LESBAR -> SanitasTexte.NICHT_LESBAR
}
