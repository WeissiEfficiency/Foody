package de.foody.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import de.foody.domain.MeasureUnit
import de.foody.domain.NutrientBasis
import de.foody.domain.TagebuchArt
import java.math.BigDecimal
import java.time.LocalDate

/*
 * Fachtabellen von foody.db, Version 11. Tabellen-, Spalten- und Indexnamen, Typen, NOT NULL, Standardwerte und
 * Fremdschlüssel entsprechen Schema 9 der v1 (SchemaVergleichTest), damit die Datenbank auf dem Handy per
 * Migration 9 → 10 übernommen werden konnte; Version 11 ergänzt den Zucker im Tagebuch. Die Eigenschaften heißen wie
 * die Spalten.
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
)
