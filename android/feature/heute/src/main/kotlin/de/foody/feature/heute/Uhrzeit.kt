package de.foody.feature.heute

import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.domain.eintragsUhrzeit
import java.time.LocalTime
import java.time.ZoneId

/** „12:40“, „7:05“ – die Uhrzeit an Einträgen in Heute und im Tagebuch. */
internal fun uhrzeitText(t: LocalTime): String = "%d:%02d".format(t.hour, t.minute)

/** Uhrzeit des Eintragens, nur wenn am Tag des Eintrags angelegt (Regel in `:domain`, [eintragsUhrzeit]). */
internal fun TagebuchEintragEntity.uhrzeit(zone: ZoneId = ZoneId.systemDefault()): LocalTime? = eintragsUhrzeit(datum, createdAt, zone)

/** Gegessene Mahlzeit in den Szenen: „12:40 · Linsensuppe, Apfel“ (Uhrzeit des ersten Eintrags), ohne Uhrzeit nur die Namen. */
internal fun MahlzeitAbschnitt.gegessenText(): String =
    listOfNotNull(uhrzeit?.let(::uhrzeitText), eintraege.joinToString(", ") { it.name }).joinToString(" · ")

/** Für TalkBack: „Linsensuppe, um 12:40“ – die Uhrzeit nach den Namen, damit die Mahlzeit vorne bleibt. */
internal fun MahlzeitAbschnitt.gegessenSprache(): String =
    eintraege.joinToString(", ") { it.name } + uhrzeit?.let { ", um ${uhrzeitText(it)}" }.orEmpty()
