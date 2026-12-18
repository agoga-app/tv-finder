import com.android.build.api.artifact.SingleArtifact
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import rs.agoga.tvfinder.buildcheck.DexScan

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
        versionCode = 13
        versionName = "0.13-pilot"
        // #255: Compose UI testovi (androidTest) samo na emulatoru tvfinder_tv30, nikad na TV-u.
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
        // N8 (pregled 5.1, #250): samo za BuildConfig.VERSION_NAME u User-Agent-u. Bez buildConfigField (KEY-02).
        buildConfig = true
    }

    // N10 (pregled 5.1): parser dex-a iz buildSrc (provere release APK-a) je i u JVM testovima, pod DexScanTest.
    sourceSets.getByName("test").java.directories.add(rootProject.file("buildSrc/src/main/java").path)
}

// MAN-03 (deo za dozvole i backup, priča 0.2): spojeni manifest release builda, sa dozvolama koje dodaju biblioteke.
// Dozvoljene su samo INTERNET i interna {applicationId}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION iz androidx.core
// (AD-14, #086); svaka druga obara build. RECORD_AUDIO je ponovo zabranjen: glas je odložen (#228, test-plan §12.0, MAN-03). Obara i networkSecurityConfig i debuggable=true.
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

// M5 (pregled 5.1, Boby #250): release APK ne sme da poziva Log.v, Log.d ni Log.i (proguard-rules.pro ih uklanja).
// Čita tabelu method_ids svakog classes*.dex u APK-u: R8 iz nje izbacuje metod na koji niko više ne poziva,
// pa ako tu postoji Landroid/util/Log; sa imenom v, d ili i, neki poziv je ostao.
abstract class CheckDexLoggingTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val apkDir: DirectoryProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val apks = apkDir.get().asFile.walkTopDown().filter { it.isFile && it.name.endsWith(".apk") }.toList()
        if (apks.isEmpty()) throw GradleException("checkReleaseDexLogging: nema release APK-a u ${apkDir.get().asFile}")
        val found = sortedSetOf<String>()
        var dexCount = 0
        for (apk in apks) {
            ZipFile(apk).use { zip ->
                for (entry in zip.entries().asSequence().filter { Regex("""classes\d*\.dex""").matches(it.name) }) {
                    dexCount++
                    val dex = zip.getInputStream(entry).use { it.readBytes() }
                    // Imena metoda klase "Landroid/util/Log;" iz skupa {v, d, i} (buildSrc DexScan, pod DexScanTest).
                    found += DexScan.diagnosticLogCalls(dex).map { "${apk.name}!${entry.name}: Log.$it" }
                }
            }
        }
        report.get().asFile.writeText("dex: $dexCount\nLog.v/d/i: ${found.ifEmpty { setOf("nema") }.joinToString()}\n")
        if (dexCount == 0) throw GradleException("checkReleaseDexLogging: APK nema classes.dex")
        if (found.isNotEmpty()) throw GradleException("Release poziva dijagnostički log (M5): ${found.joinToString()}")
    }
}

// #255 (Boby): androidTest paket (ui-test-junit4, ui-test-manifest, androidx.test runner i ext-junit) ne sme u release.
// Proverava tri mesta: graf zavisnosti releaseRuntimeClasspath, type_ids svakog classes*.dex u release APK-u
// i spojeni manifest (ui-test-manifest dodaje izvezenu androidx.activity.ComponentActivity, samo u debug).
abstract class CheckReleaseNoTestCodeTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val apkDir: DirectoryProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:Input
    abstract val runtimeModules: ListProperty<String>

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val problems = sortedSetOf<String>()
        runtimeModules.get().filter(::isTestModule).forEach { problems += "zavisnost u release: $it" }
        val apks = apkDir.get().asFile.walkTopDown().filter { it.isFile && it.name.endsWith(".apk") }.toList()
        if (apks.isEmpty()) throw GradleException("checkReleaseNoTestCode: nema release APK-a u ${apkDir.get().asFile}")
        var dexCount = 0
        for (apk in apks) {
            ZipFile(apk).use { zip ->
                for (entry in zip.entries().asSequence().filter { Regex("""classes\d*\.dex""").matches(it.name) }) {
                    dexCount++
                    val dex = zip.getInputStream(entry).use { it.readBytes() }
                    DexScan.testTypes(dex).forEach { problems += "${apk.name}!${entry.name}: $it" }
                }
            }
        }
        if (dexCount == 0) throw GradleException("checkReleaseNoTestCode: APK nema classes.dex")
        val manifest = mergedManifest.get().asFile.readText()
        for (marker in listOf("androidx.test", "androidx.compose.ui.test", "androidx.activity.ComponentActivity", "<instrumentation")) {
            if (manifest.contains(marker)) problems += "manifest: $marker"
        }
        report.get().asFile.writeText(
            "moduli: ${runtimeModules.get().size}\ndex: $dexCount\nproblemi: ${problems.ifEmpty { setOf("nema") }.joinToString()}\n",
        )
        if (problems.isNotEmpty()) throw GradleException("Release sadrži test kod (#255): ${problems.joinToString("; ")}")
    }

    private fun isTestModule(id: String): Boolean =
        id.startsWith("androidx.test") || id.startsWith("androidx.compose.ui:ui-test") || id.startsWith("junit:")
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
        val dexLogging = tasks.register<CheckDexLoggingTask>("checkReleaseDexLogging") {
            group = "verification"
            description = "Proverava da release APK ne poziva Log.v, Log.d ni Log.i (M5, proguard-rules.pro)."
            apkDir.set(variant.artifacts.get(SingleArtifact.APK))
            report.set(layout.buildDirectory.file("reports/dex/release-log-calls.txt"))
        }
        tasks.matching { it.name in setOf("assembleRelease", "check") }.configureEach { dependsOn(dexLogging) }
        val noTestCode = tasks.register<CheckReleaseNoTestCodeTask>("checkReleaseNoTestCode") {
            group = "verification"
            description = "Proverava da release nema androidx.test ni compose ui-test (zavisnosti, dex, manifest), #255."
            apkDir.set(variant.artifacts.get(SingleArtifact.APK))
            mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
            runtimeModules.set(
                variant.runtimeConfiguration.incoming.resolutionResult.rootComponent.map { root ->
                    val seen = linkedSetOf<String>()
                    fun walk(c: ResolvedComponentResult) {
                        for (d in c.dependencies) {
                            val selected = (d as? ResolvedDependencyResult)?.selected ?: continue
                            val mv = selected.moduleVersion
                            val id = if (mv != null) "${mv.group}:${mv.name}:${mv.version}" else selected.id.displayName
                            if (seen.add(id)) walk(selected)
                        }
                    }
                    walk(root)
                    seen.toList()
                },
            )
            report.set(layout.buildDirectory.file("reports/dex/release-test-code.txt"))
        }
        tasks.matching { it.name in setOf("assembleRelease", "check") }.configureEach { dependsOn(noTestCode) }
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

    // #255 (Aleksandar #254, Boby): Compose UI testovi na emulatoru; checkReleaseNoTestCode drži ih van release-a.
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
