// Kotlin plugini se pinuju na 2.5.0 ovde; org.jetbrains.kotlin.android se ne primenjuje (AGP 9 ugrađeni Kotlin, AD-13).
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
