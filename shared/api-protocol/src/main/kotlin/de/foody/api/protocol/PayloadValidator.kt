package de.foody.api.protocol

import kotlinx.serialization.SerializationException
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** Serverseitige Prüfung von Datensätzen nach den Protokoll-Grenzen (Länge, Zahlen, Einheiten, Datum, sichere ID-Token). */
object PayloadValidator {
    private const val MAX_NAME = 200
    private const val MAX_TEXT = 10_000
    private const val MAX_TAGS = 1_000
    private val ID_REGEX = Regex("^[A-Za-z0-9_-]{1,64}$")
    private val UNITS = setOf(
        "MILLIGRAM", "GRAM", "KILOGRAM", "MILLILITER", "CENTILITER", "LITER", "TEASPOON", "TABLESPOON", "PIECE", "PACKAGE", "CAN",
    )
    private val BASES = setOf("PER_100_G", "PER_100_ML")
    private val BARCODE = Regex("^[0-9]{1,14}$")
    private val MAHLZEITEN = setOf("FRUEHSTUECK", "MITTAGESSEN", "ABENDESSEN", "SNACK")
    private val TAGEBUCH_ARTEN = setOf("REZEPT", "ZUTAT", "FREI")
    private val ZUTAT_ARTEN = setOf("ZUTAT", "PRODUKT")
    private val GESCHLECHTER = setOf("MANN", "FRAU")
    private val ALTERSGRUPPEN = setOf("AB_19", "AB_25", "AB_51", "AB_65")
    private val HERKUNFT = setOf(
        "EIGENE_ANGABE", "STARTDATEN", "BLS", "OPEN_FOOD_FACTS", "NAEHRWERTTABELLE", "KI_SCHAETZUNG", "REZEPT",
    )

    /**
     * Nährstoff-Schlüssel (`Nutrient.schluessel`). Unbekannte von einer neueren App werden angenommen, aber begrenzt;
     * eine ältere App speichert sie nicht und sendet sie nach einer Änderung nicht mit. Neue Nährstoffe brauchen daher
     * eine neue Protokollversion.
     */
    private val SCHLUESSEL = Regex("^[A-Za-z0-9]{1,40}$")
    private const val MAX_NAEHRWERTE = 60

    /** Höchstzahl der Positionen einer Mahlzeit-Vorlage. */
    const val MAX_VORLAGE_POSITIONEN = 50

    /** Interner Abbruch bei der ersten Verletzung; ohne Stacktrace, da reiner Kontrollfluss. */
    private class Invalid : Exception(null, null, false, false)

    private fun fail(): Nothing = throw Invalid()
    private fun ensure(ok: Boolean) {
        if (!ok) fail()
    }

    /** `null` = gültig, sonst [ErrorCode.INVALID_PAYLOAD]. */
    fun validate(record: SyncRecord): ErrorCode? {
        if (!isValidId(record.id)) return ErrorCode.INVALID_PAYLOAD
        if (record.type == RecordType.OFF_PRODUKT && !BARCODE.matches(record.id)) return ErrorCode.INVALID_PAYLOAD
        if (record.type == RecordType.PROFIL && record.id != ProfilPayload.ID) return ErrorCode.INVALID_PAYLOAD
        val payload = record.payload
        if (record.deleted) return if (payload == null) null else ErrorCode.INVALID_PAYLOAD
        if (payload == null) return ErrorCode.INVALID_PAYLOAD
        return try {
            check(record.type.decode(payload))
            null
        } catch (_: SerializationException) {
            ErrorCode.INVALID_PAYLOAD
        } catch (_: Invalid) {
            ErrorCode.INVALID_PAYLOAD
        }
    }

    /** Datensätze, die vorhanden sein müssen, bevor [record] angenommen werden kann (Abhängigkeitsregeln). */
    fun references(record: SyncRecord): List<Pair<RecordType, String>> {
        val payload = record.payload ?: return emptyList()
        return when (val decoded = record.type.decode(payload)) {
            is RecipePayload -> decoded.lines.map { RecordType.INGREDIENT to it.ingredientId }
            is MealSlotPayload -> listOf(RecordType.RECIPE to decoded.recipeId)
            is ShoppingItemPayload -> listOfNotNull(
                RecordType.SHOPPING_LIST to decoded.listId,
                decoded.ingredientId?.let { RecordType.INGREDIENT to it },
            )
            else -> emptyList()
        }
    }

    /** Eindeutigkeitsschlüssel einer Zutat (getrimmt, klein); für andere Typen `null`. */
    fun canonicalName(record: SyncRecord): String? {
        if (record.type != RecordType.INGREDIENT) return null
        val payload = record.payload ?: return null
        return (record.type.decode(payload) as IngredientPayload).name.trim().lowercase()
    }

    /** IDs sind UUIDs oder feste Startdaten-IDs (z. B. `seed-rindersteak`): 1-64 Zeichen aus `[A-Za-z0-9_-]`. */
    private fun isValidId(text: String) = ID_REGEX.matches(text)

    private fun check(payload: Any) {
        when (payload) {
            is IngredientPayload -> {
                name(payload.name)
                optText(payload.category, MAX_NAME)
                optText(payload.source, MAX_NAME)
                ensure(payload.barcode == null || BARCODE.matches(payload.barcode))
                ensure(payload.basis == null || payload.basis in BASES)
                with(payload) {
                    listOf(density, pieceWeight, energyKj, protein, carbs, fat, fiber, sugar, salt).forEach { optNumber(it) }
                }
                naehrwerte(payload.naehrwerte)
                ensure(payload.art == null || payload.art in ZUTAT_ARTEN)
                optText(payload.marke, MAX_NAME)
                optText(payload.herkunftCode, MAX_NAME)
            }
            is RecipePayload -> {
                name(payload.name)
                ensure(payload.servings >= 1)
                ensure((payload.prep ?: 0) >= 0 && (payload.cook ?: 0) >= 0)
                ensure(payload.photo == null || PhotoHash.isValid(payload.photo))
                optText(payload.notes, MAX_TEXT)
                optText(payload.sourceUrl, MAX_TEXT)
                ensure(payload.tags.length <= MAX_TAGS)
                ensure(payload.rating == null || payload.rating in 1..5)
                payload.lines.forEach { line ->
                    ensure(isValidId(line.id) && isValidId(line.ingredientId))
                    number(line.amount)
                    ensure(line.unit in UNITS)
                    optText(line.note, MAX_TEXT)
                }
                ensure(payload.lines.map { it.id }.toSet().size == payload.lines.size)
                ensure(payload.steps.map { it.id }.toSet().size == payload.steps.size)
                payload.steps.forEach { step ->
                    ensure(isValidId(step.id))
                    ensure(step.text.length <= MAX_TEXT)
                }
            }
            is MealSlotPayload -> {
                date(payload.date)
                ensure(payload.slotType.isNotBlank() && payload.slotType.length <= MAX_NAME)
                ensure(isValidId(payload.recipeId))
                ensure(payload.servings >= 1)
            }
            is ShoppingListPayload -> {
                name(payload.name)
                payload.start?.let { date(it) }
                payload.end?.let { date(it) }
            }
            is ShoppingItemPayload -> {
                ensure(isValidId(payload.listId))
                ensure(payload.ingredientId == null || isValidId(payload.ingredientId))
                ensure(payload.name.length <= MAX_NAME)
                optNumber(payload.amount)
                ensure(payload.unit == null || payload.unit in UNITS)
                optText(payload.category, MAX_NAME)
                optText(payload.note, MAX_TEXT)
                ensure(payload.sources.map { it.id }.toSet().size == payload.sources.size)
                payload.sources.forEach { source ->
                    ensure(isValidId(source.id) && isValidId(source.mealSlotId) && isValidId(source.recipeIngredientId))
                    ensure(source.recipeName.length <= MAX_NAME)
                    date(source.date)
                    number(source.amount)
                    ensure(source.unit in UNITS)
                }
            }
            is TagebuchPayload -> {
                date(payload.datum)
                ensure(payload.mahlzeit in MAHLZEITEN)
                ensure(payload.art in TAGEBUCH_ARTEN)
                name(payload.name)
                listOf(payload.rezeptId, payload.planEintragId, payload.zutatId).forEach { ensure(it == null || isValidId(it)) }
                ensure(payload.einheit == null || payload.einheit in UNITS)
                listOf(payload.portionen, payload.menge, payload.energieKj, payload.eiweiss, payload.kohlenhydrate, payload.fett, payload.zucker)
                    .forEach { nonNegative(it) }
                naehrwerte(payload.naehrwerte)
                ensure(payload.herkunft == null || payload.herkunft in HERKUNFT)
                optText(payload.herkunftCode, MAX_NAME)
                optText(payload.unvollstaendig, MAX_TAGS)
            }
            is OffProduktPayload -> {
                name(payload.name)
                optText(payload.marke, MAX_NAME)
                optText(payload.packungsgroesse, MAX_NAME)
                ensure(payload.basis == null || payload.basis in BASES)
                naehrwerte(payload.naehrwerte)
                ensure(payload.abgerufenAm >= 0)
            }
            is MahlzeitVorlagePayload -> {
                name(payload.name)
                ensure(payload.mahlzeit in MAHLZEITEN)
                ensure(payload.positionen.size <= MAX_VORLAGE_POSITIONEN)
                payload.positionen.forEach { p ->
                    ensure(p.art in TAGEBUCH_ARTEN)
                    name(p.name)
                    listOf(p.zutatId, p.rezeptId).forEach { ensure(it == null || isValidId(it)) }
                    listOf(p.menge, p.portionen).forEach { nonNegative(it) }
                    ensure(p.einheit == null || p.einheit in UNITS)
                    naehrwerte(p.werte)
                    ensure(p.herkunft == null || p.herkunft in HERKUNFT)
                    optText(p.herkunftCode, MAX_NAME)
                    optText(p.luecken, MAX_TAGS)
                }
            }
            is ProfilPayload -> {
                ensure(payload.geschlecht == null || payload.geschlecht in GESCHLECHTER)
                ensure(payload.altersgruppe == null || payload.altersgruppe in ALTERSGRUPPEN)
            }
            else -> fail()
        }
    }

    private fun naehrwerte(werte: Map<String, String>?) {
        if (werte == null) return
        ensure(werte.size <= MAX_NAEHRWERTE)
        werte.forEach { (schluessel, wert) ->
            ensure(SCHLUESSEL.matches(schluessel))
            nonNegative(wert)
        }
    }

    private fun nonNegative(text: String?) {
        if (text == null) return
        number(text)
        ensure(BigDecimal(text).signum() >= 0)
    }

    private fun name(text: String) = ensure(text.isNotBlank() && text.length <= MAX_NAME)
    private fun optText(text: String?, max: Int) = ensure(text == null || text.length <= max)
    private fun optNumber(text: String?) {
        if (text != null) number(text)
    }

    /** Grenzen aus [ZahlGrenzen] (wie Sicherung und Eingabefelder). */
    private fun number(text: String) {
        ensure(ZahlGrenzen.lesen(text) != null)
    }

    private fun date(text: String) {
        try {
            LocalDate.parse(text)
        } catch (_: DateTimeParseException) {
            fail()
        }
    }
}
