import java.io.File
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
    alias(libs.plugins.google.services)
}

// ─────────────────────────────────────────────────────────────────────────────
// Emergency Support Passcode master secret (ECC rules/kotlin/security.md:
// "Never hardcode API keys, tokens, or credentials in source code").
//
// Resolution order (first non-blank wins):
//   1. Gradle property  -Psupport.master.secret=<value>   (CI/CD)
//   2. Env variable     FOCUSGUARD_SUPPORT_SECRET          (CI/CD)
//   3. local.properties support.master.secret=<value>      (local dev, git-ignored)
//
// The build FAILS FAST when the secret is unavailable, exactly as the security
// rule requires ("Validate that required secrets are present at startup").
// ─────────────────────────────────────────────────────────────────────────────
val localDevProperties = Properties().apply {
    val localFile = rootProject.file("local.properties")
    if (localFile.exists()) localFile.inputStream().use { load(it) }
}

fun resolveConfigValue(gradleProp: String, envVar: String, localKey: String): String = sequenceOf(
    providers.gradleProperty(gradleProp).orNull,
    System.getenv(envVar),
    localDevProperties.getProperty(localKey)
).firstNotNullOfOrNull { it?.trim()?.takeIf(String::isNotEmpty) }.orEmpty()

val supportMasterSecret: String = resolveConfigValue(
    gradleProp = "support.master.secret",
    envVar = "FOCUSGUARD_SUPPORT_SECRET",
    localKey = "support.master.secret"
)
val revenueCatApiKey: String = resolveConfigValue(
    gradleProp = "revenuecat.api.key",
    envVar = "REVENUECAT_API_KEY",
    localKey = "revenuecat.api.key"
)

val releaseStoreFilePath = resolveConfigValue("release.storeFile", "RELEASE_STORE_FILE", "release.storeFile")
val releaseStorePassword = resolveConfigValue("release.storePassword", "RELEASE_STORE_PASSWORD", "release.storePassword")
val releaseKeyAlias = resolveConfigValue("release.keyAlias", "RELEASE_KEY_ALIAS", "release.keyAlias")
val releaseKeyPassword = resolveConfigValue("release.keyPassword", "RELEASE_KEY_PASSWORD", "release.keyPassword")
val hasReleaseSigning = listOf(
    releaseStoreFilePath,
    releaseStorePassword,
    releaseKeyAlias,
    releaseKeyPassword
).all(String::isNotEmpty)

require(supportMasterSecret.isNotEmpty()) {
    "FocusGuard support-code master secret is missing. Provide it with one of:\n" +
        "  1. local.properties        -> support.master.secret=<value>   (git-ignored, local dev)\n" +
        "  2. environment variable    -> FOCUSGUARD_SUPPORT_SECRET=<value>\n" +
        "  3. gradle property         -> -Psupport.master.secret=<value>"
}
require(!supportMasterSecret.contains('"') && !supportMasterSecret.contains('\\')) {
    "support.master.secret must not contain a double quote or a backslash: it is embedded into a " +
        "BuildConfig String literal and would break the generated source."
}
require(!revenueCatApiKey.contains('"') && !revenueCatApiKey.contains('\\')) {
    "revenuecat.api.key must not contain a double quote or a backslash: it is embedded into a " +
        "BuildConfig String literal and would break the generated source."
}

android {
    namespace = "com.focusguard.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.focusguard.digitalwellbeing"
        minSdk = 26              // API 26 (Android 8): covers >95% of active devices
        targetSdk = 36
        versionCode = 4
        versionName = "1.0.3"

        buildConfigField("String", "SUPPORT_MASTER_SECRET", "\"$supportMasterSecret\"")
        buildConfigField("String", "REVENUECAT_API_KEY", "\"$revenueCatApiKey\"")
    }

    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "focusguarddebug"
            keyPassword = "android"
        }
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseStoreFilePath)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            signingConfig = signingConfigs.getByName("debug")
            isDebuggable = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true        // SupportCodeEngine reads BuildConfig.SUPPORT_MASTER_SECRET
    }
}

kotlin {
    jvmToolchain(17)
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

class RoomSchemaArgProvider(
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    val schemaDir: File
) : CommandLineArgumentProvider {
    override fun asArguments(): Iterable<String> =
        listOf("room.schemaLocation=${schemaDir.path}")
}

ksp {
    arg(RoomSchemaArgProvider(file("schemas")))
}

dependencies {
    // Core AndroidX
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.savedstate)
    implementation(libs.androidx.savedstate.ktx)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.activity.compose)

    // WorkManager (Standard runtime)
    implementation(libs.androidx.work)

    // Compose — version controlled by BOM
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    debugImplementation(libs.compose.ui.tooling)

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    // Room
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // DataStore
    implementation(libs.datastore.preferences)

    // Coroutines
    implementation(libs.coroutines.android)

    // Google Sign-In & Credential Manager
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.google.identity.googleid)

    // Firebase
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)

    // RevenueCat
    implementation(libs.revenuecat.purchases)

    // Unit Testing
    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
}
