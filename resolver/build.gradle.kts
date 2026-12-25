plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "io.github.n_a_monterocarvajal.frankupdater.resolver"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.n_a_monterocarvajal.frankupdater.resolver"
        minSdk = 23
        targetSdk = 37
        versionCode = 2
        versionName = "0.2.0"
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":core:web"))
    coreLibraryDesugaring(libs.desugar)
    testImplementation(libs.junit)
}

tasks.withType<Test>().configureEach {
    val liveWeb = providers.environmentVariable("FRANK_LIVE_WEB").orElse("0").get()
    inputs.property("liveWeb", liveWeb)
    environment("FRANK_LIVE_WEB", liveWeb)
    if (liveWeb == "1") outputs.upToDateWhen { false }
}
