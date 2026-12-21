package de.foody.feature.heute

import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.data.heute.ArtikelKurz
import de.foody.core.data.heute.GeplanteMahlzeit
import de.foody.core.data.heute.OffenerEinkauf
import de.foody.core.designsystem.komponenten.SyncAnzeige
import de.foody.domain.Mahlzeit
import de.foody.domain.MeasureUnit
import de.foody.domain.NaehrwertHerkunft
import de.foody.domain.Summe
import de.foody.domain.TagebuchArt
import de.foody.feature.heute.tagebuch.TagAbschnitt
import de.foody.feature.heute.tagebuch.TagZustand
import de.foody.feature.heute.tagebuch.VorlageKurz
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Erfundene Daten für Bild- und Screenshot-Tests (keine echten Rezepte). */
val BEISPIEL_TAG: LocalDate = LocalDate.of(2026, 10, 24)

fun beispielGeplant(bild: String? = null) = GeplanteMahlzeit(
    planEintragId = "p1", datum = BEISPIEL_TAG, slot = "ABENDESSEN", rezeptId = "r1", titel = "Ofengemüse mit Feta und Kräuterquark",
    portionen = 2, kcalJePortion = 540, zeitMinuten = 45, bild = bild, gekocht = false,
)

fun beispielZustand(bild: String? = null) = HeuteZustand(
    datum = BEISPIEL_TAG,
    naechste = NaechsteMahlzeit(beispielGeplant(bild), morgen = false),
    inspiration = null,
    tagebuch = TagebuchHeute(
        summe = Summe(kcal = 860, eiweiss = 42, kohlenhydrate = 96, fett = 31, vollstaendig = true, zucker = 32, zuckerVollstaendig = true),
        ziel = 2000,
        mahlzeiten = listOf(
            MahlzeitAbschnitt(Mahlzeit.FRUEHSTUECK, listOf(EintragKurz("e1", "Haferflocken mit Apfel", 380, true, uhrzeit = LocalTime.of(7, 30))), emptyList()),
            MahlzeitAbschnitt(Mahlzeit.MITTAGESSEN, listOf(EintragKurz("e2", "Linsensuppe", 480, true, uhrzeit = LocalTime.of(12, 40))), emptyList()),
            MahlzeitAbschnitt(Mahlzeit.SNACK, emptyList(), emptyList()),
            MahlzeitAbschnitt(Mahlzeit.ABENDESSEN, emptyList(), listOf(beispielGeplant(bild))),
        ),
    ),
    einkauf = OffenerEinkauf(
        listeId = "l1", anzahl = 9,
        artikel = listOf(
            ArtikelKurz("Paprika", "3 Stk."), ArtikelKurz("Feta", "200 g"), ArtikelKurz("Zucchini", "500 g"),
            ArtikelKurz("Kräuterquark", "250 g"), ArtikelKurz("Rote Linsen", "300 g"), ArtikelKurz("Zitrone", "1 Stk."),
        ),
    ),
    sync = SyncAnzeige.Synchron,
    datenbankLeer = false,
    // Mit Modell: Die Szenen zeigen beide Sofort-Wege, „Scannen“ und „Foto“
    fotoMoeglich = true,
)

val KEINE_AKTIONEN = HeuteAktionen({ _, _ -> }, {}, {}, {}, {}, {}, {}, {}, {})

private fun eintrag(
    id: String,
    m: Mahlzeit,
    name: String,
    kj: String,
    art: TagebuchArt = TagebuchArt.FREI,
    um: LocalTime,
    zucker: String? = null,
    herkunft: NaehrwertHerkunft? = null,
) = TagebuchEintragEntity(
    id = id, datum = BEISPIEL_TAG, mahlzeit = m.name, art = art, name = name, energieKj = BigDecimal(kj),
    portionen = if (art == TagebuchArt.REZEPT) BigDecimal.ONE else null,
    menge = if (art == TagebuchArt.ZUTAT) BigDecimal("150") else null, einheit = if (art == TagebuchArt.ZUTAT) MeasureUnit.GRAM else null,
    createdAt = BEISPIEL_TAG.atTime(um).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), updatedAt = 1,
    zucker = zucker?.let(::BigDecimal), zuckerVollstaendig = zucker != null,
    herkunft = herkunft, geschaetzt = herkunft == NaehrwertHerkunft.KI_SCHAETZUNG,
)

/**
 * Der Beispieltag aus „Alle Einträge“: Einträge um 7:30 (Foto geschätzt, ohne Makros), 12:40 (Rezept) und 16:05
 * (Walnüsse aus dem BLS, ohne Zucker), Abendessen leer. Makros und Zucker sind daher Untergrenzen.
 */
fun beispielTagZustand() = TagZustand(
    datum = BEISPIEL_TAG,
    summe = Summe(
        kcal = 1_420, eiweiss = 68, kohlenhydrate = 160, fett = 52, vollstaendig = false, zucker = 20, zuckerVollstaendig = false,
        eiweissVollstaendig = false, kohlenhydrateVollstaendig = false, fettVollstaendig = false,
    ),
    ziel = 2000,
    abschnitte = listOf(
        TagAbschnitt(Mahlzeit.FRUEHSTUECK, listOf(eintrag("e1", Mahlzeit.FRUEHSTUECK, "Haferflocken mit Apfel und Zimt", "1590", um = LocalTime.of(7, 30), zucker = "14", herkunft = NaehrwertHerkunft.KI_SCHAETZUNG))),
        TagAbschnitt(Mahlzeit.MITTAGESSEN, listOf(eintrag("e2", Mahlzeit.MITTAGESSEN, "Linsensuppe", "2008", TagebuchArt.REZEPT, LocalTime.of(12, 40), zucker = "6", herkunft = NaehrwertHerkunft.REZEPT))),
        TagAbschnitt(Mahlzeit.SNACK, listOf(eintrag("e3", Mahlzeit.SNACK, "Walnüsse", "1300", TagebuchArt.ZUTAT, LocalTime.of(16, 5), herkunft = NaehrwertHerkunft.BLS))),
        TagAbschnitt(Mahlzeit.ABENDESSEN, emptyList(), wieAm = BEISPIEL_TAG.minusDays(1), vorlagen = listOf(VorlageKurz("v1", "Mein Abendbrot"))),
    ),
)

/** Der Beispieltag für die rechte Spalte auf dem Tablet. */
fun beispielHeuteTag(
    onAendern: (TagebuchEintragEntity) -> Unit = {},
    onLoeschen: (TagebuchEintragEntity) -> Unit = {},
) = HeuteTag(beispielTagZustand(), onAendern, onLoeschen)
