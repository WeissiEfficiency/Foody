package de.foody.app.widget

import android.app.Application
import android.appwidget.AppWidgetManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.foody.app.R
import de.foody.core.data.DarstellungSpeicher
import de.foody.core.data.TageszielSpeicher
import de.foody.core.data.db.FoodyDatenbank
import de.foody.core.data.heute.HeuteRepository
import de.foody.core.data.tagebuch.TagebuchRepository
import de.foody.domain.Mahlzeit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.assertEquals

/** Die Daten der Widgets, und dass der Beobachter nur abfragt, wofür ein Widget auf dem Homescreen liegt (Review W2). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = Application::class)
class WidgetBeobachterTest {
    private val kontext = ApplicationProvider.getApplicationContext<Application>()
    private val db = Room.inMemoryDatabaseBuilder(kontext, FoodyDatenbank::class.java).addCallback(FoodyDatenbank.CALLBACK).build()
    private val tagebuch = TagebuchRepository(db) { 1L }
    private val quelle = WidgetDatenQuelle(db, HeuteRepository(db, EmptyCoroutineContext), tagebuch, TageszielSpeicher(kontext))
    private val beobachter = WidgetBeobachter(quelle, DarstellungSpeicher(kontext))

    @After
    fun schliessen() = db.close()

    /** „Kalorien“ bekommt das Eiweiß des Tages; fehlt es einem Eintrag, als Untergrenze (Regel 43). */
    @Test
    fun eiweissDesTages() = runBlocking {
        val heute = LocalDate.now()
        tagebuch.frei(heute, Mahlzeit.SNACK, "Skyr", 130, BigDecimal("22"), null, null)
        assertEquals(22 to true, quelle.heute().first().let { it.eiweiss to it.eiweissVollstaendig })
        tagebuch.frei(heute, Mahlzeit.SNACK, "Kuchen", 300, null, null, null)
        assertEquals(22 to false, quelle.heute().first().let { it.eiweiss to it.eiweissVollstaendig })
    }

    @Test
    fun ohneWidgetsBeobachtetErNichts() {
        beobachter.sicherstellen(kontext)
        assertEquals(emptySet(), beobachter.laufende())
    }

    @Test
    fun nurWasAufDemHomescreenLiegt() {
        shadowOf(AppWidgetManager.getInstance(kontext)).createWidget(KalorienWidget::class.java, R.layout.widget_kalorien)
        beobachter.sicherstellen(kontext)
        assertEquals(setOf("heute"), beobachter.laufende())
        // Ein weiteres Widget derselben Daten startet keinen zweiten Lauf, ein neues Widget seinen eigenen
        shadowOf(AppWidgetManager.getInstance(kontext)).createWidget(EinkaufWidget::class.java, R.layout.widget_einkauf)
        beobachter.sicherstellen(kontext)
        assertEquals(setOf("heute", "einkauf"), beobachter.laufende())
    }
}
