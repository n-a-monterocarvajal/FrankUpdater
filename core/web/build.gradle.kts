plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "io.github.n_a_monterocarvajal.frankupdater.sources"
    compileSdk = 37

    defaultConfig {
        minSdk = 23
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":core:model"))
    api(project(":core:compatibility"))
    api(libs.okhttp)
    implementation(libs.gson)
    implementation(libs.jsoup)
    coreLibraryDesugaring(libs.desugar)
}
