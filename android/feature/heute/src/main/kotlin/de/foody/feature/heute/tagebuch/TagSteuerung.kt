package de.foody.feature.heute.tagebuch

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import de.foody.core.data.db.TagebuchEintragEntity
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Ändern und Löschen der Einträge eines Tages, gemeinsam für „Alle Einträge“ und Heute auf dem Tablet: Antippen
 * öffnet [Dialog] (Ändern), Löschen zeigt „Eintrag gelöscht“ mit „Rückgängig“ (stellt den Eintrag mit derselben ID
 * wieder her). „Wie gestern“ ([onWieAm]) zeigt „… übernommen“ mit „Rückgängig“ (löscht die übernommenen wieder).
 */
internal class TagSteuerung(
    private val vm: TagebuchTagViewModel,
    private val bearbeitenId: MutableState<String?>,
    val onLoeschen: (TagebuchEintragEntity) -> Unit,
    val onWieAm: (LocalDate, TagAbschnitt) -> Unit,
) {
    val onAendern: (TagebuchEintragEntity) -> Unit = { bearbeitenId.value = it.id }

    /** Der Ändern-Dialog, solange ein Eintrag aus [zustand] gewählt ist. */
    @Composable
    fun Dialog(zustand: TagZustand?) {
        val id = bearbeitenId.value ?: return
        val e = zustand?.abschnitte?.firstNotNullOfOrNull { a -> a.eintraege.firstOrNull { it.id == id } } ?: return
        EintragBearbeiten(e, onSpeichern = { menge, m, tag, werte, getippt ->
            vm.aendern(e.id, menge, m, tag, werte, getippt)
            bearbeitenId.value = null
        }, onAbbrechen = { bearbeitenId.value = null })
    }
}

/** [TagSteuerung] mit gespeichertem Dialog (übersteht Drehen und Dunkelmodus); „Rückgängig“ erscheint in [snackbar]. */
@Composable
internal fun rememberTagSteuerung(vm: TagebuchTagViewModel, snackbar: SnackbarHostState): TagSteuerung {
    val bereich = rememberCoroutineScope()
    val bearbeitenId = rememberSaveable { mutableStateOf<String?>(null) }
    return remember(vm, snackbar, bearbeitenId) {
        TagSteuerung(
            vm, bearbeitenId,
            onLoeschen = { e ->
                bereich.launch {
                    val weg = vm.loeschen(e.id) ?: return@launch
                    val antwort = snackbar.showSnackbar("Eintrag gelöscht", actionLabel = "Rückgängig", duration = SnackbarDuration.Long)
                    if (antwort == SnackbarResult.ActionPerformed) vm.wiederherstellen(weg)
                }
            },
            onWieAm = { tag, a ->
                bereich.launch {
                    val ids = vm.wieAm(tag, a).ifEmpty { return@launch }
                    val text = if (ids.size == 1) "1 Eintrag übernommen" else "${ids.size} Einträge übernommen"
                    val antwort = snackbar.showSnackbar(text, actionLabel = "Rückgängig", duration = SnackbarDuration.Long)
                    if (antwort == SnackbarResult.ActionPerformed) vm.rueckgaengig(ids)
                }
            },
        )
    }
}
