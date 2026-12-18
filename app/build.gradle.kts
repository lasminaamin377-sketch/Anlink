plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Biner C (hasil andro/build_native.sh di folder bin/) dimasukkan ke APK sebagai lib<nama>.so
val nativeDir = layout.buildDirectory.dir("generated/jniLibs").get().asFile
val copyNative by tasks.registering(Copy::class) {
    from(rootProject.file("bin")) { rename { "lib$it.so" } }
    into(File(nativeDir, "arm64-v8a"))
}
tasks.configureEach {
    if (name.contains("JniLibFolders")) dependsOn(copyNative)
}

android {
    namespace = "com.androlink.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.androlink.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 2
        versionName = "2.0"
        ndk { abiFilters.add("arm64-v8a") }
    }
    sourceSets {
        getByName("main") { jniLibs.srcDir(nativeDir) }
    }
    packaging {
        jniLibs { useLegacyPackaging = true }
    }
    buildTypes {
        release { isMinifyEnabled = false }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
