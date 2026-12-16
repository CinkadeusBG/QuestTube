plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.jetbrains.kotlin.android)
    alias(libs.plugins.meta.spatial.plugin)
}

android {
    namespace = "com.questtube"
    // Horizon OS on Quest 3 is Android 14 (API 34). Match the Spatial SDK samples.
    //noinspection GradleDependency
    compileSdk = 34

    defaultConfig {
        applicationId = "com.questtube"
        minSdk = 34
        //noinspection OldTargetApi,ExpiredTargetSdkVersion
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"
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

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.meta.spatial.sdk.base)
    implementation(libs.meta.spatial.sdk.toolkit)
    implementation(libs.meta.spatial.sdk.vr)
    implementation(libs.meta.spatial.sdk.isdk)
    implementation(libs.meta.spatial.sdk.castinputforward)
    implementation(libs.meta.spatial.sdk.hotreload)
    implementation(libs.meta.spatial.sdk.datamodelinspector)
}

// The theater screen is spawned in QuestTubeActivity, so this project does not
// export a Spatial Editor scene. The first build does not need the Editor CLI.
//
// When app/scenes/Main.metaspatial exists, add an exportItems item:
//   projectPath.set(layout.projectDirectory.dir("scenes").file("Main.metaspatial"))
//   outputPath.set(layout.projectDirectory.dir("src/main/assets/scenes"))
// Set cliPath only if Editor is not on the default install path, for example:
//   cliPath.set("C:/Program Files/Meta Spatial Editor/CLI.exe")
spatial {
    allowUsageDataCollection.set(false)
    hotReload {
        appPackage.set("com.questtube")
        appMainActivity.set(".QuestTubeActivity")
        assetsDir.set(project.layout.projectDirectory.dir("src/main/assets"))
    }
}
