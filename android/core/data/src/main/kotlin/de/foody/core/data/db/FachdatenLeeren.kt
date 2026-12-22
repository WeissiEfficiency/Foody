package de.foody.core.data.db

/**
 * Leert die Fachtabellen, Kinder zuerst, auch die Mahlzeit-Vorlagen und das Profil (ADR 0029: es kommt wie alles
 * andere vom Server oder aus der Sicherung; eine ältere Sicherung ohne Profil stellt das vorhandene selbst wieder her);
 * mit [mitZutaten] auch den Zutatenkatalog und die gemerkten Produkte aus
 * Open Food Facts. Erfolglose Suchen bleiben (nur auf dem Gerät, nicht in Sicherung und Sync; „Alle Daten löschen“ leert
 * sie eigens). Eine neue Fachtabelle kommt nur hier
 * dazu: Die Sicherung ersetzt alles, das Verwerfen beim Trennen vom Server behält die Zutaten. Nur in einer Transaktion
 * aufrufen.
 */
suspend fun FoodyDatenbank.fachdatenLeeren(mitZutaten: Boolean) {
    tagebuchDao().alleLoeschen()
    mahlzeitVorlageDao().alleLoeschen()
    profilDao().alleLoeschen()
    einkaufsartikelQuelleDao().alleLoeschen()
    einkaufsartikelDao().alleLoeschen()
    einkaufslisteDao().alleLoeschen()
    planEintragDao().alleLoeschen()
    arbeitsschrittDao().alleLoeschen()
    rezeptZutatDao().alleLoeschen()
    rezeptDao().alleLoeschen()
    if (mitZutaten) {
        zutatDao().alleLoeschen()
        offProduktDao().alleLoeschen()
    }
}
