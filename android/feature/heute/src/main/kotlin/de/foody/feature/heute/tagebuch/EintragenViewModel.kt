package de.foody.feature.heute.tagebuch

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.foody.core.data.bls.BlsNachschlag
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.db.LetzteMenge
import de.foody.core.data.db.OffProduktEntity
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.data.db.ZutatEntity
import de.foody.core.data.heute.HeuteRepository
import de.foody.core.data.suche.SuchLuecken
import de.foody.core.data.tagebuch.LetzteMengen
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.core.data.tagebuch.naehrwerte
import de.foody.core.data.tagebuch.zuletztKandidaten
import de.foody.core.data.tagebuch.zuletztUndOft
import de.foody.core.data.vorlagen.VorlagenRepository
import de.foody.core.data.zutaten.OffProdukte
import de.foody.core.data.zutaten.Packungswerte
import de.foody.core.data.zutaten.ZutatErgebnis
import de.foody.core.data.zutaten.ZutatenRepository
import de.foody.core.data.zutaten.nameBereinigt
import de.foody.core.data.zutaten.packung
import de.foody.core.data.zutaten.zahlAus
import de.foody.core.data.zutaten.zahlText
import de.foody.core.designsystem.SolangeAppOffen
import de.foody.core.erkennung.ErkennungEinstellung
import de.foody.core.erkennung.ErkennungLauf
import de.foody.core.erkennung.FotoGedaechtnis
import de.foody.core.erkennung.MahlzeitErkenner
import de.foody.core.scan.Markensuche
import de.foody.core.scan.PackungScan
import de.foody.core.scan.ProduktSuche
import de.foody.core.scan.ScanAusgang
import de.foody.core.scan.ScanLauf
import de.foody.domain.BlsDichte
import de.foody.domain.BlsTreffer
import de.foody.domain.FotoAnweisung
import de.foody.domain.FotoVorschlag
import de.foody.domain.Mahlzeit
import de.foody.domain.MeasureUnit
import de.foody.domain.Nutrient
import de.foody.domain.NutrientBasis
import de.foody.domain.Packungsgroesse
import de.foody.domain.StueckSchaetzung
import de.foody.domain.Suchrang
import de.foody.domain.Tagebuch
import de.foody.domain.TagebuchArt
import de.foody.feature.heute.mahlzeitNachUhrzeit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

private val SCHRITT = BigDecimal("0.5")

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class EintragenViewModel @Inject constructor(
    /** Eingaben, Auftrag und Scan-Knopf überstehen damit ein Prozessende (etwa während das Kamerafoto entsteht). */
    private val gespeichert: SavedStateHandle,
    heute: HeuteRepository,
    private val tagebuch: TagebuchRepository,
    db: FoodyDatenbank,
    scan: PackungScan,
    erkenner: MahlzeitErkenner,
    erkennung: ErkennungEinstellung,
    /** Eigene Korrekturen nach einem Foto (Phase 6): nachschlagen beim Vorschlag, merken beim Speichern. */
    private val gedaechtnis: FotoGedaechtnis,
    bls: BlsNachschlag,
    private val zutatenRepo: ZutatenRepository,
    /** Uhr für die Mahlzeit nach Uhrzeit (aus `DatenModul.uhr`; Tests geben die Uhrzeit beim Öffnen vor). */
    private val uhr: Clock = Clock.systemDefaultZone(),
    /** Markensuche bei Open Food Facts (V5); in Tests ohne Angabe aus. */
    private val markensuche: Markensuche = Markensuche(ProduktSuche { ProduktSuche.Antwort.Offline }, { false }, { 0L }),
) : ViewModel() {
    private val eingaben = gespeichert.getMutableStateFlow(EINGABEN, Eingaben())

    init {
        // Stirbt der Prozess, während der Google-Scanner offen ist, kommt sein Ergebnis nicht mehr an (Rückruf im alten
        // Prozess): wieder am Ausgangspunkt, ohne dass ein späteres „Abbrechen“ die Seite schließt
        if (eingaben.value.sofort == SofortStart.SCANNEN) eingaben.update { it.copy(sofort = null) }
    }

    /**
     * Der Scan-Knopf; Erkennung läuft im viewModelScope weiter, auch wenn gedreht wird. Schon der gelesene Strichcode
     * öffnet Bestätigen ([scanGelesen]), die Packung füllt sich, sobald Katalog bzw. Open Food Facts antworten.
     */
    val scanLauf = ScanLauf(scan, viewModelScope, gespeichert, ::packungUebernehmen, ::imKatalog, ::scanGelesen, ::ohneTreffer)

    init {
        // Ebenso beim Sofort-Start „Nährwerttabelle“, wenn die Kamera nicht offen war (der Prozess starb vor dem Start
        // oder während der Auswertung): Erfassen statt einer leeren Seite oder einer zweiten Kamera
        if (eingaben.value.sofort == SofortStart.TABELLE && scanLauf.zustand.fotoPfad == null) eingaben.update { it.copy(sofort = null) }
    }

    /** Der Foto-Knopf; die Erkennung läuft im viewModelScope und übersteht Drehen und Prozessende. */
    val fotoLauf = ErkennungLauf(erkenner, viewModelScope, gespeichert, ::fotoUebernehmen)

    /**
     * Foto-Knopf zeigen: Schalter an und Modell auf diesem Gerät (auf dem Tablet ohne Modell nie). `null`, bis die
     * Einstellung gelesen ist: Erfassen hält dann den Platz frei, statt den Knopf zu tauschen.
     */
    val fotoKnopf: StateFlow<Boolean?> = erkennung.sichtbar.stateIn(viewModelScope, SolangeAppOffen, null)

    /** Während des Speicherns und nach Erfolg gesperrt (bis zum nächsten [oeffnen]): ein Doppeltipp legt nichts doppelt an. */
    private val gesperrt = MutableStateFlow(false)

    private val vorlagenRepo = VorlagenRepository(db) { uhr.millis() }

    /** Die Vorlagen der gewählten Mahlzeit (Regel 52), nur ohne Suchtext; ein Tipp trägt sie ein ([vorlageEintragen]). */
    val vorlagen: StateFlow<List<VorlageKurz>> =
        combine(vorlagenRepo.alle(), eingaben) { alle, e ->
            // Eine unbekannte Mahlzeit (neuere App) gilt als Snack, wie bei den Einträgen
            if (e.suche.isNotBlank()) {
                emptyList()
            } else {
                alle.filter { (Mahlzeit.ausText(it.mahlzeit) ?: Mahlzeit.SNACK) == e.mahlzeit }.map { VorlageKurz(it.id, it.name) }
            }
        }.distinctUntilChanged().stateIn(viewModelScope, SolangeAppOffen, emptyList())

    /**
     * Warum die zuletzt angetippte Vorlage nichts eingetragen hat ([vorlageEingetragenText]); `null` vor dem ersten Tipp,
     * nach Erfolg und nach [oeffnen].
     */
    val vorlageMeldung = MutableStateFlow<String?>(null)

    /**
     * Trägt die Vorlage [v] an Tag und Mahlzeit der Seite ein (Regel 52); höchstens einmal. Mit Einträgen schließt die
     * Seite. Ohne Eintrag (alles ausgelassen, Vorlage gelöscht) oder bei einem Fehler bleibt sie offen, zeigt
     * [vorlageMeldung] und gibt die Sperre wieder frei. Das Schreiben läuft zu Ende, auch wenn die Seite gedreht wird.
     */
    fun vorlageEintragen(v: VorlageKurz) {
        if (!gesperrt.compareAndSet(expect = false, update = true)) return
        val e = eingaben.value
        vorlageMeldung.value = null
        viewModelScope.launch {
            var zu = false
            try {
                val r = withContext(NonCancellable) { vorlagenRepo.eintragen(v.id, e.datum, e.mahlzeit) }
                if (r != null && r.ids.isNotEmpty()) {
                    zu = true
                    schliessenKanal.trySend(Unit)
                } else {
                    vorlageMeldung.value = vorlageEingetragenText(v.name, r)
                }
            } catch (c: CancellationException) {
                throw c
            } catch (f: Exception) {
                Log.w("Eintragen", "Vorlage nicht eingetragen", f)
                vorlageMeldung.value = "„${v.name}“: nicht eingetragen"
            } finally {
                if (!zu) gesperrt.value = false
            }
        }
    }

    /** Lücken-Liste (V10, Regel 45): Suchen, nach denen kein Treffer daraus eingetragen wurde. */
    private val luecken = SuchLuecken(db) { uhr.millis() }

    /** Gemerkte Produkte aus Open Food Facts (Regel 46). */
    private val offProdukte = OffProdukte(db) { uhr.millis() }

    /** Während „Als Produkt anlegen“ schreibt: Ein Doppeltipp legt nichts doppelt an. */
    private val legtAn = MutableStateFlow(false)

    /** Einmal gerechnet für Plan und Rezeptsuche; nur solange die Seite offen ist. */
    private val rezepte = heute.rezepteKurz().shareIn(viewModelScope, SolangeAppOffen, replay = 1)

    /** Heutige, noch nicht eingetragene Plan-Einträge des gewählten Tags. */
    private val offenerPlan = eingaben.map { it.datum }.distinctUntilChanged().flatMapLatest { tag ->
        combine(heute.planHeuteUndMorgen(tag, rezepte), tagebuch.amTag(tag)) { plan, eintraege ->
            val uebernommen = eintraege.mapNotNull { it.planEintragId }.toSet()
            plan.filter { it.datum == tag && it.planEintragId !in uebernommen }
        }
    }

    private val zutatDao = db.zutatDao()

    /** Der ganze Katalog, auch für den Stückgewicht-Vorschlag. */
    private val katalog = zutatDao.alleFlow().stateIn(viewModelScope, SolangeAppOffen, emptyList())

    /** Gemerkte Produkte von Open Food Facts, einmal gelesen für Suche und Packungsgrößen. */
    private val gemerkteProdukte = offProdukte.alle().shareIn(viewModelScope, SolangeAppOffen, replay = 1)

    /** Packungsgrößen nach Strichcode; ein neu gemerktes Produkt ohne Größe rechnet den Katalog nicht neu. */
    private val packungsgroessen = gemerkteProdukte
        .map { off -> off.mapNotNull { p -> p.packungsgroesse?.let { p.id to it } }.toMap() }
        .stateIn(viewModelScope, SolangeAppOffen, emptyMap())

    /** Katalog für die Suche: alle Zutaten, gescannte Produkte (mit Strichcode) eingeschlossen. */
    private val katalogSicht = combine(katalog, tagebuch.anzahlJeZutat(), packungsgroessen) { z, oft, groessen ->
        KatalogSicht(
            zutaten = z.sortedBy { it.canonicalName.lowercase() }.map { ZutatKurz(it.id, it.canonicalName) },
            nachId = z.associateBy { it.id },
            oft = oft,
            packungsgroessen = groessen,
        )
    }.shareIn(viewModelScope, SolangeAppOffen, replay = 1)

    /** Menge und Einheit vom letzten Mal (Regel 47); lebt mit [zustand] (über [planUndZuletzt]). */
    private val letzteMengen = tagebuch.letzteMengen().stateIn(viewModelScope, SolangeAppOffen, LetzteMengen())

    /**
     * Kandidaten für „Zuletzt & oft“ (Regel 38): nur, was es noch gibt; zusammen mit dem Geplanten und den Mengen vom
     * letzten Mal, weil `combine` höchstens fünf Flows nimmt.
     */
    private val planUndZuletzt = combine(
        offenerPlan,
        combine(tagebuch.juengste(), rezepte, katalog) { e, r, k ->
            zuletztKandidaten(e, r.keys, k.mapTo(HashSet()) { it.id }, LocalDate.now(uhr))
        },
        eingaben.map { it.suchname }.distinctUntilChanged(),
        letzteMengen,
    ) { plan, kandidaten, suche, _ -> plan to ZuletztSicht(suche, zuletztUndOft(kandidaten, suche)) }

    /**
     * BLS-Treffer zur Suche samt Ersatzwörtern, nur im Schritt Erfassen; läuft im Speicher, bricht bei neuer Eingabe ab.
     */
    private val blsTreffer = eingaben.map { if (it.schritt == EintragenSchritt.ERFASSEN) it.suchname else "" }
        .distinctUntilChanged()
        .mapLatest { s ->
            if (s.isEmpty()) {
                BlsSuchergebnis.LEER
            } else {
                val haupt = bls.gerankt(s, MAX_TREFFER)
                val ersatz = if (haupt.isEmpty()) Suchrang.ersatzWoerter(s).associateWith { bls.gerankt(it, MAX_TREFFER) } else emptyMap()
                BlsSuchergebnis(s, haupt, ersatz)
            }
        }

    /**
     * Markensuche (V5, Regel 46): erst ab [MIN_MARKENSUCHE] Zeichen und wenn [PAUSE_MARKENSUCHE_MS] lang nicht getippt
     * wurde, nur im Schritt Erfassen; neue Eingabe bricht die wartende Suche ab. Gebremst (Grenze erreicht) versucht sie
     * es alle [GEBREMST_WARTEN_MS] wieder. Behält die letzte Antwort; ohne neue Treffer (offline, gebremst) auch deren
     * Treffer.
     */
    private val offSicht = combine(
        gemerkteProdukte.map { l -> l.map(OffProduktEntity::packung) },
        eingaben.map { if (it.schritt == EintragenSchritt.ERFASSEN) it.suchname else "" }
            .distinctUntilChanged()
            .transformLatest { s ->
                if (s.length < MIN_MARKENSUCHE) return@transformLatest
                delay(PAUSE_MARKENSUCHE_MS)
                while (true) {
                    val antwort = markensuche.suchen(s)
                    emit(OffSuchergebnis.aus(s, antwort))
                    if (antwort != ProduktSuche.NamenAntwort.Gebremst) break
                    delay(GEBREMST_WARTEN_MS)
                }
            }
            .runningFold(OffSuchergebnis.LEER) { alt, neu -> if (neu.hinweis != null) neu.copy(treffer = alt.treffer) else neu },
        ::OffSicht,
    )

    /** Rezeptvorschläge, einmal gerechnet für Suche und Zustand. */
    private val vorschlaege = heute.rezeptVorschlaege(rezepte).shareIn(viewModelScope, SolangeAppOffen, replay = 1)

    /** Treffer der Suche; rechnet nur bei neuem Suchtext, Katalog, Rezept oder BLS-Ergebnis, nicht bei jeder Eingabe. */
    private val suchTreffer = combine(
        eingaben.map { it.suchname }.distinctUntilChanged(), vorschlaege, katalogSicht, blsTreffer, offSicht, ::suchtreffer,
    )

    /**
     * Startet mit den gesicherten Eingaben, bevor die Listen da sind: Nach einem Prozessende in Bestätigen blitzt so
     * nicht erst Erfassen auf.
     */
    val zustand: StateFlow<EintragenZustand> =
        combine(eingaben, vorschlaege, katalogSicht, planUndZuletzt, suchTreffer) { e, rezepte, k, (plan, zuletzt), treffer ->
            // „Zuletzt & oft“ filtert beim Tippen mit; was dort steht, steht nicht noch einmal darunter
            val schonDa = if (zuletzt.suche.isEmpty()) emptySet() else zuletzt.eintraege.mapNotNullTo(HashSet()) { it.zutatId ?: it.rezeptId }
            EintragenZustand(
                eingaben = e,
                rezepte = treffer.rezepte.filterNot { it.id in schonDa },
                lebensmittel = treffer.lebensmittel.filterNot { it.zutatId != null && it.zutatId in schonDa },
                plan = plan,
                produkt = if (e.weg == EintragenWeg.FREI) produktKnopf(e, k.zutaten) else null,
                ersatzFuer = treffer.ersatzFuer,
                auswahlName = auswahlName(e, rezepte, k.nachId, plan),
                kcalDazu = kcalDazu(e, rezepte, k.nachId, plan),
                einheiten = einheiten(e.zutatId?.let(k.nachId::get)),
                packungsMengen = packungsMengen(e, k),
                stueckGeschaetzt = e.zutatId?.let(k.nachId::get)?.pieceWeightG == null,
                zuletzt = zuletzt.eintraege,
                offHinweis = treffer.offHinweis,
                dublette = if (e.weg == EintragenWeg.FREI && e.produktId == null) dublette(e, k) else null,
            )
        }.stateIn(viewModelScope, SolangeAppOffen, EintragenZustand(eingaben.value, emptyList(), emptyList(), emptyList()))

    val speichernMoeglich: StateFlow<Boolean> =
        combine(eingaben, gesperrt) { e, sperre -> !sperre && gueltig(e) }.stateIn(viewModelScope, SolangeAppOffen, false)

    private var letzterAuftrag: String?
        get() = gespeichert[AUFTRAG]
        set(wert) {
            gespeichert[AUFTRAG] = wert
        }

    private val schliessenKanal = Channel<Unit>(Channel.CONFLATED)

    /** Ein Wert: Der Sofort-Start ist abgebrochen (Kamera oder Scanner ohne Ergebnis), die Seite soll zugehen. */
    val schliessen: Flow<Unit> = schliessenKanal.receiveAsFlow()

    /**
     * Neue Seite: alles zurück, Schritt Erfassen; Mahlzeit aus der angetippten Zeile, sonst nach Uhrzeit. Derselbe
     * [auftrag] erneut (Neuaufbau nach Drehen) lässt die Eingaben stehen; ein neuer bricht eine laufende Fotoerkennung
     * und Packungssuche ab und vergisst die Scan-Meldung. [sofort]: gleich Kamera bzw. Scanner (ohne Play-Dienste
     * bleibt es beim Erfassen).
     */
    fun oeffnen(datum: LocalDate, mahlzeit: Mahlzeit?, uhrzeit: LocalTime = LocalTime.now(uhr), auftrag: String? = null, sofort: SofortStart? = null) {
        if (auftrag != null && auftrag == letzterAuftrag) return
        letzterAuftrag = auftrag
        fotoLauf.abbrechen()
        scanLauf.abbrechen()
        scanLauf.zustand.menueVersuch()
        fotoDateiLoeschen()
        val m = mahlzeit ?: mahlzeitNachUhrzeit(uhrzeit)
        val scannen = sofort == SofortStart.SCANNEN && scanLauf.verfuegbar
        // Scanner und Tabelle brauchen die Play-Dienste; ohne bleibt es beim Erfassen
        val moeglich = sofort == SofortStart.FOTO || scanLauf.verfuegbar
        eingaben.value = Eingaben(
            geoeffnet = true, datum = datum, mahlzeit = m, mahlzeitStart = m, sofort = sofort.takeIf { moeglich },
        )
        gesperrt.value = false
        vorlageMeldung.value = null
        // Beim Sofort-Start keine Tastatur, wenn Erfassen danach (etwa nach einem Fehler der Kamera) erscheint
        sucheFokusOffen = eingaben.value.sofort == null
        tabelleSofortOffen = eingaben.value.sofort == SofortStart.TABELLE
        // Widgets: nur einmal je Auftrag (der Abgleich oben), also nicht erneut nach Drehen oder Prozessende. Die Kamera
        // startet die Seite (sie hält die Launcher), auch ohne Modell: Die Kamera braucht keins, Bestätigen zeigt dann das
        // Vorschaubild, leere Felder und die Meldung der Erkennung.
        if (scannen) scanLauf.strichcode()
        if (sofort == SofortStart.FOTO) fotoLauf.kameraAnfragen() else fotoLauf.kameraAnfrageErledigt()
    }

    private var sucheFokusOffen = false
    private var tabelleSofortOffen = false

    /**
     * Soll die Kamera für die Nährwerttabelle jetzt aufgehen (Sofort-Start, V6)? Einmal je [oeffnen]: nicht wieder nach
     * Drehen; nach einem Prozessende gilt `init`.
     */
    fun tabelleSofortNehmen(): Boolean = tabelleSofortOffen.also { tabelleSofortOffen = false }

    /**
     * Soll die Suche den Fokus bekommen (V6)? Einmal je [oeffnen]: nicht wieder nach Drehen oder „Zurück“ aus Bestätigen,
     * damit eine geschlossene Tastatur zu und die Bildlaufstelle bleibt.
     */
    fun sucheFokusNehmen(): Boolean = sucheFokusOffen.also { sucheFokusOffen = false }

    fun mahlzeit(m: Mahlzeit) = eingaben.update { it.copy(mahlzeit = m) }

    /** Suchtext; aus einem Satz mit Menge („200 Gramm Skyr“) sucht nur der Name, die Menge geht an den Treffer (Regel 60). */
    fun suche(text: String) = eingaben.update { it.copy(suche = text).let { neu -> neu.copy(getippt = neu.gesagt?.name ?: text) } }
    fun rezeptWaehlen(id: String) {
        val titel = zustand.value.rezepte.firstOrNull { it.id == id }?.titel
        eingaben.update { it.bestaetigen().trefferGewaehlt().copy(rezeptId = id, weg = EintragenWeg.REZEPT).mitGesagtenPortionen(titel) }
    }

    fun portionen(text: String) = eingaben.update { it.copy(portionen = text) }

    /** − / + in Schritten von 0,5; nie unter 0,5. */
    fun portionenSchritt(mehr: Boolean) = eingaben.update {
        val alt = zahlAus(it.portionen) ?: BigDecimal.ONE
        it.copy(portionen = zahlText((if (mehr) alt + SCHRITT else alt - SCHRITT).max(SCHRITT)))
    }

    /** Zutat gewählt: mit der gesagten Menge (Regel 60), der vom letzten Mal, sonst 1 Stück bzw. 100 g/ml (Regel 37, 47; [mitZutat]). */
    fun zutatWaehlen(id: String) = eingaben.update {
        it.bestaetigen().trefferGewaehlt().mitZutat(id).copy(weg = EintragenWeg.ZUTAT).mitGesagterMenge(zutatAusKatalog(id))
    }

    private fun zutatAusKatalog(id: String?): ZutatEntity? = katalog.value.firstOrNull { it.id == id }

    /**
     * Die Menge aus dem Satz in der Suche (Regel 60) statt der vorbelegten für die gewählte [zutat]. Sie zählt als
     * vorbelegt: Ein Wechsel der Einheit rechnet sie um. Lässt sie sich nicht rechnen, sagt Bestätigen das ([Eingaben.mengeOffen]).
     */
    private fun Eingaben.mitGesagterMenge(zutat: ZutatEntity?): Eingaben {
        val g = gesagtFuer(zutat?.canonicalName) ?: return this
        val (menge, einheit) = gesagteMenge(g, zutat, zutat?.barcode?.let(packungsgroessen.value::get)) ?: return copy(mengeOffen = mengeText(g))
        return copy(menge = zahlText(menge), einheit = einheit, mengeGetippt = false)
    }

    /** Wie [mitGesagterMenge] für die Packung [p]. */
    private fun Eingaben.mitGesagterPackungsmenge(p: Packungswerte): Eingaben {
        val g = gesagtFuer(pName) ?: return this
        val groesse = p.packungsgroesse ?: p.strichcode?.let(packungsgroessen.value::get)
        val menge = gesagtePackungsmenge(g, packungsEinheit(pBasis), groesse) ?: return copy(mengeOffen = mengeText(g))
        return copy(pMenge = zahlText(menge))
    }

    /** Wie [mitGesagterMenge] für das Rezept [titel] ([gesagtePortionen]). */
    private fun Eingaben.mitGesagtenPortionen(titel: String?): Eingaben {
        val g = gesagtFuer(titel) ?: return this
        val portionen = gesagtePortionen(g) ?: return copy(mengeOffen = mengeText(g))
        return copy(portionen = zahlText(portionen))
    }

    /**
     * „Gibt es schon“ (V9, Regel 49): statt die Packung bzw. die freie Angabe als Produkt anzulegen, die vorhandene
     * Zutat [id] nehmen. Eine getippte Menge bleibt, wenn sich die Zutat in ihrer Einheit (Packung g bzw. ml, frei g)
     * rechnen lässt; eine nur vorbelegte Menge der Packung zählt nicht, dann wie [zutatWaehlen] (Regel 47). Der
     * Strichcode der Packung kommt beim Eintragen an die Zutat ([ZutatenRepository.strichcodeAnhaengen]).
     */
    fun dubletteNehmen(id: String) = eingaben.update { e ->
        val zutat = katalog.value.firstOrNull { it.id == id } ?: return@update e
        val packung = e.packung
        val (menge, einheit) = if (packung != null) e.pMenge to packungsEinheit(e.pBasis) else e.freiMenge to MeasureUnit.GRAM
        val getippt = packung == null || menge.trim() != packungsMenge(packung.strichcode, einheit)
        val gewaehlt = e.trefferGewaehlt().mitZutat(id).copy(
            weg = EintragenWeg.ZUTAT, suche = zutat.canonicalName, packung = null, mengeOffen = null,
            strichcodeNehmen = packung?.strichcode?.takeIf { it.isNotBlank() }, strichcodeFuer = id,
        )
        if (getippt && zahlAus(menge).positiv() && einheit in einheiten(zutat)) {
            // Eine angetippte Packungsgröße zählt auch hier als vorbelegt (Regel 57)
            val angetippt = packungsMengen(Packungsgroesse.lesen(packung?.packungsgroesse)).any { zahlText(it.menge) == menge.trim() }
            gewaehlt.copy(menge = menge.trim(), mengeGetippt = !angetippt, einheit = einheit)
        } else {
            gewaehlt
        }
    }

    /**
     * Die Zutat [id] gewählt (Regel 47): Menge und Einheit vom letzten Mal, sonst 1 Stück (mit Stückgewicht), sonst
     * 100 g bzw. 100 ml nach ihrer Basis.
     */
    private fun Eingaben.mitZutat(id: String): Eingaben {
        val stueckG = stueckVorgabe(id)
        val vorher = letzteMenge(id, stueckG)
        val stueck = katalog.value.firstOrNull { it.id == id }?.let(::startetInStueck) == true
        return copy(
            zutatId = id, stueckG = stueckG,
            einheit = vorher?.einheit ?: if (stueck) MeasureUnit.PIECE else einheitFuer(id),
            menge = vorher?.let { zahlText(it.menge) } ?: if (stueck) "1" else STANDARD_MENGE,
            mengeGetippt = false,
        )
    }

    /**
     * Menge vom letzten Mal für die Zutat [id], wenn ihre Einheit noch rechenbar ist (Stück nur mit Gewicht je Stück
     * [stueckG]); sonst `null`.
     */
    private fun letzteMenge(id: String, stueckG: String): LetzteMenge? = letzteMengen.value.zutat[id]?.takeIf { v ->
        val zutat = katalog.value.firstOrNull { it.id == id }
        v.menge.signum() > 0 && v.einheit in einheiten(zutat) && (v.einheit != MeasureUnit.PIECE || zahlAus(stueckG).positiv())
    }

    /** Gramm je Stück der Zutat [id] als Text: ihr eigenes, sonst nach [name] bzw. ihrem Namen geschätzt, sonst leer. */
    private fun stueckVorgabe(id: String, name: String? = null): String {
        val z = katalog.value.firstOrNull { it.id == id }
        val g = z?.pieceWeightG ?: StueckSchaetzung.gramm(name ?: z?.canonicalName.orEmpty())
        return g?.let(::zahlText).orEmpty()
    }

    /** Einheit der Zutat [id] nach ihrer Basis im Katalog; unbekannt oder ohne Basis g. */
    private fun einheitFuer(id: String): MeasureUnit =
        packungsEinheit(katalog.value.firstOrNull { it.id == id }?.nutrientBasis ?: NutrientBasis.PER_100_G)

    /**
     * Produkt aus Open Food Facts gewählt (Regel 46): merken, dann wie ein Strichcode-Treffer zum Bestätigen mit den
     * Werten der Packung. Scheitert das Merken, lässt es sich trotzdem eintragen.
     */
    fun offWaehlen(p: Packungswerte) {
        packungUebernehmen(p)
        eingaben.update { it.trefferGewaehlt().mitGesagterPackungsmenge(p) }
        viewModelScope.launch {
            try {
                offProdukte.merken(p)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Eintragen", "Produkt nicht gemerkt", e)
            }
        }
    }

    /**
     * BLS-Treffer gewählt: in den Katalog übernehmen (heißt schon eine Zutat so, diese nehmen) und auswählen, mit der
     * gesagten Menge (Regel 60; der Satz bleibt dann in der Suche stehen), der vom letzten Mal, sonst mit Stückgewicht
     * 1 Stück, bei Flüssigem 100 ml, sonst 100 g (Regel 47). Läuft im viewModelScope (übersteht Drehen).
     */
    fun blsWaehlen(t: BlsTreffer): Job = viewModelScope.launch {
        val id = when (val r = zutatenRepo.ausBls(t)) {
            is ZutatErgebnis.Gespeichert -> r.id
            is ZutatErgebnis.NameVergeben -> r.id
            else -> return@launch
        }
        // Gerade erst angelegt, steht sie vielleicht noch nicht in [katalog]; die Menge braucht ihre Einheiten
        val zutat = zutatDao.nachId(id)
        eingaben.update {
            val einheit = when {
                t.stueckG != null -> MeasureUnit.PIECE
                BlsDichte.gProMl(t.lebensmittel) != null -> MeasureUnit.MILLILITER
                else -> MeasureUnit.GRAM
            }
            val stueck = t.stueckG ?: StueckSchaetzung.gramm(t.vorschlagName) ?: StueckSchaetzung.gramm(t.lebensmittel.name)
            val stueckG = stueck?.let(::zahlText).orEmpty()
            val vorher = letzteMenge(id, stueckG)
            it.bestaetigen().trefferGewaehlt().copy(
                zutatId = id, suche = if (it.gesagt == null) t.vorschlagName else it.suche, weg = EintragenWeg.ZUTAT, stueckG = stueckG,
                einheit = vorher?.einheit ?: einheit,
                menge = vorher?.let { v -> zahlText(v.menge) } ?: if (einheit == MeasureUnit.PIECE) "1" else STANDARD_MENGE,
                mengeGetippt = false,
            ).mitGesagterMenge(zutat)
        }
    }

    fun menge(text: String) = eingaben.update { it.copy(menge = text, mengeGetippt = true) }

    /** Andere Einheit; eine nur vorbelegte Menge passt sich an ([mengeFuer]). */
    fun einheit(u: MeasureUnit) = eingaben.update { it.copy(menge = mengeFuer(it, u), einheit = u) }

    /** Packungsgröße angetippt: Menge der Zutat bzw. der gescannten Packung; sie zählt als vorbelegt, damit aus 450 g nicht 450 Stück werden. */
    fun packungsMenge(p: PackungsMenge) {
        val text = zahlText(p.menge)
        if (eingaben.value.weg == EintragenWeg.FREI) {
            pMenge(text)
        } else {
            eingaben.update { it.copy(menge = text, mengeGetippt = false, einheit = p.einheit) }
        }
    }

    fun stueckG(text: String) = eingaben.update { it.copy(stueckG = text) }
    fun freiName(text: String) = produktFeld { it.copy(freiName = text) }
    fun freiKcal(text: String) = produktFeld { it.copy(freiKcal = text) }
    fun freiEiweiss(text: String) = produktFeld { it.copy(freiEiweiss = text) }
    fun freiKh(text: String) = produktFeld { it.copy(freiKh = text) }
    fun freiFett(text: String) = produktFeld { it.copy(freiFett = text) }
    fun freiZucker(text: String) = produktFeld { it.copy(freiZucker = text) }
    fun freiStueckG(text: String) = produktFeld { it.copy(freiStueckG = text) }

    /**
     * Menge in g. Nach einem Foto mit geschätzter Menge rechnet eine neue Menge kcal und Makros um, die noch dem bisher
     * angezeigten Wert gleichen (Regel 29); Getipptes bleibt. Leer oder ungültig rechnet nichts um.
     */
    fun freiMenge(text: String) = produktFeld {
        val stand = it.foto
        val gramm = grammAus(text)
        if (stand?.gramm == null || gramm == null) return@produktFeld it.copy(freiMenge = text)
        val alt = stand.angezeigt
        val neuerStand = stand.copy(gramm = gramm)
        val neu = neuerStand.angezeigt
        fun feld(wert: String, vorher: String, nachher: String) = if (wieImFoto(wert, vorher)) nachher else wert
        it.copy(
            freiMenge = text, freiKcal = feld(it.freiKcal, alt.kcal, neu.kcal), freiEiweiss = feld(it.freiEiweiss, alt.eiweiss, neu.eiweiss),
            freiKh = feld(it.freiKh, alt.kh, neu.kh), freiFett = feld(it.freiFett, alt.fett, neu.fett), foto = neuerStand,
        )
    }

    /** Geplantes gewählt: mit der Mahlzeit des Plans (so speichert es [TagebuchRepository.ausPlan] ohnehin). */
    fun planWaehlen(id: String) {
        val mahlzeit = zustand.value.plan.firstOrNull { it.planEintragId == id }?.let { Mahlzeit.ausText(it.slot) }
        eingaben.update { it.bestaetigen().trefferGewaehlt().copy(planEintragId = id, weg = EintragenWeg.PLAN, mahlzeit = mahlzeit ?: it.mahlzeit) }
    }

    /**
     * Eintrag unter „Zuletzt“ angetippt (Regel 38): Bestätigen wie beim letzten Mal – Rezept mit seinen Portionen, Zutat
     * mit Menge und Einheit, eine Packung ([alsPackung]) wieder als Packung mit ihrer Menge, Freies mit Name, Werten und
     * der Menge in g (Regel 39; eine KI-Schätzung bleibt geschätzt). Eine gesagte Menge geht vor (Regel 60). Datum und
     * Mahlzeit bleiben die der Seite; gespeichert erst mit „Eintragen“.
     */
    fun zuletztWaehlen(id: String) {
        val e = zustand.value.zuletzt.firstOrNull { it.id == id } ?: return
        eingaben.update {
            when (e.art) {
                TagebuchArt.REZEPT ->
                    it.bestaetigen().copy(rezeptId = e.rezeptId, weg = EintragenWeg.REZEPT, portionen = zahlText(e.portionen))
                        .mitGesagtenPortionen(e.name)
                TagebuchArt.ZUTAT -> it.bestaetigen().mitZutat(e.zutatId!!)
                    .copy(weg = EintragenWeg.ZUTAT, menge = zahlText(e.menge), einheit = e.einheit!!).mitGesagterMenge(zutatAusKatalog(e.zutatId))
                TagebuchArt.FREI -> alsPackung(e)?.let { p ->
                    it.erfassenStand().bestaetigen().copy(
                        weg = EintragenWeg.FREI, packung = p, pName = e.name, pBasis = p.basis!!, pMenge = zahlText(e.menge),
                        pKcal = p.kcalText, pEiweiss = p.feldText(Nutrient.PROTEIN_G), pKh = p.feldText(Nutrient.CARBS_G),
                        pFett = p.feldText(Nutrient.FAT_G), pZucker = p.feldText(Nutrient.SUGAR_G),
                    ).mitGesagterPackungsmenge(p)
                } ?: it.erfassenStand().bestaetigen().mitFreiem(e)
            }.trefferGewaehlt()
        }
    }

    /** Der freie Eintrag [e] noch einmal, auf eine gesagte Menge in g umgerechnet, wenn er selbst eine hat (Regel 39, 60). */
    private fun Eingaben.mitFreiem(e: TagebuchEintragEntity): Eingaben {
        val g = gesagtFuer(e.name)
        val alt = e.menge.takeIf { e.einheit == MeasureUnit.GRAM }
        val neu = if (g != null && alt.positiv()) gesagtePackungsmenge(g, MeasureUnit.GRAM, null) else null
        val w = Tagebuch.skaliert(TagebuchArt.ZUTAT, e.naehrwerte(), alt, neu)
        // „ein Cappuccino“ ist der Eintrag, wie er war
        val offen = g != null && neu == null && gesagtePortionen(g)?.compareTo(BigDecimal.ONE) != 0
        return copy(
            weg = EintragenWeg.FREI, freiName = e.name, freiKcal = w.kcal.toString(), freiMenge = zahlText(neu ?: alt),
            freiEiweiss = zehntelText(w.eiweiss), freiKh = zehntelText(w.kohlenhydrate), freiFett = zehntelText(w.fett),
            freiZucker = zehntelText(w.zucker), freiGeschaetzt = e.geschaetzt, mengeOffen = if (offen) mengeText(g) else null,
        )
    }

    /** „Nicht dabei? Frei eintragen“: Bestätigen mit leeren Feldern. */
    fun freiEintragen() = eingaben.update { it.erfassenStand().bestaetigen().copy(weg = EintragenWeg.FREI) }

    /**
     * Foto da (Kamera oder Galerie): Bestätigen auf [EintragenWeg.FREI] mit leeren Feldern, die die Erkennung füllt.
     * [datei], das Kamerafoto, bleibt fürs Vorschaubild, bis „Zurück“ oder das Ende der Seite es löscht.
     */
    fun fotoGemacht(bildUri: String, datei: String?) {
        eingaben.update { it.erfassenStand().bestaetigen().copy(weg = EintragenWeg.FREI, fotoBild = bildUri, fotoDatei = datei) }
        fotoLauf.erkennen(bildUri)
    }

    fun fotoAngabe(text: String) = eingaben.update { it.copy(fotoAngabe = text.take(FotoAnweisung.MAX_HINWEIS)) }

    /** Dasselbe Foto noch einmal, jetzt mit dem, was der Nutzer dazu sagt (Regel 29); ohne Foto oder Hinweis nichts. */
    fun mitHinweisErkennen() {
        val e = eingaben.value
        val bild = e.fotoBild ?: return
        if (e.fotoAngabe.isNotBlank()) fotoLauf.mitHinweis(bild, e.fotoAngabe.trim())
    }

    /** Sofort-Start ohne Kamera-App: Erfassen zeigt die Meldung, statt leer zu bleiben. */
    fun sofortVorbei() = eingaben.update { it.copy(sofort = null) }

    /** Kamera oder Scanner ohne Ergebnis zurück: Beim Sofort-Start geht die Seite zu ([schliessen]), sonst bleibt alles. */
    fun aufnahmeAbgebrochen() {
        if (eingaben.value.sofort == null) return
        eingaben.update { it.copy(sofort = null) }
        schliessenKanal.trySend(Unit)
    }

    /**
     * „Zurück“: aus Bestätigen nach Erfassen (`true`) – Fotoerkennung und Packungssuche brechen ab (eine späte Antwort
     * holt nicht wieder nach Bestätigen), Scan-Meldung und Foto-Angebot sind vergessen, das Kamerafoto wird gelöscht,
     * Wahl, Felder, Packung und Foto sind verworfen; Suche und Datum bleiben, nach Geplantem gilt wieder die Mahlzeit vom
     * Öffnen. In Erfassen `false`: Die Seite geht zu.
     */
    fun zurueck(): Boolean {
        val e = eingaben.value
        if (e.schritt != EintragenSchritt.BESTAETIGEN) {
            // Die Seite geht ohne Eintrag zu: Die Suche hat nichts gebracht (Regel 45); läuft zu Ende, auch wenn sie schließt
            viewModelScope.launch { withContext(NonCancellable) { sucheOhneTreffer(e.getippt) } }
            return false
        }
        fotoLauf.abbrechen()
        scanLauf.abbrechen()
        scanLauf.zustand.menueVersuch()
        fotoDateiLoeschen()
        eingaben.value = e.erfassenStand().copy(mahlzeit = if (e.weg == EintragenWeg.PLAN) e.mahlzeitStart else e.mahlzeit)
        return true
    }

    /** Das Kamerafoto fürs Vorschaubild aus den gesicherten Eingaben; das Aufräumen beim Aufbau lässt es liegen. */
    internal val fotoDatei: String? get() = eingaben.value.fotoDatei

    private fun fotoDateiLoeschen() {
        eingaben.value.fotoDatei?.let { File(it).delete() }
    }

    /** Die Seite endet: Das Kamerafoto wird nicht mehr gebraucht. */
    override fun onCleared() {
        fotoDateiLoeschen()
    }

    /**
     * Scan-Ergebnis: Bestätigen auf [EintragenWeg.FREI] mit der Packung. Name bereinigt (höchstens 200 Zeichen) – ohne
     * Namen in [p] (Foto der Nährwerttabelle) bleibt der bisherige, sonst als Vorschlag (V8, Regel 48) der zuletzt
     * gesuchte Text, sonst „Packung vom T.M.“ –, Werte ungerundet, Knopf „Als Produkt anlegen“ nach dem Namen. Die Menge
     * ist vorbelegt (Regel 47); eine schon getippte bleibt (Bestätigen ist offen, während Open Food Facts sucht und bevor
     * das Tabellenfoto kommt).
     */
    fun packungUebernehmen(p: Packungswerte) {
        val gescannt = nameBereinigt(p.name.orEmpty()).take(MAX_NAME)
        eingaben.update {
            val name = gescannt.ifEmpty { it.pName }.ifEmpty {
                namensVorschlag(it.getippt, it.datum, MAX_NAME) { n -> katalog.value.any { z -> z.canonicalName.equals(n, ignoreCase = true) } }
            }
            val packung = if (p.strichcode == null) p.copy(strichcode = it.packung?.strichcode) else p
            val basis = p.basis ?: NutrientBasis.PER_100_G
            // Eine vorbelegte Menge rechnet neu (nach dem Lesen kommt die Basis erst mit Open Food Facts), eine getippte bleibt
            val vorbelegt = it.packung?.let { alt -> packungsMenge(alt.strichcode, packungsEinheit(it.pBasis)) }
            val menge = if (it.pMenge.isBlank() || it.pMenge == vorbelegt) packungsMenge(packung.strichcode, packungsEinheit(basis)) else it.pMenge
            it.bestaetigen().copy(
                weg = EintragenWeg.FREI, packung = packung, pName = name, pBasis = basis, pMenge = menge,
                pKcal = p.kcalText, pEiweiss = p.feldText(Nutrient.PROTEIN_G), pKh = p.feldText(Nutrient.CARBS_G),
                pFett = p.feldText(Nutrient.FAT_G), pZucker = p.feldText(Nutrient.SUGAR_G), produktId = null,
            )
        }
    }

    /** Menge einer Packung (Regel 47): die vom letzten Mal mit diesem Strichcode in derselben Einheit, sonst 100. */
    private fun packungsMenge(strichcode: String?, einheit: MeasureUnit): String =
        strichcode?.let(letzteMengen.value.strichcode::get)?.takeIf { it.einheit == einheit && it.menge.signum() > 0 }
            ?.let { zahlText(it.menge) } ?: STANDARD_MENGE

    /** Strichcode gelesen: Bestätigen mit der leeren Packung und dem Code, während Katalog und Open Food Facts noch suchen. */
    private fun scanGelesen(code: String) = packungUebernehmen(leerePackung(code))

    /**
     * Scan ohne Treffer. Ohne Werte (nicht gefunden, keine Tabelle, nicht verfügbar, Fehler): Bestätigen mit der leeren
     * Packung, falls noch keine da ist; die Meldung kommt aus [scanLauf], die Foto-Knöpfe stehen bei jeder Packung ohne
     * Werte. Lädt der Scanner noch, bleibt es beim Erfassen; abgebrochen wie [aufnahmeAbgebrochen].
     */
    private fun ohneTreffer(a: ScanAusgang) {
        when (a) {
            is ScanAusgang.NichtGefunden -> leerePackungZeigen(a.strichcode)
            is ScanAusgang.KeineTabelle -> leerePackungZeigen(a.strichcode)
            ScanAusgang.NichtVerfuegbar, ScanAusgang.Fehler -> leerePackungZeigen(null)
            ScanAusgang.WirdGeladen -> eingaben.update { it.copy(sofort = null) }
            ScanAusgang.Abgebrochen -> aufnahmeAbgebrochen()
            // Kommen über onPackung bzw. onImKatalog
            is ScanAusgang.Gefunden, is ScanAusgang.ImKatalog -> Unit
        }
    }

    private fun leerePackungZeigen(code: String?) {
        if (eingaben.value.packung == null) packungUebernehmen(leerePackung(code))
    }

    /**
     * Vorschlag aus dem Foto: ersetzt die freien Felder; kennt das Gedächtnis den Namen, mit den eigenen Werten vom
     * letzten Mal statt der Schätzung. Eine schon eingetragene eigene Menge ([eigeneMenge]) bleibt, die Werte sind auf sie
     * umgerechnet. Gespeichert erst mit „Eintragen“.
     */
    suspend fun fotoUebernehmen(v: FotoVorschlag) {
        val gemerkt = gedaechtnis.nachschlagen(v.name)
        val geschaetzt = FotoStand(v, gemerkt ?: v, ausGedaechtnis = gemerkt != null)
        eingaben.update {
            val eigene = eigeneMenge(it)
            val stand = if (eigene != null && geschaetzt.gramm != null) geschaetzt.copy(gramm = eigene) else geschaetzt
            val w = stand.angezeigt
            it.copy(
                freiName = w.name, freiKcal = w.kcal, freiEiweiss = w.eiweiss, freiKh = w.kh, freiFett = w.fett,
                freiMenge = if (eigene != null) it.freiMenge else w.menge,
                foto = stand, produktId = null,
            )
        }
    }

    /**
     * Den Strichcode trägt schon eine Zutat: Bestätigen mit ihr (Menge wie bei [zutatWaehlen]), Suche auf ihrem Namen.
     * Die leere Packung vom Lesen ([scanGelesen]) ist damit erledigt.
     */
    fun imKatalog(t: ScanAusgang.ImKatalog) {
        eingaben.update {
            it.bestaetigen().trefferGewaehlt().mitZutat(t.id).copy(weg = EintragenWeg.ZUTAT, suche = t.name, packung = null)
        }
    }

    fun pName(text: String) = produktFeld { it.copy(pName = text) }
    fun pMenge(text: String) = produktFeld { it.copy(pMenge = text) }
    fun pBasis(b: NutrientBasis) = produktFeld { it.copy(pBasis = b) }
    fun pKcal(text: String) = produktFeld { it.copy(pKcal = text) }
    fun pEiweiss(text: String) = produktFeld { it.copy(pEiweiss = text) }
    fun pKh(text: String) = produktFeld { it.copy(pKh = text) }
    fun pFett(text: String) = produktFeld { it.copy(pFett = text) }
    fun pZucker(text: String) = produktFeld { it.copy(pZucker = text) }
    fun pStueckG(text: String) = produktFeld { it.copy(pStueckG = text) }

    /**
     * Ein Feld des Produkts ändert sich: Das angelegte Produkt stimmt nicht mehr, „Eintragen“ nimmt wieder die Felder;
     * eine alte Meldung vom Anlegen gilt nicht mehr.
     */
    private fun produktFeld(aendern: (Eingaben) -> Eingaben) {
        eingaben.update { alt -> aendern(alt).let { if (it == alt) it else it.copy(produktId = null) } }
        anlegenFehler.value = null
    }

    /**
     * „Als Produkt anlegen“ (Regel 37): legt die Zutat mit Namen, Werten je 100 und Stückgewicht an bzw. aktualisiert
     * die gleichnamige. Danach zeigt der Knopf „Angelegt“, und „Eintragen“ trägt die Zutat ein. Ändert sich währenddessen
     * etwas, gilt das Anlegen nicht für die neuen Eingaben. Läuft im viewModelScope zu Ende.
     */
    fun produktAnlegen(): Job = viewModelScope.launch {
        val e = eingaben.value
        val p = produktAusEingaben(e) ?: return@launch
        if (!legtAn.compareAndSet(expect = false, update = true)) return@launch
        anlegenFehler.value = null
        try {
            val r = withContext(NonCancellable) { zutatenRepo.produktAnlegen(p.name, p.werte, p.stueckG) }
            if (r is ZutatErgebnis.Gespeichert) eingaben.update { if (it == e) it.copy(produktId = r.id) else it }
            anlegenFehler.value = anlegenMeldung(r)
        } catch (c: CancellationException) {
            throw c
        } catch (f: Exception) {
            anlegenFehler.value = "Nicht angelegt: ${f.message ?: f.javaClass.simpleName}"
        } finally {
            legtAn.value = false
        }
    }

    /** Warum „Als Produkt anlegen“ zuletzt nichts angelegt hat ([anlegenMeldung]); `null` nach Erfolg und vor dem ersten Tipp. */
    val anlegenFehler = MutableStateFlow<String?>(null)

    /**
     * Speichert nach dem gewählten Weg; `null`, wenn die Eingaben ungültig sind oder Rezept/Zutat/Plan fehlen. Das
     * Schreiben läuft zu Ende, auch wenn die Seite mittendrin gedreht wird; nur ein Fehler gibt „Speichern“ wieder frei.
     */
    suspend fun speichern(): String? {
        val e = eingaben.value
        if (!gueltig(e) || !gesperrt.compareAndSet(expect = false, update = true)) return null
        var fertig = false
        try {
            return withContext(NonCancellable) { schreiben(e).also { fertig = true } }
        } finally {
            if (!fertig) gesperrt.value = false
        }
    }

    private suspend fun schreiben(e: Eingaben): String? {
        val id = when (e.weg) {
            EintragenWeg.REZEPT -> tagebuch.ausRezept(e.datum, e.mahlzeit, e.rezeptId!!, zahlAus(e.portionen)!!)
            EintragenWeg.ZUTAT -> {
                val code = e.strichcodeNehmen?.takeIf { e.strichcodeFuer == e.zutatId }
                code?.let { zutatenRepo.strichcodeAnhaengen(e.zutatId!!, it) }
                tagebuch.ausZutat(e.datum, e.mahlzeit, e.zutatId!!, zahlAus(e.menge)!!, e.einheit, stueckGewicht(e))
            }
            EintragenWeg.PLAN -> tagebuch.ausPlan(e.planEintragId!!)
            EintragenWeg.FREI -> if (e.packung != null) {
                val menge = zahlAus(e.pMenge)!!
                val einheit = packungsEinheit(e.pBasis)
                e.produktId?.let { tagebuch.ausZutat(e.datum, e.mahlzeit, it, menge, einheit) }
                    ?: tagebuch.ausPackung(e.datum, e.mahlzeit, e.pName, menge, einheit, formularWerte(e))
            } else {
                val kcal = e.freiKcal.trim().toInt()
                val gespeichert = FotoVorschlag(
                    e.freiName.trim(), kcal, optional(e.freiEiweiss), optional(e.freiKh), optional(e.freiFett), grammAus(e.freiMenge),
                )
                val id = e.produktId?.let { tagebuch.ausZutat(e.datum, e.mahlzeit, it, zahlAus(e.freiMenge)!!, MeasureUnit.GRAM) }
                    ?: tagebuch.frei(
                        e.datum, e.mahlzeit, gespeichert.name, kcal, gespeichert.eiweiss, gespeichert.kohlenhydrate, gespeichert.fett,
                        optional(e.freiZucker), mengeG = zahlAus(e.freiMenge), geschaetzt = e.foto != null || e.freiGeschaetzt,
                    )
                id.also { e.foto?.let { f -> gedaechtnis.merken(f.modell, f.ausGedaechtnis, gespeichert) } }
            }
        }
        if (id == null) gesperrt.value = false
        // Frei, Packung oder Foto statt eines Treffers: Die Suche davor hat nichts gebracht (Regel 45)
        if (id != null && e.weg == EintragenWeg.FREI) sucheOhneTreffer(e.getippt)
        return id
    }

    /** Zählt [suche] in der Lücken-Liste; ein Fehler dabei stört das Eintragen nicht. */
    private suspend fun sucheOhneTreffer(suche: String) {
        try {
            luecken.merken(suche)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Eintragen", "Erfolglose Suche nicht gezählt", e)
        }
    }
}

private const val EINGABEN = "eintragen"

/** „Zuletzt & oft“ zum Suchtext [suche] (Regel 38). */
private data class ZuletztSicht(val suche: String, val eintraege: List<TagebuchEintragEntity>)

/** Menge, wenn es kein „letztes Mal“ gibt (g bzw. ml; Regel 47). */
internal const val STANDARD_MENGE = "100"

/** Markensuche erst ab so vielen Zeichen … */
internal const val MIN_MARKENSUCHE = 3

/** … und nach so langer Tipp-Pause (Grenze von Open Food Facts: 10 Suchen je Minute). */
internal const val PAUSE_MARKENSUCHE_MS = 1_000L

/** Gebremst: so lange bis zum nächsten Versuch derselben Suche. */
internal const val GEBREMST_WARTEN_MS = 10_000L
private const val AUFTRAG = "eintragenAuftrag"
