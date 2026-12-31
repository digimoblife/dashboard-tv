// AGP membawa plugin Kotlin 2.2.10; versi ini menyamakannya dengan yang dipakai proyek lain di Mac ini.
buildscript {
    repositories { google(); mavenCentral() }
    dependencies { classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21") }
}
plugins { id("com.android.application") version "9.5.1" apply false }
