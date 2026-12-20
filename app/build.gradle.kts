import java.io.File
import java.util.Properties

plugins {
    id("com.android.application")
}

// Firebase يشتغل بس لما google-services.json يتحط في app/ (مش بيتحط في الريبو)
val hasGoogleServices = file("google-services.json").exists()
if (hasGoogleServices) {
    apply(plugin = "com.google.gms.google-services")
}

/** النسخة من ملف واحد: ../version.properties */
val ver = Properties().apply {
    val f = rootProject.file("version.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

/** بيانات التوقيع من متغيرات البيئة أولًا، وبعدين من ملف محلي (مش في الريبو). */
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
        versionCode = (ver.getProperty("androidVersionCode") ?: "1100").trim().toInt()
        versionName = (ver.getProperty("androidVersionName") ?: "1.1.0").trim()
        // معرّف عميل الويب بتاع Google في مشروع Firebase (نفس المشروع بتاع مصروفي).
        // مش سر: الحماية في قواعد Firestore. بيتقرأ من gradle.properties أو بيقعد فاضي.
        val googleClientId = (project.findProperty("googleClientId") as String?)
            ?: (System.getenv("MAQ_GOOGLE_CLIENT_ID") ?: "")
        buildConfigField("String", "GOOGLE_CLIENT_ID", "\"" + googleClientId + "\"")
        buildConfigField("boolean", "FIREBASE_CONFIGURED", hasGoogleServices.toString())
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
        buildConfig = true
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
    // تخزين مشفّر لرمز الدخول (نفس اللي مصروفي بيستخدمه)
    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    // الحساب والمزامنة (نفس مكتبات مصروفي)
    implementation(platform("com.google.firebase:firebase-bom:33.4.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")


    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.12.2")
    testImplementation("androidx.test:core:1.5.0")
}
