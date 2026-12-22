import com.android.build.api.dsl.CommonExtension
import com.android.build.api.variant.AndroidComponentsExtension
import com.android.build.api.variant.HasHostTests
import com.android.build.api.variant.HasHostTestsBuilder
import com.android.build.api.variant.HostTestBuilder
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.CacheableRule
import org.gradle.api.artifacts.ComponentMetadataContext
import org.gradle.api.artifacts.ComponentMetadataRule
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.newInstance
import org.gradle.kotlin.dsl.withType
import org.gradle.process.CommandLineArgumentProvider
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile
import javax.inject.Inject

/** Android-Versionen aller Module an einer Stelle. Alle Geräte im Haushalt laufen mit dem neuesten Android (ADR 0009). */
object FoodySdk {
    const val COMPILE = 37

    /** Compose Foundation 1.13 (Compose-BOM 2026.11) verlangt compileSdk 37.1 (S14). */
    const val COMPILE_MINOR = 1
    const val MIN = 36
    const val TARGET = 37
}

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

/** Gemeinsam für App und Bibliotheken: SDK-Stände, Java 17, Kotlin ohne Warnungen. */
internal fun Project.configureAndroid(android: CommonExtension) {
    android.compileSdk = FoodySdk.COMPILE
    android.compileSdkMinor = FoodySdk.COMPILE_MINOR
    android.defaultConfig.minSdk = FoodySdk.MIN
    android.compileOptions.sourceCompatibility = JavaVersion.VERSION_17
    android.compileOptions.targetCompatibility = JavaVersion.VERSION_17
    configureKotlin()
    werkzeugeMindestversionen()
}

/**
 * Lint, die Test-Werkzeuge des Android-Plugins und der Hilt-Compiler laden Pakete mit bekannten Lücken. Ihre Konfigurationen
 * legen die Plugins selbst an (Lint sogar losgelöst vom Modul), deshalb hängen die Mindestversionen (Bundle `werkzeugMindest` in
 * `gradle/libs.versions.toml`) als Metadaten-Regel an den Google-Bibliotheken, die sie mitbringen.
 */
private fun Project.werkzeugeMindestversionen() {
    val mindest = libs.findBundle("werkzeugMindest").get().get().map { it.toString() }
    for (modul in WERKZEUGE) dependencies.components.withModule(modul, WerkzeugMindestversionen::class.java) { params(mindest) }
}

private val WERKZEUGE = listOf(
    "com.android.tools.lint:lint-gradle", "com.android.tools:common", "com.android.tools:sdk-common", "com.android.tools:sdklib",
    "com.android.tools:repository", "com.android.tools.build:apkzlib", "com.android.tools.build:builder",
    "com.android.tools.analytics-library:crash", "com.google.dagger:hilt-compiler",
)

/** Setzt [mindest] („gruppe:name:version“) als Constraints an ein Modul; sie greifen nur, wenn das Paket ohnehin dabei ist. */
@CacheableRule
internal abstract class WerkzeugMindestversionen @Inject constructor(private val mindest: List<String>) : ComponentMetadataRule {
    override fun execute(context: ComponentMetadataContext) {
        context.details.allVariants { withDependencyConstraints { mindest.forEach { add(it) } } }
    }
}

/**
 * Unit-Tests nur in der Debug-Variante (E1): Release und Vorschau unterscheiden sich in Unit-Tests nicht (R8 läuft dort
 * nicht), `check` ließe sonst jeden Robolectric-Test zwei- bis dreimal laufen.
 */
internal fun Project.unitTestsNurDebug() {
    extensions.getByType(AndroidComponentsExtension::class.java).beforeVariants { variante ->
        if (variante.buildType != "debug") {
            (variante as? HasHostTestsBuilder)?.hostTests?.get(HostTestBuilder.UNIT_TEST_TYPE)?.enable = false
        }
    }
}

/**
 * Robolectric ohne eigenen Download (Stufe 9, S2): Von sich aus lädt Robolectric sein Android (`android-all-instrumented`,
 * gut 200 MB) erst im Test von Maven Central, ohne Wiederholung und an Gradles Cache vorbei. In der CI scheiterte das
 * oft (`MavenArtifactFetcher`). Jetzt lädt Gradle das Jar als gewöhnliche Abhängigkeit (Cache, auch der von
 * `setup-gradle`), und Robolectric liest es offline aus Gradles Cache-Ordner.
 */
internal fun Project.robolectricOffline() {
    val jars = configurations.create("robolectricAndroid") {
        isCanBeConsumed = false
        isTransitive = false
    }
    dependencies.add(jars.name, libs.findLibrary("robolectric-android-all").get())
    val argumente = objects.newInstance<RobolectricOffline>().apply { this.jars.from(jars) }
    tasks.withType<Test>().configureEach { jvmArgumentProviders.add(argumente) }
}

/** Schaltet Robolectric für einen Testlauf offline und zeigt ihm den Ordner mit dem Jar. */
internal abstract class RobolectricOffline : CommandLineArgumentProvider {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val jars: ConfigurableFileCollection

    // Robolectric sucht im Ordner nach `<artifactId>-<version>.jar`; so heißt die Datei auch in Gradles Cache.
    override fun asArguments() = listOf(
        "-Drobolectric.offline=true",
        "-Drobolectric.dependency.dir=${jars.singleFile.parentFile.absolutePath}",
    )
}

/**
 * Ruhende Stile (ADR 0025): Ihr Code liegt je Modul in `src/stile/` (Kotlin und Ressourcen), ihre Tests in
 * `src/testStile/kotlin`. Gradle baut beides nur mit `-Pfoody.stile`; sonst kommt `src/ohneStile/` dazu, das „kein
 * Stil“ meldet. Greift Milchglas-Code auf Stil-Code zu, bricht deshalb der normale Build.
 */
internal fun Project.stilQuellen() {
    val mitStilen = providers.gradleProperty("foody.stile").isPresent
    val haupt = if (mitStilen) "src/stile" else "src/ohneStile"
    fun vorhanden(ordner: String) = ordner.takeIf { file(it).isDirectory }
    // Beim Umschalten fallen ganze Quellordner weg; die inkrementelle Übersetzung ließ dabei alte Klassen stehen
    // (gesehen 2026-12-16: ein Stil-Test lief ohne Schalter). Als Eingabe erzwingt der Schalter ein volles Übersetzen.
    tasks.matching { it.name.startsWith("compile") && it.name.endsWith("Kotlin") }.configureEach {
        inputs.property("foody.stile", mitStilen)
    }
    extensions.getByType(AndroidComponentsExtension::class.java).onVariants { variante ->
        vorhanden("$haupt/kotlin")?.let { variante.sources.kotlin?.addStaticSourceDirectory(it) }
        vorhanden("$haupt/res")?.let { variante.sources.res?.addStaticSourceDirectory(it) }
        if (mitStilen) {
            val test = (variante as? HasHostTests)?.hostTests?.get(HostTestBuilder.UNIT_TEST_TYPE)
            vorhanden("src/testStile/kotlin")?.let { test?.sources?.kotlin?.addStaticSourceDirectory(it) }
        }
    }
}

internal fun Project.configureKotlin() {
    tasks.withType<KotlinJvmCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
            // Der Code ist warnungsfrei – so bleibt er es (z. B. neue Deprecations nach Bibliotheks-Updates).
            allWarningsAsErrors.set(true)
        }
    }
}
