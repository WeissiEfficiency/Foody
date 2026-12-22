package de.foody.core.data.sync

import de.foody.api.protocol.RecordType
import de.foody.core.data.db.FoodyDatenbank

/** Fragen des Syncs an die lokalen Datensätze je [RecordType]: gibt es ihn, welche IDs, wird er noch gebraucht? */
internal class LokaleDatensaetze(private val db: FoodyDatenbank) {
    private val dao get() = db.syncDao()

    /**
     * Würde das Löschen lokal noch gebrauchte Daten reißen (Fremdschlüssel RESTRICT oder Kaskade über offene
     * Änderungen)? Gilt für Server-Löschungen und den Voll-Abgleich.
     */
    suspend fun nochGebraucht(typ: RecordType, id: String): Boolean = when (typ) {
        RecordType.INGREDIENT -> dao.zutatVerwendungen(id) > 0 || dao.wartendeArtikelZurZutat(id)
        RecordType.RECIPE -> dao.wartendePlanEintraegeZumRezept(id)
        RecordType.SHOPPING_LIST -> dao.wartendeArtikelDerListe(id)
        else -> false
    }

    /** Gibt es den Datensatz lokal? */
    suspend fun existiert(typ: RecordType, id: String): Boolean = when (typ) {
        RecordType.INGREDIENT -> db.zutatDao().nachId(id) != null
        RecordType.RECIPE -> db.rezeptDao().nachId(id) != null
        RecordType.MEAL_SLOT -> db.planEintragDao().nachId(id) != null
        RecordType.SHOPPING_LIST -> db.einkaufslisteDao().nachId(id) != null
        RecordType.SHOPPING_ITEM -> db.einkaufsartikelDao().nachId(id) != null
        RecordType.TAGEBUCH_EINTRAG -> db.tagebuchDao().nachId(id) != null
        RecordType.OFF_PRODUKT -> db.offProduktDao().nachId(id) != null
        RecordType.MAHLZEIT_VORLAGE -> db.mahlzeitVorlageDao().nachId(id) != null
        RecordType.PROFIL -> db.profilDao().nachId(id) != null
    }

    /** Alle lokalen IDs eines Typs (Voll-Abgleich). */
    suspend fun ids(typ: RecordType): List<String> = when (typ) {
        RecordType.INGREDIENT -> dao.zutatIds()
        RecordType.RECIPE -> dao.rezeptIds()
        RecordType.MEAL_SLOT -> dao.planEintragIds()
        RecordType.SHOPPING_LIST -> dao.einkaufslisteIds()
        RecordType.SHOPPING_ITEM -> dao.einkaufsartikelIds()
        RecordType.TAGEBUCH_EINTRAG -> dao.tagebuchIds()
        RecordType.OFF_PRODUKT -> dao.offProduktIds()
        RecordType.MAHLZEIT_VORLAGE -> dao.mahlzeitVorlageIds()
        RecordType.PROFIL -> dao.profilIds()
    }
}
