package de.foody.core.scan

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentLength
import io.ktor.utils.io.readBuffer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.io.readByteArray
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import java.io.IOException

/**
 * Produktsuche bei Open Food Facts. Gesendet wird die Produktnummer bzw. für die Markensuche (V5) der Suchtext; der
 * Client kennt bewusst nicht die lokale Zertifizierungsstelle des Sync-Servers (eigener [http]).
 */
class OffProduktSuche(private val http: HttpClient, private val appVersion: String) : ProduktSuche {
    private val userAgent get() = "Foody/$appVersion (privat; Android)"

    /**
     * Namenssuche über Search-a-licious (`search.openfoodfacts.org`; die alte `cgi/search.pl` verlangt ein Konto).
     * Höchstens [MAX_TREFFER] Treffer; gesucht in deutschen und englischen Namen (nur deutsch fände etwa „Kellogg's
     * Cornflakes“ nicht und zeigte zu „Kinder Riegel“ Riegel für Kinder; gemessen 16.12.).
     */
    override suspend fun namen(text: String): ProduktSuche.NamenAntwort = try {
        http.prepareGet("https://search.openfoodfacts.org/search") {
            header(HttpHeaders.UserAgent, userAgent)
            parameter("q", text)
            parameter("langs", "de,en")
            parameter("page_size", MAX_TREFFER)
            parameter("fields", OpenFoodFacts.FELDER)
        }.execute { antwort ->
            when {
                antwort.status == HttpStatusCode.OK -> {
                    val text = antwort.begrenztLesen()
                    // Bis 256 kB auswerten, nicht im Main-Thread des Aufrufers
                    withContext(Dispatchers.Default) {
                        ProduktSuche.NamenAntwort.Gefunden(OpenFoodFacts.treffer(Json.parseToJsonElement(text).jsonObject))
                    }
                }
                antwort.status == HttpStatusCode.TooManyRequests -> ProduktSuche.NamenAntwort.Gebremst
                // Die Suche verstand den Text nicht: nichts gefunden, nicht „nicht erreichbar“
                antwort.status.value in 400..499 -> ProduktSuche.NamenAntwort.Gefunden(emptyList())
                else -> ProduktSuche.NamenAntwort.Offline
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        ProduktSuche.NamenAntwort.Offline
    }

    override suspend fun suche(code: String): ProduktSuche.Antwort = try {
        // prepareGet/execute: Der Body wird gezählt gelesen statt ungeprüft in den Speicher
        http.prepareGet("https://world.openfoodfacts.org/api/v2/product/$code.json") {
            header(HttpHeaders.UserAgent, userAgent)
            parameter("fields", OpenFoodFacts.FELDER)
        }.execute { antwort ->
            when (antwort.status) {
                HttpStatusCode.OK -> OpenFoodFacts.auswerten(Json.parseToJsonElement(antwort.begrenztLesen()).jsonObject, code)
                    ?.let { ProduktSuche.Antwort.Gefunden(it) } ?: ProduktSuche.Antwort.Unbekannt
                HttpStatusCode.NotFound -> ProduktSuche.Antwort.Unbekannt
                else -> ProduktSuche.Antwort.Offline
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // Kein Netz, Zeitüberschreitung, kaputte Antwort: Foto anbieten
        ProduktSuche.Antwort.Offline
    }

    /** Body als Text, höchstens [MAX_ANTWORT_BYTES]; mehr gilt als kaputte Antwort (dann Foto anbieten). */
    private suspend fun HttpResponse.begrenztLesen(): String {
        if ((contentLength() ?: 0) > MAX_ANTWORT_BYTES) throw IOException(ZU_GROSS)
        val bytes = bodyAsChannel().readBuffer(MAX_ANTWORT_BYTES + 1).readByteArray()
        if (bytes.size > MAX_ANTWORT_BYTES) throw IOException(ZU_GROSS)
        return bytes.decodeToString()
    }

    companion object {
        /** Eine Produktantwort mit den angefragten Feldern hat wenige kB; 256 kB lassen viel Luft. */
        const val MAX_ANTWORT_BYTES = 256L * 1024

        /** So viele Treffer holt die Markensuche; mehr liest niemand. */
        const val MAX_TREFFER = 20
        private const val ZU_GROSS = "Antwort von Open Food Facts zu groß"
    }
}
