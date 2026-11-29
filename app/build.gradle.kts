plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Version: set by CI from the git tag (v1.2.3 -> 1.2.3); local builds use the default.
val appVersionName: String = (System.getenv("APP_VERSION") ?: "0.1.0").removePrefix("v")
// Room for many small test versions: 0.1.1 ... 0.1.9999 (each step stays newer).
val appVersionCode: Int = appVersionName.split(".").let { p ->
    val n = p.map { it.toIntOrNull() ?: 0 } + listOf(0, 0, 0)
    n[0] * 1_000_000 + n[1].coerceAtMost(99) * 10_000 + n[2].coerceAtMost(9_999)
}.coerceAtLeast(1)

android {
    // Never change: Google Play knows the app by this id.
    namespace = "com.bdcoder.sathi"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.bdcoder.sathi"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
    }

    // The signing key never lives in the repository. CI writes it from GitHub
    // Secrets into a temporary file and passes its path in SIGNING_STORE_FILE.
    val storeFilePath = System.getenv("SIGNING_STORE_FILE")
    signingConfigs {
        if (storeFilePath != null) {
            create("release") {
                storeFile = file(storeFilePath)
                storeType = "pkcs12"
                storePassword = System.getenv("SIGNING_STORE_PASSWORD")
                keyAlias = System.getenv("SIGNING_KEY_ALIAS")
                keyPassword = System.getenv("SIGNING_STORE_PASSWORD")
            }
        }
    }

    // github: the test build from GitHub releases, updates itself.
    // play: the Google Play build; Play updates it (no self-update code or permission).
    flavorDimensions += "store"
    productFlavors {
        create("github") { dimension = "store" }
        create("play") { dimension = "store" }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (storeFilePath != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
        // real photos in tests need more than the default 512 MB
        unitTests.all { it.maxHeapSize = "1g" }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.10.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    // reads the medicine name from a photo, on the phone (Google ML Kit, free, offline model inside the app)
    implementation("com.google.mlkit:text-recognition:16.0.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    // tests only (not in the app): run Android code such as photo saving on the computer
    testImplementation("org.robolectric:robolectric:4.16")
    testImplementation("androidx.test:core:1.6.1")
    // tests only: render the real screens to pictures (Play Store screenshots)
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
