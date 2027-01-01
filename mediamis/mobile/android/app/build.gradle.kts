plugins {
    id("com.android.application")
}

if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

val mediaMisConfigFile = rootProject.file("../../mediamis-config.json")
if (!mediaMisConfigFile.isFile) {
    throw GradleException("Missing mediamis/mediamis-config.json. Upload the filled build config before building.")
}
val mediaMisConfig = groovy.json.JsonSlurper().parse(mediaMisConfigFile) as? Map<*, *>
    ?: throw GradleException("Invalid MediaMIS build config: root must be a JSON object.")
val mediaMisApp = mediaMisConfig["app"] as? Map<*, *>
    ?: throw GradleException("Missing app section in MediaMIS build config.")
val mediaMisServer = mediaMisConfig["server"] as? Map<*, *>
    ?: throw GradleException("Missing server section in MediaMIS build config.")
val mediaMisAndroid = mediaMisConfig["android"] as? Map<*, *>
    ?: throw GradleException("Missing android section in MediaMIS build config.")

val mediaMisVersion = mediaMisApp["version"] as? String
    ?: throw GradleException("app.version must be a string.")
val mediaMisAppUrl = mediaMisServer["app_url"] as? String
    ?: throw GradleException("server.app_url must be a string.")
val mediaMisApplicationId = mediaMisAndroid["application_id"] as? String
    ?: throw GradleException("android.application_id must be a string.")
val mediaMisVersionCode = (mediaMisAndroid["version_code"] as? Number)?.toInt()
    ?: throw GradleException("android.version_code must be an integer.")
val mediaMisMinSdk = (mediaMisAndroid["min_sdk"] as? Number)?.toInt()
    ?: throw GradleException("android.min_sdk must be an integer.")
val mediaMisTargetSdk = (mediaMisAndroid["target_sdk"] as? Number)?.toInt()
    ?: throw GradleException("android.target_sdk must be an integer.")

android {
    namespace = "com.mediamis.messenger"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = mediaMisApplicationId
        minSdk = mediaMisMinSdk
        targetSdk = mediaMisTargetSdk
        versionCode = mediaMisVersionCode
        versionName = mediaMisVersion
        buildConfigField("String", "APP_URL", groovy.json.JsonOutput.toJson(mediaMisAppUrl))
    }

    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug { }
    }
}

dependencies {
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-messaging")
    implementation("androidx.core:core:1.17.0")
    implementation("androidx.activity:activity:1.12.0")
}
