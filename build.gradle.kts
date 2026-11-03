buildscript {
    repositories { google(); mavenCentral() }
    dependencies {
        // GeckoView 158 ships Kotlin 2.4 metadata; AGP's built-in Kotlin must be at least that new.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.20")
    }
}
plugins {
    id("com.android.application") version "9.4.1" apply false
    id("com.android.library") version "9.4.1" apply false
}
