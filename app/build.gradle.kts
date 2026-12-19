import java.io.File
import java.util.Properties

plugins {
    id("com.android.application")
}

/** Signing values come from the environment first, then from a local (gitignored) properties file. */
fun signProp(key: String): String? {
    val env = System.getenv("MAQ_" + key.replace(Regex("([a-z])([A-Z])"), "$1_$2").uppercase())
    if (!env.isNullOrBlank()) return env
    val f = File(System.getProperty("user.home"), ".keys/maqtanyati.properties")
    if (!f.exists()) return null
    val props = Properties()
    f.inputStream().use { props.load(it) }
    return props.getProperty(key)
}

android {
    namespace = "com.mans.maqtanyati"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.mans.maqtanyati"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
    }

    signingConfigs {
        create("release") {
            storeFile = file(signProp("storeFile") ?: (System.getProperty("user.home") + "/keys/maqtanyati.jks"))
            storePassword = signProp("storePassword") ?: ""
            keyAlias = signProp("keyAlias") ?: "maqtanyati"
            keyPassword = signProp("keyPassword") ?: ""
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        viewBinding = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.12.2")
    testImplementation("androidx.test:core:1.5.0")
}
