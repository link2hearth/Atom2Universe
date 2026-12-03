import org.gradle.api.tasks.PathSensitivity
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import java.util.Properties
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
}

/**
 * Les dessins et images tirés de packs ou générés ne sont jamais en clair dans l'APK : [EncryptAssetsTask] les
 * compresse puis les chiffre (AES) au moment du build, et `util/SecureAssets.kt` les rend lisibles à la lecture.
 * La clé vient de `local.properties` (`a2u.assetKey`, jamais sur GitHub) : sans elle (une copie du dépôt), rien
 * n'est chiffré, et ces dossiers y sont de toute façon chiffrés par git-crypt, donc absents pour l'appli.
 * Un nouveau dossier à protéger s'ajoute ici ET dans `.gitattributes`, et se lit par `SecureAssets`.
 */
val assetKeyHex: String = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}.getProperty("a2u.assetKey", "").trim()

// La clé n'est pas une chaîne du dex : elle est brouillée en octets dans la bibliothèque native (voir
// cpp/assetkey_jni.cpp), reconstituée à l'exécution. L'en-tête `assetkey_generated.h` (ignoré par git) est
// réécrit ici depuis `local.properties`, chaque octet masqué par (0x5A + i*31). Copie du dépôt sans clé = pas
// d'en-tête, clé vide, et les images chiffrées par git-crypt sont de toute façon absentes.
run {
    val bytes = if (assetKeyHex.length == 32) {
        (0 until 16).map { i -> (assetKeyHex.substring(i * 2, i * 2 + 2).toInt(16) xor ((0x5A + i * 31) and 0xFF)) }
    } else null
    val header = buildString {
        append("// Généré au build depuis local.properties — ne pas éditer ni committer.\n")
        if (bytes == null) append("#define A2U_HAS_KEY 0\n")
        else {
            append("#define A2U_HAS_KEY 1\n")
            append("static const unsigned char A2U_ENC[16] = {")
            append(bytes.joinToString(",") { it.toString() })
            append("};\n")
        }
    }
    val file = file("src/main/cpp/assetkey_generated.h")
    if (!file.exists() || file.readText() != header) file.writeText(header)
}

val protectedAssetPrefixes = listOf(
    "pixel/", "glutton/", "papattes/", "mercerie/", "mochi/", "mahjong/",
    "colorstack/backdrops/", "golf/textures/", "studio/hub.webp", "garden/field_vehicles.png",
)

abstract class EncryptAssetsTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val input: DirectoryProperty

    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @get:Input
    abstract val keyHex: Property<String>

    @get:Input
    abstract val prefixes: ListProperty<String>

    @TaskAction
    fun run() {
        val inDir = input.get().asFile
        val outDir = output.get().asFile
        outDir.deleteRecursively()
        outDir.mkdirs()
        val key = keyHex.get().chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val random = SecureRandom()
        inDir.walkTopDown().filter { it.isFile }.forEach { file ->
            val rel = file.relativeTo(inDir).invariantSeparatorsPath
            val dest = File(outDir, rel).apply { parentFile.mkdirs() }
            if (key.isEmpty() || prefixes.get().none { rel.startsWith(it) }) {
                file.copyTo(dest, overwrite = true)
                return@forEach
            }
            // Compressé avant d'être chiffré : un fichier chiffré ne se compresse plus dans l'APK.
            val packed = ByteArrayOutputStream().also { bytes ->
                DeflaterOutputStream(bytes, Deflater(9)).use { it.write(file.readBytes()) }
            }.toByteArray()
            val iv = ByteArray(16).also(random::nextBytes)
            val cipher = Cipher.getInstance("AES/CTR/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"),
                IvParameterSpec(iv))
            dest.outputStream().use { out ->
                out.write("A2UE".toByteArray())
                out.write(iv)
                out.write(cipher.doFinal(packed))
            }
        }
    }
}

androidComponents {
    onVariants { variant ->
        val task = tasks.register<EncryptAssetsTask>("encrypt${variant.name.replaceFirstChar { it.uppercase() }}Assets") {
            keyHex.set(assetKeyHex)
            prefixes.set(protectedAssetPrefixes)
        }
        variant.artifacts.use(task)
            .wiredWithDirectories(EncryptAssetsTask::input, EncryptAssetsTask::output)
            .toTransform(com.android.build.api.artifact.SingleArtifact.ASSETS)
    }
}

android {
    namespace = "com.Atom2Universe.app"
    compileSdk = 36
    buildFeatures {
        buildConfig = true
        prefab = true  // Enable prefab for native dependencies (FluidSynth)
    }


    defaultConfig {
        applicationId = "com.Atom2Universe.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 20

        versionName = "0.3.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Seules l'anglais (défaut) et le français sont livrés.
        resourceConfigurations += listOf("en", "fr")

        // arm64 uniquement pour réduire la taille de l'APK
        // ChromeOS (x86_64) n'est pas ciblé
        ndk {
            abiFilters += "arm64-v8a"
        }

        // Configure CMake for FluidSynth JNI wrapper
        externalNativeBuild {
            cmake {
                cppFlags += "-std=c++17"
                arguments += "-DANDROID_STL=c++_shared"
            }
        }
    }

    // CMake build configuration
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    lint {
        disable += "ChromeOsAbiSupport"
    }

    buildTypes {
        debug {
            // Suffixe pour avoir debug et release en parallèle
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-DEBUG"
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }

    // Robolectric charge les ressources de l'appli pour les tests d'interface.
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    // La banque Orchestral (60 Mo) est lue directement dans l'APK : compressée, il faudrait la
    // décompresser à chaque ouverture (≈ 0,6 s sur tablette) pour 10 Mo gagnés.
    androidResources {
        noCompress += "sf2"
    }

    // Résout les conflits de librairies natives entre mididriver, ffmpeg-kit et fluidsynth
    packaging {
        jniLibs {
            pickFirsts += listOf(
                "lib/arm64-v8a/libc++_shared.so",
                "lib/arm64-v8a/liboboe.so"
            )
        }
        resources {
            excludes += listOf(
                "META-INF/INDEX.LIST",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/license.txt",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
                "META-INF/notice.txt"
            )
        }
    }

    // Garde l'anglais ET le français dans l'AAB : sans ça, le Play Store n'installerait que
    // la langue du téléphone, et le choix de langue dans l'appli n'aurait plus rien à afficher.
    bundle {
        language {
            enableSplit = false
        }
    }
}

/**
 * Les fichiers de chaines comptent comme entrees des tests unitaires.
 *
 * `GearPanelFormatTest` lit `strings_trebuchet.xml` **sur le disque** pour essayer chaque
 * format avec l'argument qu'il recevra a l'ecran : c'est le seul moyen d'attraper un
 * `%d` nourri par un `Float`, que rien dans le Kotlin ne peut voir. Mais Gradle ne
 * devine pas cette lecture — pour lui, une tache de test ne depend que des classes — et
 * il declarait donc la tache a jour quand seul le XML avait bouge. Le garde-fou restait
 * vert sur une chaine deja cassee, ce qui est pire que pas de garde-fou du tout.
 */
tasks.withType<Test>().configureEach {
    inputs.files(
        fileTree("src/main/res") { include("values*/strings*.xml") }
    ).withPropertyName("stringResources").withPathSensitivity(PathSensitivity.RELATIVE)
}

/**
 * Deux familles dans `src/test`, qu'il ne faut pas lancer ensemble.
 *
 * - Les **garde-fous** verifient quelque chose (assertions) et durent quelques secondes :
 *   ils tournent par defaut avec `testDebugUnitTest`.
 * - Les **bancs de mesure** simulent des milliers de parties ou dessinent des apercus, pour
 *   *regler* un jeu ; ils ne verifient (presque) rien et peuvent durer des dizaines de
 *   minutes. Ils ne tournent que sur demande explicite :
 *
 *       ./gradlew testDebugUnitTest -PbancsMesure --tests "*RoguelikeSimulationTest.goldEconomy"
 *
 * Sans `-PbancsMesure`, ces classes sont exclues : meme un `--tests` qui les vise ne trouve
 * rien. Quand un nouveau banc apparait, l'ajouter a cette liste.
 */
val bancsDeMesure = listOf(
    "*.atomblocks.AtomBlocksBalanceSimulationTest",
    "*.roguelike.RoguelikeSimulationTest",
    "*.trebuchet.TrebuchetApercuTest",
    "*.coinpusher.CoinPusherLevelDumpTest",
    "*.coinpusher.CoinPusherPileBakeTest",
    "*.zoomcanvas.ZoomPerfBench",
    "*.toyboxracers.ToyboxCircuitApercuTest",
    "*.caves.world.CaveReliefApercuTest",
    "*.golf.ClassicGolfApercuTest",
    "*.golf.GolfTerrainApercuTest",
    "*.golf.GolfTerrainPerformanceTest",
    "*.papattes.PapattesDiagTest",
    "*.golf.MiniGolfApercuTest",
    "*.golf.GardensScoringCalibrationTest",
    "*.golf.GardensPuttingBenchmarkTest",
    "*.mycology.FungusPlateApercuTest",
    "*.mercerie.MercerieBalanceTest",
    "*.sokoban.SokobanForgeBench",
    "*.motocross.MotoRobotBench",
    "*.pixel.PxCloudsApercuTest",
)
if (!providers.gradleProperty("bancsMesure").isPresent) {
    tasks.withType<Test>().configureEach {
        filter { bancsDeMesure.forEach { excludeTestsMatching(it) } }
    }
} else {
    // Changing a campaign's seed/sample set must run it again even when the code is unchanged.
    tasks.withType<Test>().configureEach {
        // Les bancs explorent des millions de positions (fabrique du Sokoban) : plus de mémoire.
        maxHeapSize = "4g"
        listOf("ATOM_BLOCKS_SIM_TAG", "ATOM_BLOCKS_SIM_SAMPLES", "ATOM_BLOCKS_SIM_SEED_OFFSET").forEach { name ->
            inputs.property(name, providers.environmentVariable(name).orElse(""))
        }
    }
}

dependencies {
    // Atlas anatomique natif : conserver les trois bibliothèques à la même version.
    implementation(libs.filament.android)
    implementation(libs.filament.gltfio)
    implementation(libs.filament.utils)
    // Core Android
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)

    // Layout & UI
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.gridlayout)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.viewpager2)
    implementation(libs.flexbox)

    // Lifecycle
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.livedata.ktx)

    // Room Database (MIDI & Music library)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Media & Audio
    implementation(libs.androidx.media)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.hls)

    // Network & Async
    implementation(libs.okhttp)
    implementation(libs.kotlinx.coroutines.android)

    // File access
    implementation(libs.androidx.documentfile)

    // MIDI Driver (Sonivox EAS synthesis) - local module
    implementation(project(":mididriver"))

    // SF2 SoundFont support via FluidSynth
    implementation(libs.fluidsynth)

    // MIDI Parser (android-midi-lib)
    implementation(libs.android.midi.lib)

    // JAudioTagger for ID3 tag editing - local module
    implementation(project(":jaudiotagger"))

    // FFmpeg-kit for audio processing (Audio Editor)
    implementation(libs.ffmpeg.kit)

    // Cloud Sync - Google Sign-In
    implementation(libs.google.play.services.auth)
    implementation(libs.kotlinx.coroutines.play.services)

    // Google Play Billing (Premium)
    implementation(libs.google.billing)

    // Cloud Sync - Google Drive API
    implementation(libs.google.api.client.android)
    implementation(libs.google.api.services.drive)

    // WorkManager for background sync
    implementation(libs.androidx.work.runtime.ktx)

    // Testing
    testImplementation(libs.junit)
    // Les org.json d'Android ne sont que des coquilles vides en JVM : le stockage des projets pixel art se teste avec la vraie bibliothèque.
    testImplementation("org.json:json:20240303")
    // Une vraie base SQLite en JVM : la sauvegarde du canvas infini (Room) se teste de bout en bout.
    testImplementation("org.robolectric:robolectric:4.14.1")
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
