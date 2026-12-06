// Pure Kotlin/JVM module: the Mnemosyne Course Package format (model, safe reader,
// validator, migrations). It has no Android dependency so it can be unit-tested
// quickly and reused by command-line tooling.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        optIn.add("kotlinx.serialization.ExperimentalSerializationApi")
    }
}

dependencies {
    api(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
}

// The test suite validates the example packages in /examples; declare them as inputs so
// editing a demo course re-runs the tests.
tasks.test {
    inputs.dir(rootProject.layout.projectDirectory.dir("examples"))
        .withPropertyName("examples")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}
