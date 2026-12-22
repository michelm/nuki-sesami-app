import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.roborazzi)
}

/**
 * Compute a strictly monotonic Android versionCode from SemVer (e.g. "1.3.0" -> 10300, "1.4.2" -> 10402).
 * Supports 2-part ("1.3") or 3-part ("1.3.1") versions and ignores pre-release suffixes ("1.4.0-rc1").
 */
fun computeVersionCode(versionName: String): Int {
    val core = versionName.substringBefore("-")
    val parts = core.split(".").mapNotNull { it.toIntOrNull() }
    val major = parts.getOrElse(0) { 1 }
    val minor = parts.getOrElse(1) { 0 }
    val patch = parts.getOrElse(2) { 0 }
    return major * 10000 + minor * 100 + patch
}

val appVersionName: String = (project.findProperty("nukiVersionName") as String?) ?: "1.3.0"
val appVersionCode: Int = (project.findProperty("nukiVersionCode") as String?)?.toIntOrNull()
    ?: computeVersionCode(appVersionName)

/**
 * Load release signing properties from:
 *   1. Environment variables (CI / GitHub Actions):
 *        KEYSTORE_PATH, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD
 *   2. Local user config (laptop / workstation, gitignored):
 *        ~/.config/nuki-sesami-app/signing.properties
 */
fun loadReleaseSigning(): Map<String, String>? {
    val envStore = System.getenv("KEYSTORE_PATH")
    val envStorePass = System.getenv("KEYSTORE_PASSWORD")
    val envAlias = System.getenv("KEY_ALIAS")
    val envKeyPass = System.getenv("KEY_PASSWORD")
    if (!envStore.isNullOrBlank() &&
        !envStorePass.isNullOrBlank() &&
        !envAlias.isNullOrBlank() &&
        !envKeyPass.isNullOrBlank()
    ) {
        return mapOf(
            "storeFile" to envStore,
            "storePassword" to envStorePass,
            "keyAlias" to envAlias,
            "keyPassword" to envKeyPass
        )
    }

    val home = System.getProperty("user.home") ?: return null
    val propsFile = File(home, ".config/nuki-sesami-app/signing.properties")
    if (!propsFile.isFile) {
        return null
    }
    val props = Properties().apply { propsFile.inputStream().use { load(it) } }
    val storeFile = props.getProperty("storeFile")?.trim()
    val storePassword = props.getProperty("storePassword")?.trim()
    val keyAlias = props.getProperty("keyAlias")?.trim()
    val keyPassword = props.getProperty("keyPassword")?.trim()
    if (storeFile.isNullOrBlank() ||
        storePassword.isNullOrBlank() ||
        keyAlias.isNullOrBlank() ||
        keyPassword.isNullOrBlank()
    ) {
        return null
    }
    return mapOf(
        "storeFile" to storeFile,
        "storePassword" to storePassword,
        "keyAlias" to keyAlias,
        "keyPassword" to keyPassword
    )
}

val releaseSigning = loadReleaseSigning()

android {
    namespace = "com.example.nuki_sesami_app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.nuki_sesami_app"
        minSdk = 29
        targetSdk = 34
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (releaseSigning != null) {
            create("release") {
                storeFile = file(releaseSigning.getValue("storeFile"))
                storePassword = releaseSigning.getValue("storePassword")
                keyAlias = releaseSigning.getValue("keyAlias")
                keyPassword = releaseSigning.getValue("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (releaseSigning != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlinOptions {
        jvmTarget = "11"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
            all {
                it.systemProperty("robolectric.graphicsMode", "NATIVE")
            }
        }
        managedDevices {
            localDevices {
                create("pixel6Api29") {
                    device = "Pixel 6"
                    apiLevel = 29
                    systemImageSource = "google"
                }
                create("pixel6Api34") {
                    device = "Pixel 6"
                    apiLevel = 34
                    systemImageSource = "google"
                }
            }
        }
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        checkReleaseBuilds = true
        htmlReport = true
        xmlReport = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

roborazzi {
    outputDir.set(file("src/test/snapshots/images"))
}

ktlint {
    android.set(true)
    outputToConsole.set(true)
    ignoreFailures.set(false)
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.org.eclipse.paho.client.mqtt)
    implementation(libs.zxing.core)
    implementation(libs.gson)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.ui.test.junit4)
    testImplementation(libs.androidx.ui.test.manifest)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}
