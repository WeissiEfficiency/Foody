package de.foody.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import de.foody.api.protocol.ProfilPayload
import de.foody.domain.MeasureUnit
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
import de.foody.domain.TagebuchArt
import de.foody.domain.ZutatArt
import java.math.BigDecimal
import java.time.LocalDate

/*
 * Fachtabellen von foody.db, Version 15. Tabellen-, Spalten- und Indexnamen, Typen, NOT NULL, Standardwerte und
 * Fremdschlüssel entsprechen Schema 9 der v1 (SchemaVergleichTest), damit die Datenbank auf dem Handy per
 * Migration 9 → 10 übernommen werden konnte; Version 11 ergänzt den Zucker im Tagebuch, Version 12 die Nährwerte von
 * V4, Herkunft, Produkte, Open Food Facts und erfolglose Suchen (ADR 0026), Version 13 die Mahlzeit-Vorlagen
 * (ADR 0027), Version 14 die offenen Tage für Health Connect (ADR 0028), Version 15 das Profil für die
 * Referenzwerte (ADR 0029). Die Eigenschaften heißen wie die Spalten.
 */

/** Zutat mit Nährwerten (`ingredient`). */
@Entity(tableName = "ingredient", indices = [Index("canonicalName", unique = true), Index("barcode")])
data class ZutatEntity(
    @PrimaryKey val id: String,
    val canonicalName: String,
    val category: String? = null,
    val densityGPerMl: BigDecimal? = null,
    val pieceWeightG: BigDecimal? = null,
    val nutrientBasis: NutrientBasis? = null,
    val energyKj: BigDecimal? = null,
    val protein: BigDecimal? = null,
    val carbs: BigDecimal? = null,
    val fat: BigDecimal? = null,
    val fiber: BigDecimal? = null,
    val sugar: BigDecimal? = null,
    val salt: BigDecimal? = null,
    val nutrientSource: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Int = 1,
    /** Strichcode (EAN/UPC) der Packung, damit ein erneuter Scan die Zutat offline findet. */
    val barcode: String? = null,
    /** Seit Version 12: Nährwerte über die sieben älteren hinaus. */
    @Embedded val zusatz: ZusatzNaehrwerte = ZusatzNaehrwerte(),
    /** Zutat oder Produkt (seit Version 12; vorher alles mit Strichcode ein Produkt). */
    @ColumnInfo(defaultValue = "ZUTAT") val art: ZutatArt = ZutatArt.ZUTAT,
    val marke: String? = null,
    /** Herkunft der Nährwerte; `null` ohne Nährwerte. [nutrientSource] bleibt als Detail. */
    val naehrwertHerkunft: NaehrwertHerkunft? = null,
    /** BLS-Code oder Strichcode, aus dem die Nährwerte stammen. */
    val herkunftCode: String? = null,
)

/** Rezept (`recipe`). */
@Entity(tableName = "recipe", indices = [Index("name"), Index("sourceUrl")])
data class RezeptEntity(
    @PrimaryKey val id: String,
    val name: String,
    val defaultServings: Int,
    val prepMinutes: Int?,
    val cookMinutes: Int?,
    val imageUri: String?,
    val notes: String?,
    val tags: String,
    val archivedAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Int = 1,
    @ColumnInfo(defaultValue = "0") val favorite: Boolean = false,
    /** Quell-URL eines importierten Rezepts; erkennt doppelte Importe. */
    val sourceUrl: String? = null,
    /** Eigene Bewertung 1–5, null = unbewertet. */
    val rating: Int? = null,
    /** Festgelegte Mahlzeiten (Enum-Namen, kommagetrennt); null = vermuten, "" = bewusst keine. */
    val mahlzeiten: String? = null,
    /** Festgelegte Gänge wie [mahlzeiten]. */
    val gaenge: String? = null,
)

/** Zutat eines Rezepts mit Menge (`recipe_ingredient`). */
@Entity(
    tableName = "recipe_ingredient",
    foreignKeys = [
        ForeignKey(RezeptEntity::class, ["id"], ["recipeId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ZutatEntity::class, ["id"], ["ingredientId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("recipeId"), Index("ingredientId")],
)
data class RezeptZutatEntity(
    @PrimaryKey val id: String,
    val recipeId: String,
    val ingredientId: String,
    val amount: BigDecimal,
    val unit: MeasureUnit,
    val sortOrder: Int,
    val preparationNote: String?,
    val optional: Boolean,
)

/** Arbeitsschritt eines Rezepts (`instruction_step`). */
@Entity(
    tableName = "instruction_step",
    foreignKeys = [ForeignKey(RezeptEntity::class, ["id"], ["recipeId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("recipeId")],
)
data class ArbeitsschrittEntity(
    @PrimaryKey val id: String,
    val recipeId: String,
    val position: Int,
    val text: String,
)

/** Eintrag im Wochenplan (`meal_slot`). */
@Entity(
    tableName = "meal_slot",
    foreignKeys = [ForeignKey(RezeptEntity::class, ["id"], ["recipeId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("date"), Index("recipeId")],
)
data class PlanEintragEntity(
    @PrimaryKey val id: String,
    val date: LocalDate,
    val slotType: String,
    val recipeId: String,
    val servings: Int,
    val cookedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

/** Einkaufsliste (`shopping_list`). */
@Entity(tableName = "shopping_list")
data class EinkaufslisteEntity(
    @PrimaryKey val id: String,
    val name: String,
    val rangeStart: LocalDate? = null,
    val rangeEnd: LocalDate? = null,
    val generationVersion: Int = 1,
    val createdAt: Long,
    val updatedAt: Long,
)

/** Artikel einer Einkaufsliste (`shopping_item`). */
@Entity(
    tableName = "shopping_item",
    foreignKeys = [ForeignKey(EinkaufslisteEntity::class, ["id"], ["listId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("listId")],
)
data class EinkaufsartikelEntity(
    @PrimaryKey val id: String,
    val listId: String,
    /** null bei manuellen Freitexteinträgen. */
    val ingredientId: String? = null,
    /** Festgehaltener Name, damit spätere Umbenennungen die Liste nicht verändern. */
    val name: String,
    /** Menge in [unit]; null = ohne Mengenangabe. */
    val amount: BigDecimal? = null,
    val unit: MeasureUnit? = null,
    val checked: Boolean = false,
    val manual: Boolean = false,
    val category: String? = null,
    val sortOrder: Int,
    /** Eigene Angabe zum Artikel („500 g“, „Bio“). */
    val note: String? = null,
    /** Zeitpunkt der letzten Änderung (Epoch-ms); 0 = nie. */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    /** Zeitpunkt der letzten Änderung von [checked] (Epoch-ms). */
    @ColumnInfo(defaultValue = "0") val checkedChangedAt: Long = 0,
)

/** Herkunft eines Einkaufsartikels aus einem Plan-Eintrag (`shopping_item_source`). */
@Entity(
    tableName = "shopping_item_source",
    foreignKeys = [ForeignKey(EinkaufsartikelEntity::class, ["id"], ["shoppingItemId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("shoppingItemId")],
)
data class EinkaufsartikelQuelleEntity(
    @PrimaryKey val id: String,
    val shoppingItemId: String,
    val mealSlotId: String,
    val recipeIngredientId: String,
    val recipeName: String,
    val date: LocalDate,
    val contributedAmount: BigDecimal,
    val unit: MeasureUnit,
)

/**
 * Tagebuch-Eintrag (`tagebuch_eintrag`): was gegessen wurde, gerechnet pro Person. Nährwerte sind beim Eintragen
 * festgehalten; `rezeptId`, `zutatId` und `planEintragId` sind lose Verweise ohne Fremdschlüssel, damit Löschen von
 * Rezept, Zutat oder Plan-Eintrag den Verlauf nie verändert.
 */
@Entity(tableName = "tagebuch_eintrag", indices = [Index("datum"), Index("planEintragId")])
data class TagebuchEintragEntity(
    @PrimaryKey val id: String,
    val datum: LocalDate,
    /** `Mahlzeit`-Enum-Name. */
    val mahlzeit: String,
    val art: TagebuchArt,
    val name: String,
    val rezeptId: String? = null,
    val planEintragId: String? = null,
    val portionen: BigDecimal? = null,
    val zutatId: String? = null,
    val menge: BigDecimal? = null,
    val einheit: MeasureUnit? = null,
    val energieKj: BigDecimal? = null,
    val eiweiss: BigDecimal? = null,
    val kohlenhydrate: BigDecimal? = null,
    val fett: BigDecimal? = null,
    val vollstaendig: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
    /** Gesamtzucker in g (seit Version 11); `null` = unbekannt, etwa bei freien Einträgen ohne Angabe. */
    val zucker: BigDecimal? = null,
    /** Zucker für alles im Eintrag bekannt; `false` ohne [zucker] oder wenn er nur für einen Teil bekannt ist. */
    @ColumnInfo(defaultValue = "0") val zuckerVollstaendig: Boolean = false,
    /** Seit Version 12: Ballaststoffe in g; `null` = unbekannt. */
    val ballaststoffe: BigDecimal? = null,
    /** Seit Version 12: Salz in g; `null` = unbekannt. */
    val salz: BigDecimal? = null,
    /** Seit Version 12: die übrigen Nährwerte. */
    @Embedded val zusatz: ZusatzNaehrwerte = ZusatzNaehrwerte(),
    /** Herkunft der Werte; `null` bei Einträgen vor Version 12. */
    val herkunft: NaehrwertHerkunft? = null,
    /** BLS-Code oder Strichcode zur [herkunft]. */
    val herkunftCode: String? = null,
    /** Werte geschätzt (Teller-Foto, geschätztes Stückgewicht). */
    @ColumnInfo(defaultValue = "0") val geschaetzt: Boolean = false,
    /** Schlüssel (`Nutrient.schluessel`, kommagetrennt) der Werte, die nur für einen Teil des Eintrags bekannt sind. */
    val unvollstaendig: String? = null,
)

/**
 * Gemerktes Produkt aus Open Food Facts (`off_produkt`, seit Version 12): eigene Tabelle wegen der Lizenz (ODbL,
 * ADR 0026), getrennt von BLS und Katalog. [id] ist der Strichcode, damit beide Geräte dasselbe Produkt unter
 * derselben Kennung merken. Werte je 100 g bzw. 100 ml wie in `ingredient`.
 */
@Entity(tableName = "off_produkt", indices = [Index("name")])
data class OffProduktEntity(
    @PrimaryKey val id: String,
    val name: String,
    val marke: String? = null,
    /** Packungsgröße, wie Open Food Facts sie nennt („500 g“). */
    val packungsgroesse: String? = null,
    val nutrientBasis: NutrientBasis? = null,
    val energyKj: BigDecimal? = null,
    val protein: BigDecimal? = null,
    val carbs: BigDecimal? = null,
    val fat: BigDecimal? = null,
    val fiber: BigDecimal? = null,
    val sugar: BigDecimal? = null,
    val salt: BigDecimal? = null,
    @Embedded val zusatz: ZusatzNaehrwerte = ZusatzNaehrwerte(),
    /** Zeitpunkt des letzten Abrufs bei Open Food Facts, der etwas änderte (Epoch-ms). */
    val abgerufenAm: Long,
    val createdAt: Long,
    val updatedAt: Long,
) {
    /** Alle Nährwerte nach Nährstoff, auch die unbekannten (`null`). */
    fun naehrwerte(): Map<Nutrient, BigDecimal?> = mapOf(
        Nutrient.ENERGY_KJ to energyKj, Nutrient.PROTEIN_G to protein, Nutrient.CARBS_G to carbs, Nutrient.FAT_G to fat,
        Nutrient.FIBER_G to fiber, Nutrient.SUGAR_G to sugar, Nutrient.SALT_G to salt,
    ) + zusatz.werte()

    /** Mit Basis [basis] und genau den Werten aus [werte]; was fehlt, ist unbekannt. */
    fun mitNaehrwerten(basis: NutrientBasis?, werte: Map<Nutrient, BigDecimal?>): OffProduktEntity = copy(
        nutrientBasis = basis, energyKj = werte[Nutrient.ENERGY_KJ], protein = werte[Nutrient.PROTEIN_G],
        carbs = werte[Nutrient.CARBS_G], fat = werte[Nutrient.FAT_G], fiber = werte[Nutrient.FIBER_G],
        sugar = werte[Nutrient.SUGAR_G], salt = werte[Nutrient.SALT_G], zusatz = ZusatzNaehrwerte.aus(werte),
    )
}

/**
 * Mahlzeit-Vorlage (`mahlzeit_vorlage`, seit Version 13, ADR 0027), etwa „Mein Frühstück“: gehört zu einer Mahlzeit
 * und trägt ihre Positionen. Die Positionen sind eine JSON-Spalte statt einer Kindtabelle, damit die Vorlage ein
 * einziger Sync-Datensatz mit Wurzel-Triggern bleibt; Verweise auf Zutat und Rezept darin sind lose.
 */
@Entity(tableName = "mahlzeit_vorlage")
data class MahlzeitVorlageEntity(
    @PrimaryKey val id: String,
    val name: String,
    /** `Mahlzeit`-Enum-Name. */
    val mahlzeit: String,
    /** Positionen in ihrer Reihenfolge ([Converters]). */
    val positionen: List<VorlagePosition>,
    val createdAt: Long,
    val updatedAt: Long,
)

/** Erfolglose Suche beim Eintragen (`suche_ohne_treffer`, seit Version 12, V10): nur auf dem Gerät, ohne Sync. */
@Entity(tableName = "suche_ohne_treffer")
data class SucheOhneTrefferEntity(
    /** Suchbegriff, klein geschrieben und ohne Leerraum am Rand. */
    @PrimaryKey val begriff: String,
    val anzahl: Int,
    /** Zuletzt gesucht (Epoch-ms). */
    val zuletzt: Long,
)

/**
 * Tag, dessen Ernährung noch nach Health Connect muss (`hc_offen`, seit Version 14, ADR 0028). Trigger auf
 * `tagebuch_eintrag` merken jeden geänderten Tag, auch aus dem Sync ([SyncTrigger.anweisungenFassung14]); die Aufgabe in
 * `:core:gesundheit` erledigt ihn nach dem Schreiben. Nur auf dem Gerät: kein Sync, keine Sicherung. [datum] als
 * Epoch-Tag wie `tagebuch_eintrag.datum`.
 */
@Entity(tableName = "hc_offen")
data class HcOffenEntity(@PrimaryKey val datum: LocalDate)

/**
 * Profil für die Referenzwerte (`profil`, seit Version 15, ADR 0029): genau eine Zeile mit der ID [ProfilPayload.ID].
 * Geschlecht und Altersgruppe als Enum-Namen (`Geschlecht`, `Altersgruppe`) oder `null` für „Keine Angabe“; ein
 * unbekannter Name gilt beim Lesen als `null`. Synchronisiert wie eine Wurzeltabelle.
 */
@Entity(tableName = "profil")
data class ProfilEntity(
    @PrimaryKey val id: String = ProfilPayload.ID,
    val geschlecht: String? = null,
    val altersgruppe: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)
