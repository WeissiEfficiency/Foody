package de.foody.core.data.sanitas

import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.PackageInfo
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import de.foody.domain.Tagesziele
import de.foody.domain.Wochenziel
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import java.time.LocalDate
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/** Schein-Sanitas: antwortet mit [antwort], merkt sich die gefragten Spalten und auf welchem Thread. */
private class ScheinSanitas(private val antwort: () -> Cursor?) : ContentProvider() {
    val spalten = mutableListOf<String>()
    var thread: Thread? = null

    override fun onCreate() = true

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? {
        assertEquals("content://de.gesundheit.training.ziele/tagesziel", uri.toString())
        spalten += projection.orEmpty()
        thread = Thread.currentThread()
        return antwort()
    }

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}

/** Lesen aus Sanitas (Regel 61, ADR 0032): Schlüssel, Adresse, kaputte und zu viele Zeilen, Fehler der anderen App. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class SanitasLeserTest {
    private val kontext = RuntimeEnvironment.getApplication()
    private var echt = true

    /** Robolectric kennt `hasSigningCertificate` nicht; auf dem Gerät antwortet Android. */
    private val leser = SanitasLeser(kontext) { paket, sha256 ->
        assertEquals(SANITAS_PAKET, paket)
        // Der Schlüssel, mit dem Sanitas ausgeliefert wird; nie ein Debug-Schlüssel
        assertEquals("0f42b2bdb9824e4b1767bcbe1c2e56580c6b10e12927e790bf102bf912306937", sha256.toHexString())
        echt
    }

    private fun installieren() {
        shadowOf(kontext.packageManager).installPackage(PackageInfo().apply { packageName = SANITAS_PAKET })
    }

    private fun anbieter(paket: String = SANITAS_PAKET, antwort: () -> Cursor?): ScheinSanitas {
        val info = ProviderInfo().apply {
            packageName = paket
            name = "Ziele"
            authority = SanitasVertrag.AUTHORITY
        }
        shadowOf(kontext.packageManager).addOrUpdateProvider(info)
        return ScheinSanitas(antwort).also {
            it.attachInfo(kontext, info)
            ShadowContentResolver.registerProviderInternal(SanitasVertrag.AUTHORITY, it)
        }
    }

    private fun zeilen(vararg zeilen: Pair<Any?, Any?>) = MatrixCursor(arrayOf("ab", "kcal")).apply {
        zeilen.forEach { addRow(arrayOf(it.first, it.second)) }
    }

    private fun ziel(ab: String, kcal: Int) = Wochenziel(LocalDate.parse(ab), kcal)

    @Test
    fun liestGeordnetUndNichtAufDemAufrufendenThread() = runTest {
        installieren()
        val s = anbieter { zeilen("2026-12-28" to 2200, "2026-12-21" to 2100L) }
        assertEquals(SanitasAntwort(SanitasLage.GELESEN, listOf(ziel("2026-12-21", 2100), ziel("2026-12-28", 2200))), leser.lesen())
        assertContentEquals(listOf("ab", "kcal"), s.spalten)
        assertEquals(false, s.thread === Thread.currentThread())
    }

    @Test
    fun ohneZeilenIstGelesenUndLeer() = runTest {
        installieren()
        anbieter { zeilen() }
        assertEquals(SanitasAntwort(SanitasLage.GELESEN), leser.lesen())
    }

    @Test
    fun nichtInstalliert() = runTest {
        assertEquals(SanitasAntwort(SanitasLage.NICHT_INSTALLIERT), leser.lesen())
    }

    /** Ein anderer Schlüssel (auch der Debug-Schlüssel von Sanitas): Es wird nicht einmal gefragt. */
    @Test
    fun fremderSchluesselWirdNichtGefragt() = runTest {
        installieren()
        echt = false
        val s = anbieter { zeilen("2026-12-21" to 2100) }
        assertEquals(SanitasAntwort(SanitasLage.FREMD), leser.lesen())
        assertEquals(null, s.thread)
    }

    @Test
    fun adresseEinerAnderenAppWirdNichtGefragt() = runTest {
        installieren()
        val s = anbieter(paket = "com.example.anders") { zeilen("2026-12-21" to 2100) }
        assertEquals(SanitasAntwort(SanitasLage.FREMD), leser.lesen())
        assertEquals(null, s.thread)
    }

    /** Sanitas 0.1.0: installiert, aber ohne Provider. */
    @Test
    fun ohneProviderVeraltet() = runTest {
        installieren()
        assertEquals(SanitasAntwort(SanitasLage.VERALTET), leser.lesen())
    }

    @Test
    fun kaputteZeilenFallenEinzelnWeg() = runTest {
        installieren()
        anbieter {
            zeilen(
                "2026-12-14" to 499, "2026-12-14" to 10_001, "2026-02-30" to 2000, "21.12.2026" to 2000, null to 2000, "2026-12-14" to null,
                "2026-12-14" to "2000", "2026-12-14" to 2000.5, 20261214 to 2000, "2026-12-21" to 2100,
            )
        }
        assertEquals(SanitasAntwort(SanitasLage.GELESEN, listOf(ziel("2026-12-21", 2100))), leser.lesen())
    }

    @Test
    fun hoechstensTausendZeilen() = runTest {
        installieren()
        val erster = LocalDate.of(2020, 1, 1)
        val alle = Array<Pair<Any?, Any?>>(Tagesziele.MAX_ZEILEN + 5) { "${erster.plusDays(it.toLong())}" to 2000 }
        anbieter { zeilen(*alle) }
        val gelesen = leser.lesen().ziele
        assertEquals(Tagesziele.MAX_ZEILEN, gelesen.size)
        assertEquals(erster, gelesen.first().ab)
    }

    @Test
    fun fehlerDerAnderenAppHeissenNichtLesbar() = runTest {
        installieren()
        val faelle = mapOf<String, () -> Cursor?>(
            "ohne Erlaubnis" to { throw SecurityException("TAGESZIEL_LESEN") },
            "Fehler" to { throw IllegalStateException("kaputt") },
            "keine Antwort" to { null },
            "andere Spalten" to { MatrixCursor(arrayOf("datum", "kcal")).apply { addRow(arrayOf<Any>("2026-12-21", 2100)) } },
            "nur kaputte Zeilen" to { zeilen("2026-12-21" to 1) },
        )
        for ((name, antwort) in faelle) {
            anbieter(antwort = antwort)
            assertEquals(SanitasAntwort(SanitasLage.NICHT_LESBAR), leser.lesen(), name)
        }
    }
}
