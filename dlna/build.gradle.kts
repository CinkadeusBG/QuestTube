plugins {
    alias(libs.plugins.jetbrains.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

// Pure Kotlin/JVM, like :youtube: no Android imports. XML is read with the JDK's own DOM parser, which
// Android has too, so the only dependency is the HTTP client the build already carries.
dependencies {
    api(libs.okhttp)
    testImplementation(libs.junit)
}
