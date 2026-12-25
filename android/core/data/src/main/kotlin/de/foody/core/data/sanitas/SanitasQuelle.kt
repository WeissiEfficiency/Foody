package de.foody.core.data.sanitas

import android.content.ContentProviderClient
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.RemoteException
import android.util.Log
import androidx.core.net.toUri
import de.foody.core.data.TAGESZIEL_MAX
import de.foody.core.data.TAGESZIEL_MIN
import de.foody.domain.Tagesziele
import de.foody.domain.Wochenziel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Was beim letzten Lesen aus Sanitas herauskam (ADR 0032). */
enum class SanitasLage {
    /** Ziele gelesen; die Liste ist leer, solange Sanitas noch keines hat. */
    GELESEN,

    /** Sanitas ist nicht auf dem Gerät. */
    NICHT_INSTALLIERT,

    /** Die App unter diesem Namen trägt nicht den Schlüssel von Sanitas, oder die Adresse gehört einer anderen App. */
    FREMD,

    /** Sanitas ist da, gibt aber noch keine Ziele weiter (0.1.0). */
    VERALTET,

    /** Sanitas ist da, ließ sich aber gerade nicht lesen: Erlaubnis fehlt, Absturz oder unverständliche Antwort. */
    NICHT_LESBAR,
}

/** Ergebnis eines Lesens; [ziele] sind geprüft und aufsteigend, nur bei [SanitasLage.GELESEN] nicht leer. */
data class SanitasAntwort(val lage: SanitasLage, val ziele: List<Wochenziel> = emptyList())

/** Liest die Tagesziele aus Sanitas; eine Schnittstelle, damit Tests ohne fremde App auskommen. */
fun interface SanitasQuelle {
    suspend fun lesen(): SanitasAntwort
}

/** Paket von Sanitas; steht auch in `<queries>` im Manifest von `:app`, sonst fände Android es nicht. */
const val SANITAS_PAKET = "de.gesundheit.training"

/** Der Vertrag mit Sanitas (ADR 0032): Adresse und Spalten. */
object SanitasVertrag {
    const val AUTHORITY = "de.gesundheit.training.ziele"
    val ADRESSE: Uri = "content://$AUTHORITY/tagesziel".toUri()

    /** Erster Tag der Woche als TEXT `yyyy-MM-dd`. */
    const val AB = "ab"

    /** Tagesziel als INTEGER. */
    const val KCAL = "kcal"
}

/**
 * SHA-256 des Zertifikats, mit dem Sanitas ausgeliefert wird. Gilt in jeder Foody-Variante: Eine Sanitas mit
 * Debug-Schlüssel nimmt auch „Foody Debug“ nicht an.
 */
internal const val SANITAS_ZERTIFIKAT = "0f42b2bdb9824e4b1767bcbe1c2e56580c6b10e12927e790bf102bf912306937"

/**
 * Liest `content://de.gesundheit.training.ziele/tagesziel`, nachdem feststeht, dass die Adresse Sanitas gehört und Sanitas
 * mit [SANITAS_ZERTIFIKAT] signiert ist (ADR 0032; [signiertMit] nur für Tests ersetzbar). Alles, was kommt, ist fremde Eingabe: höchstens [Tagesziele.MAX_ZEILEN]
 * Zeilen, jede einzeln geprüft ([Tagesziele.zeile]), und kein Fehler der anderen App reißt Foody mit. Läuft auf IO.
 */
class SanitasLeser(
    private val kontext: Context,
    private val signiertMit: (paket: String, sha256: ByteArray) -> Boolean = { paket, sha256 ->
        kontext.packageManager.hasSigningCertificate(paket, sha256, PackageManager.CERT_INPUT_SHA256)
    },
) : SanitasQuelle {
    override suspend fun lesen(): SanitasAntwort = withContext(Dispatchers.IO) {
        val lage = pruefen()
        if (lage != SanitasLage.GELESEN) return@withContext SanitasAntwort(lage)
        try {
            // Unstable: Stürzt Sanitas beim Antworten ab, beendet Android Foody nicht gleich mit
            kontext.contentResolver.acquireUnstableContentProviderClient(SanitasVertrag.ADRESSE).use(::abfragen)
        } catch (e: RemoteException) {
            nichtLesbar(e)
        } catch (e: RuntimeException) {
            // SecurityException ohne Erlaubnis, sonst alles, was ein fremder Provider über die Prozessgrenze wirft
            nichtLesbar(e)
        }
    }

    /** [SanitasLage.GELESEN] = darf gelesen werden, sonst warum nicht. */
    private fun pruefen(): SanitasLage {
        val pm = kontext.packageManager
        try {
            pm.getPackageInfo(SANITAS_PAKET, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            return SanitasLage.NICHT_INSTALLIERT
        }
        if (!signiertMit(SANITAS_PAKET, SANITAS_ZERTIFIKAT.hexToByteArray())) return SanitasLage.FREMD
        val anbieter = pm.resolveContentProvider(SanitasVertrag.AUTHORITY, 0) ?: return SanitasLage.VERALTET
        return if (anbieter.packageName == SANITAS_PAKET) SanitasLage.GELESEN else SanitasLage.FREMD
    }

    private fun abfragen(client: ContentProviderClient?): SanitasAntwort {
        val zeiger = client?.query(SanitasVertrag.ADRESSE, arrayOf(SanitasVertrag.AB, SanitasVertrag.KCAL), Bundle.EMPTY, null)
            ?: return nichtLesbar(null)
        return zeiger.use(::auswerten)
    }

    private fun auswerten(zeiger: Cursor): SanitasAntwort {
        val ab = zeiger.getColumnIndex(SanitasVertrag.AB)
        val kcal = zeiger.getColumnIndex(SanitasVertrag.KCAL)
        if (ab < 0 || kcal < 0) return nichtLesbar(null)
        val ziele = mutableListOf<Wochenziel>()
        var zeilen = 0
        while (zeilen < Tagesziele.MAX_ZEILEN && zeiger.moveToNext()) {
            zeilen++
            val datum = if (zeiger.getType(ab) == Cursor.FIELD_TYPE_STRING) zeiger.getString(ab) else null
            val wert = if (zeiger.getType(kcal) == Cursor.FIELD_TYPE_INTEGER) zeiger.getLong(kcal) else null
            Tagesziele.zeile(datum, wert, TAGESZIEL_MIN..TAGESZIEL_MAX)?.let(ziele::add)
        }
        // Zeilen, von denen keine stimmt: Da passt etwas grundsätzlich nicht, die gemerkten Ziele bleiben besser stehen
        if (zeilen > 0 && ziele.isEmpty()) return nichtLesbar(null)
        return SanitasAntwort(SanitasLage.GELESEN, Tagesziele.geordnet(ziele))
    }

    private fun nichtLesbar(fehler: Exception?): SanitasAntwort {
        Log.w("FoodySanitas", "Tagesziel nicht lesbar" + if (fehler == null) ": keine passende Antwort" else "", fehler)
        return SanitasAntwort(SanitasLage.NICHT_LESBAR)
    }
}
