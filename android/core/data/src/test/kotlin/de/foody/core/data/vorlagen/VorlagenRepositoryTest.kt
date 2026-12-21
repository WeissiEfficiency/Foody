package de.foody.core.data.vorlagen

import androidx.room.Room
import de.foody.api.protocol.PayloadValidator
import de.foody.core.data.db.Converters
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.MahlzeitVorlageEntity
import de.foody.core.data.db.SyncZustandEntity
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.data.db.VorlagePosition
import de.foody.core.data.db.ZusatzNaehrwerte
import de.foody.core.data.db.ZutatEntity
import de.foody.core.data.heute.bestand
import de.foody.core.data.heute.plan
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.domain.Mahlzeit
import de.foody.domain.MeasureUnit
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.TagebuchArt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Mahlzeit-Vorlagen (Regel 52): anlegen, umbenennen, löschen und eintragen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class VorlagenRepositoryTest {
    private lateinit var db: FoodyDatenbank
    private lateinit var repo: VorlagenRepository
    private var jetzt = 5_000L
    private val heute = LocalDate.of(2026, 12, 21)

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), FoodyDatenbank::class.java)
            .addCallback(FoodyDatenbank.CALLBACK).allowMainThreadQueries().build()
        repo = VorlagenRepository(db) { jetzt }
    }

    @After
    fun tearDown() = db.close()

    private fun zahl(text: String) = BigDecimal(text)

    private fun vorlage(id: String, name: String, mahlzeit: Mahlzeit, vararg positionen: VorlagePosition) =
        MahlzeitVorlageEntity(id = id, name = name, mahlzeit = mahlzeit.name, positionen = positionen.toList(), createdAt = 1, updatedAt = 1)

    private val kaffee = TagebuchEintragEntity(
        id = "t-kaffee", datum = heute, mahlzeit = Mahlzeit.FRUEHSTUECK.name, art = TagebuchArt.FREI, name = "Kaffee mit Milch",
        menge = zahl("200"), einheit = MeasureUnit.MILLILITER, energieKj = zahl("150.5"), eiweiss = zahl("2"),
        kohlenhydrate = zahl("3"), fett = zahl("1.5"), zucker = zahl("3"), zuckerVollstaendig = true, ballaststoffe = zahl("0"),
        salz = zahl("0.1"), zusatz = ZusatzNaehrwerte(calcium = zahl("120")), herkunft = NaehrwertHerkunft.NAEHRWERTTABELLE,
        herkunftCode = "4001", createdAt = 30, updatedAt = 30,
    )

    @Test
    fun ausMahlzeitUebernimmtEintraegeInReihenfolge() = runTest {
        db.bestand()
        var uhr = 10L
        val tagebuch = TagebuchRepository(db) { uhr }
        assertNotNull(tagebuch.ausZutat(heute, Mahlzeit.FRUEHSTUECK, "z-reis", zahl("60"), MeasureUnit.GRAM))
        uhr = 20
        assertNotNull(tagebuch.ausRezept(heute, Mahlzeit.FRUEHSTUECK, "r1", zahl("0.5")))
        db.tagebuchDao().upsert(kaffee)
        // Aus dem Plan übernommen: der Plan-Bezug fällt weg
        db.planEintragDao().upsert(plan("p1", heute, "Frühstück", "r1"))
        uhr = 40
        assertNotNull(tagebuch.ausPlan("p1"))
        // Andere Mahlzeit und anderer Tag zählen nicht
        assertNotNull(tagebuch.ausZutat(heute, Mahlzeit.MITTAGESSEN, "z-reis", zahl("100"), MeasureUnit.GRAM))
        assertNotNull(tagebuch.ausZutat(heute.minusDays(1), Mahlzeit.FRUEHSTUECK, "z-reis", zahl("100"), MeasureUnit.GRAM))

        val gespeichert = assertNotNull(repo.ausMahlzeit(heute, Mahlzeit.FRUEHSTUECK, "  Mein   Frühstück "))
        assertEquals("Mein Frühstück", gespeichert.name)
        val v = assertNotNull(db.mahlzeitVorlageDao().nachId(gespeichert.id))
        assertEquals("Mein Frühstück", v.name)
        assertEquals("FRUEHSTUECK", v.mahlzeit)
        assertEquals(jetzt, v.createdAt)
        assertEquals(jetzt, v.updatedAt)
        assertEquals(
            listOf(
                VorlagePosition(art = "ZUTAT", name = "Reis", zutatId = "z-reis", menge = "60", einheit = "GRAM"),
                VorlagePosition(art = "REZEPT", name = "Reispfanne", rezeptId = "r1", portionen = "0.5"),
                VorlagePosition(
                    art = "FREI", name = "Kaffee mit Milch", menge = "200", einheit = "MILLILITER",
                    werte = mapOf(
                        "kj" to "150.5", "eiweiss" to "2", "kohlenhydrate" to "3", "fett" to "1.5", "zucker" to "3",
                        "ballaststoffe" to "0", "salz" to "0.1", "calcium" to "120",
                    ),
                    herkunft = "NAEHRWERTTABELLE", herkunftCode = "4001", zuckerVollstaendig = true,
                ),
                VorlagePosition(art = "REZEPT", name = "Reispfanne", rezeptId = "r1", portionen = "1"),
            ),
            v.positionen,
        )
    }

    @Test
    fun ohneNamenOderOhneEintraegeKeineVorlage() = runTest {
        db.tagebuchDao().upsert(kaffee)
        assertNull(repo.ausMahlzeit(heute, Mahlzeit.FRUEHSTUECK, ""))
        assertNull(repo.ausMahlzeit(heute, Mahlzeit.FRUEHSTUECK, "   "))
        assertNull(repo.ausMahlzeit(heute, Mahlzeit.ABENDESSEN, "Abendbrot"))
        assertNull(repo.ausMahlzeit(heute.plusDays(1), Mahlzeit.FRUEHSTUECK, "Morgen"))
        assertTrue(db.mahlzeitVorlageDao().alle().isEmpty())
    }

    @Test
    fun hoechstensFuenfzigPositionen() = runTest {
        repeat(PayloadValidator.MAX_VORLAGE_POSITIONEN + 1) { i ->
            db.tagebuchDao().upsert(kaffee.copy(id = "t$i", name = "Kaffee $i", createdAt = i.toLong(), updatedAt = i.toLong()))
        }
        val v = assertNotNull(db.mahlzeitVorlageDao().nachId(assertNotNull(repo.ausMahlzeit(heute, Mahlzeit.FRUEHSTUECK, "Viel")).id))
        assertEquals(PayloadValidator.MAX_VORLAGE_POSITIONEN, v.positionen.size)
        assertEquals("Kaffee 0", v.positionen.first().name)
    }

    @Test
    fun eintragenRechnetAusHeutigemKatalogUndHaeltReihenfolge() = runTest {
        db.bestand()
        db.mahlzeitVorlageDao().upsert(
            vorlage(
                "v1", "Mein Frühstück", Mahlzeit.FRUEHSTUECK,
                VorlagePosition(art = "ZUTAT", name = "Reis (alt)", zutatId = "z-reis", menge = "60", einheit = "GRAM"),
                VorlagePosition(art = "REZEPT", name = "Reispfanne", rezeptId = "r1", portionen = "0.5"),
                VorlagePosition(
                    art = "FREI", name = "Kaffee mit Milch", menge = "200", einheit = "MILLILITER",
                    werte = mapOf("kj" to "150.5", "eiweiss" to "2", "zucker" to "3", "salz" to "0.1", "calcium" to "120", "omega3" to "1"),
                    herkunft = "NAEHRWERTTABELLE", zuckerVollstaendig = true,
                ),
            ),
        )
        // Der Katalog hat sich seit dem Anlegen geändert: es zählt der heutige Stand (ADR 0007)
        val reis = assertNotNull(db.zutatDao().nachId("z-reis"))
        db.zutatDao().upsert(reis.copy(energyKj = zahl("1000"), nutrientSource = "BLS 4.0 (MRI): Reis", herkunftCode = "C350000"))

        val ergebnis = assertNotNull(repo.eintragen("v1", heute, Mahlzeit.MITTAGESSEN))
        assertEquals(0, ergebnis.uebersprungen)
        assertEquals(3, ergebnis.ids.size)
        val e = ergebnis.ids.map { assertNotNull(db.tagebuchDao().nachId(it)) }
        assertEquals(listOf(jetzt, jetzt + 1, jetzt + 2), e.map { it.createdAt })
        assertEquals(e.map { it.createdAt }, e.map { it.updatedAt })
        assertTrue(e.all { it.datum == heute && it.mahlzeit == "MITTAGESSEN" })
        assertEquals(e.map { it.id }, db.tagebuchDao().amTag(heute).first().map { it.id })

        val (zutat, rezept, frei) = e
        assertEquals(TagebuchArt.ZUTAT, zutat.art)
        assertEquals("Reis", zutat.name)
        assertEquals(0, zahl("600").compareTo(zutat.energieKj))
        assertEquals(NaehrwertHerkunft.BLS, zutat.herkunft)
        assertEquals("C350000", zutat.herkunftCode)
        assertEquals(zahl("60"), zutat.menge)
        assertEquals(MeasureUnit.GRAM, zutat.einheit)
        assertEquals(TagebuchArt.REZEPT, rezept.art)
        assertEquals("r1", rezept.rezeptId)
        // 400 g Reis zu 1000 kJ/100 g für 2 Portionen, davon eine halbe
        assertEquals(0, zahl("1000").compareTo(rezept.energieKj))
        assertEquals(zahl("0.5"), rezept.portionen)
        assertEquals(NaehrwertHerkunft.REZEPT, rezept.herkunft)

        assertEquals(TagebuchArt.FREI, frei.art)
        assertEquals("Kaffee mit Milch", frei.name)
        assertEquals(zahl("150.5"), frei.energieKj)
        assertTrue(frei.vollstaendig)
        assertEquals(zahl("2"), frei.eiweiss)
        assertNull(frei.fett)
        assertEquals(zahl("3"), frei.zucker)
        assertTrue(frei.zuckerVollstaendig)
        assertEquals(zahl("0.1"), frei.salz)
        assertNull(frei.ballaststoffe)
        assertEquals(ZusatzNaehrwerte(calcium = zahl("120")), frei.zusatz)
        assertEquals(NaehrwertHerkunft.NAEHRWERTTABELLE, frei.herkunft)
        assertEquals(zahl("200"), frei.menge)
        assertEquals(MeasureUnit.MILLILITER, frei.einheit)
        assertNull(frei.planEintragId)
    }

    @Test
    fun eintragenUeberspringtWasFehltOderNichtRechnet() = runTest {
        db.bestand()
        db.zutatDao().upsert(ZutatEntity(id = "z-leer", canonicalName = "Wasser", createdAt = 1, updatedAt = 1))
        db.mahlzeitVorlageDao().upsert(
            vorlage(
                "v1", "Reste", Mahlzeit.ABENDESSEN,
                VorlagePosition(art = "ZUTAT", name = "Gelöscht", zutatId = "z-weg", menge = "50", einheit = "GRAM"),
                VorlagePosition(art = "ZUTAT", name = "Reis", zutatId = "z-reis", menge = "100", einheit = "GRAM"),
                VorlagePosition(art = "REZEPT", name = "Gelöscht", rezeptId = "r-weg", portionen = "1"),
                // Reis hat kein Stückgewicht: die Menge ist nicht zu rechnen
                VorlagePosition(art = "ZUTAT", name = "Reis", zutatId = "z-reis", menge = "2", einheit = "PIECE"),
                // Eine Zutat ganz ohne Werte kommt wie beim einzelnen Eintragen, nur unvollständig
                VorlagePosition(art = "ZUTAT", name = "Wasser", zutatId = "z-leer", menge = "250", einheit = "MILLILITER"),
                VorlagePosition(art = "NEU", name = "Von einer neueren App"),
                VorlagePosition(art = "FREI", name = "Apfel", werte = mapOf("kj" to "200")),
            ),
        )
        val ergebnis = assertNotNull(repo.eintragen("v1", heute, Mahlzeit.ABENDESSEN))
        assertEquals(4, ergebnis.uebersprungen)
        val e = ergebnis.ids.map { assertNotNull(db.tagebuchDao().nachId(it)) }
        assertEquals(listOf("Reis", "Wasser", "Apfel"), e.map { it.name })
        assertEquals(listOf(jetzt, jetzt + 1, jetzt + 2), e.map { it.createdAt })
        assertNull(e[1].energieKj)
        assertFalse(e[1].vollstaendig)
        // Freier Eintrag ohne Menge: ohne Menge und Einheit
        assertNull(e[2].menge)
        assertNull(e[2].einheit)
        assertEquals(3, db.tagebuchDao().alle().size)

        assertNull(repo.eintragen("gibt-es-nicht", heute, Mahlzeit.ABENDESSEN))
    }

    @Test
    fun alleNachMahlzeitUndName() = runTest {
        listOf(
            vorlage("a", "Zwischendurch", Mahlzeit.SNACK),
            vorlage("b", "Brotzeit", Mahlzeit.ABENDESSEN),
            vorlage("c", "Äpfel und Nüsse", Mahlzeit.SNACK),
            vorlage("d", "müsli", Mahlzeit.FRUEHSTUECK),
            vorlage("e", "Brot", Mahlzeit.FRUEHSTUECK),
            vorlage("f", "Kantine", Mahlzeit.MITTAGESSEN),
        ).forEach { db.mahlzeitVorlageDao().upsert(it) }
        // Reihenfolge des Tages: Frühstück, Mittag, Snack, Abend; Namen nach deutscher Sortierung
        assertEquals(listOf("e", "d", "f", "c", "a", "b"), repo.alle().first().map { it.id })
    }

    @Test
    fun umbenennenUndLoeschen() = runTest {
        db.mahlzeitVorlageDao().upsert(vorlage("v1", "Frühstück", Mahlzeit.FRUEHSTUECK))
        assertTrue(repo.umbenennen("v1", "  Sonntagsfrühstück "))
        val umbenannt = assertNotNull(db.mahlzeitVorlageDao().nachId("v1"))
        assertEquals("Sonntagsfrühstück", umbenannt.name)
        assertEquals(jetzt, umbenannt.updatedAt)
        assertFalse(repo.umbenennen("v1", " "))
        assertFalse(repo.umbenennen("v2", "Gibt es nicht"))
        assertEquals("Sonntagsfrühstück", db.mahlzeitVorlageDao().nachId("v1")?.name)

        assertEquals(umbenannt, repo.loeschen("v1"))
        assertNull(db.mahlzeitVorlageDao().nachId("v1"))
        assertNull(repo.loeschen("v1"))
    }

    /** Der Tipp an der Mahlzeitkarte trägt nur in eine leere Mahlzeit ein: Ein schneller zweiter Tipp trägt nichts doppelt ein. */
    @Test
    fun nurInLeereTraegtNichtsDoppeltEin() = runTest {
        db.bestand()
        db.mahlzeitVorlageDao().upsert(
            vorlage("v1", "Mittag", Mahlzeit.MITTAGESSEN, VorlagePosition(art = "ZUTAT", name = "Reis", zutatId = "z-reis", menge = "100", einheit = "GRAM")),
        )
        val erstes = assertNotNull(repo.eintragen("v1", heute, Mahlzeit.MITTAGESSEN, nurInLeere = true))
        assertEquals(1, erstes.ids.size)
        assertFalse(erstes.mahlzeitBelegt)
        assertEquals(VorlageEingetragen(emptyList(), 0, mahlzeitBelegt = true), repo.eintragen("v1", heute, Mahlzeit.MITTAGESSEN, nurInLeere = true))
        assertEquals(1, db.tagebuchDao().alle().size)

        // Eine unbekannte Mahlzeit (neuere App) gilt als Snack, wie in der Anzeige
        db.tagebuchDao().upsert(kaffee.copy(id = "t-brunch", mahlzeit = "BRUNCH"))
        assertTrue(assertNotNull(repo.eintragen("v1", heute, Mahlzeit.SNACK, nurInLeere = true)).mahlzeitBelegt)
        // Andere Mahlzeit oder ohne die Prüfung (Erfassen): eingetragen
        assertEquals(1, assertNotNull(repo.eintragen("v1", heute, Mahlzeit.ABENDESSEN, nurInLeere = true)).ids.size)
        assertEquals(1, assertNotNull(repo.eintragen("v1", heute, Mahlzeit.MITTAGESSEN)).ids.size)
        assertEquals(4, db.tagebuchDao().alle().size)
    }

    /** Ein freier Eintrag aus der Vorlage gleicht dem Eintrag, aus dem sie entstand – wie bei „Wie gestern“. */
    @Test
    fun freiePositionBehaeltAlleAngaben() = runTest {
        val geschaetzt = kaffee.copy(
            id = "t-teller", name = "Teller Nudeln", art = TagebuchArt.FREI, herkunft = NaehrwertHerkunft.KI_SCHAETZUNG,
            herkunftCode = "C123", geschaetzt = true, vollstaendig = false, zuckerVollstaendig = false, unvollstaendig = "vitaminD,calcium",
        )
        db.tagebuchDao().upsert(geschaetzt)
        val id = assertNotNull(repo.ausMahlzeit(heute, Mahlzeit.FRUEHSTUECK, "Teller")).id
        val neu = assertNotNull(db.tagebuchDao().nachId(assertNotNull(repo.eintragen(id, heute.plusDays(1), Mahlzeit.FRUEHSTUECK)).ids.single()))
        val wieGestern = assertNotNull(db.tagebuchDao().nachId(TagebuchRepository(db) { jetzt }.wieAm(heute, heute.plusDays(2), Mahlzeit.FRUEHSTUECK).single()))
        assertEquals(wieGestern.copy(id = neu.id, datum = neu.datum), neu)
        assertEquals(geschaetzt.copy(id = neu.id, datum = neu.datum, createdAt = jetzt, updatedAt = jetzt), neu)
    }

    /**
     * Ein Zutat- oder Rezept-Eintrag, der sich aus dem Katalog nicht wieder rechnen ließe, wird als freie Position mit
     * seinen festgehaltenen Werten gespeichert, statt beim Eintragen verloren zu gehen.
     */
    @Test
    fun nichtRechenbaresWirdFreiGespeichert() = runTest {
        db.bestand()
        val reis = TagebuchEintragEntity(
            id = "t1", datum = heute, mahlzeit = Mahlzeit.MITTAGESSEN.name, art = TagebuchArt.ZUTAT, name = "Reis", zutatId = "z-reis",
            menge = zahl("100"), einheit = MeasureUnit.GRAM, energieKj = zahl("1500"), herkunft = NaehrwertHerkunft.BLS, herkunftCode = "C350000",
            createdAt = 10, updatedAt = 10,
        )
        listOf(
            // Rechenbar: bleibt Zutat
            reis,
            // Zutat gelöscht
            reis.copy(id = "t2", name = "Basmati", zutatId = "z-weg", createdAt = 11, updatedAt = 11),
            // Reis hat kein Stückgewicht
            reis.copy(id = "t3", menge = zahl("2"), einheit = MeasureUnit.PIECE, energieKj = zahl("2000"), createdAt = 12, updatedAt = 12),
            // Ohne Menge
            reis.copy(id = "t4", menge = null, einheit = null, energieKj = zahl("300"), createdAt = 13, updatedAt = 13),
            // Rezept gelöscht; ein vorhandenes bleibt Rezept
            TagebuchEintragEntity(
                id = "t5", datum = heute, mahlzeit = Mahlzeit.MITTAGESSEN.name, art = TagebuchArt.REZEPT, name = "Alte Pfanne", rezeptId = "r-weg",
                portionen = zahl("1"), energieKj = zahl("900"), herkunft = NaehrwertHerkunft.REZEPT, createdAt = 14, updatedAt = 14,
            ),
            TagebuchEintragEntity(
                id = "t6", datum = heute, mahlzeit = Mahlzeit.MITTAGESSEN.name, art = TagebuchArt.REZEPT, name = "Reispfanne", rezeptId = "r1",
                portionen = zahl("1"), energieKj = zahl("3000"), createdAt = 15, updatedAt = 15,
            ),
        ).forEach { db.tagebuchDao().upsert(it) }

        val id = assertNotNull(repo.ausMahlzeit(heute, Mahlzeit.MITTAGESSEN, "Mittag")).id
        assertEquals(
            listOf(
                VorlagePosition(art = "ZUTAT", name = "Reis", zutatId = "z-reis", menge = "100", einheit = "GRAM"),
                VorlagePosition(
                    art = "FREI", name = "Basmati", menge = "100", einheit = "GRAM", werte = mapOf("kj" to "1500"), herkunft = "BLS",
                    herkunftCode = "C350000",
                ),
                VorlagePosition(
                    art = "FREI", name = "Reis", menge = "2", einheit = "PIECE", werte = mapOf("kj" to "2000"), herkunft = "BLS", herkunftCode = "C350000",
                ),
                VorlagePosition(art = "FREI", name = "Reis", werte = mapOf("kj" to "300"), herkunft = "BLS", herkunftCode = "C350000"),
                VorlagePosition(art = "FREI", name = "Alte Pfanne", werte = mapOf("kj" to "900"), herkunft = "REZEPT"),
                VorlagePosition(art = "REZEPT", name = "Reispfanne", rezeptId = "r1", portionen = "1"),
            ),
            assertNotNull(db.mahlzeitVorlageDao().nachId(id)).positionen,
        )
        val ergebnis = assertNotNull(repo.eintragen(id, heute.plusDays(1), Mahlzeit.MITTAGESSEN))
        assertEquals(VorlageEingetragen(ergebnis.ids, 0), ergebnis)
        val e = ergebnis.ids.map { assertNotNull(db.tagebuchDao().nachId(it)) }
        assertEquals(listOf("1500", "1500", "2000", "300", "900", "3000"), e.map { it.energieKj?.stripTrailingZeros()?.toPlainString() })
    }

    @Test
    fun vorlageUndEintraegeGehenBeiAktivemSyncInDieOutbox() = runTest {
        db.syncDao().upsertZustand(SyncZustandEntity(active = true))
        db.tagebuchDao().upsert(kaffee)
        val id = assertNotNull(repo.ausMahlzeit(heute, Mahlzeit.FRUEHSTUECK, "Kaffee")).id
        val neu = assertNotNull(repo.eintragen(id, heute.plusDays(1), Mahlzeit.FRUEHSTUECK)).ids.single()
        val outbox = db.syncDao().outbox().map { it.type to it.recordId }.toSet()
        assertTrue("mahlzeit_vorlage" to id in outbox, outbox.toString())
        assertTrue("tagebuch_eintrag" to neu in outbox, outbox.toString())
    }

    @Test
    fun jsonSpalteIgnoriertUnbekannteFelder() {
        val positionen = VorlagePosition.ausJson("""[{"art":"FREI","name":"Tee","werte":{"kj":"4"},"spaeter":true}]""")
        assertEquals(listOf(VorlagePosition(art = "FREI", name = "Tee", werte = mapOf("kj" to "4"))), positionen)
        assertEquals("""[{"art":"FREI","name":"Tee","werte":{"kj":"4"}}]""", VorlagePosition.alsJson(positionen))
    }

    /** Kaputtes JSON in der Spalte lässt die Flows nicht abstürzen: Die Vorlage hat dann keine Positionen. */
    @Test
    fun kaputteSpalteErgibtLeerePositionen() = runTest {
        assertEquals(emptyList(), Converters().zuPositionen("""[{"art":"FREI""""))
        assertEquals(emptyList(), Converters().zuPositionen("kein JSON"))
        db.mahlzeitVorlageDao().upsert(vorlage("v1", "Kaputt", Mahlzeit.SNACK, VorlagePosition(art = "FREI", name = "Tee")))
        db.openHelper.writableDatabase.execSQL("UPDATE mahlzeit_vorlage SET positionen = '[{' WHERE id = 'v1'")
        assertEquals(emptyList(), repo.alle().first().single().positionen)
        assertEquals(VorlageEingetragen(emptyList(), 0), repo.eintragen("v1", heute, Mahlzeit.SNACK))
    }
}
