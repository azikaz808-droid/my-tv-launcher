plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "ru.azik.mytvlauncher"
    compileSdk = 34

    defaultConfig {
        applicationId = "ru.azik.mytvlauncher"
        minSdk = 23
        targetSdk = 30
        versionCode = 14
        versionName = "2.3.0"
    }

    signingConfigs {
        getByName("debug") {
            // Р СџР С•РЎРѓРЎвЂљР С•РЎРЏР Р…Р Р…Р В°РЎРЏ Р С—Р С•Р Т‘Р С—Р С‘РЎРѓРЎРЉ: Р С”Р В»РЎР‹РЎвЂЎ Р В»Р ВµР В¶Р С‘РЎвЂљ Р Р† app/keystore.jks (PKCS12, alias Р’В«mytvР’В»).
            // Р вЂР ВµР В· Р Р…Р ВµР С–Р С• Р С”Р В°Р В¶Р Т‘Р В°РЎРЏ РЎРѓР В±Р С•РЎР‚Р С”Р В° Р Р† CI Р С—Р С•Р В»РЎС“РЎвЂЎР В°Р В»Р В° Р В±РЎвЂ№ Р Р…Р С•Р Р†РЎвЂ№Р в„– РЎРѓР В»РЎС“РЎвЂЎР В°Р в„–Р Р…РЎвЂ№Р в„– debug-Р С”Р В»РЎР‹РЎвЂЎ,
            // Р С‘ Р С•Р В±Р Р…Р С•Р Р†Р С‘РЎвЂљРЎРЉ Р С—РЎР‚Р С‘Р В»Р С•Р В¶Р ВµР Р…Р С‘Р Вµ Р С—Р С•Р Р†Р ВµРЎР‚РЎвЂ¦ РЎС“РЎРѓРЎвЂљР В°Р Р…Р С•Р Р†Р В»Р ВµР Р…Р Р…Р С•Р С–Р С• Р В±РЎвЂ№Р В»Р С• Р В±РЎвЂ№ Р Р…Р ВµР Р†Р С•Р В·Р СР С•Р В¶Р Р…Р С•
            // (Р’В«signatures do not matchР’В»). Р В Р ВµР С—Р С•Р В·Р С‘РЎвЂљР С•РЎР‚Р С‘Р в„– Р В»Р С‘РЎвЂЎР Р…РЎвЂ№Р в„–, РЎРѓР ВµР С”РЎР‚Р ВµРЎвЂљ Р Р…Р Вµ Р С”РЎР‚Р С‘РЎвЂљР С‘РЎвЂЎР ВµР Р….
            storeFile = file("keystore.jks")
            storeType = "PKCS12"
            storePassword = "mytv123"
            keyAlias = "mytv"
            keyPassword = "mytv123"
        }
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
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
}
