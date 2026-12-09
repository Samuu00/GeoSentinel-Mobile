// Script di build del modulo shared, il cuore dell'app in Kotlin Multiplatform: contiene logica, accesso ai dati e
// interfaccia in Compose, condivisi tra Android e iOS. Su iOS diventa il framework statico "Shared" usato da Xcode.
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.konan.target.KonanTarget
import java.net.URI
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

/** Slice dell'xcframework di ONNX Runtime per ogni target Kotlin. */
val ONNX_RUNTIME_SLICES = mapOf(KonanTarget.IOS_ARM64 to "ios-arm64", KonanTarget.IOS_SIMULATOR_ARM64 to "ios-arm64_x86_64-simulator")
val onnxRuntimeVersion = libs.versions.onnxruntime.get()
val onnxRuntimeDir = layout.buildDirectory.dir("onnxruntime/$onnxRuntimeVersion").get().asFile

/**
 * ONNX Runtime per iOS (riconoscimento dei funghi, M16): Microsoft non pubblica più il pacchetto Swift, quindi
 * l'xcframework statico si prende dal pacchetto NuGet ufficiale Microsoft.ML.OnnxRuntime (firmato da Microsoft, stessa
 * versione dell'AAR Android). Si usa solo se lo SHA-256 del pacchetto è quello fissato qui; per ogni slice il task lascia
 * `libonnxruntime.a` e gli header.
 */
val prepareOnnxRuntimeIos = tasks.register("prepareOnnxRuntimeIos") {
    val url = "https://api.nuget.org/v3-flatcontainer/microsoft.ml.onnxruntime/$onnxRuntimeVersion/microsoft.ml.onnxruntime.$onnxRuntimeVersion.nupkg"
    // SHA-256 del .nupkg 1.32.0: va aggiornato insieme alla versione in libs.versions.toml.
    val sha256 = "a9150bc2992cbbb6722070da9910e1ffa989a8bfc67bdd5bb8e745ca755641db"
    val outputDir = onnxRuntimeDir
    val slices = ONNX_RUNTIME_SLICES.values.toList()
    val workDir = temporaryDir
    inputs.property("url", url)
    inputs.property("sha256", sha256)
    outputs.dir(outputDir)
    // Kotlin/Native compila per iOS solo su macOS: altrove il pacchetto (184 MB) non si scarica.
    onlyIf { System.getProperty("os.name").startsWith("Mac") }
    doLast {
        val nupkg = File(workDir, "onnxruntime.nupkg")
        val digest = MessageDigest.getInstance("SHA-256")
        URI(url).toURL().openStream().use { input ->
            DigestInputStream(input, digest).use { verified -> nupkg.outputStream().use { verified.copyTo(it) } }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        check(actual == sha256) { "SHA-256 del pacchetto ONNX Runtime diverso da quello atteso: $actual" }

        val xcframeworkZip = File(workDir, "onnxruntime.xcframework.zip")
        ZipFile(nupkg).use { zip ->
            zip.getInputStream(zip.getEntry("runtimes/ios/native/onnxruntime.xcframework.zip")).use { input ->
                xcframeworkZip.outputStream().use { input.copyTo(it) }
            }
        }
        outputDir.deleteRecursively()
        // Dall'xcframework servono solo binario e header delle slice usate (la slice Mac Catalyst ha link simbolici).
        ZipFile(xcframeworkZip).use { zip ->
            for (entry in zip.entries()) {
                if (entry.isDirectory) continue
                for (slice in slices) {
                    val prefix = "onnxruntime.xcframework/$slice/onnxruntime.framework/"
                    if (!entry.name.startsWith(prefix)) continue
                    val rest = entry.name.removePrefix(prefix)
                    val target = when {
                        rest == "onnxruntime" -> File(outputDir, "$slice/libonnxruntime.a")
                        rest.startsWith("Headers/") && !rest.contains("..") -> File(outputDir, "$slice/include/" + rest.removePrefix("Headers/"))
                        else -> null
                    } ?: continue
                    target.parentFile.mkdirs()
                    zip.getInputStream(entry).use { input -> target.outputStream().use { input.copyTo(it) } }
                }
            }
        }
        for (slice in slices) check(File(outputDir, "$slice/libonnxruntime.a").isFile) { "slice $slice mancante nel pacchetto" }
        nupkg.delete()
        xcframeworkZip.delete()
    }
}

kotlin {
    compilerOptions {
        // Room in KMP richiede un expect object (AppDatabaseConstructor), e le classi expect/actual sono ancora in Beta:
        // l'opzione abilita esplicitamente la funzionalità.
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }
    listOf(
        // Target iOS (dispositivo e simulatore Apple Silicon): ognuno produce il framework statico "Shared".
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
        // API C di ONNX Runtime: header e libreria statica della slice giusta, preparati da prepareOnnxRuntimeIos.
        // La libreria finisce nel klib e da lì nel framework statico Shared.
        val slice = File(onnxRuntimeDir, ONNX_RUNTIME_SLICES.getValue(iosTarget.konanTarget))
        iosTarget.compilations.getByName("main").cinterops.create("onnxruntime") {
            definitionFile = project.file("src/nativeInterop/cinterop/onnxruntime.def")
            packageName = "it.unical.geosentinel_mobile.onnxruntime"
            compilerOpts("-I${File(slice, "include").absolutePath}")
            extraOpts("-libraryPath", slice.absolutePath, "-staticLibrary", "libonnxruntime.a")
            tasks.named(interopProcessingTaskName) { dependsOn(prepareOnnxRuntimeIos) }
        }
    }

    android {
        namespace = "it.unical.geosentinel_mobile.shared"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()

        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        // Le risorse Android sono abilitate e disponibili anche ai test host (Robolectric).
        androidResources {
            enable = true
        }
        withHostTest {
            isIncludeAndroidResources = true
        }
        // Test sul dispositivo in un albero separato da commonTest: i test comuni girano già sulla JVM e su iOS, e i loro
        // nomi con gli spazi non passano da D8 per le versioni di Android precedenti alla 11 (minSdk 24).
        withDeviceTestBuilder {}.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }

    sourceSets {
        // Dipendenze solo Android: motore HTTP OkHttp, Credential Manager e ID token di Google per il login.
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.compose.uiTooling)
            implementation(libs.ktor.client.okhttp)
            // Riconoscimento dei funghi sul telefono (M16): solo il runtime CPU, nessun modello nell'APK
            implementation(libs.onnxruntime.android)
            // Activity Compose serve al selettore di foto di sistema (Photo Picker).
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.credentials)
            implementation(libs.androidx.credentials.playServices)
            implementation(libs.googleid)
            // Su Android il motore di MapLibre va scelto esplicitamente (OpenGL ES o Vulkan): senza, la mappa va in crash
            // all'apertura perché manca libmaplibre-native-c.so. OpenGL ES funziona su tutti i telefoni e sull'emulatore;
            // su iOS il motore Metal arriva da solo.
            implementation(libs.maplibre.native.runtime.opengl)
        }
        // Dipendenze solo iOS: motore HTTP Darwin (URLSession).
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        // Dipendenze comuni: client generato dell'API, Compose, ciclo di vita, Ktor, kotlinx, Koin, navigazione, Room,
        // DataStore, MapLibre, Coil e Kermit.
        commonMain.dependencies {
            implementation(project(":apiClient"))
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.materialIconsCore)
            implementation(libs.compose.ui)
            implementation(libs.compose.ui.backhandler)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)

            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.auth)
            implementation(libs.ktor.client.contentNegotiation)
            implementation(libs.ktor.client.logging)
            implementation(libs.ktor.serialization.kotlinxJson)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.datetime)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.koin.core)
            implementation(libs.koin.composeViewmodel)
            implementation(libs.navigation.compose)
            implementation(libs.room.runtime)
            implementation(libs.sqlite.bundled)
            implementation(libs.datastore.preferences)
            implementation(libs.maplibre.compose)
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor3)
            implementation(libs.kermit)
        }
        // Dipendenze dei test comuni: kotlin-test, coroutine di test, Turbine e motore HTTP finto di Ktor.
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
            implementation(libs.ktor.client.mock)
        }
        // Test di UI di Compose sulla JVM con Robolectric: girano nel job android della CI.
        getByName("androidHostTest").dependencies {
            implementation(libs.compose.uiTestJunit4)
            implementation(libs.robolectric)
        }
        // Test sull'emulatore o su un dispositivo (./gradlew :shared:connectedAndroidDeviceTest), con il Keystore vero.
        getByName("androidDeviceTest").dependencies {
            implementation(libs.kotlin.testJunit)
            implementation(libs.androidx.testRunner)
            implementation(libs.androidx.testExt.junit)
        }
    }
}

// Cartella in cui Room esporta lo schema del database a ogni versione; va salvata nel repository per le migrazioni.
room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    androidRuntimeClasspath(libs.compose.uiTooling)
    // Room in KMP: il compilatore delle annotazioni va aggiunto a KSP per ogni target.
    add("kspAndroid", libs.room.compiler)
    add("kspIosArm64", libs.room.compiler)
    add("kspIosSimulatorArm64", libs.room.compiler)
}