package de.foody.feature.heute.tagebuch

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import de.foody.core.data.db.TagebuchEintragEntity
import de.foody.core.designsystem.komponenten.FoodyKnopf
import de.foody.core.designsystem.komponenten.FoodyTextfeld
import de.foody.core.designsystem.komponenten.KnopfArt
import de.foody.core.designsystem.komponenten.anzeigename
import de.foody.domain.Mahlzeit
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Was eine Mahlzeitkarte außer Ändern und Löschen kann: „Wie gestern“ (Regel 51), eine Vorlage eintragen und die
 * Mahlzeit als Vorlage speichern (Regel 52). Ohne Angabe tut nichts davon etwas (Bildtests, ruhende Stile).
 */
data class MahlzeitAktionen(
    val onWieAm: (LocalDate, TagAbschnitt) -> Unit = { _, _ -> },
    val onVorlage: (LocalDate, TagAbschnitt, VorlageKurz) -> Unit = { _, _, _ -> },
    val onAlsVorlage: (LocalDate, TagAbschnitt) -> Unit = { _, _ -> },
)

/**
 * Ändern und Löschen der Einträge eines Tages, gemeinsam für „Alle Einträge“ und Heute auf dem Tablet: Antippen
 * öffnet [Dialog] (Ändern), Löschen zeigt „Eintrag gelöscht“ mit „Rückgängig“ (stellt den Eintrag mit derselben ID
 * wieder her). „Wie gestern“ und eine Vorlage zeigen, was eingetragen wurde, mit „Rückgängig“ (löscht es wieder);
 * „Als Vorlage speichern“ fragt nach dem Namen.
 */
internal class TagSteuerung(
    private val vm: TagebuchTagViewModel,
    private val bearbeitenId: MutableState<String?>,
    /** Mahlzeit, die als Vorlage gespeichert werden soll, als „Datum|Mahlzeit“ (übersteht Drehen). */
    private val alsVorlage: MutableState<String?>,
    val onLoeschen: (TagebuchEintragEntity) -> Unit,
    val mahlzeit: MahlzeitAktionen,
    private val vorlageSpeichern: (LocalDate, Mahlzeit, String) -> Unit,
) {
    val onAendern: (TagebuchEintragEntity) -> Unit = { bearbeitenId.value = it.id }

    /** Der Ändern-Dialog, solange ein Eintrag aus [zustand] gewählt ist, und die Frage nach dem Namen einer Vorlage. */
    @Composable
    fun Dialog(zustand: TagZustand?) {
        alsVorlage.value?.let { wahl ->
            val (tag, m) = wahl.split('|').let { LocalDate.parse(it[0]) to Mahlzeit.valueOf(it[1]) }
            VorlageNennen(m, onSpeichern = { name -> alsVorlage.value = null; vorlageSpeichern(tag, m, name) }, onAbbrechen = { alsVorlage.value = null })
        }
        val id = bearbeitenId.value ?: return
        val e = zustand?.abschnitte?.firstNotNullOfOrNull { a -> a.eintraege.firstOrNull { it.id == id } } ?: return
        EintragBearbeiten(e, onSpeichern = { menge, m, tag, werte, getippt ->
            vm.aendern(e.id, menge, m, tag, werte, getippt)
            bearbeitenId.value = null
        }, onAbbrechen = { bearbeitenId.value = null })
    }
}

/** Name der neuen Vorlage, vorbelegt mit dem Namen der Mahlzeit; „Speichern“ erst mit einem Namen. */
@Composable
private fun VorlageNennen(mahlzeit: Mahlzeit, onSpeichern: (String) -> Unit, onAbbrechen: () -> Unit) {
    var name by rememberSaveable(mahlzeit) { mutableStateOf(mahlzeit.anzeigename()) }
    AlertDialog(
        onDismissRequest = onAbbrechen,
        title = { Text("Als Vorlage speichern") },
        text = { FoodyTextfeld("Name der Vorlage", name, satzanfangGross = true, onFertig = { if (name.isNotBlank()) onSpeichern(name) }) { name = it } },
        confirmButton = { FoodyKnopf("Speichern", { onSpeichern(name) }, art = KnopfArt.TEXT, aktiv = name.isNotBlank()) },
        dismissButton = { FoodyKnopf("Abbrechen", onAbbrechen, art = KnopfArt.TEXT) },
    )
}

/**
 * [TagSteuerung] mit gespeichertem Dialog (übersteht Drehen und Dunkelmodus); „Rückgängig“ erscheint in [snackbar].
 * „Wie gestern“, Vorlagen und „Als Vorlage speichern“ schreiben im ViewModel; ihre Meldungen ([TagebuchTagViewModel.meldungen])
 * zeigt die Snackbar, mit Einträgen samt „Rückgängig“.
 */
@Composable
internal fun rememberTagSteuerung(vm: TagebuchTagViewModel, snackbar: SnackbarHostState): TagSteuerung {
    val bereich = rememberCoroutineScope()
    val bearbeitenId = rememberSaveable { mutableStateOf<String?>(null) }
    val alsVorlage = rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(vm, snackbar) {
        vm.meldungen.collect { m ->
            // Je Meldung eine eigene Coroutine: Die Snackbar reiht sie selbst ein, der Kanal wartet nicht
            launch {
                if (m.ids.isEmpty()) {
                    snackbar.showSnackbar(m.text)
                } else {
                    val antwort = snackbar.showSnackbar(m.text, actionLabel = "Rückgängig", duration = SnackbarDuration.Long)
                    if (antwort == SnackbarResult.ActionPerformed) vm.rueckgaengig(m.ids)
                }
            }
        }
    }
    return remember(vm, snackbar, bearbeitenId, alsVorlage) {
        TagSteuerung(
            vm, bearbeitenId, alsVorlage,
            onLoeschen = { e ->
                bereich.launch {
                    val weg = vm.loeschen(e.id) ?: return@launch
                    val antwort = snackbar.showSnackbar("Eintrag gelöscht", actionLabel = "Rückgängig", duration = SnackbarDuration.Long)
                    if (antwort == SnackbarResult.ActionPerformed) vm.wiederherstellen(weg)
                }
            },
            mahlzeit = MahlzeitAktionen(
                onWieAm = { tag, a -> vm.wieAm(tag, a) },
                onVorlage = { tag, a, v -> vm.vorlageEintragen(tag, a.mahlzeit, v) },
                onAlsVorlage = { tag, a -> alsVorlage.value = "$tag|${a.mahlzeit.name}" },
            ),
            vorlageSpeichern = vm::alsVorlageSpeichern,
        )
    }
}
