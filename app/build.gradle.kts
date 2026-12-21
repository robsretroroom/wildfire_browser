plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// The name of the update. Empty while Wildfire is in beta; it joins Hearth, Cauldron and Ember's names later.
val updateName = ""

// Firefox's engine. A new Firefox comes out every four weeks: raising this number is the whole update.
val geckoviewVersion = "162.0.20261214154921"

android {
    namespace = "app.hearth.wildfire"
    // Android 17 with its second minor update (37.2): GeckoView 162 is built against it
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    // The NDK strips the debug symbols from Firefox's engine. The build uses the one on GitHub's machine (NDK_VERSION, set by the workflow).
    System.getenv("NDK_VERSION")?.let { ndkVersion = it }

    defaultConfig {
        applicationId = "app.hearth.wildfire"
        minSdk = 26
        targetSdk = 35
        versionCode = (System.getenv("VERSION_CODE") ?: "2").toInt()
        versionName = System.getenv("VERSION_NAME") ?: "0.1.0-beta2"
        buildConfigField("String", "UPDATE_NAME", "\"$updateName\"")
        buildConfigField("String", "GECKO_VERSION", "\"$geckoviewVersion\"")
        // arm64 only: handhelds and phones of the last years. One engine copy keeps the APK around 40 MB.
        ndk { abiFilters += "arm64-v8a" }
    }

    signingConfigs {
        create("release") {
            val ks = System.getenv("KEYSTORE_FILE")
            if (ks != null) {
                storeFile = file(ks)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            buildConfigField("String", "HEARTH_PACKAGE", "\"app.hearth.home\"")
            isMinifyEnabled = false
            // Without the release key (a fork or a pull request) the APK is signed with the debug key, so it still installs.
            signingConfig = if (System.getenv("KEYSTORE_FILE") != null) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
        debug {
            // Hearth's debug build has its own address; src/debug/AndroidManifest.xml makes it visible
            buildConfigField("String", "HEARTH_PACKAGE", "\"app.hearth.home.debug\"")
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        // Firefox's engine is compressed in the APK: about 45 MB to download instead of 200 MB.
        // Android unpacks it once when installing.
        jniLibs { useLegacyPackaging = true }
    }
}

/** Copies LICENSE, NOTICE.md and the MPL into the app, so the Licences pop-up always shows the same texts as the repo. */
abstract class LicenceTexts : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val licence: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val notices: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mpl: RegularFileProperty

    @get:OutputDirectory
    abstract val out: DirectoryProperty

    @TaskAction
    fun copy() {
        val dir = out.get().asFile
        licence.get().asFile.copyTo(dir.resolve("LICENSE"), overwrite = true)
        notices.get().asFile.copyTo(dir.resolve("NOTICE.md"), overwrite = true)
        mpl.get().asFile.copyTo(dir.resolve("MPL-2.0.txt"), overwrite = true)
    }
}

androidComponents {
    onVariants { variant ->
        val task = tasks.register<LicenceTexts>("${variant.name}LicenceTexts") {
            licence.set(rootProject.file("LICENSE"))
            notices.set(rootProject.file("NOTICE.md"))
            mpl.set(rootProject.file("MPL-2.0.txt"))
        }
        variant.sources.assets?.addGeneratedSourceDirectory(task, LicenceTexts::out)
    }
}

dependencies {
    implementation("org.mozilla.geckoview:geckoview-arm64-v8a:$geckoviewVersion")

    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.core:core-ktx:1.15.0")
}
