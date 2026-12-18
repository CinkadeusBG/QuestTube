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
    // Only for the P1-6 TV solver spike, which calls NewPipe's solver directly.
    implementation(libs.newpipe.extractor)
}
