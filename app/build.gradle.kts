plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.appchamsocbenhnhan"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.appchamsocbenhnhan"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "DB_HOST", "\"10.0.2.2\"")
        buildConfigField("int", "DB_PORT", "1433")
        buildConfigField("String", "DB_INSTANCE", "\"SQLEXPRESS\"")
        buildConfigField("String", "DB_NAME", "\"HomeCareDB\"")
        buildConfigField("String", "DB_USER", "\"homecare_app\"")
        buildConfigField("String", "DB_PASSWORD", "\"HomeCare#App2026\"")
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11

        isCoreLibraryDesugaringEnabled = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)
    implementation(libs.recyclerview)
    implementation(libs.swiperefreshlayout)

    implementation(libs.jtds)

    testImplementation(libs.junit)
    testImplementation(libs.jtds)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}
