plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "bo.org.hacklab.r00thouse"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "bo.org.hacklab.r00thouse"
        minSdk = 19
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
        multiDexEnabled = true

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "src/main/keepRules/rules.keep"
            )
        }
        // Installable, non-debuggable build for the hacklab tablets. Same as
        // release but signed with the debug key so it can be installed with adb.
        // Non-debuggable matters: the platform only shows the "Detected problems
        // with app native libraries" dialog for debuggable apps.
        create("tablet") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            isDebuggable = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true
    }
    packaging {
        resources.excludes += setOf("META-INF/DEPENDENCIES", "META-INF/LICENSE*", "META-INF/NOTICE*")
    }
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.recyclerview)
    implementation(libs.zxing.core)
    implementation(libs.okhttp)
    implementation(libs.okio)
    implementation(libs.androidx.multidex)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
