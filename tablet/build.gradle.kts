plugins { id("com.android.application") }
android {
    namespace = "id.rumah.dasbor.tablet"
    compileSdk = 36
    defaultConfig {
        applicationId = "id.rumah.dasbor.tablet"
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "0.1"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    // Pemakaian pribadi: ditandatangani dengan kunci debug Mac ini, supaya pembaruan bisa menimpa versi lama.
    buildTypes { release { signingConfig = signingConfigs.getByName("debug"); isMinifyEnabled = false } }
}
dependencies { implementation(project(":inti")) }
