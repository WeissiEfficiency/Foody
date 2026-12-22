// Health Connect (V11, ADR 0028): Ernährung aus dem Tagebuch nach Health Connect schreiben – Erlaubnis, Aufgabe
// (WorkManager) und Abbildung auf NutritionRecord. Der allgemeine Zugang liegt in :core:healthconnect (ADR 0030).
plugins {
    alias(libs.plugins.foody.android.library)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "de.foody.core.gesundheit"
}

dependencies {
    implementation(project(":core:data"))
    implementation(project(":core:healthconnect"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.coroutines.android)
    // api: NutritionRecord steht in der Schnittstelle (GesundheitZugang, Abbildung)
    api(libs.health.connect.client)
    // Aufgabe: einmaliger, eindeutiger Auftrag, Worker über Hilt (wie :core:sync)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.work.testing)
}
