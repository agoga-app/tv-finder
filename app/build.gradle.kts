import com.android.build.api.artifact.SingleArtifact
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "rs.agoga.tvfinder"
    // 37.1: Compose BOM 2026.12.00 (Compose 1.13.1, androidx.core 1.19.0) traži kompajliranje protiv 37.1 (AD-13, #086).
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    // Potpis za release (AD-13): putanja i lozinke samo iz ~/.gradle/gradle.properties na laptopu.
    // Bez ova četiri svojstva release se gradi nepotpisan (app-release-unsigned.apk); postupak je u app/README.md.
    val signingProps = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
        .associateWith { providers.gradleProperty("tvfinder.release.$it").orNull }
    val releaseSigning = when {
        signingProps.values.all { it.isNullOrBlank() } -> null
        signingProps.values.any { it.isNullOrBlank() } -> throw GradleException(
            "Potpis za release: u ~/.gradle/gradle.properties nedostaju " +
                signingProps.filterValues { it.isNullOrBlank() }.keys.joinToString { "tvfinder.release.$it" } +
                " (vidi app/README.md).",
        )
        else -> {
            val store = file(signingProps.getValue("storeFile")!!)
            if (!store.isFile) {
                throw GradleException("Potpis za release: tvfinder.release.storeFile ne pokazuje na postojeći fajl (vidi app/README.md).")
            }
            signingConfigs.create("release") {
                storeFile = store
                storePassword = signingProps.getValue("storePassword")
                keyAlias = signingProps.getValue("keyAlias")
                keyPassword = signingProps.getValue("keyPassword")
            }
        }
    }

    defaultConfig {
        applicationId = "rs.agoga.tvfinder"
        minSdk = 28
        targetSdk = 36
        // Ručno +1 pre svake instalacije na TV (adb install -r); tabela instalacija je u app/README.md.
        versionCode = 6
        versionName = "0.6-pilot"
    }

    buildTypes {
        debug {
            // Druga aplikacija sa svojim podacima: ne dira ključeve ni knjigu release aplikacije (AD-13, W7).
            applicationIdSuffix = ".debug"
        }
        release {
            // R8 uključen (AD-13): skraćivanje koda i resursa.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = releaseSigning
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

// MAN-03 (deo za dozvole i backup, priča 0.2): spojeni manifest release builda, sa dozvolama koje dodaju biblioteke.
// Dozvoljene su samo INTERNET, RECORD_AUDIO i interna {applicationId}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION
// iz androidx.core (AD-14, #086); svaka druga obara build. Obara i networkSecurityConfig i debuggable=true.
// <queries> se proverava od priče 0.4.
abstract class CheckMergedManifestTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:Input
    abstract val applicationId: Property<String>

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val ns = "http://schemas.android.com/apk/res/android"
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val root = factory.newDocumentBuilder().parse(mergedManifest.get().asFile).documentElement
        fun elements(tag: String): List<Element> {
            val nodes = root.getElementsByTagName(tag)
            return (0 until nodes.length).map { nodes.item(it) as Element }
        }
        val allowed = setOf(
            "android.permission.INTERNET",
            "android.permission.RECORD_AUDIO",
            "${applicationId.get()}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
        )
        val permissions = (elements("uses-permission") + elements("uses-permission-sdk-23"))
            .map { it.getAttributeNS(ns, "name") }
            .sorted()
        val app = elements("application").single()
        val problems = buildList {
            (permissions.toSet() - allowed).forEach { add("nedozvoljena dozvola: $it") }
            if (app.getAttributeNS(ns, "allowBackup") != "false") add("allowBackup nije false")
            if (app.getAttributeNS(ns, "usesCleartextTraffic") != "false") add("usesCleartextTraffic nije false")
            if (app.getAttributeNS(ns, "fullBackupContent") != "false") add("fullBackupContent nije false")
            if (app.getAttributeNS(ns, "dataExtractionRules").isEmpty()) add("nema dataExtractionRules")
            // Murat #122 N3: networkSecurityConfig ima prednost nad usesCleartextTraffic (Android 7+), pa ga ne dozvoljavamo.
            if (app.getAttributeNS(ns, "networkSecurityConfig").isNotEmpty()) add("postoji networkSecurityConfig")
            // Murat #122 N5: release ne sme biti debuggable.
            if (app.getAttributeNS(ns, "debuggable") == "true") add("debuggable je true")
        }
        report.get().asFile.writeText(
            "dozvole: ${permissions.joinToString()}\nproblemi: ${problems.ifEmpty { listOf("nema") }.joinToString()}\n",
        )
        if (problems.isNotEmpty()) {
            throw GradleException("Spojeni manifest ne poštuje AD-14: ${problems.joinToString("; ")}")
        }
    }
}

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        val check = tasks.register<CheckMergedManifestTask>("checkReleaseMergedManifest") {
            group = "verification"
            description = "Proverava dozvole i backup u spojenom manifestu release builda (AD-14)."
            mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
            applicationId.set(variant.applicationId)
            report.set(layout.buildDirectory.file("reports/manifest/release-merged-manifest.txt"))
        }
        tasks.matching { it.name in setOf("packageRelease", "bundleRelease", "check") }.configureEach { dependsOn(check) }
    }

    // Murat #122 N4 i N5: release se potpisuje samo release ključem (ili ostaje nepotpisan) i nije debuggable.
    finalizeDsl { ext ->
        val release = ext.buildTypes.getByName("release")
        val signing = release.signingConfig
        if (signing != null && signing.name != "release") {
            throw GradleException("Release sme biti potpisan samo release ključem, a ne '${signing.name}' (AD-13).")
        }
        if (release.isDebuggable) {
            throw GradleException("Release ne sme biti debuggable (AD-13).")
        }
    }
}

// Story01BuildContractTest čita ove fajlove preko File; deklarisani su kao ulazi, pa izmena bilo kog
// od njih ponovo pokreće testove i bez clean (Murat #102, N1).
tasks.withType<Test>().configureEach {
    // Zvuk splasha 4.6: SplashSoundTest upisuje WAV za slušanje pre TV-a samo kad se zada
    // -Ptvfinder.splashWav=<putanja> (van repoa, npr. tv-finder-privatno/splash-zvuk.wav).
    providers.gradleProperty("tvfinder.splashWav").orNull?.let { systemProperty("tvfinder.splashWav", it) }
    inputs.files(
        "src/main/AndroidManifest.xml",
        "src/main/res/values/strings.xml",
        "src/debug/res/values/strings.xml",
        "src/main/res/xml/data_extraction_rules.xml",
        "src/main/res",
        "src/main/java/rs/agoga/tvfinder/MainActivity.kt",
        // Priča 0.1b: Story01bSplashContractTest čita sve .kt fajlove u paketu (Splash.kt, SplashTiming.kt).
        "src/main/java",
        "build.gradle.kts",
        "proguard-rules.pro",
        "README.md",
        rootProject.file("build.gradle.kts"),
        rootProject.file("settings.gradle.kts"),
        rootProject.file("gradle.properties"),
        rootProject.file("gradle/libs.versions.toml"),
        // Priča 0.3: DesignTokensTest poredi tokene sa Sallynim DESIGN.md.
        rootProject.file("docs/02-ux/DESIGN.md"),
    ).withPropertyName("contractFiles").withPathSensitivity(PathSensitivity.RELATIVE)
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.tv.material)
    implementation(libs.androidx.activity.compose)
    // Prototip (#188), odobreno u #065: mreža, JSON, coroutines, slike.
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver3)
}
