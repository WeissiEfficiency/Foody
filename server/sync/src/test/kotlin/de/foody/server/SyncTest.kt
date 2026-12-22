package de.foody.server

import de.foody.api.protocol.ErrorCode
import de.foody.api.protocol.IngredientPayload
import de.foody.api.protocol.MahlzeitVorlagePayload
import de.foody.api.protocol.OffProduktPayload
import de.foody.api.protocol.ProfilPayload
import de.foody.api.protocol.Protocol
import de.foody.api.protocol.PullResponse
import de.foody.api.protocol.PushStatus
import de.foody.api.protocol.RecipePayload
import de.foody.api.protocol.RecordType
import de.foody.api.protocol.SyncRecord
import de.foody.api.protocol.TagebuchPayload
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SyncTest {
    @Test
    fun pushThenPullReturnsRecordsWithIncreasingRevs() = testServer { env ->
        val (token, _) = env.setupKonto()
        val results = client.pushOk(token, listOf(ingredient("i1"), recipe("r1", listOf("i1")))).results
        assertEquals(listOf(PushStatus.ACCEPTED, PushStatus.ACCEPTED), results.map { it.status })
        assertEquals(listOf(1L, 2L), results.map { it.rev })
        val pulled = client.pull(token, 0)
        assertEquals(listOf("i1", "r1"), pulled.records.map { it.id })
        assertEquals(listOf(1L, 2L), pulled.records.map { it.rev })
        assertTrue(pulled.records.all { it.baseRev == null && !it.deleted })
        assertEquals(2L, pulled.nextCursor)
        assertEquals(false, pulled.hasMore)
    }

    @Test
    fun pullPagesWithLimit() = testServer { env ->
        val (token, _) = env.setupKonto()
        client.pushOk(token, (1..5).map { ingredient("i$it", "Zutat $it") })
        val p1 = client.pull(token, 0, 2)
        val p2 = client.pull(token, p1.nextCursor, 2)
        val p3 = client.pull(token, p2.nextCursor, 2)
        assertEquals(listOf(2, 2, 1), listOf(p1, p2, p3).map { it.records.size })
        assertEquals(listOf(true, true, false), listOf(p1, p2, p3).map { it.hasMore })
        assertEquals(listOf(2L, 4L, 5L), listOf(p1, p2, p3).map { it.nextCursor })
    }

    @Test
    fun sameRecordTwiceInOnePushLastWins() = testServer { env ->
        val (token, _) = env.setupKonto()
        val results = client.pushOk(token, listOf(ingredient("i1", "A"), ingredient("i1", "B").copy(updatedAt = 2))).results
        assertEquals(listOf(1L, 2L), results.map { it.rev })
        assertTrue(results.all { it.status == PushStatus.ACCEPTED })
        val pulled = client.pull(token, 0)
        assertEquals(1, pulled.records.size)
        assertEquals(2L, pulled.records[0].rev)
        assertEquals(JsonPrimitive("B"), pulled.records[0].payload!!["name"])
    }

    @Test
    fun unknownPayloadFieldsArePreserved() = testServer { env ->
        val (token, _) = env.setupKonto()
        client.pushOk(token, listOf(ingredient("i1", extra = mapOf("futureField" to "x"))))
        val payload = client.pull(token, 0).records.single().payload!!
        assertEquals(JsonPrimitive("x"), payload["futureField"])
    }

    @Test
    fun pullBeyondHeadExpiresCursor() = testServer { env ->
        // Ein Cursor hinter dem Server-Stand (z. B. nach dem Einspielen einer älteren Sicherung) verlangt einen Voll-Abgleich.
        val (token, _) = env.setupKonto()
        client.pushOk(token, listOf(ingredient("i1"), ingredient("i2", "Salz")))
        val expired = client.pullRaw(token, "?since=10")
        assertEquals(HttpStatusCode.Gone, expired.status)
        assertEquals(ErrorCode.CURSOR_EXPIRED, expired.errorCode())
        val atHead = client.pull(token, 2)
        assertEquals(emptyList(), atHead.records)
        assertEquals(2L, atHead.nextCursor)
        assertEquals(false, atHead.hasMore)
    }

    @Test
    fun invalidRecordIsRejectedOthersAccepted() = testServer { env ->
        val (token, _) = env.setupKonto()
        val bad = recipe("r1", listOf("i1"), amount = "1E999999999")
        val results = client.pushOk(token, listOf(ingredient("i1"), bad, ingredient("i2", "Salz"))).results
        assertEquals(listOf(PushStatus.ACCEPTED, PushStatus.REJECTED, PushStatus.ACCEPTED), results.map { it.status })
        assertEquals(ErrorCode.INVALID_PAYLOAD, results[1].code)
        assertNull(results[1].rev)
    }

    @Test
    fun duplicateChildIdsAreRejected() = testServer { env ->
        val (token, _) = env.setupKonto()
        val dup = recipe("r1", listOf("i1", "i1"))
        val payload = Protocol.json.decodeFromJsonElement<RecipePayload>(dup.payload!!)
        val broken = dup.copy(payload = Protocol.json.encodeToJsonElement(payload.copy(lines = payload.lines.map { it.copy(id = "same") })) as JsonObject)
        val results = client.pushOk(token, listOf(ingredient("i1"), broken)).results
        assertEquals(PushStatus.REJECTED, results[1].status)
        assertEquals(ErrorCode.INVALID_PAYLOAD, results[1].code)
    }

    @Test
    fun malformedPayloadIsRejectedNotServerError() = testServer { env ->
        val (token, _) = env.setupKonto()
        val broken = SyncRecord("r1", RecordType.RECIPE, updatedAt = 1, payload = JsonObject(mapOf("foo" to JsonPrimitive(1))))
        val results = client.pushOk(token, listOf(broken)).results
        assertEquals(ErrorCode.INVALID_PAYLOAD, results.single().code)
    }

    @Test
    fun missingReferenceIsRejected() = testServer { env ->
        val (token, _) = env.setupKonto()
        val alone = client.pushOk(token, listOf(recipe("r1", listOf("i1")))).results.single()
        assertEquals(PushStatus.REJECTED, alone.status)
        assertEquals(ErrorCode.MISSING_REFERENCE, alone.code)
        val together = client.pushOk(token, listOf(ingredient("i1"), recipe("r1", listOf("i1")))).results
        assertTrue(together.all { it.status == PushStatus.ACCEPTED })
    }

    @Test
    fun shoppingItemNeedsItsListAndDeletedReferenceIsMissing() = testServer { env ->
        val (token, _) = env.setupKonto()
        val orphan = client.pushOk(token, listOf(shoppingItem("s1", "l1", checked = false, checkedChangedAt = 0))).results.single()
        assertEquals(ErrorCode.MISSING_REFERENCE, orphan.code)
        client.pushOk(token, listOf(shoppingList("l1")))
        client.pushOk(token, listOf(SyncRecord("l1", RecordType.SHOPPING_LIST, deleted = true, updatedAt = 2)))
        val afterDelete = client.pushOk(token, listOf(shoppingItem("s1", "l1", checked = false, checkedChangedAt = 0))).results.single()
        assertEquals(ErrorCode.MISSING_REFERENCE, afterDelete.code)
    }

    @Test
    fun deleteStoresTombstoneWithoutPayload() = testServer { env ->
        val (token, _) = env.setupKonto()
        val result = client.pushOk(token, listOf(SyncRecord("never-seen", RecordType.INGREDIENT, deleted = true, updatedAt = 2)))
            .results.single()
        assertEquals(PushStatus.ACCEPTED, result.status)
        val record = client.pull(token, 0).records.single()
        assertTrue(record.deleted)
        assertNull(record.payload)
        assertEquals(result.rev, record.rev)
    }

    @Test
    fun kontenAreIsolated() = testServer { env ->
        val (tokenA, _) = env.setupKonto()
        val (tokenB, _) = env.setupKonto()
        client.pushOk(tokenA, listOf(ingredient("x")))
        assertEquals(emptyList(), client.pull(tokenB, 0).records)
        val result = client.pushOk(tokenB, listOf(recipe("r1", listOf("x")))).results.single()
        assertEquals(ErrorCode.MISSING_REFERENCE, result.code)
    }

    @Test
    fun revsAreCountedPerKonto() = testServer { env ->
        val (tokenA, _) = env.setupKonto()
        val (tokenB, _) = env.setupKonto()
        assertEquals(1L, client.pushOk(tokenA, listOf(ingredient("x"))).results.single().rev)
        assertEquals(1L, client.pushOk(tokenB, listOf(ingredient("x"))).results.single().rev)
    }

    @Test
    fun tooManyRecordsIsTooLarge() = testServer { env ->
        val (token, _) = env.setupKonto()
        val response = client.push(token, (1..501).map { ingredient("i$it", "Z$it") })
        assertEquals(HttpStatusCode.PayloadTooLarge, response.status)
        assertEquals(ErrorCode.TOO_LARGE, response.errorCode())
    }

    @Test
    fun oversizedBodyIsTooLarge() = testServer { env ->
        val (token, _) = env.setupKonto()
        val response = client.post("/api/v3/sync/push") {
            protocol()
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody("{\"records\":[],\"pad\":\"" + "a".repeat(Protocol.MAX_PUSH_BYTES.toInt() + 10) + "\"}")
        }
        assertEquals(HttpStatusCode.PayloadTooLarge, response.status)
        assertEquals(ErrorCode.TOO_LARGE, response.errorCode())
    }

    @Test
    fun invalidQueryAndBodyAreBadRequests() = testServer { env ->
        val (token, _) = env.setupKonto()
        for (query in listOf("?since=-1", "?since=abc", "?limit=abc")) {
            val r = client.pullRaw(token, query)
            assertEquals(HttpStatusCode.BadRequest, r.status, query)
            assertEquals(ErrorCode.INVALID_INPUT, r.errorCode(), query)
        }
        val garbage = client.post("/api/v3/sync/push") {
            protocol()
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody("{nope")
        }
        assertEquals(HttpStatusCode.BadRequest, garbage.status)
        assertEquals(ErrorCode.INVALID_INPUT, garbage.errorCode())
    }

    @Test
    fun limitIsCoercedIntoRangeAndDefaultsToMax() = testServer { env ->
        val (token, _) = env.setupKonto()
        client.pushOk(token, listOf(ingredient("i1"), ingredient("i2", "Salz")))
        assertEquals(1, client.pull(token, 0, 0).records.size)
        assertEquals(2, client.pull(token, 0, 100_000).records.size)
        val noParams = client.pullRaw(token, "")
        assertEquals(2, Protocol.json.decodeFromString(PullResponse.serializer(), noParams.bodyAsText()).records.size)
    }

    @Test
    fun tagebuchEintragRoundTrip() = testServer { env ->
        val (token, _) = env.setupKonto()
        val payload = TagebuchPayload(datum = "2026-10-10", mahlzeit = "SNACK", art = "FREI", name = "Apfel", energieKj = "335")
        val record = SyncRecord(id = "dddddddd-dddd-4ddd-8ddd-dddddddddddd", type = RecordType.TAGEBUCH_EINTRAG, updatedAt = 1, payload = obj(payload))
        assertEquals(listOf(PushStatus.ACCEPTED), client.pushOk(token, listOf(record)).results.map { it.status })
        val pulled = client.pull(token, 0).records.single()
        assertEquals(RecordType.TAGEBUCH_EINTRAG, pulled.type)
        assertEquals(payload, Protocol.json.decodeFromJsonElement<TagebuchPayload>(pulled.payload!!))
    }

    /** Protokoll 4: übrige Nährwerte, Herkunft und gemerkte Produkte kommen unverändert zurück. */
    @Test
    fun naehrwerteUndOffProduktRoundTrip() = testServer { env ->
        val (token, _) = env.setupKonto()
        val zutat = IngredientPayload(
            name = "Joghurt", basis = "PER_100_G", energyKj = "380", naehrwerte = mapOf("calcium" to "120", "vitaminB12" to "0.4"),
            art = "PRODUKT", marke = "Weihenstephan", herkunftCode = "4006040002031", barcode = "4006040002031",
        )
        val eintrag = TagebuchPayload(
            datum = "2026-12-16", mahlzeit = "SNACK", art = "ZUTAT", name = "Joghurt", energieKj = "570",
            naehrwerte = mapOf("salz" to "0.15", "calcium" to "180"), herkunft = "OPEN_FOOD_FACTS", geschaetzt = true,
            unvollstaendig = "vitaminD",
        )
        val produkt = OffProduktPayload(name = "Kernige Haferflocken", marke = "Kölln", basis = "PER_100_G", naehrwerte = mapOf("kj" to "1528"), abgerufenAm = 5)
        val records = listOf(
            SyncRecord(id = "eeeeeeee-eeee-4eee-8eee-eeeeeeeeeeee", type = RecordType.INGREDIENT, updatedAt = 1, payload = obj(zutat)),
            SyncRecord(id = "dddddddd-dddd-4ddd-8ddd-dddddddddddd", type = RecordType.TAGEBUCH_EINTRAG, updatedAt = 1, payload = obj(eintrag)),
            SyncRecord(id = "4000540000108", type = RecordType.OFF_PRODUKT, updatedAt = 1, payload = obj(produkt)),
        )
        assertEquals(List(3) { PushStatus.ACCEPTED }, client.pushOk(token, records).results.map { it.status })
        val pulled = client.pull(token, 0).records.associateBy { it.type }
        assertEquals(zutat, Protocol.json.decodeFromJsonElement<IngredientPayload>(pulled.getValue(RecordType.INGREDIENT).payload!!))
        assertEquals(eintrag, Protocol.json.decodeFromJsonElement<TagebuchPayload>(pulled.getValue(RecordType.TAGEBUCH_EINTRAG).payload!!))
        assertEquals(produkt, Protocol.json.decodeFromJsonElement<OffProduktPayload>(pulled.getValue(RecordType.OFF_PRODUKT).payload!!))

        // Ein ungültiger Nährwert wird abgelehnt, nicht gespeichert
        val falsch = records[0].copy(id = "ffffffff-ffff-4fff-8fff-ffffffffffff", payload = obj(zutat.copy(name = "Quark", naehrwerte = mapOf("calcium" to "-1"))))
        assertEquals(listOf(PushStatus.REJECTED), client.pushOk(token, listOf(falsch)).results.map { it.status })
    }

    /** „Als Produkt anlegen“ ohne Strichcode (Regel 37): Der Server nimmt das Produkt an und gibt es unverändert zurück. */
    @Test
    fun produktOhneStrichcodeRoundTrip() = testServer { env ->
        val (token, _) = env.setupKonto()
        val zutat = IngredientPayload(
            name = "Riegel", basis = "PER_100_G", energyKj = "1882.8", art = "PRODUKT", marke = "Ferrero", source = "Open Food Facts, von Hand geändert",
        )
        val record = SyncRecord(id = "eeeeeeee-eeee-4eee-8eee-eeeeeeeeeeee", type = RecordType.INGREDIENT, updatedAt = 1, payload = obj(zutat))
        assertEquals(listOf(PushStatus.ACCEPTED), client.pushOk(token, listOf(record)).results.map { it.status })
        assertEquals(zutat, Protocol.json.decodeFromJsonElement<IngredientPayload>(client.pull(token, 0).records.single().payload!!))
    }

    /** Eine App mit Protokoll 3 kennt off_produkt nicht und bekommt „bitte aktualisieren“ statt eines Dekodierfehlers. */
    @Test
    fun appMitProtokollDreiMussAktualisieren() = testServer { env ->
        val (token, _) = env.setupKonto()
        val alt = client.get("/api/v3/sync/pull?since=0") { protocol(3); bearerAuth(token) }
        assertEquals(io.ktor.http.HttpStatusCode.Conflict, alt.status)
        assertEquals(ErrorCode.PROTOCOL_TOO_OLD, alt.errorCode())
    }

    /** Protokoll 5: Eine Mahlzeit-Vorlage kommt mit allen Positionen unverändert zurück, eine ungültige wird abgelehnt. */
    @Test
    fun mahlzeitVorlageRoundTrip() = testServer { env ->
        val (token, _) = env.setupKonto()
        val vorlage = MahlzeitVorlagePayload(
            name = "Mein Frühstück", mahlzeit = "FRUEHSTUECK",
            positionen = listOf(
                // Lose Verweise: Zutat und Rezept müssen auf dem Server nicht vorhanden sein
                MahlzeitVorlagePayload.Position(art = "ZUTAT", name = "Haferflocken", zutatId = "seed-haferflocken", menge = "60", einheit = "GRAM"),
                MahlzeitVorlagePayload.Position(art = "REZEPT", name = "Porridge", rezeptId = "rrrrrrrr-rrrr-4rrr-8rrr-rrrrrrrrrrrr", portionen = "0.5"),
                MahlzeitVorlagePayload.Position(
                    art = "FREI", name = "Kaffee", menge = "200", einheit = "MILLILITER", werte = mapOf("kj" to "8", "calcium" to "10"),
                    herkunft = "EIGENE_ANGABE",
                ),
            ),
        )
        val record = SyncRecord(id = "abababab-abab-4bab-8bab-abababababab", type = RecordType.MAHLZEIT_VORLAGE, updatedAt = 1, payload = obj(vorlage))
        assertEquals(listOf(PushStatus.ACCEPTED), client.pushOk(token, listOf(record)).results.map { it.status })
        val pulled = client.pull(token, 0).records.single()
        assertEquals(RecordType.MAHLZEIT_VORLAGE, pulled.type)
        assertEquals(vorlage, Protocol.json.decodeFromJsonElement<MahlzeitVorlagePayload>(pulled.payload!!))

        val falsch = record.copy(id = "cdcdcdcd-cdcd-4dcd-8dcd-cdcdcdcdcdcd", payload = obj(vorlage.copy(mahlzeit = "Brunch")))
        assertEquals(listOf(PushStatus.REJECTED), client.pushOk(token, listOf(falsch)).results.map { it.status })
    }

    /** Eine App mit Protokoll 4 kennt mahlzeit_vorlage nicht und bekommt „bitte aktualisieren“ statt eines Dekodierfehlers. */
    @Test
    fun appMitProtokollVierMussAktualisieren() = testServer { env ->
        val (token, _) = env.setupKonto()
        val alt = client.get("/api/v3/sync/pull?since=0") { protocol(4); bearerAuth(token) }
        assertEquals(io.ktor.http.HttpStatusCode.Conflict, alt.status)
        assertEquals(ErrorCode.PROTOCOL_TOO_OLD, alt.errorCode())
    }

    /**
     * Protokoll 6: Das Profil hat eine feste ID. Zwei Geräte legen es unabhängig an; nur beim ersten Senden ohne
     * `baseRev` zählt `updatedAt`, und der jüngere Stand gewinnt (wie bei den Startzutaten). Danach gewinnt, wer zuletzt
     * sendet, siehe [profilMitVeraltetemBaseRevErsetztDenGanzenDatensatz].
     */
    @Test
    fun profilMitFesterIdNachLetzterAenderung() = testServer { env ->
        val (token, _) = env.setupKonto()
        fun profil(p: ProfilPayload, updatedAt: Long, baseRev: Long? = null) =
            SyncRecord(id = ProfilPayload.ID, type = RecordType.PROFIL, updatedAt = updatedAt, baseRev = baseRev, payload = obj(p))
        val frau = ProfilPayload(geschlecht = "FRAU", altersgruppe = "AB_25")
        val erstes = client.pushOk(token, listOf(profil(frau, updatedAt = 10))).results.single()
        assertEquals(PushStatus.ACCEPTED, erstes.status)

        // Das andere Gerät hatte früher gewählt und kannte den Server-Stand nicht: Der Stand des Servers bleibt.
        val aelter = client.pushOk(token, listOf(profil(ProfilPayload(geschlecht = "MANN"), updatedAt = 5))).results.single()
        assertEquals(PushStatus.MERGED, aelter.status)
        assertEquals(frau, Protocol.json.decodeFromJsonElement<ProfilPayload>(aelter.current!!.payload!!))

        // Eine spätere Änderung mit bekanntem Stand gewinnt.
        val mann = ProfilPayload(geschlecht = "MANN", altersgruppe = "AB_51")
        assertEquals(PushStatus.ACCEPTED, client.pushOk(token, listOf(profil(mann, updatedAt = 20, baseRev = erstes.rev))).results.single().status)
        val pulled = client.pull(token, 0).records.single()
        assertEquals(RecordType.PROFIL, pulled.type)
        assertEquals(mann, Protocol.json.decodeFromJsonElement<ProfilPayload>(pulled.payload!!))

        val andereId = profil(mann, updatedAt = 30).copy(id = "abababab-abab-4bab-8bab-abababababab")
        val unbekannt = profil(ProfilPayload(geschlecht = "DIVERS"), updatedAt = 30)
        assertEquals(listOf(PushStatus.REJECTED, PushStatus.REJECTED), client.pushOk(token, listOf(andereId, unbekannt)).results.map { it.status })
    }

    /**
     * Zwei Geräte ändern das Profil auf demselben Stand, eines Geschlecht, das andere Alter: Wer zuletzt sendet, gewinnt
     * mit dem ganzen Datensatz, auch mit veraltetem `baseRev` und älterem `updatedAt`. Zusammengeführt wird nichts.
     */
    @Test
    fun profilMitVeraltetemBaseRevErsetztDenGanzenDatensatz() = testServer { env ->
        val (token, _) = env.setupKonto()
        fun profil(p: ProfilPayload, updatedAt: Long, baseRev: Long?) =
            SyncRecord(id = ProfilPayload.ID, type = RecordType.PROFIL, updatedAt = updatedAt, baseRev = baseRev, payload = obj(p))
        val start = client.pushOk(token, listOf(profil(ProfilPayload(geschlecht = "FRAU", altersgruppe = "AB_25"), 10, null))).results.single()
        val alter = profil(ProfilPayload(geschlecht = "FRAU", altersgruppe = "AB_51"), updatedAt = 30, baseRev = start.rev)
        assertEquals(PushStatus.ACCEPTED, client.pushOk(token, listOf(alter)).results.single().status)

        // Das andere Gerät hatte früher geändert (offline) und sendet später; es kennt nur den ersten Stand
        val geschlecht = ProfilPayload(geschlecht = "MANN", altersgruppe = "AB_25")
        assertEquals(PushStatus.ACCEPTED, client.pushOk(token, listOf(profil(geschlecht, updatedAt = 20, baseRev = start.rev))).results.single().status)
        val stand = client.pull(token, 0).records.single()
        assertEquals(geschlecht, Protocol.json.decodeFromJsonElement<ProfilPayload>(stand.payload!!))
        assertEquals(20, stand.updatedAt)
    }

    /** Eine App mit Protokoll 5 kennt profil nicht und bekommt „bitte aktualisieren“ statt eines Dekodierfehlers. */
    @Test
    fun appMitProtokollFuenfMussAktualisieren() = testServer { env ->
        val (token, _) = env.setupKonto()
        val alt = client.get("/api/v3/sync/pull?since=0") { protocol(5); bearerAuth(token) }
        assertEquals(io.ktor.http.HttpStatusCode.Conflict, alt.status)
        assertEquals(ErrorCode.PROTOCOL_TOO_OLD, alt.errorCode())
    }

    /** Eine App ohne Tagebuch-Typ (Protokoll 1) bekommt „bitte aktualisieren“ statt eines Dekodierfehlers. */
    @Test
    fun appOhneTagebuchMussAktualisieren() = testServer { env ->
        val (token, _) = env.setupKonto()
        val alt = client.get("/api/v3/sync/pull?since=0") { protocol(1); bearerAuth(token) }
        assertEquals(io.ktor.http.HttpStatusCode.Conflict, alt.status)
        assertEquals(ErrorCode.PROTOCOL_TOO_OLD, alt.errorCode())
        assertEquals(6, Protocol.MIN_VERSION)
    }
}
