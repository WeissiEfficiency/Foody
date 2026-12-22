package de.foody.api.protocol

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject

// Feldnamen wie BackupDto in der App; Zahlen sind Strings (BigDecimal ohne Rundung).

@Serializable
data class IngredientPayload(
    val name: String,
    val category: String? = null,
    val density: String? = null,
    val pieceWeight: String? = null,
    val basis: String? = null,
    val energyKj: String? = null,
    val protein: String? = null,
    val carbs: String? = null,
    val fat: String? = null,
    val fiber: String? = null,
    val sugar: String? = null,
    val salt: String? = null,
    val source: String? = null,
    /** Strichcode der Packung; seit App-DB v9 (optional, ältere Apps ignorieren ihn). */
    val barcode: String? = null,
    /**
     * Seit Protokoll 4: die übrigen Nährwerte nach Schlüssel (`Nutrient.schluessel`, Regel 41). Eine App mit
     * Protokoll 4 sendet die Map immer (leer, wenn nichts bekannt ist); fehlt sie, stammt der Datensatz von davor.
     */
    val naehrwerte: Map<String, String>? = null,
    /** `ZUTAT` oder `PRODUKT`. */
    val art: String? = null,
    val marke: String? = null,
    /** BLS-Code oder Strichcode, aus dem die Nährwerte stammen. */
    val herkunftCode: String? = null,
)

@Serializable
data class RecipePayload(
    val name: String,
    val servings: Int,
    val prep: Int? = null,
    val cook: Int? = null,
    val photo: String? = null,
    val notes: String? = null,
    val tags: String,
    val archivedAt: Long? = null,
    val favorite: Boolean,
    val sourceUrl: String? = null,
    val rating: Int? = null,
    val lines: List<Line>,
    val steps: List<Step>,
    /** Festgelegte Mahlzeiten/Gänge (Enum-Namen, kommagetrennt); null = nicht festgelegt. Seit App-DB v7. */
    val mahlzeiten: String? = null,
    val gaenge: String? = null,
) {
    @Serializable
    data class Line(
        val id: String,
        val ingredientId: String,
        val amount: String,
        val unit: String,
        val sortOrder: Int,
        val note: String? = null,
        val optional: Boolean,
    )

    @Serializable
    data class Step(val id: String, val position: Int, val text: String)
}

@Serializable
data class MealSlotPayload(
    val date: String,
    val slotType: String,
    val recipeId: String,
    val servings: Int,
    val cookedAt: Long? = null,
)

@Serializable
data class ShoppingListPayload(
    val name: String,
    val start: String? = null,
    val end: String? = null,
    val version: Int,
)

@Serializable
data class ShoppingItemPayload(
    val listId: String,
    val ingredientId: String? = null,
    val name: String,
    val amount: String? = null,
    val unit: String? = null,
    val checked: Boolean,
    val checkedChangedAt: Long,
    val manual: Boolean,
    val category: String? = null,
    val sortOrder: Int,
    val note: String? = null,
    val sources: List<Source>,
) {
    @Serializable
    data class Source(
        val id: String,
        val mealSlotId: String,
        val recipeIngredientId: String,
        val recipeName: String,
        val date: String,
        val amount: String,
        val unit: String,
    )
}

/** Tagebuch-Eintrag; Nährwerte festgehalten, Referenzen lose (ohne Prüfung auf Existenz). */
@Serializable
data class TagebuchPayload(
    val datum: String,
    val mahlzeit: String,
    val art: String,
    val name: String,
    val rezeptId: String? = null,
    val planEintragId: String? = null,
    val portionen: String? = null,
    val zutatId: String? = null,
    val menge: String? = null,
    val einheit: String? = null,
    val energieKj: String? = null,
    val eiweiss: String? = null,
    val kohlenhydrate: String? = null,
    val fett: String? = null,
    val vollstaendig: Boolean = true,
    /** Gesamtzucker in g; fehlt bei älteren Apps (unbekannt). */
    val zucker: String? = null,
    val zuckerVollstaendig: Boolean = false,
    /** Seit Protokoll 4: Ballaststoffe, Salz und die übrigen Nährwerte nach Schlüssel; wie bei [IngredientPayload.naehrwerte]. */
    val naehrwerte: Map<String, String>? = null,
    /** Herkunft der Werte (`NaehrwertHerkunft`). */
    val herkunft: String? = null,
    val herkunftCode: String? = null,
    val geschaetzt: Boolean = false,
    /** Schlüssel der Nährstoffe, die in der Summe fehlen (kommagetrennt). */
    val unvollstaendig: String? = null,
)

/** Gemerktes Produkt aus Open Food Facts (Protokoll 4); die Datensatz-ID ist der Strichcode. */
@Serializable
data class OffProduktPayload(
    val name: String,
    val marke: String? = null,
    val packungsgroesse: String? = null,
    val basis: String? = null,
    /** Alle Nährwerte nach Schlüssel (`Nutrient.schluessel`), auch Energie und Makros. */
    val naehrwerte: Map<String, String> = emptyMap(),
    val abgerufenAm: Long,
)

/**
 * Mahlzeit-Vorlage (Protokoll 5, ADR 0027): Name, Mahlzeit (`Mahlzeit`-Enum-Name) und die Positionen in ihrer
 * Reihenfolge. Verweise auf Zutat und Rezept sind lose (ohne Prüfung auf Existenz), wie im Tagebuch.
 */
@Serializable
data class MahlzeitVorlagePayload(
    val name: String,
    val mahlzeit: String,
    val positionen: List<Position> = emptyList(),
) {
    /**
     * Eine Position: [art] ist der Name von `TagebuchArt`. Zutaten tragen Menge und Einheit, Rezepte Portionen; ihre
     * Werte rechnet das Eintragen aus dem Katalog. Nur freie Einträge tragen [werte] (nach `Nutrient.schluessel`, auch
     * Energie und Makros), ihre [herkunft] (`NaehrwertHerkunft`) mit [herkunftCode], [geschaetzt], die [luecken]
     * (Schlüssel kommagetrennt wie [TagebuchPayload.unvollstaendig]) und ob Energie ([vollstaendig]) und Zucker
     * ([zuckerVollstaendig]) für alles bekannt sind – wie im Tagebuch-Eintrag.
     */
    @Serializable
    data class Position(
        val art: String,
        val name: String,
        val zutatId: String? = null,
        val rezeptId: String? = null,
        val menge: String? = null,
        val einheit: String? = null,
        val portionen: String? = null,
        val werte: Map<String, String>? = null,
        val herkunft: String? = null,
        val herkunftCode: String? = null,
        val geschaetzt: Boolean = false,
        val luecken: String? = null,
        val vollstaendig: Boolean = true,
        val zuckerVollstaendig: Boolean = false,
    )
}

/**
 * Profil für die Referenzwerte (Protokoll 6, ADR 0029): [geschlecht] (`Geschlecht`-Enum-Name) und [altersgruppe]
 * (`Altersgruppe`-Enum-Name), beide optional („Keine Angabe“). Es gibt genau einen Datensatz, seine ID ist [ID].
 */
@Serializable
data class ProfilPayload(
    val geschlecht: String? = null,
    val altersgruppe: String? = null,
) {
    companion object {
        /** Feste ID des einen Profils, auf jedem Gerät dieselbe. */
        const val ID = "profil"
    }
}

/** Dekodiert [payload] in den zum Typ passenden Payload-Typ; wirft [SerializationException] bei Formfehlern. */
fun RecordType.decode(payload: JsonObject): Any {
    val json = Protocol.json
    return when (this) {
        RecordType.INGREDIENT -> json.decodeFromJsonElement(IngredientPayload.serializer(), payload)
        RecordType.RECIPE -> json.decodeFromJsonElement(RecipePayload.serializer(), payload)
        RecordType.MEAL_SLOT -> json.decodeFromJsonElement(MealSlotPayload.serializer(), payload)
        RecordType.SHOPPING_LIST -> json.decodeFromJsonElement(ShoppingListPayload.serializer(), payload)
        RecordType.SHOPPING_ITEM -> json.decodeFromJsonElement(ShoppingItemPayload.serializer(), payload)
        RecordType.TAGEBUCH_EINTRAG -> json.decodeFromJsonElement(TagebuchPayload.serializer(), payload)
        RecordType.OFF_PRODUKT -> json.decodeFromJsonElement(OffProduktPayload.serializer(), payload)
        RecordType.MAHLZEIT_VORLAGE -> json.decodeFromJsonElement(MahlzeitVorlagePayload.serializer(), payload)
        RecordType.PROFIL -> json.decodeFromJsonElement(ProfilPayload.serializer(), payload)
    }
}
