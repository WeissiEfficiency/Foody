package de.foody.api.protocol

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PayloadValidatorTest {
    private val a = "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa"
    private val b = "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb"
    private val c = "cccccccc-cccc-4ccc-8ccc-cccccccccccc"

    private inline fun <reified T> obj(value: T): JsonObject = Protocol.json.encodeToJsonElement(value) as JsonObject

    private fun ingredient(name: String = "Mehl") = IngredientPayload(name = name, density = "0.6", basis = "PER_100_G")

    private fun recipe(
        name: String = "Brot",
        stepText: String = "Backen",
        ingredientIds: List<String> = listOf(a, b),
        amount: String = "500",
        unit: String = "GRAM",
    ) = RecipePayload(
        name = name, servings = 4, prep = null, cook = null, photo = null, notes = null, tags = "", archivedAt = null,
        favorite = false, sourceUrl = null, rating = null,
        lines = ingredientIds.mapIndexed { i, ing -> RecipePayload.Line("line-$i", ing, amount, unit, i, null, false) },
        steps = listOf(RecipePayload.Step(b, 0, stepText)),
    )

    private inline fun <reified T> rec(type: RecordType, payload: T, id: String = c) =
        SyncRecord(id = id, type = type, updatedAt = 1, payload = obj(payload))

    private fun item(ingredientId: String? = null) = ShoppingItemPayload(
        listId = a, ingredientId = ingredientId, name = "x", amount = null, unit = null, checked = false, checkedChangedAt = 0,
        manual = true, category = null, sortOrder = 0, note = null, sources = emptyList(),
    )

    @Test
    fun photoMustBeNullOrLowercaseHex64() {
        fun check(photo: String?) = PayloadValidator.validate(rec(RecordType.RECIPE, recipe().copy(photo = photo)))
        val hash = "a".repeat(64)
        assertNull(check(null))
        assertNull(check(hash))
        assertEquals(ErrorCode.INVALID_PAYLOAD, check("A".repeat(64)))
        assertEquals(ErrorCode.INVALID_PAYLOAD, check("a".repeat(63)))
        assertEquals(ErrorCode.INVALID_PAYLOAD, check("a".repeat(65)))
        assertEquals(ErrorCode.INVALID_PAYLOAD, check("../" + "a".repeat(61)))
        assertEquals(ErrorCode.INVALID_PAYLOAD, check("file:///x.jpg"))
        assertEquals(ErrorCode.INVALID_PAYLOAD, check(""))
    }

    @Test
    fun validRecordsPass() {
        val records = listOf(
            rec(RecordType.INGREDIENT, ingredient()),
            rec(RecordType.RECIPE, recipe()),
            rec(RecordType.MEAL_SLOT, MealSlotPayload("2026-10-04", "DINNER", a, 2, null)),
            rec(RecordType.SHOPPING_LIST, ShoppingListPayload("Woche", "2026-10-04", null, 1)),
            rec(RecordType.SHOPPING_ITEM, item(ingredientId = b)),
        )
        for (r in records) assertNull(PayloadValidator.validate(r), r.type.name)
    }

    @Test
    fun duplicateChildIdsAreRejected() {
        val base = recipe()
        fun check(p: RecipePayload) = PayloadValidator.validate(rec(RecordType.RECIPE, p))
        val line = base.lines.first()
        assertEquals(ErrorCode.INVALID_PAYLOAD, check(base.copy(lines = listOf(line, line.copy(ingredientId = b)))))
        val step = base.steps.single()
        assertEquals(ErrorCode.INVALID_PAYLOAD, check(base.copy(steps = listOf(step, step.copy(position = 1)))))
        assertNull(check(base.copy(steps = listOf(step, step.copy(id = c, position = 1)))))

        val source = ShoppingItemPayload.Source(a, a, b, "Brot", "2026-10-04", "1", "GRAM")
        val shopping = item(ingredientId = b)
        fun checkItem(p: ShoppingItemPayload) = PayloadValidator.validate(rec(RecordType.SHOPPING_ITEM, p))
        assertEquals(ErrorCode.INVALID_PAYLOAD, checkItem(shopping.copy(sources = listOf(source, source.copy(amount = "2")))))
        assertNull(checkItem(shopping.copy(sources = listOf(source, source.copy(id = b)))))
    }

    @Test
    fun deletedRecordMustNotCarryPayload() {
        val r = rec(RecordType.INGREDIENT, ingredient()).copy(deleted = true)
        assertEquals(ErrorCode.INVALID_PAYLOAD, PayloadValidator.validate(r))
        assertNull(PayloadValidator.validate(r.copy(payload = null)))
    }

    @Test
    fun liveRecordNeedsPayload() {
        assertEquals(ErrorCode.INVALID_PAYLOAD, PayloadValidator.validate(rec(RecordType.INGREDIENT, ingredient()).copy(payload = null)))
    }

    @Test
    fun idMustBeSafeToken() {
        fun envelope(id: String) = PayloadValidator.validate(rec(RecordType.INGREDIENT, ingredient(), id = id))
        assertNull(envelope("seed-rindersteak"))
        assertNull(envelope(a))
        assertNull(envelope("a".repeat(64)))
        for (bad in listOf("../x", "", "a".repeat(65), "a/b", "a.b", "a b", "a\nb")) {
            assertEquals(ErrorCode.INVALID_PAYLOAD, envelope(bad), "id=" + bad)
        }
        assertNull(PayloadValidator.validate(rec(RecordType.RECIPE, recipe(ingredientIds = listOf("seed-rindersteak")))))
        assertEquals(ErrorCode.INVALID_PAYLOAD, PayloadValidator.validate(rec(RecordType.RECIPE, recipe(ingredientIds = listOf("../x")))))
    }

    @Test
    fun decimalLimits() {
        fun check(amount: String) = PayloadValidator.validate(rec(RecordType.RECIPE, recipe(amount = amount)))
        assertEquals(ErrorCode.INVALID_PAYLOAD, check("1E999999999"))
        assertEquals(ErrorCode.INVALID_PAYLOAD, check("1".repeat(41)))
        assertEquals(ErrorCode.INVALID_PAYLOAD, check("1".repeat(31)))
        assertEquals(ErrorCode.INVALID_PAYLOAD, check("abc"))
        assertNull(check("0.000001"))
    }

    @Test
    fun textLimits() {
        fun name(n: Int) = PayloadValidator.validate(rec(RecordType.RECIPE, recipe(name = "a".repeat(n))))
        fun step(n: Int) = PayloadValidator.validate(rec(RecordType.RECIPE, recipe(stepText = "a".repeat(n))))
        assertEquals(ErrorCode.INVALID_PAYLOAD, name(201))
        assertNull(name(200))
        assertEquals(ErrorCode.INVALID_PAYLOAD, step(10_001))
        assertNull(step(10_000))
    }

    @Test
    fun unknownUnitIsRejected() {
        assertEquals(ErrorCode.INVALID_PAYLOAD, PayloadValidator.validate(rec(RecordType.RECIPE, recipe(unit = "BUCKET"))))
    }

    @Test
    fun referencesFollowDependencyRules() {
        assertEquals(
            listOf(RecordType.INGREDIENT to a, RecordType.INGREDIENT to b),
            PayloadValidator.references(rec(RecordType.RECIPE, recipe(ingredientIds = listOf(a, b)))),
        )
        assertEquals(listOf(RecordType.SHOPPING_LIST to a), PayloadValidator.references(rec(RecordType.SHOPPING_ITEM, item())))
        assertEquals(
            listOf(RecordType.SHOPPING_LIST to a, RecordType.INGREDIENT to b),
            PayloadValidator.references(rec(RecordType.SHOPPING_ITEM, item(ingredientId = b))),
        )
        assertEquals(
            listOf(RecordType.RECIPE to a),
            PayloadValidator.references(rec(RecordType.MEAL_SLOT, MealSlotPayload("2026-10-04", "DINNER", a, 2, null))),
        )
    }

    @Test
    fun canonicalNameIsTrimmedLowercase() {
        assertEquals("zwiebel", PayloadValidator.canonicalName(rec(RecordType.INGREDIENT, ingredient(" Zwiebel "))))
        assertNull(PayloadValidator.canonicalName(rec(RecordType.RECIPE, recipe())))
    }

    private fun tagebuch(
        mahlzeit: String = "ABENDESSEN", energieKj: String? = "1464", art: String = "REZEPT", zucker: String? = "7.5",
    ) = TagebuchPayload(
        datum = "2026-10-10", mahlzeit = mahlzeit, art = art, name = "Curry", rezeptId = a, planEintragId = b,
        portionen = "1", energieKj = energieKj, eiweiss = "12.5", zucker = zucker, zuckerVollstaendig = zucker != null,
    )

    @Test
    fun tagebuchGueltigUndUngueltig() {
        assertNull(PayloadValidator.validate(rec(RecordType.TAGEBUCH_EINTRAG, tagebuch())))
        assertEquals(ErrorCode.INVALID_PAYLOAD, PayloadValidator.validate(rec(RecordType.TAGEBUCH_EINTRAG, tagebuch(mahlzeit = "Brunch"))))
        assertEquals(ErrorCode.INVALID_PAYLOAD, PayloadValidator.validate(rec(RecordType.TAGEBUCH_EINTRAG, tagebuch(energieKj = "-1"))))
        assertEquals(ErrorCode.INVALID_PAYLOAD, PayloadValidator.validate(rec(RecordType.TAGEBUCH_EINTRAG, tagebuch(zucker = "-0.5"))))
        assertEquals(ErrorCode.INVALID_PAYLOAD, PayloadValidator.validate(rec(RecordType.TAGEBUCH_EINTRAG, tagebuch(zucker = "viel"))))
        assertNull(PayloadValidator.validate(rec(RecordType.TAGEBUCH_EINTRAG, tagebuch(zucker = null))))
        assertEquals(ErrorCode.INVALID_PAYLOAD, PayloadValidator.validate(rec(RecordType.TAGEBUCH_EINTRAG, tagebuch(art = "X"))))
        // Lose Referenzen: Rezept und Plan-Eintrag dürfen fehlen, ohne dass der Datensatz zurückgehalten wird
        assertEquals(emptyList(), PayloadValidator.references(rec(RecordType.TAGEBUCH_EINTRAG, tagebuch())))
    }

    @Test
    fun strichcodeNurZiffernHoechstens14() {
        assertNull(PayloadValidator.validate(rec(RecordType.INGREDIENT, IngredientPayload(name = "J", barcode = "4006040002031"))))
        assertEquals(ErrorCode.INVALID_PAYLOAD, PayloadValidator.validate(rec(RecordType.INGREDIENT, IngredientPayload(name = "J", barcode = "123456789012345"))))
        assertEquals(ErrorCode.INVALID_PAYLOAD, PayloadValidator.validate(rec(RecordType.INGREDIENT, IngredientPayload(name = "J", barcode = "40060x"))))
    }

    @Test
    fun naehrwerteSeitProtokollVier() {
        fun zutat(p: IngredientPayload) = PayloadValidator.validate(rec(RecordType.INGREDIENT, p))
        val ok = IngredientPayload(name = "Joghurt", naehrwerte = mapOf("calcium" to "120", "vitaminB12" to "0.4"), art = "PRODUKT", marke = "Weihenstephan")
        assertNull(zutat(ok))
        assertNull(zutat(ok.copy(naehrwerte = emptyMap())))
        // Unbekannte Schlüssel einer neueren App sind erlaubt, aber nur als einfache Namen
        assertNull(zutat(ok.copy(naehrwerte = mapOf("omega3" to "1"))))
        assertEquals(ErrorCode.INVALID_PAYLOAD, zutat(ok.copy(naehrwerte = mapOf("calcium" to "-1"))))
        assertEquals(ErrorCode.INVALID_PAYLOAD, zutat(ok.copy(naehrwerte = mapOf("calcium" to "viel"))))
        assertEquals(ErrorCode.INVALID_PAYLOAD, zutat(ok.copy(naehrwerte = mapOf("../x" to "1"))))
        assertEquals(ErrorCode.INVALID_PAYLOAD, zutat(ok.copy(naehrwerte = (1..61).associate { "n$it" to "1" })))
        assertEquals(ErrorCode.INVALID_PAYLOAD, zutat(ok.copy(art = "REZEPT")))
        assertEquals(ErrorCode.INVALID_PAYLOAD, zutat(ok.copy(marke = "m".repeat(201))))

        fun eintrag(p: TagebuchPayload) = PayloadValidator.validate(rec(RecordType.TAGEBUCH_EINTRAG, p))
        val t = tagebuch().copy(naehrwerte = mapOf("salz" to "0.5"), herkunft = "BLS", herkunftCode = "B101000", geschaetzt = true)
        assertNull(eintrag(t))
        assertEquals(ErrorCode.INVALID_PAYLOAD, eintrag(t.copy(herkunft = "IRGENDWO")))
        assertEquals(ErrorCode.INVALID_PAYLOAD, eintrag(t.copy(naehrwerte = mapOf("salz" to "-0.5"))))
    }

    @Test
    fun offProduktMitStrichcodeAlsId() {
        val p = OffProduktPayload(name = "Kernige Haferflocken", marke = "Kölln", basis = "PER_100_G", naehrwerte = mapOf("kj" to "1528"), abgerufenAm = 5)
        assertNull(PayloadValidator.validate(rec(RecordType.OFF_PRODUKT, p, id = "4000540000108")))
        assertEquals(ErrorCode.INVALID_PAYLOAD, PayloadValidator.validate(rec(RecordType.OFF_PRODUKT, p, id = a)))
        assertEquals(ErrorCode.INVALID_PAYLOAD, PayloadValidator.validate(rec(RecordType.OFF_PRODUKT, p.copy(name = " "), id = "4000540000108")))
        assertEquals(ErrorCode.INVALID_PAYLOAD, PayloadValidator.validate(rec(RecordType.OFF_PRODUKT, p.copy(basis = "PER_STUECK"), id = "4000540000108")))
        assertEquals(ErrorCode.INVALID_PAYLOAD, PayloadValidator.validate(rec(RecordType.OFF_PRODUKT, p.copy(abgerufenAm = -1), id = "4000540000108")))
        assertEquals(emptyList(), PayloadValidator.references(rec(RecordType.OFF_PRODUKT, p, id = "4000540000108")))
    }

    @Test
    fun mahlzeitVorlageGueltigUndUngueltig() {
        val zutat = MahlzeitVorlagePayload.Position(art = "ZUTAT", name = "Haferflocken", zutatId = a, menge = "60", einheit = "GRAM")
        val rezept = MahlzeitVorlagePayload.Position(art = "REZEPT", name = "Porridge", rezeptId = b, portionen = "1.5")
        val frei = MahlzeitVorlagePayload.Position(
            art = "FREI", name = "Kaffee", menge = "200", einheit = "MILLILITER", werte = mapOf("kj" to "8", "salz" to "0"),
            herkunft = "EIGENE_ANGABE",
        )
        val ok = MahlzeitVorlagePayload(name = "Mein Frühstück", mahlzeit = "FRUEHSTUECK", positionen = listOf(zutat, rezept, frei))
        fun pruefen(p: MahlzeitVorlagePayload) = PayloadValidator.validate(rec(RecordType.MAHLZEIT_VORLAGE, p))
        assertNull(pruefen(ok))
        assertNull(pruefen(ok.copy(positionen = emptyList())))
        assertNull(pruefen(ok.copy(positionen = List(PayloadValidator.MAX_VORLAGE_POSITIONEN) { zutat })))
        assertEquals(ErrorCode.INVALID_PAYLOAD, pruefen(ok.copy(positionen = List(PayloadValidator.MAX_VORLAGE_POSITIONEN + 1) { zutat })))
        assertEquals(ErrorCode.INVALID_PAYLOAD, pruefen(ok.copy(name = " ")))
        assertEquals(ErrorCode.INVALID_PAYLOAD, pruefen(ok.copy(name = "n".repeat(201))))
        assertEquals(ErrorCode.INVALID_PAYLOAD, pruefen(ok.copy(mahlzeit = "Brunch")))
        fun mit(p: MahlzeitVorlagePayload.Position) = pruefen(ok.copy(positionen = listOf(p)))
        assertEquals(ErrorCode.INVALID_PAYLOAD, mit(zutat.copy(art = "PRODUKT")))
        assertEquals(ErrorCode.INVALID_PAYLOAD, mit(zutat.copy(name = "")))
        assertEquals(ErrorCode.INVALID_PAYLOAD, mit(zutat.copy(zutatId = "../x")))
        assertEquals(ErrorCode.INVALID_PAYLOAD, mit(rezept.copy(rezeptId = "r".repeat(65))))
        assertEquals(ErrorCode.INVALID_PAYLOAD, mit(zutat.copy(menge = "-1")))
        assertEquals(ErrorCode.INVALID_PAYLOAD, mit(zutat.copy(menge = "1E999999999")))
        assertEquals(ErrorCode.INVALID_PAYLOAD, mit(zutat.copy(einheit = "PRISE")))
        assertEquals(ErrorCode.INVALID_PAYLOAD, mit(rezept.copy(portionen = "viel")))
        assertEquals(ErrorCode.INVALID_PAYLOAD, mit(frei.copy(werte = mapOf("kj" to "-8"))))
        assertEquals(ErrorCode.INVALID_PAYLOAD, mit(frei.copy(werte = mapOf("k j" to "8"))))
        assertEquals(ErrorCode.INVALID_PAYLOAD, mit(frei.copy(herkunft = "IRGENDWO")))
        assertNull(mit(frei.copy(herkunftCode = "C350000", geschaetzt = true, luecken = "calcium,vitaminD", vollstaendig = false, zuckerVollstaendig = true)))
        assertEquals(ErrorCode.INVALID_PAYLOAD, mit(frei.copy(herkunftCode = "c".repeat(201))))
        assertEquals(ErrorCode.INVALID_PAYLOAD, mit(frei.copy(luecken = "l".repeat(1_001))))
        // Lose Verweise wie im Tagebuch: Zutat und Rezept dürfen fehlen
        assertEquals(emptyList(), PayloadValidator.references(rec(RecordType.MAHLZEIT_VORLAGE, ok)))
    }

    @Test
    fun profilGueltigUndUngueltig() {
        fun pruefen(p: ProfilPayload, id: String = ProfilPayload.ID) = PayloadValidator.validate(rec(RecordType.PROFIL, p, id = id))
        assertNull(pruefen(ProfilPayload(geschlecht = "MANN", altersgruppe = "AB_19")))
        assertNull(pruefen(ProfilPayload(geschlecht = "FRAU", altersgruppe = "AB_65")))
        // Ohne Angabe ist gültig: Keine Angabe ist eine Wahl
        assertNull(pruefen(ProfilPayload()))
        assertNull(pruefen(ProfilPayload(geschlecht = "FRAU")))
        assertEquals(ErrorCode.INVALID_PAYLOAD, pruefen(ProfilPayload(geschlecht = "DIVERS")))
        assertEquals(ErrorCode.INVALID_PAYLOAD, pruefen(ProfilPayload(geschlecht = "mann")))
        assertEquals(ErrorCode.INVALID_PAYLOAD, pruefen(ProfilPayload(altersgruppe = "AB_18")))
        assertEquals(ErrorCode.INVALID_PAYLOAD, pruefen(ProfilPayload(altersgruppe = "")))
        // Es gibt genau ein Profil: jede andere ID wird abgelehnt, auch beim Löschen
        assertEquals(ErrorCode.INVALID_PAYLOAD, pruefen(ProfilPayload(geschlecht = "MANN"), id = c))
        assertEquals(
            ErrorCode.INVALID_PAYLOAD,
            PayloadValidator.validate(SyncRecord(id = c, type = RecordType.PROFIL, deleted = true, updatedAt = 1)),
        )
        assertNull(PayloadValidator.validate(SyncRecord(id = ProfilPayload.ID, type = RecordType.PROFIL, deleted = true, updatedAt = 1)))
        assertEquals(emptyList(), PayloadValidator.references(rec(RecordType.PROFIL, ProfilPayload(), id = ProfilPayload.ID)))
    }
}
