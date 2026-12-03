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
        versionCode = 8
        versionName = "2.0.1"
    }

    signingConfigs {
        getByName("debug") {
            // РџРѕСЃС‚РѕСЏРЅРЅР°СЏ РїРѕРґРїРёСЃСЊ: РєР»СЋС‡ Р»РµР¶РёС‚ РІ app/keystore.jks (PKCS12, alias В«mytvВ»).
            // Р‘РµР· РЅРµРіРѕ РєР°Р¶РґР°СЏ СЃР±РѕСЂРєР° РІ CI РїРѕР»СѓС‡Р°Р»Р° Р±С‹ РЅРѕРІС‹Р№ СЃР»СѓС‡Р°Р№РЅС‹Р№ debug-РєР»СЋС‡,
            // Рё РѕР±РЅРѕРІРёС‚СЊ РїСЂРёР»РѕР¶РµРЅРёРµ РїРѕРІРµСЂС… СѓСЃС‚Р°РЅРѕРІР»РµРЅРЅРѕРіРѕ Р±С‹Р»Рѕ Р±С‹ РЅРµРІРѕР·РјРѕР¶РЅРѕ
            // (В«signatures do not matchВ»). Р РµРїРѕР·РёС‚РѕСЂРёР№ Р»РёС‡РЅС‹Р№, СЃРµРєСЂРµС‚ РЅРµ РєСЂРёС‚РёС‡РµРЅ.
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
