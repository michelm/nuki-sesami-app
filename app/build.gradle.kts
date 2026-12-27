import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.roborazzi)
}

/**
 * Compute a strictly monotonic Android versionCode from SemVer:
 *   major * 1_000_000 + minor * 10_000 + patch * 100 + preReleaseOffset
 *
 * Pre-release offsets:
 *   alphaN -> 1..19, betaN -> 20..49, rcN -> 50..98, other pre-release -> 1..19, final -> 99.
 * Examples:
 *   "1.4.0-alpha1" -> 1040001
 *   "1.4.0-beta1"  -> 1040021
 *   "1.4.0-rc1"    -> 1040051
 *   "1.4.0-rc2"    -> 1040052
 *   "1.4.0"        -> 1040099
 * All values strictly exceed legacy v1.3.0 (10300) for seamless sideload upgrades.
 */
fun computeVersionCode(versionName: String): Int {
    val core = versionName.substringBefore("-")
    val suffix = versionName.substringAfter("-", missingDelimiterValue = "").lowercase()
    val parts = core.split(".").mapNotNull { it.toIntOrNull() }
    val major = parts.getOrElse(0) { 1 }
    val minor = parts.getOrElse(1) { 0 }.coerceIn(0, 99)
    val patch = parts.getOrElse(2) { 0 }.coerceIn(0, 99)

    val preReleaseOffset = if (suffix.isEmpty()) {
        99
    } else {
        val num = Regex("(\\d+)").find(suffix)?.groupValues?.get(1)?.toIntOrNull() ?: 1
        when {
            suffix.startsWith("rc") -> (50 + num).coerceIn(50, 98)
            suffix.startsWith("beta") || suffix.startsWith("b") -> (20 + num).coerceIn(20, 49)
            suffix.startsWith("alpha") || suffix.startsWith("a") -> num.coerceIn(1, 19)
            else -> num.coerceIn(1, 19)
        }
    }

    return major * 1_000_000 + minor * 10_000 + patch * 100 + preReleaseOffset
}

val appVersionName: String = (project.findProperty("nukiVersionName") as String?) ?: "2.0.1"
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

val robolectricSdkConfigs = listOf(
    "robolectricSdk31" to libs.robolectric.sdk31,
    "robolectricSdk34" to libs.robolectric.sdk34,
    "robolectricSdk35" to libs.robolectric.sdk35
).map { (cfgName, dep) ->
    configurations.create(cfgName) {
        isTransitive = false
    }.also { cfg ->
        dependencies.add(cfg.name, dep)
    }
}
val robolectricSdkDir = layout.buildDirectory.dir("robolectric-sdks")
val prepareRobolectricSdks by tasks.registering(Copy::class) {
    robolectricSdkConfigs.forEach { from(it) }
    into(robolectricSdkDir)
}

android {
    namespace = "com.example.nuki_sesami_app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.nuki_sesami_app"
        minSdk = 31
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
            isMinifyEnabled = true
            isShrinkResources = true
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
                it.dependsOn(prepareRobolectricSdks)
                it.systemProperty("robolectric.graphicsMode", "NATIVE")
                it.systemProperty("robolectric.offline", "true")
                it.systemProperty(
                    "robolectric.dependency.dir",
                    robolectricSdkDir.get().asFile.absolutePath
                )
            }
        }
        managedDevices {
            localDevices {
                create("pixel6Api31") {
                    device = "Pixel 6"
                    apiLevel = 31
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

val verifyVersionCode by tasks.registering {
    group = "verification"
    description = "Verify SemVer versionCode monotonicity across pre-release and final versions"
    doLast {
        val sequence = listOf(
            "1.4.0-alpha1",
            "1.4.0-alpha2",
            "1.4.0-beta1",
            "1.4.0-rc1",
            "1.4.0-rc2",
            "1.4.0",
            "1.4.1-rc1",
            "1.4.1",
            "2.0.0-rc1",
            "2.0.0",
            "2.0.1"
        )
        val legacyV130Code = 10300
        var prevCode = legacyV130Code
        var prevLabel = "1.3.0 (legacy)"
        for (version in sequence) {
            val code = computeVersionCode(version)
            check(code > prevCode) {
                "Expected versionCode($version)=$code > versionCode($prevLabel)=$prevCode"
            }
            prevCode = code
            prevLabel = version
        }
    }
}

val verifyReleaseR8Mapping by tasks.registering {
    group = "verification"
    description = "Verify R8 release minification preserves Paho MQTTv5 reflective classes and Gson JSON-RPC models"
    dependsOn("minifyReleaseWithR8")
    doLast {
        val mappingFile = layout.buildDirectory.file("outputs/mapping/release/mapping.txt").get().asFile
        val usageFile = layout.buildDirectory.file("outputs/mapping/release/usage.txt").get().asFile
        check(mappingFile.isFile) { "Missing R8 mapping file: ${mappingFile.absolutePath}" }
        check(usageFile.isFile) { "Missing R8 usage file: ${usageFile.absolutePath}" }

        val mapping = mappingFile.readText()
        val usage = usageFile.readText()

        val requiredKeptClasses = listOf(
            "org.eclipse.paho.mqttv5.client.logging.Logger",
            "org.eclipse.paho.mqttv5.client.logging.JSR47Logger",
            "org.eclipse.paho.mqttv5.client.internal.MessageCatalog",
            "org.eclipse.paho.mqttv5.client.internal.ResourceBundleCatalog",
            "org.eclipse.paho.mqttv5.client.spi.NetworkModuleFactory",
            "org.eclipse.paho.mqttv5.client.internal.TCPNetworkModuleFactory",
            "org.eclipse.paho.mqttv5.client.internal.SSLNetworkModuleFactory",
            "com.example.nuki_sesami_app.jsonrpc.StatusMessage",
            "com.example.nuki_sesami_app.jsonrpc.DoorRequestMessage"
        )
        for (fqcn in requiredKeptClasses) {
            check(mapping.contains("$fqcn -> $fqcn:")) {
                "R8 did not preserve required class $fqcn in ${mappingFile.name}"
            }
        }

        // Guard against cascading dead-code removal of the MQTT client stack (e.g. if LoggerFactory throws unconditionally)
        check(mapping.contains("com.example.nuki_sesami_app.connections.MqttClient\$connectClient\$1 ->")) {
            "R8 stripped MqttClient.connectClient callback — check Paho MQTTv5 keep rules!"
        }
        check(mapping.contains("org.eclipse.paho.mqttv5.client.MqttAsyncClient ->")) {
            "R8 removed MqttAsyncClient from release mapping!"
        }
        check(mapping.contains("org.eclipse.paho.mqttv5.client.internal.ClientComms ->")) {
            "R8 stripped Paho ClientComms — check Paho MQTTv5 keep rules!"
        }
        check(!usage.lines().any { it.trim() == "org.eclipse.paho.mqttv5.client.logging.JSR47Logger" }) {
            "R8 stripped Paho JSR47Logger!"
        }
    }
}

tasks.matching { it.name == "assembleRelease" }.configureEach {
    finalizedBy(verifyReleaseR8Mapping)
}

tasks.named("check") {
    dependsOn(verifyVersionCode)
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.fragment)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.org.eclipse.paho.client.mqtt)
    implementation(libs.gson)
    implementation(libs.play.services.code.scanner)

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
