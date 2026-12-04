package de.foody.feature.heute.tagebuch

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.data.tagebuch.naehrwerte
import de.foody.core.designsystem.FoodyTheme
import de.foody.core.designsystem.komponenten.ganzzahlDeutsch
import de.foody.core.designsystem.komponenten.kcalText
import de.foody.core.designsystem.token.FoodyAbstaende
import de.foody.domain.EintragWerte
import de.foody.domain.Mahlzeit
import de.foody.domain.Naehrwerte
import de.foody.domain.Tagebuch

/** Mahlzeit eines Eintrags; alte Freitext-Mahlzeiten („Sonstiges“) zählen als Snack. */
internal fun TagebuchEintragEntity.eintragMahlzeit(): Mahlzeit = Mahlzeit.ausText(mahlzeit) ?: Mahlzeit.SNACK

internal fun TagebuchEintragEntity.werte(): Naehrwerte = naehrwerte()

/** „12 g Zucker“; nur teilweise bekannt „≥ 12 g Zucker“ (wie die kcal eines Eintrags). */
internal fun zuckerKurz(gramm: Int, vollstaendig: Boolean): String = (if (vollstaendig) "" else "≥ ") + "${ganzzahlDeutsch(gramm)} g Zucker"

/**
 * Zucker einer Mahlzeit oder eines Eintrags ([zuckerKurz]); `null`, wenn bei keinem Eintrag Zucker bekannt ist. Fehlt
 * er bei einem, ist die Summe eine Untergrenze (Regel 36).
 */
internal fun mahlzeitZucker(eintraege: List<TagebuchEintragEntity>): String? {
    if (eintraege.none { it.zucker != null }) return null
    val s = Tagebuch.bilanz(eintraege.map { EintragWerte(it.eintragMahlzeit(), it.werte()) }).tag
    return zuckerKurz(s.zucker, s.zuckerVollstaendig)
}

/** Höchstlänge eines Namens (wie der Server). */
internal const val MAX_NAME = 200
