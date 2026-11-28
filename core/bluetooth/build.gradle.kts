plugins { alias(libs.plugins.android.library) }

android {
    namespace = "com.kimvuelle.media.pocketphoto.bluetooth"
    compileSdk = libs.versions.compile.sdk.get().toInt()
    defaultConfig { minSdk = libs.versions.min.sdk.get().toInt() }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":core:protocol"))
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
}
