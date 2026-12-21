plugins {
    // Android's build tools 9.3+ compile against Android 17 (API 37), which GeckoView 162 needs. They build Kotlin themselves.
    id("com.android.application") version "9.3.3" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.10" apply false
}
