package de.foody.core.designsystem.komponenten

import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Kalender zur Wahl eines Tages, [datum] vorgewählt; der DatePicker rechnet in UTC-Millisekunden. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodyDatumWahl(datum: LocalDate, onDatum: (LocalDate) -> Unit, onAbbrechen: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = datum.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = onAbbrechen,
        confirmButton = {
            FoodyKnopf("Übernehmen", {
                state.selectedDateMillis?.let { onDatum(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) } ?: onAbbrechen()
            }, art = KnopfArt.TEXT)
        },
        dismissButton = { FoodyKnopf("Abbrechen", onAbbrechen, art = KnopfArt.TEXT) },
    ) { DatePicker(state) }
}
