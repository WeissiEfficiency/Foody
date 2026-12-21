package de.foody.core.gesundheit

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import de.foody.core.data.Rechnen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlin.coroutines.CoroutineContext

/** Langlebiger Bereich des [GesundheitPlaner]s; lebt so lange wie die App. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class GesundheitBereich

/** Hilt-Modul der Anbindung an Health Connect. */
@Module
@InstallIn(SingletonComponent::class)
object GesundheitModul {
    @Provides
    @Singleton
    fun zugang(@ApplicationContext context: Context): GesundheitZugang =
        HealthConnectZugang({ HealthConnectClient.getSdkStatus(context) }, { HealthConnectClient.getOrCreate(context) })

    @Provides
    @Singleton
    @GesundheitBereich
    fun bereich(@Rechnen rechnen: CoroutineContext): CoroutineScope = CoroutineScope(SupervisorJob() + rechnen)
}

/** Die Einstellungen sehen nur die [GesundheitSteuerung]. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class GesundheitBindungen {
    @Binds
    abstract fun steuerung(dienst: GesundheitDienst): GesundheitSteuerung
}
