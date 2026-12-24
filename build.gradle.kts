// AGP 9 sudah membawa dukungan Kotlin, jadi plugin kotlin-android tidak dipasang.
plugins {
    id("com.android.application") version "9.5.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
}
