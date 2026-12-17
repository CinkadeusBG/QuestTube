plugins {
    alias(libs.plugins.jetbrains.kotlin.jvm)
    application
}

kotlin {
    jvmToolchain(17)
}

application {
    mainClass.set("com.questtube.youtube.cli.MainKt")
}

dependencies {
    implementation(project(":youtube"))
}
