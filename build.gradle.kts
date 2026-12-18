// Top-level build file. Each plugin is declared once here (`apply false` = "make it available,
// don't use it in the root project") and then applied by the modules that need it.
// Declaring the Kotlin plugins here also tells AGP's built-in Kotlin which Kotlin version to use.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
