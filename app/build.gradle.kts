// all-DevPages app module
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Firebase (Analytics + Crashlytics) activates only when app/google-services.json is present.
// Register com.landenlabs.all_devpages in the Firebase console and drop the file in app/.
// Without it the app still builds; Firebase stays dormant (see Telemetry.kt).
val hasFirebaseConfig = file("google-services.json").exists()
if (hasFirebaseConfig) {
    apply(plugin = libs.plugins.google.services.get().pluginId)
    apply(plugin = libs.plugins.firebase.crashlytics.get().pluginId)
} else {
    logger.warn("all-DevPages: app/google-services.json missing - Firebase Analytics/Crashlytics disabled in this build")
}

android {
    namespace = "com.landenlabs.all_devpages"
    // AndroidX 2026.11 libraries require compiling against API 37; runtime target stays 36.
    compileSdk { version = release(37) { minorApiLevel = 2 } }

    defaultConfig {
        applicationId = "com.landenlabs.all_devpages"
        minSdk = 26
        targetSdk = 36
        // Version is set by common/set-version.bash (versionCode = M*10000 + mm*100 + pp).
        versionCode = 61127
        versionName = "6.11.27"
        buildConfigField("boolean", "FIREBASE_CONFIGURED", hasFirebaseConfig.toString())
    }

    // "free" is the store build. "pro" adds batch uninstall on the Packages page: its permission
    // (REQUEST_DELETE_PACKAGES) and accessibility helper live only in src/pro/AndroidManifest.xml.
    // Same applicationId for now (google-services.json registers only that id), so the two
    // replace each other on a device. For side-by-side installs add applicationIdSuffix = ".pro"
    // and register com.landenlabs.all_devpages.pro in Firebase.
    flavorDimensions += "tier"
    productFlavors {
        create("free") {
            dimension = "tier"
            isDefault = true
        }
        create("pro") {
            dimension = "tier"
            versionNameSuffix = "-pro"
        }
    }

    signingConfigs {
        // Optional: ${rootDir}/release.properties with keyStore, keyStorePassword, keyAlias, keyAliasPassword
        val propsFile = rootProject.file("release.properties")
        if (propsFile.exists()) {
            val props = Properties().apply { propsFile.inputStream().use { load(it) } }
            create("release") {
                storeFile = file(props.getProperty("keyStore"))
                storePassword = props.getProperty("keyStorePassword")
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyAliasPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // docs/privacy.html is the single source for the web (GitHub Pages) and in-app policy.
    sourceSets.getByName("main").assets.srcDir("../docs")

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// Guard: the free build must never ship the pro-only uninstall capabilities. Runs after every
// free manifest merge (debug and release) and fails the build if any of these appear.
val proOnlyManifestEntries = listOf(
    "android.permission.REQUEST_DELETE_PACKAGES",
    "android.permission.DELETE_PACKAGES",
    "android.permission.BIND_ACCESSIBILITY_SERVICE",
    "android.accessibilityservice.AccessibilityService",
)
tasks.configureEach {
    if (name.startsWith("processFree") && name.endsWith("MainManifest")) {
        val merged = outputs.files
        val forbidden = proOnlyManifestEntries
        doLast {
            val manifests = merged.asFileTree.matching { include("**/AndroidManifest.xml") }.files
            check(manifests.isNotEmpty()) { "verifyFreeManifest: no merged manifest found in ${merged.files}" }
            manifests.forEach { f ->
                val found = forbidden.filter { f.readText().contains(it) }
                if (found.isNotEmpty()) throw GradleException("Free flavor manifest contains pro-only entries $found: $f")
            }
            logger.lifecycle("verifyFreeManifest: OK, no pro-only entries in ${manifests.joinToString { it.parentFile.name }}")
        }
    }
}

// ./gradlew listFlavors - print product flavors and the build variants they produce.
tasks.register("listFlavors") {
    group = "help"
    description = "Lists the product flavors and build variants of the app module."
    // Resolve at configuration time into plain strings (configuration-cache safe).
    val flavorLines = android.productFlavors.map { f ->
        val extras = listOfNotNull(
            f.dimension?.let { "dimension=$it" },
            "default".takeIf { f.isDefault },
            f.applicationIdSuffix?.let { "applicationIdSuffix=$it" },
            f.versionNameSuffix?.let { "versionNameSuffix=$it" },
        )
        "  ${f.name}" + if (extras.isEmpty()) "" else "  (${extras.joinToString(", ")})"
    }
    val buildTypes = android.buildTypes.map { it.name }
    val variants = android.productFlavors.flatMap { f ->
        buildTypes.map { bt -> f.name + bt.replaceFirstChar { it.uppercase() } }
    }
    doLast {
        println("Flavors:")
        flavorLines.forEach { println(it) }
        println("Build variants:")
        variants.forEach { println("  $it") }
    }
}

// AGP names APKs "<archivesName>-<flavor>-<buildType>.apk" (e.g. devpage-v6.11.26-pro-debug.apk).
base {
    archivesName.set("devpage-v${android.defaultConfig.versionName}")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.fragment)  // override outdated transitive 1.1.0 from play-services-base

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material3.navigation.suite)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.adaptive)
    implementation(libs.adaptive.layout)
    implementation(libs.adaptive.navigation)
    debugImplementation(libs.compose.ui.tooling)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)

    testImplementation(libs.junit)
}
