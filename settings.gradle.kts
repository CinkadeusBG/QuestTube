pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // NewPipeExtractor is published only on JitPack. Nothing else may resolve from it.
        maven("https://jitpack.io") {
            content {
                includeGroup("com.github.teamnewpipe")
                includeGroup("com.github.TeamNewPipe") // nanojson, pulled in by the extractor
            }
        }
    }
}

rootProject.name = "QuestTube"
include(":app")
include(":youtube")
include(":youtube-cli")
include(":dlna")
