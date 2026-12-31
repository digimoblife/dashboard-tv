plugins { `java-library` }
java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
dependencies {
    // Di Android, org.json sudah disediakan sistem. Pakai hanya metode yang ada di keduanya.
    compileOnly("org.json:json:20180813")
    testImplementation("org.json:json:20180813")
    testImplementation("junit:junit:4.13.2")
}
