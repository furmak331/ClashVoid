import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// :engine — the ClashVoid battle simulation as a plain Kotlin/JVM library.
//
// It has NO Android dependency. That isn't a promise kept by discipline: this module simply
// can't see android.* or androidx.* classes, so the compiler enforces the boundary.
// Result: the whole game is unit-tested on your laptop in under a second.
plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

dependencies {
    testImplementation(libs.junit)
}

tasks.withType<Test>().configureEach {
    useJUnit()
}
