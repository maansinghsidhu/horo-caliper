import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties =
    Properties().apply {
        if (keystorePropertiesFile.exists()) {
            keystorePropertiesFile.inputStream().use { load(it) }
        }
    }

val envKeystorePath = System.getenv("PLAY_KEYSTORE_PATH")
val resolvedKeystoreFile =
    when {
        !envKeystorePath.isNullOrBlank() -> {
            val moduleRelative = file(envKeystorePath)
            if (moduleRelative.exists()) moduleRelative else rootProject.file(envKeystorePath)
        }
        keystoreProperties.getProperty("storeFile")?.isNotBlank() == true -> {
            val propPath = keystoreProperties.getProperty("storeFile")
            val moduleRelative = file(propPath)
            if (moduleRelative.exists()) moduleRelative else rootProject.file(propPath)
        }
        else -> null
    }

android {
    namespace = "com.northfield.horocaliper"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.northfield.horocaliper"
        minSdk = 26
        targetSdk = 36
        versionCode = 10000
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"fleet-02-maani\"")
        buildConfigField("String", "FIREBASE_TENANT_ID", "\"horo-caliper-0a4rx\"")
        buildConfigField("String", "FIRESTORE_DATABASE_ID", "\"horo-caliper\"")
        buildConfigField(
            "String",
            "PRIVACY_POLICY_URL",
            "\"https://maansinghsidhu.github.io/northfield-software-ltd/privacy-policy.html#horo-caliper\"",
        )
    }

    signingConfigs {
        create("release") {
            if (resolvedKeystoreFile != null && resolvedKeystoreFile.exists()) {
                storeFile = resolvedKeystoreFile
                storePassword =
                    System.getenv("PLAY_KEYSTORE_PASSWORD")
                        ?: keystoreProperties.getProperty("storePassword", "")
                keyAlias =
                    System.getenv("PLAY_KEY_ALIAS")
                        ?: keystoreProperties.getProperty("keyAlias", "")
                keyPassword =
                    System.getenv("PLAY_KEY_PASSWORD")
                        ?: keystoreProperties.getProperty("keyPassword", "")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            ndk {
                debugSymbolLevel = "FULL"
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (resolvedKeystoreFile != null && resolvedKeystoreFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            applicationIdSuffix = ""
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

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.maxHeapSize = "2048m"
                it.systemProperty(
                    "robolectric.dependency.repo.url",
                    "https://maven-central.storage-download.googleapis.com/maven2",
                )
                it.systemProperty("robolectric.dependency.repo.id", "google-maven-mirror")
            }
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// Prevent kspDebugKotlin and kspReleaseKotlin from concurrently truncating Room's 1.json schema export.
tasks.matching { it.name == "kspDebugKotlin" }.configureEach {
    mustRunAfter(tasks.matching { it.name == "kspReleaseKotlin" })
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.play.billing.ktx)

    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.google.identity.googleid)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.ai)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.androidx.room.testing)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
}

if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}
