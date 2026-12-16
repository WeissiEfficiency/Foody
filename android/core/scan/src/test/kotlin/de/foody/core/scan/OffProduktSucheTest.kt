package de.foody.core.scan

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class OffProduktSucheTest {
    private var userAgent: String? = null
    private var pfad: String? = null

    private fun suche(antwort: suspend io.ktor.client.engine.mock.MockRequestHandleScope.() -> io.ktor.client.request.HttpResponseData) =
        OffProduktSuche(HttpClient(MockEngine { req -> userAgent = req.headers[HttpHeaders.UserAgent]; pfad = req.url.encodedPath; antwort() }), "1.2.3")

    @Test fun gefunden() = runTest {
        val a = suche {
            respond("""{"status":1,"product":{"product_name":"Joghurt","nutriments":{"energy-kj_100g":276}}}""",
                headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }.suche("4006040002031")
        assertEquals("Joghurt", assertIs<ProduktSuche.Antwort.Gefunden>(a).packung.name)
        assertEquals("/api/v2/product/4006040002031.json", pfad)
        assertTrue(userAgent!!.startsWith("Foody/1.2.3"), userAgent)
    }

    private var anfrage: io.ktor.http.Url? = null

    private fun namen(antwort: suspend io.ktor.client.engine.mock.MockRequestHandleScope.() -> io.ktor.client.request.HttpResponseData) =
        OffProduktSuche(HttpClient(MockEngine { req -> userAgent = req.headers[HttpHeaders.UserAgent]; anfrage = req.url; antwort() }), "1.2.3")

    /**
     * V5: Der Suchtext geht an die Namenssuche, mit Foody im User-Agent; Serverfehler, kein Netz und zu Großes gelten als
     * offline, 429 als gebremst, ein unverstandener Text (400) als „nichts gefunden“.
     */
    @Test fun namenssuche() = runTest {
        val a = namen {
            respond("""{"hits":[{"code":"3017620422003","product_name":"Nutella","nutriments":{"energy-kj_100g":2252}}]}""")
        }.namen("Nutella Ferrero")
        assertEquals(listOf("Nutella"), assertIs<ProduktSuche.NamenAntwort.Gefunden>(a).treffer.map { it.name })
        assertEquals("search.openfoodfacts.org", anfrage!!.host)
        assertEquals("/search", anfrage!!.encodedPath)
        assertEquals("Nutella Ferrero", anfrage!!.parameters["q"])
        assertEquals("de,en", anfrage!!.parameters["langs"])
        assertEquals("20", anfrage!!.parameters["page_size"])
        assertEquals(OpenFoodFacts.FELDER, anfrage!!.parameters["fields"])
        assertTrue(userAgent!!.startsWith("Foody/1.2.3"), userAgent)
        assertEquals(ProduktSuche.NamenAntwort.Offline, namen { respondError(HttpStatusCode.ServiceUnavailable) }.namen("x"))
        assertEquals(ProduktSuche.NamenAntwort.Offline, namen { throw IOException("kein Netz") }.namen("x"))
        assertEquals(ProduktSuche.NamenAntwort.Gebremst, namen { respondError(HttpStatusCode.TooManyRequests) }.namen("x"))
        assertEquals(ProduktSuche.NamenAntwort.Gefunden(emptyList()), namen { respondError(HttpStatusCode.BadRequest) }.namen("x"))
        val gross = """{"hits":[{"code":"1","product_name":"${"x".repeat(OffProduktSuche.MAX_ANTWORT_BYTES.toInt())}"}]}"""
        assertEquals(ProduktSuche.NamenAntwort.Offline, namen { respond(gross) }.namen("x"))
    }

    @Test fun unbekannt() = runTest {
        assertEquals(ProduktSuche.Antwort.Unbekannt, suche { respond("""{"status":0}""", HttpStatusCode.NotFound) }.suche("1"))
    }

    @Test fun serverfehlerUndOfflineGeltenAlsOffline() = runTest {
        assertEquals(ProduktSuche.Antwort.Offline, suche { respondError(HttpStatusCode.ServiceUnavailable) }.suche("1"))
        assertEquals(ProduktSuche.Antwort.Offline, suche { throw IOException("kein Netz") }.suche("1"))
    }

    @Test fun zuGrosseAntwortGiltAlsOffline() = runTest {
        // Gültiges JSON, aber über der Grenze: wird nicht ausgewertet, auch ohne Content-Length
        val gross = """{"status":1,"product":{"product_name":"${"x".repeat(OffProduktSuche.MAX_ANTWORT_BYTES.toInt())}",""" +
            """"nutriments":{"energy-kj_100g":276}}}"""
        assertEquals(ProduktSuche.Antwort.Offline, suche { respond(gross) }.suche("1"))
        val knapp = """{"status":1,"product":{"product_name":"Joghurt","nutriments":{"energy-kj_100g":276}}}"""
        assertIs<ProduktSuche.Antwort.Gefunden>(suche { respond(knapp) }.suche("1"))
    }
}
