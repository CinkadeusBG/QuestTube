import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.jetbrains.kotlin.android)
    alias(libs.plugins.meta.spatial.plugin)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "com.questtube"
    // Horizon OS on Quest 3 is Android 14 (API 34): minSdk and targetSdk stay there.
    // compileSdk is 36 only because Media3 1.11 requires it to build (owner approved, 17 Dec 2026).
    compileSdk = 36
    // The Spatial plugin compiles app/src/shaders with the NDK's glslc (floor glow, P6-3). The version
    // Meta's Premium Media sample uses; installed with your OK on 18 Dec 2026.
    ndkVersion = "27.0.12077973"

    defaultConfig {
        applicationId = "com.questtube"
        minSdk = 34
        //noinspection OldTargetApi,ExpiredTargetSdkVersion
        targetSdk = 34
        // Issue #24: one number, shown as "v1" on Settings' Account card. Raised by one with each pull
        // request to main that changes the app (AGENTS.md). It is the versionCode too, so it only goes up.
        val appVersion = 10
        versionCode = appVersion
        versionName = "$appVersion"
        // Until your own account signs in (end of Phase 7), the app writes (like, subscribe, save) only on
        // the test account named in the bench config outside the repo, as the bench does. Empty: no writes.
        val benchConfig = File(System.getProperty("user.home"), ".questtube/config.json")
        val writeAccount = if (benchConfig.isFile) {
            ((groovy.json.JsonSlurper().parse(benchConfig) as Map<*, *>)["testAccount"] as? String).orEmpty()
                .let { if (it.isEmpty() || it.startsWith("@")) it else "@$it" }
        } else ""
        buildConfigField("String", "WRITE_ACCOUNT", "\"$writeAccount\"")
    }

    packaging {
        resources.excludes.add("META-INF/LICENSE")
        resources.excludes.add("META-INF/LICENSE.txt")
        resources.excludes.add("META-INF/NOTICE")
        resources.excludes.add("META-INF/NOTICE.txt")
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }

    // P7-5: the release key and its passwords live outside the repo, in .questtube under the home
    // folder (signing.properties beside release.jks). Without that file the release build is unsigned.
    val signingFile = File(System.getProperty("user.home"), ".questtube/signing.properties")
    val releaseSigning = if (signingFile.isFile) {
        val props = Properties().apply { signingFile.inputStream().use { load(it) } }
        signingConfigs.create("release") {
            storeFile = File(props.getProperty("storeFile"))
            storePassword = props.getProperty("storePassword")
            keyAlias = props.getProperty("keyAlias")
            keyPassword = props.getProperty("keyPassword")
        }
    } else null

    buildTypes {
        // The debug build is its own app beside the release one: com.questtube.debug, "QuestTube debug".
        // It keeps its own sign-in, for testing on the test account (your choice of 18 Dec 2026).
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            signingConfig = releaseSigning
            // No R8, as in every Meta Spatial SDK sample (all set isMinifyEnabled = false). With R8 on, the
            // SDK lost a JNI method its native code calls and merged its systems so that it refused them as
            // duplicates (P7-5). Most of the APK is native libraries R8 cannot shrink anyway.
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    // Robolectric needs the app's resources and manifest to host a Compose test (issue #17).
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.material3)

    implementation(project(":youtube"))
    // Phase 10: media servers on the local network (planning/08-dlna.md).
    implementation(project(":dlna"))
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.dash)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    implementation(libs.meta.spatial.sdk.base)
    implementation(libs.meta.spatial.sdk.compose)
    // Text entry (search) uses the UI Set's fields, which bring up the system keyboard (AGENTS.md).
    implementation(libs.meta.spatial.sdk.uiset)
    implementation(libs.meta.spatial.sdk.toolkit)
    implementation(libs.meta.spatial.sdk.vr)
    // Debug-only SDK features (AGENTS.md); registered from src/debug/.../DebugFeatures.kt.
    debugImplementation(libs.meta.spatial.sdk.castinputforward)
    debugImplementation(libs.meta.spatial.sdk.hotreload)
    debugImplementation(libs.meta.spatial.sdk.datamodelinspector)

    testImplementation(libs.junit)
    // The seek bar's pointer handling is tested on the PC, in real Compose (issue #17).
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.ui.test.junit4)
}

// The room is spawned in QuestTubeActivity, so this project does not export a
// Spatial Editor scene. Do not add scenes { exportItems } until a .metaspatial
// file exists. That task shells out to the Spatial Editor CLI and fails without it.
spatial {
    allowUsageDataCollection.set(false)
    shaders {
        sources.add(project.layout.projectDirectory.dir("src/shaders"))
    }
    hotReload {
        appPackage.set("com.questtube.debug")
        appMainActivity.set(".QuestTubeActivity")
        assetsDir.set(project.layout.projectDirectory.dir("src/main/assets"))
    }
}
