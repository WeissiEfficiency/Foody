package de.foody.core.data.vorlagen

import androidx.room.withTransaction
import de.foody.api.protocol.PayloadValidator
import de.foody.api.protocol.ZahlGrenzen
import de.foody.core.data.alsIngredient
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.MahlzeitVorlageEntity
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.data.db.VorlagePosition
import de.foody.core.data.db.alsText
import de.foody.core.data.neueId
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.data.tagebuch.lueckenAus
import de.foody.core.data.tagebuch.lueckenText
import de.foody.core.data.tagebuch.mit
import de.foody.core.data.zutaten.NAME_MAX
import de.foody.core.data.zutaten.nameBereinigt
import de.foody.domain.Mahlzeit
import de.foody.domain.MeasureUnit
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.Naehrwerte
import de.foody.domain.Nutrient
import de.foody.domain.Tagebuch
import de.foody.domain.TagebuchArt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.math.BigDecimal
import java.text.Collator
import java.time.LocalDate
import java.util.Locale

/**
 * Ergebnis von [VorlagenRepository.eintragen]: die neuen Tagebuch-IDs in Vorlagenreihenfolge und die übersprungenen
 * Positionen. [mahlzeitBelegt]: Nichts eingetragen, weil die Mahlzeit schon Einträge hatte (`nurInLeere`).
 */
data class VorlageEingetragen(val ids: List<String>, val uebersprungen: Int, val mahlzeitBelegt: Boolean = false)

/** Ergebnis von [VorlagenRepository.ausMahlzeit]: ID und tatsächlich gespeicherter (bereinigter) Name der Vorlage. */
data class VorlageGespeichert(val id: String, val name: String)

/**
 * Mahlzeit-Vorlagen (Regel 52, ADR 0027): aus einer Mahlzeit anlegen, umbenennen, löschen und mit einem Tipp ins
 * Tagebuch eintragen. Zutaten und Rezepte speichern keine Werte, sie werden beim Eintragen aus dem heutigen Katalog
 * gerechnet – über dieselben Funktionen wie beim einzelnen Eintragen ([TagebuchRepository.ausZutat] und
 * [TagebuchRepository.ausRezept], ADR 0007). Freie Einträge haben keinen Katalogbezug und tragen ihre Werte selbst.
 */
class VorlagenRepository(private val db: FoodyDatenbank, private val uhr: () -> Long) {
    private val dao = db.mahlzeitVorlageDao()
    private val sortierung = Collator.getInstance(Locale.GERMAN).apply { strength = Collator.SECONDARY }

    /** Alle Vorlagen, nach Mahlzeit (Reihenfolge des Tages) und Name sortiert, laufend aktuell. */
    fun alle(): Flow<List<MahlzeitVorlageEntity>> = dao.beobachten().map { l ->
        l.sortedWith(
            compareBy<MahlzeitVorlageEntity> { Mahlzeit.reihenfolge(it.mahlzeit) }.thenBy(sortierung) { it.name }.thenBy { it.id },
        )
    }

    /**
     * Legt aus den Einträgen der [mahlzeit] am [datum] eine Vorlage namens [name] an, in Eintragsreihenfolge, und liefert
     * ihre ID und den gespeicherten Namen. `null` (nichts geschrieben) ohne Einträge oder ohne Namen; der Name wird
     * bereinigt und auf [NAME_MAX] Zeichen gekürzt. Mehr als [PayloadValidator.MAX_VORLAGE_POSITIONEN] Einträge nimmt
     * sie nicht auf.
     *
     * Ein Zutat- oder Rezept-Eintrag, der sich aus dem heutigen Katalog nicht wieder rechnen ließe (Zutat oder Rezept
     * fehlt, Menge oder Einheit fehlen, die Zutat kann die Menge nicht rechnen, obwohl sie Werte hat), wird als freie
     * Position mit seinen festgehaltenen Werten gespeichert – sonst ginge er beim Eintragen verloren.
     */
    suspend fun ausMahlzeit(datum: LocalDate, mahlzeit: Mahlzeit, name: String): VorlageGespeichert? = db.withTransaction {
        val n = nameBereinigt(name).take(NAME_MAX)
        if (n.isEmpty()) return@withTransaction null
        val eintraege = db.tagebuchDao().amTagEinmal(datum).filter { it.mahlzeitOderSnack() == mahlzeit }
        if (eintraege.isEmpty()) return@withTransaction null
        val jetzt = uhr()
        val vorlage = MahlzeitVorlageEntity(
            id = neueId(), name = n, mahlzeit = mahlzeit.name,
            positionen = eintraege.take(PayloadValidator.MAX_VORLAGE_POSITIONEN).map { position(it) },
            createdAt = jetzt, updatedAt = jetzt,
        )
        dao.upsert(vorlage)
        VorlageGespeichert(vorlage.id, vorlage.name)
    }

    /** Benennt die Vorlage um; `false` (nichts geändert) ohne Namen oder ohne Vorlage. Name wie bei [ausMahlzeit]. */
    suspend fun umbenennen(id: String, name: String): Boolean = db.withTransaction {
        val n = nameBereinigt(name).take(NAME_MAX)
        val alt = dao.nachId(id)
        if (n.isEmpty() || alt == null) return@withTransaction false
        if (alt.name != n) dao.upsert(alt.copy(name = n, updatedAt = uhr()))
        true
    }

    /** Löscht die Vorlage und liefert sie (für die Meldung mit ihrem Namen); `null` ohne Vorlage. */
    suspend fun loeschen(id: String): MahlzeitVorlageEntity? = db.withTransaction {
        dao.nachId(id)?.also { dao.loeschen(id) }
    }

    /**
     * Trägt alle Positionen der Vorlage [vorlageId] als [mahlzeit] am [datum] ein, in einer Transaktion und in ihrer
     * Reihenfolge (`createdAt` je Eintrag eine Millisekunde später). Übersprungen und gezählt wird eine Position, deren
     * Zutat oder Rezept es nicht mehr gibt, deren Zutat die Menge nicht mehr rechnen kann (etwa Stück ohne
     * Stückgewicht) oder deren Daten unbrauchbar sind. `null` ohne Vorlage.
     *
     * [nurInLeere] (der Tipp an der Mahlzeitkarte): nur, solange die Mahlzeit an [datum] leer ist – wie bei
     * „Wie gestern“ ([TagebuchRepository.wieAm]) trägt ein schneller zweiter Tipp so nichts doppelt ein. Sonst kommt
     * nichts dazu ([VorlageEingetragen.mahlzeitBelegt]). „Rückgängig“ läuft über [TagebuchRepository.entfernen].
     */
    suspend fun eintragen(vorlageId: String, datum: LocalDate, mahlzeit: Mahlzeit, nurInLeere: Boolean = false): VorlageEingetragen? =
        db.withTransaction {
            val vorlage = dao.nachId(vorlageId) ?: return@withTransaction null
            if (nurInLeere && db.tagebuchDao().amTagEinmal(datum).any { it.mahlzeitOderSnack() == mahlzeit }) {
                return@withTransaction VorlageEingetragen(emptyList(), 0, mahlzeitBelegt = true)
            }
            var zeit = uhr()
            // Eigene Uhr: Jeder Eintrag bekommt einen eigenen Zeitpunkt, so bleibt die Reihenfolge der Vorlage
            val tagebuch = TagebuchRepository(db) { zeit }
            val ids = mutableListOf<String>()
            for (p in vorlage.positionen) {
                val id = when (TagebuchArt.entries.firstOrNull { it.name == p.art }) {
                    TagebuchArt.ZUTAT -> zutatEintragen(tagebuch, p, datum, mahlzeit)
                    TagebuchArt.REZEPT -> rezeptEintragen(tagebuch, p, datum, mahlzeit)
                    TagebuchArt.FREI -> freiEintragen(p, datum, mahlzeit, zeit)
                    null -> null
                } ?: continue
                ids += id
                zeit++
            }
            VorlageEingetragen(ids, vorlage.positionen.size - ids.size)
        }

    /**
     * Zutat wie beim einzelnen Eintragen. Kann sie die Menge nicht rechnen, obwohl sie Werte hat, wird die Position
     * übersprungen; eine Zutat ganz ohne Werte kommt wie dort als unvollständiger Eintrag ohne Werte.
     */
    private suspend fun zutatEintragen(tagebuch: TagebuchRepository, p: VorlagePosition, datum: LocalDate, mahlzeit: Mahlzeit): String? {
        val zutat = p.zutatId?.let { db.zutatDao().nachId(it) } ?: return null
        val menge = p.menge?.let(ZahlGrenzen::lesen)?.takeIf { it.signum() > 0 } ?: return null
        val einheit = p.einheit?.let { e -> MeasureUnit.entries.firstOrNull { it.name == e } } ?: return null
        if (zutat.energyKj != null && Tagebuch.naehrwerteZutat(zutat.alsIngredient(), menge, einheit) == null) return null
        return tagebuch.ausZutat(datum, mahlzeit, zutat.id, menge, einheit)
    }

    /** Rezept wie beim einzelnen Eintragen; ohne Portionen eine. */
    private suspend fun rezeptEintragen(tagebuch: TagebuchRepository, p: VorlagePosition, datum: LocalDate, mahlzeit: Mahlzeit): String? {
        val rezeptId = p.rezeptId ?: return null
        val portionen = if (p.portionen == null) BigDecimal.ONE else ZahlGrenzen.lesen(p.portionen)?.takeIf { it.signum() > 0 } ?: return null
        return tagebuch.ausRezept(datum, mahlzeit, rezeptId, portionen)
    }

    /**
     * Freier Eintrag mit den gespeicherten Werten, Lücken, Herkunft und Schätzung, so wie der Eintrag, aus dem die
     * Position entstand; unbekannte Schlüssel und ungültige Zahlen fallen weg.
     */
    private suspend fun freiEintragen(p: VorlagePosition, datum: LocalDate, mahlzeit: Mahlzeit, zeit: Long): String? {
        val name = p.name.trim().ifEmpty { return null }
        val werte = p.werte.orEmpty().mapNotNull { (k, v) -> Nutrient.ausSchluessel(k)?.let { n -> ZahlGrenzen.lesen(v)?.let { n to it } } }.toMap()
        val energie = werte[Nutrient.ENERGY_KJ]
        val zucker = werte[Nutrient.SUGAR_G]
        val w = Naehrwerte(
            energie, werte[Nutrient.PROTEIN_G], werte[Nutrient.CARBS_G], werte[Nutrient.FAT_G], vollstaendig = energie != null && p.vollstaendig,
            zucker = zucker, zuckerVollstaendig = zucker != null && p.zuckerVollstaendig, weitere = werte - HAUPTWERTE,
            luecken = lueckenAus(p.luecken),
        )
        val menge = p.menge?.let(ZahlGrenzen::lesen)?.takeIf { it.signum() > 0 }
        val einheit = p.einheit?.let { e -> MeasureUnit.entries.firstOrNull { it.name == e } } ?: MeasureUnit.GRAM
        val e = TagebuchEintragEntity(
            id = neueId(), datum = datum, mahlzeit = mahlzeit.name, art = TagebuchArt.FREI, name = name,
            menge = menge, einheit = if (menge != null) einheit else null, createdAt = zeit, updatedAt = zeit,
            herkunft = p.herkunft?.let { h -> NaehrwertHerkunft.entries.firstOrNull { it.name == h } },
            herkunftCode = p.herkunftCode, geschaetzt = p.geschaetzt,
        ).mit(w)
        db.tagebuchDao().upsert(e)
        return e.id
    }

    /**
     * Position aus einem Tagebuch-Eintrag: Zutat mit Menge und Einheit, Rezept mit Portionen, solange sie sich aus dem
     * Katalog wieder rechnen lassen (wie beim Eintragen); sonst und bei freien Einträgen frei ([freiePosition]).
     */
    private suspend fun position(e: TagebuchEintragEntity): VorlagePosition = when (e.art) {
        TagebuchArt.ZUTAT -> {
            val zutat = e.zutatId?.let { db.zutatDao().nachId(it) }
            val rechenbar = zutat != null && e.menge != null && e.einheit != null &&
                (zutat.energyKj == null || Tagebuch.naehrwerteZutat(zutat.alsIngredient(), e.menge, e.einheit) != null)
            if (rechenbar) {
                VorlagePosition(art = e.art.name, name = e.name, zutatId = e.zutatId, menge = e.menge.toPlainString(), einheit = e.einheit.name)
            } else {
                e.freiePosition()
            }
        }
        TagebuchArt.REZEPT -> if (e.rezeptId != null && db.rezeptDao().nachId(e.rezeptId) != null) {
            VorlagePosition(art = e.art.name, name = e.name, rezeptId = e.rezeptId, portionen = e.portionen?.toPlainString())
        } else {
            e.freiePosition()
        }
        TagebuchArt.FREI -> e.freiePosition()
    }

    private companion object {
        /** Die Werte, die im Eintrag eigene Felder haben; alle übrigen gehen als „weitere“ hinein. */
        val HAUPTWERTE = setOf(Nutrient.ENERGY_KJ, Nutrient.PROTEIN_G, Nutrient.CARBS_G, Nutrient.FAT_G, Nutrient.SUGAR_G)
    }
}

/** Mahlzeit wie in der Anzeige: unbekannter Text (neuere App) gilt als Snack. */
private fun TagebuchEintragEntity.mahlzeitOderSnack() = Mahlzeit.ausText(mahlzeit) ?: Mahlzeit.SNACK

/**
 * Freie Position mit den festgehaltenen Angaben des Eintrags: Name, Werte (Energie, Makros, Zucker, Ballaststoffe, Salz
 * und übrige), Lücken, Vollständigkeit, Menge, Einheit, Herkunft samt Code und Schätzung. Katalog- und Plan-Bezug
 * fallen weg.
 */
private fun TagebuchEintragEntity.freiePosition(): VorlagePosition {
    val eigeneFelder = mapOf(
        Nutrient.ENERGY_KJ to energieKj, Nutrient.PROTEIN_G to eiweiss, Nutrient.CARBS_G to kohlenhydrate, Nutrient.FAT_G to fett,
        Nutrient.SUGAR_G to zucker, Nutrient.FIBER_G to ballaststoffe, Nutrient.SALT_G to salz,
    )
    return VorlagePosition(
        art = TagebuchArt.FREI.name, name = name, menge = menge?.toPlainString(), einheit = einheit?.name,
        werte = (eigeneFelder + zusatz.werte()).alsText().orEmpty(), herkunft = herkunft?.name, herkunftCode = herkunftCode,
        geschaetzt = geschaetzt, luecken = lueckenText(lueckenAus(unvollstaendig)), vollstaendig = vollstaendig,
        zuckerVollstaendig = zucker != null && zuckerVollstaendig,
    )
}
