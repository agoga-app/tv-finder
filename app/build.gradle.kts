plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "rs.agoga.tvfinder"
    // 37.1: Compose BOM 2026.12.00 (Compose 1.13.1, androidx.core 1.19.0) traži kompajliranje protiv 37.1 (AD-13, #086).
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "rs.agoga.tvfinder"
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "0.1"
    }

    buildTypes {
        debug {
            // Druga aplikacija sa svojim podacima: ne dira ključeve ni knjigu release aplikacije (AD-13, W7).
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

// Story01BuildContractTest čita ove fajlove preko File; deklarisani su kao ulazi, pa izmena bilo kog
// od njih ponovo pokreće testove i bez clean (Murat #102, N1).
tasks.withType<Test>().configureEach {
    inputs.files(
        "src/main/AndroidManifest.xml",
        "src/main/res/values/strings.xml",
        "src/debug/res/values/strings.xml",
        "src/main/res/xml/data_extraction_rules.xml",
        "build.gradle.kts",
        rootProject.file("build.gradle.kts"),
        rootProject.file("settings.gradle.kts"),
        rootProject.file("gradle.properties"),
        rootProject.file("gradle/libs.versions.toml"),
    ).withPropertyName("story01ContractFiles").withPathSensitivity(PathSensitivity.RELATIVE)
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.tv.material)
    implementation(libs.androidx.activity.compose)

    testImplementation(libs.junit)
}
