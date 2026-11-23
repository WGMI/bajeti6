import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.sentry.android)
}

val localProperties = Properties().apply {
    val localPropertiesFile = rootProject.file("local.properties")
    if (localPropertiesFile.exists()) {
        localPropertiesFile.inputStream().use(::load)
    }
}

fun configValue(name: String): String? =
    providers.gradleProperty(name).orNull
        ?: providers.environmentVariable(name).orNull
        ?: localProperties.getProperty(name)

fun requiredConfigValue(name: String): String =
    configValue(name)
        ?: error("$name is not configured. Add it to local.properties or your build environment.")

fun quotedBuildConfigString(value: String): String =
    "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""

val clerkPublishableKey = requiredConfigValue("CLERK_PUBLISHABLE_KEY")
val oauthRedirectScheme = configValue("BAJETI_OAUTH_REDIRECT_SCHEME") ?: "com.bajeti.app"
val sentryDsn = configValue("SENTRY_DSN") ?: ""
val sentryEnvironment = configValue("SENTRY_ENVIRONMENT") ?: "production"
val sentryTracesSampleRate = (configValue("SENTRY_TRACES_SAMPLE_RATE") ?: "0.1").toDouble()

android {
    namespace = "com.example.bajeti"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.bajeti.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField(
            "String",
            "CLERK_PUBLISHABLE_KEY",
            quotedBuildConfigString(clerkPublishableKey)
        )
        buildConfigField("String", "SENTRY_DSN", quotedBuildConfigString(sentryDsn))
        buildConfigField("String", "SENTRY_ENVIRONMENT", quotedBuildConfigString(sentryEnvironment))
        buildConfigField("double", "SENTRY_TRACES_SAMPLE_RATE", sentryTracesSampleRate.toString())
        manifestPlaceholders["oauthRedirectScheme"] = oauthRedirectScheme
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

sentry {
    includeProguardMapping.set(true)
    autoUploadProguardMapping.set(false)
    org.set(configValue("SENTRY_ORG") ?: "")
    projectName.set(configValue("SENTRY_ANDROID_PROJECT") ?: configValue("SENTRY_PROJECT") ?: "")
    authToken.set(configValue("SENTRY_AUTH_TOKEN") ?: "")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.clerk.android)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp.logging)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.coil.compose)
    implementation(libs.sentry.android)
    implementation(libs.sentry.okhttp)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
