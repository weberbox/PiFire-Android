import com.android.build.api.variant.impl.VariantOutputImpl
import com.github.triplet.gradle.androidpublisher.ReleaseStatus
import com.github.triplet.gradle.androidpublisher.ResolutionStrategy
import io.sentry.android.gradle.extensions.InstrumentationFeature
import java.io.FileInputStream
import java.util.EnumSet
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.google.gms.services)
    alias(libs.plugins.sentry.android.gradle)
    alias(libs.plugins.android.dagger.hilt)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.android.ksp)
    alias(libs.plugins.play.publisher)
}

// google-services.json isn't committed. Clean clones build against a placeholder with fake ids, so
// Firebase compiles and its calls just fail at runtime (Remote Config falls back to bundled defaults).
val googleServicesFile = file("google-services.json")
if (!googleServicesFile.exists()) {
    file("google-services.placeholder.json").copyTo(googleServicesFile)
}

private val keystoreProperties = getKeystoreProperties()
private val localProperties = getLocalProperties()

val vMajor = 3
val vMinor = 4
val vPatch = 4
val isAlpha = false

android {
    // Compose 1.13 needs the 37.1+ APIs at compile time; targetSdk stays 37.
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    namespace = "com.weberbox.pifire"

    defaultConfig {
        applicationId = "com.weberbox.pifire"
        minSdk = 24
        targetSdk = 37
        versionCode = vMajor * 1000000 + vMinor * 10000 + vPatch * 100
        versionName = "$vMajor.$vMinor.$vPatch"
        buildConfigField("String", "SENTRY_DSN", "\"${localProperties.getProperty("SENTRY_DSN", "")}\"")
        buildConfigField("String", "ONESIGNAL_APP_ID", "\"${localProperties.getProperty("ONESIGNAL_APP_ID", "")}\"")
        buildConfigField("String", "PUSH_RELAY_URL", "\"${localProperties.getProperty("PUSH_RELAY_URL", "")}\"")
    }

    if (keystoreProperties.isNotEmpty()) {
        signingConfigs {
            create("release") {
                keyAlias = keystoreProperties["keyAlias"] as String
                keyPassword = keystoreProperties["keyPassword"] as String
                storeFile = file(keystoreProperties["storeFile"] as String)
                storePassword = keystoreProperties["storePassword"] as String
            }
        }
    }

    buildTypes {
        release {
            manifestPlaceholders.putAll(mapOf("appName" to "PiFire"))
            isMinifyEnabled = true
            isShrinkResources = true
            setProguardFiles(
                listOf(
                    getDefaultProguardFile("proguard-android-optimize.txt"),
                    "proguard-rules.pro",
                ),
            )
            buildConfigField("Boolean", "ALPHA_BUILD", isAlpha.toString())
            buildConfigField("String", "BUILD_TIME", "\"${getCurrentTime()}\"")
            buildConfigField("String", "GIT_BRANCH", "\"${getGitBranch()}\"")
            buildConfigField("String", "GIT_REV", "\"${getGitRevCount()}\"")
            if (keystoreProperties.isNotEmpty()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            manifestPlaceholders.putAll(mapOf("appName" to "PiFire Debug"))
            applicationIdSuffix = ".debug"
            isDebuggable = true
            buildConfigField("Boolean", "ALPHA_BUILD", isAlpha.toString())
            buildConfigField("String", "BUILD_TIME", "\"${getCurrentTime()}\"")
            buildConfigField("String", "GIT_BRANCH", "\"${getGitBranch()}\"")
            buildConfigField("String", "GIT_REV", "\"${getGitRevCount()}\"")
        }
    }

    flavorDimensions += "version"
    productFlavors {
        create("github") {
            dimension = "version"
        }
        create("playstore") {
            dimension = "version"
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        resValues = true
        buildConfig = true
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    playConfigs {
        register("playstore") {
            enabled.set(true)
        }
    }
}

// Google Play publishing (release workflow only). Credentials come from the
// ANDROID_PUBLISHER_CREDENTIALS environment variable, never a file. Release notes are written by the
// workflow to src/playstore/play/release-notes/ from changelog.json.
play {
    enabled.set(false)
    // Open testing ("beta" in the Play API); switch to "production" once the app leaves testing.
    track.set("beta")
    releaseStatus.set(ReleaseStatus.COMPLETED)
    defaultToAppBundles.set(true)
    // A rerun after the bundle already reached Play skips the upload instead of failing.
    resolutionStrategy.set(ResolutionStrategy.IGNORE)
}

androidComponents {
    onVariants { variant ->
        val appName = rootProject.name.lowercase()
        val flavor = variant.flavorName
        val buildType = variant.buildType
        variant.outputs.forEach {
            val apkName = "$appName-$flavor-$buildType-${it.versionName.get()}.apk"
            (it as VariantOutputImpl).outputFileName = apkName
        }
    }
}

dependencies {
    ksp(libs.google.dagger.hilt.complier)
    implementation(platform(libs.androidx.compose.bom))
    implementation(platform(libs.firebase.bom))
    implementation(libs.androidx.compose.navigation)
    implementation(libs.androidx.hilt.navigation)
    implementation(libs.androidx.hilt.viewmodel)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.material3.window.size)
    implementation(libs.androidx.compose.material3.android)
    implementation(libs.androidx.material.icons)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.uitooling)
    implementation(libs.androidx.compose.uitoolingpreview)
    implementation(libs.androidx.palette)
    implementation(libs.androidx.compose.fonts)
    implementation(libs.androidx.datastore)
    implementation(libs.androidx.splashscreen)
    implementation(libs.androidx.crypto)
    implementation(libs.androidx.biometric)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.sentry.android)
    implementation(libs.sentry.android.timber)
    implementation(libs.google.dagger.hilt)
    implementation(libs.google.play.scanner)
    implementation(libs.google.play.update)
    implementation(libs.composables.core)
    implementation(libs.haze.android)
    implementation(libs.haze.blur)
    implementation(libs.haze.blur.materials)
    implementation(libs.timber.android)
    implementation(libs.compose.ratingbar) {
        // It lists the Compose compiler plugin as a runtime dependency, which R8 warns about
        exclude(group = "androidx.compose.compiler", module = "compiler")
    }
    implementation(libs.compose.preference)
    implementation(libs.compose.lottie)
    implementation(libs.compose.coil)
    implementation(libs.squareup.okhttp)
    implementation(libs.squareup.okhttp.sse)
    implementation(libs.squareup.retrofit)
    implementation(libs.squareup.retrofit.kotlinx)
    implementation(libs.zoomable)
    implementation(libs.onesignal)
    implementation(libs.firebase.messaging)
    implementation(libs.firebase.config)
    implementation(libs.socket.io) {
        exclude(group = "org.json", module = "json")
    }
    coreLibraryDesugaring(libs.desugar)
    debugImplementation(libs.squareup.leakcanary)

    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.squareup.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.konsist)
}

sentry {
    tracingInstrumentation {
        enabled.set(true)
        features.set(EnumSet.allOf(InstrumentationFeature::class.java) - InstrumentationFeature.OKHTTP)
    }
    // Uploading the R8 mapping needs a Sentry auth token; without one (e.g. a clean clone) release
    // builds still get instrumentation, but their crash reports stay obfuscated.
    autoUploadProguardMapping.set(
        System.getenv("SENTRY_AUTH_TOKEN") != null || rootProject.file("sentry.properties").exists(),
    )
}

fun getKeystoreProperties(): Properties {
    val propertiesFile = project.findProperty("propertiesFile") as? String
    val keystoreProperties = Properties()
    propertiesFile?.let { file ->
        val keystoreFile = File(file)
        if (keystoreFile.exists()) {
            keystoreProperties.load(FileInputStream(keystoreFile))
        }
    }
    return keystoreProperties
}

// local.defaults.properties (committed) supplies fallbacks so clean clones build; local.properties overrides it.
fun getLocalProperties(): Properties {
    val properties = Properties()
    listOf("local.defaults.properties", "local.properties").forEach { name ->
        val file = rootProject.file(name)
        if (file.exists()) {
            FileInputStream(file).use { properties.load(it) }
        }
    }
    return properties
}

fun getCurrentTime(): String = System.currentTimeMillis().toString()

fun getGitRevCount(): String = gitOutput("rev-list", "--count", "HEAD")

fun getGitBranch(): String = gitOutput("rev-parse", "--abbrev-ref", "HEAD")

// providers.exec instead of ProcessBuilder: Gradle deprecated starting processes at configuration time
// outside it. A source archive without .git gets "unknown" instead of failing.
fun gitOutput(vararg args: String): String {
    val result = providers.exec {
        commandLine("git", *args)
        isIgnoreExitValue = true
    }
    val output = result.standardOutput.asText.get().trim()
    return if (result.result.get().exitValue == 0 && output.isNotEmpty()) output else "unknown"
}
