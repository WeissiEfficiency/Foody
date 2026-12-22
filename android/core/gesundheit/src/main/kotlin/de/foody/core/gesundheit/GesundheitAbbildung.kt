package de.foody.core.gesundheit

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.health.connect.client.records.MealType
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Mass
import dagger.hilt.android.qualifiers.ApplicationContext
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.data.tagebuch.naehrwerte
import de.foody.domain.GesundheitsDatensatz
import de.foody.domain.GesundheitsEintrag
import de.foody.domain.Gesundheitsdaten
import de.foody.domain.Mahlzeit
import de.foody.domain.NaehrstoffEinheit
import de.foody.domain.Nutrient
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject

/** Ab dieser kleinsten Bildschirmbreite ist das Gerät ein Tablet. */
private const val TABLET_AB_DP = 600

/**
 * Das Gerät, das schreibt. Health Connect kennt keinen Tablet-Typ (`Device.TYPE_*` hat Telefon, Uhr, Waage, …): Ein
 * Tablet ([kleinsteBreiteDp] ≥ 600) schreibt `TYPE_UNKNOWN`, ein Handy `TYPE_PHONE`; Hersteller und Modell machen beide
 * kenntlich.
 */
fun geraet(kleinsteBreiteDp: Int, hersteller: String?, modell: String?): Device =
    Device(type = if (kleinsteBreiteDp >= TABLET_AB_DP) Device.TYPE_UNKNOWN else Device.TYPE_PHONE, manufacturer = hersteller, model = modell)

/** Mahlzeit als `MealType` von Health Connect. */
fun mahlzeitTyp(m: Mahlzeit): Int = when (m) {
    Mahlzeit.FRUEHSTUECK -> MealType.MEAL_TYPE_BREAKFAST
    Mahlzeit.MITTAGESSEN -> MealType.MEAL_TYPE_LUNCH
    Mahlzeit.ABENDESSEN -> MealType.MEAL_TYPE_DINNER
    Mahlzeit.SNACK -> MealType.MEAL_TYPE_SNACK
}

/** Ein Tag für Health Connect: was sich jetzt schreiben lässt; [wartetBis] = wann der nächste Eintrag so weit ist. */
data class Tagesdaten(val datensaetze: List<NutritionRecord>, val wartetBis: Instant?)

/**
 * Die Datensätze von [datum] für Health Connect (Regel 53): je Eintrag mit bekannten Werten ein [NutritionRecord] mit
 * Name, Mahlzeit, fester Uhrzeit im Offset von [zone] an diesem Tag (Sommer- oder Winterzeit) und
 * `Metadata.manualEntry(clientRecordId = Tagebuch-ID, clientRecordVersion = updatedAt, device = [geraet])`. Energie in
 * kJ, Massen in der Einheit des Nährstoffs (g, mg, µg). Ein Datensatz, den Health Connect trotzdem ablehnte, fällt weg,
 * statt den ganzen Tag scheitern zu lassen. Was erst nach [jetzt] endet, wartet ([Gesundheitsdaten.schreibbarAb]).
 */
fun tagesdaten(datum: LocalDate, eintraege: List<TagebuchEintragEntity>, zone: ZoneId, geraet: Device, jetzt: Instant): Tagesdaten {
    val nachId = eintraege.associateBy { it.id }
    val (faellig, wartend) = Gesundheitsdaten.tag(eintraege.map { GesundheitsEintrag(it.id, it.mahlzeit, it.createdAt, it.naehrwerte()) })
        .partition { Gesundheitsdaten.schreibbarAb(datum, it, zone) <= jetzt }
    val datensaetze = faellig.mapNotNull { d ->
        val eintrag = nachId.getValue(d.id)
        try {
            datensatz(datum, d, eintrag, zone, geraet)
        } catch (e: IllegalArgumentException) {
            Log.w("FoodyGesundheit", "Eintrag ${d.id} nicht nach Health Connect: ${e.message}")
            null
        }
    }
    return Tagesdaten(datensaetze, wartend.minOfOrNull { Gesundheitsdaten.schreibbarAb(datum, it, zone) })
}

private fun datensatz(datum: LocalDate, d: GesundheitsDatensatz, e: TagebuchEintragEntity, zone: ZoneId, geraet: Device): NutritionRecord {
    val beginn = ZonedDateTime.of(datum, d.beginn, zone)
    val ende = ZonedDateTime.of(datum, d.ende, zone)
    fun masse(n: Nutrient): Mass? = d.werte[n]?.let { masse(n, it) }
    return NutritionRecord(
        startTime = beginn.toInstant(),
        startZoneOffset = beginn.offset,
        endTime = ende.toInstant(),
        endZoneOffset = ende.offset,
        metadata = Metadata.manualEntry(clientRecordId = e.id, clientRecordVersion = e.updatedAt, device = geraet),
        energy = d.werte[Nutrient.ENERGY_KJ]?.let { Energy.kilojoules(it.toDouble()) },
        protein = masse(Nutrient.PROTEIN_G),
        totalCarbohydrate = masse(Nutrient.CARBS_G),
        sugar = masse(Nutrient.SUGAR_G),
        dietaryFiber = masse(Nutrient.FIBER_G),
        totalFat = masse(Nutrient.FAT_G),
        saturatedFat = masse(Nutrient.SATURATED_FAT_G),
        sodium = masse(Nutrient.SODIUM_MG),
        vitaminA = masse(Nutrient.VITAMIN_A_UG),
        vitaminD = masse(Nutrient.VITAMIN_D_UG),
        vitaminE = masse(Nutrient.VITAMIN_E_MG),
        vitaminK = masse(Nutrient.VITAMIN_K_UG),
        thiamin = masse(Nutrient.THIAMIN_MG),
        riboflavin = masse(Nutrient.RIBOFLAVIN_MG),
        niacin = masse(Nutrient.NIACIN_MG),
        vitaminB6 = masse(Nutrient.VITAMIN_B6_MG),
        folate = masse(Nutrient.FOLATE_UG),
        vitaminB12 = masse(Nutrient.VITAMIN_B12_UG),
        vitaminC = masse(Nutrient.VITAMIN_C_MG),
        potassium = masse(Nutrient.POTASSIUM_MG),
        calcium = masse(Nutrient.CALCIUM_MG),
        magnesium = masse(Nutrient.MAGNESIUM_MG),
        phosphorus = masse(Nutrient.PHOSPHORUS_MG),
        iron = masse(Nutrient.IRON_MG),
        zinc = masse(Nutrient.ZINC_MG),
        iodine = masse(Nutrient.IODINE_UG),
        name = e.name,
        mealType = mahlzeitTyp(d.mahlzeit),
    )
}

/** [wert] in der Einheit von [n] als [Mass]. */
private fun masse(n: Nutrient, wert: BigDecimal): Mass = when (n.einheit) {
    NaehrstoffEinheit.G -> Mass.grams(wert.toDouble())
    NaehrstoffEinheit.MG -> Mass.milligrams(wert.toDouble())
    NaehrstoffEinheit.UG -> Mass.micrograms(wert.toDouble())
    NaehrstoffEinheit.KJ -> error("Energie ist keine Masse")
}

/** [tagesdaten] mit der Systemzone zum Zeitpunkt des Schreibens und diesem Gerät. */
class GesundheitAbbildung internal constructor(private val zone: () -> ZoneId, private val geraet: () -> Device) {
    @Inject constructor(@ApplicationContext context: Context) : this(
        ZoneId::systemDefault,
        { geraet(context.resources.configuration.smallestScreenWidthDp, Build.MANUFACTURER, Build.MODEL) },
    )

    fun tagesdaten(datum: LocalDate, eintraege: List<TagebuchEintragEntity>, jetzt: Instant): Tagesdaten =
        tagesdaten(datum, eintraege, zone(), geraet(), jetzt)
}
