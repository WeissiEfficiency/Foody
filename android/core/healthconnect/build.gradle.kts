// Zugang zu Health Connect ohne Foodys Daten (V13, ADR 0030): Verfügbarkeit, Erlaubnisse, Schreiben und Löschen beliebiger
// Datensätze, Weg zur Rechteverwaltung. Gemeinsamer Baustein für mehrere Apps: hängt nie an :core:data oder einem Feature.
plugins {
    alias(libs.plugins.foody.android.library)
}

android {
    namespace = "de.foody.core.healthconnect"
}

dependencies {
    // api: Datensätze, Zeiträume und der Vertrag der Erlaubnis-Anfrage stehen in der Schnittstelle
    api(libs.health.connect.client)
    constraints { implementation(libs.guava) { because("connect-client bringt eine Version mit bekannten Lücken mit") } }

    testImplementation(libs.junit4)
    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.robolectric)
}
