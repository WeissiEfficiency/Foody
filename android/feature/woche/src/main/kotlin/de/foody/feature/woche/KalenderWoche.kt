package de.foody.feature.woche

import de.foody.domain.Mahlzeit
import java.time.LocalDate
import java.time.temporal.WeekFields

/** „KW 44 · 26.10.–1.11.“ – Kalenderwoche nach ISO 8601. */
fun wochenTitel(montag: LocalDate): String {
    val sonntag = montag.plusDays(6)
    val kw = montag.get(WeekFields.ISO.weekOfWeekBasedYear())
    return "KW $kw · ${montag.dayOfMonth}.${montag.monthValue}.–${sonntag.dayOfMonth}.${sonntag.monthValue}."
}
