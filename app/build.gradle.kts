import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// ── AdMob ID ────────────────────────────────────────────────────────────────
// 우선순위: local.properties (저장소에 올라가지 않음) → gradle.properties / -P → 환경변수 → Google 공식 테스트 ID
// 실 ID는 local.properties 의 ADMOB_APP_ID · ADMOB_BANNER_ID 에만 넣으면 릴리스 빌드에 바로 반영된다.
fun localProperty(name: String): String? = rootProject.file("local.properties")
    .takeIf { it.exists() }
    ?.let { file ->
        Properties().apply { file.inputStream().use { load(it) } }.getProperty(name)?.trim()
    }
    ?.takeIf { it.isNotEmpty() }

fun adMobId(name: String, testDefault: String): String =
    localProperty(name)
        ?: providers.gradleProperty(name).orNull?.trim()?.takeIf { it.isNotEmpty() }
        ?: System.getenv(name)?.trim()?.takeIf { it.isNotEmpty() }
        ?: testDefault

// Google AdMob 공식 테스트 ID (실제 수익이 발생하지 않는 테스트 광고)
val adMobTestAppId = "ca-app-pub-3940256099942544~3347511713"
val adMobTestBannerId = "ca-app-pub-3940256099942544/6300978111"
val adMobAppId: String = adMobId("ADMOB_APP_ID", adMobTestAppId)
val adMobBannerId: String = adMobId("ADMOB_BANNER_ID", adMobTestBannerId)

// 로컬 디버그 키스토어 (tv-matjip-android 와 동일: HOME/.android/debug.keystore 또는 ANDROID_USER_HOME)
val sharedDebugKeystore: File? = listOfNotNull(
    System.getenv("INGEUP_DEBUG_KEYSTORE"),
    System.getenv("HOME")?.let { "$it/.android/debug.keystore" },
    System.getenv("ANDROID_USER_HOME")?.let { "$it/debug.keystore" }
).map { File(it) }.firstOrNull { it.exists() }

// ── 릴리스 업로드 서명 키 ───────────────────────────────────────────────────
// 우선순위: local.properties (저장소에 올라가지 않음) → 환경변수.
// 키 정보가 없으면 release 빌드는 서명 없이 만들어진다(디버그 빌드에는 영향 없음).
//   RELEASE_STORE_FILE=/workspace/.keys/ingeupdong-upload.jks
//   RELEASE_STORE_PASSWORD=...
//   RELEASE_KEY_ALIAS=ingeupdong-upload
//   RELEASE_KEY_PASSWORD=...
fun signingValue(name: String): String? =
    localProperty(name)
        ?: System.getenv(name)?.trim()?.takeIf { it.isNotEmpty() }

val releaseStoreFile: File? = signingValue("RELEASE_STORE_FILE")
    ?.let { rootProject.file(it) }
    ?.takeIf { it.exists() }
val releaseStorePassword: String? = signingValue("RELEASE_STORE_PASSWORD")
val releaseKeyAlias: String? = signingValue("RELEASE_KEY_ALIAS")
val releaseKeyPassword: String? = signingValue("RELEASE_KEY_PASSWORD")
val hasReleaseSigning = releaseStoreFile != null &&
    !releaseStorePassword.isNullOrEmpty() &&
    !releaseKeyAlias.isNullOrEmpty() &&
    !releaseKeyPassword.isNullOrEmpty()

// ── JVM Compose 스크린샷 렌더(Robolectric + Roborazzi) ─────────────────────
// `-PscreenshotTests` 를 붙였을 때만 소스·의존성이 추가된다. 기본 `./gradlew test` 에는 영향 없음.
// 사용: ./gradlew --no-daemon testDebugUnitTest --tests "*StoreScreenshotsTest*" -PscreenshotTests
val screenshotTestsEnabled: Boolean = providers.gradleProperty("screenshotTests").isPresent

android {
    namespace = "com.ingeupdong.android"
    compileSdk = 36

    signingConfigs {
        if (sharedDebugKeystore != null) {
            create("sharedDebug") {
                storeFile = sharedDebugKeystore
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword!!
                keyAlias = releaseKeyAlias!!
                keyPassword = releaseKeyPassword!!
            }
        }
    }

    defaultConfig {
        applicationId = "com.ingeupdong.android"
        minSdk = 26
        targetSdk = 36
        versionCode = 9
        versionName = "0.6.3"

        vectorDrawables {
            useSupportLibrary = true
        }

        // AdMob: AndroidManifest 의 APPLICATION_ID 메타데이터와 BuildConfig 상수로 주입
        manifestPlaceholders["admobAppId"] = adMobAppId
        buildConfigField("String", "ADMOB_APP_ID", "\"$adMobAppId\"")
        buildConfigField("String", "ADMOB_BANNER_ID", "\"$adMobBannerId\"")
    }

    buildTypes {
        debug {
            signingConfigs.findByName("sharedDebug")?.let { signingConfig = it }
        }
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // 업로드 키가 준비돼 있을 때만 릴리스 서명한다.
            signingConfigs.findByName("release")?.let { signingConfig = it }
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
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        if (screenshotTestsEnabled) {
            unitTests.isIncludeAndroidResources = true
            unitTests.all { test ->
                // Roborazzi: captureRoboImage(...) 가 PNG 를 실제로 기록하도록 기록 모드로 실행
                test.systemProperty("roborazzi.test.record", "true")
                // Robolectric 이 내려받는 android-all jar(~150MB)는 /tmp(128MB RAM 디스크)가 아니라
                // 작업공간 안에 캐시하도록 user.home·java.io.tmpdir 를 작업공간으로 둔다.
                test.systemProperty("user.home", System.getenv("HOME") ?: "/workspace")
                val tmpDir = layout.buildDirectory.dir("test-tmp").get().asFile.apply { mkdirs() }
                test.systemProperty("java.io.tmpdir", tmpDir.absolutePath)
            }
        }
    }

    if (screenshotTestsEnabled) {
        sourceSets.getByName("test").java.srcDir("src/screenshotTest/java")
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    // 썸네일 이미지 로드 (인터넷 연결 시)
    implementation("io.coil-kt:coil-compose:2.7.0")

    // Google AdMob (하단 띠 배너 광고)
    implementation("com.google.android.gms:play-services-ads:23.6.0")

    // 새 1위 로컬 알림 (6시간 주기 WorkManager 작업, exact alarm 미사용)
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")

    if (screenshotTestsEnabled) {
        // JVM(에뮬레이터 없이)에서 실제 Compose 앱 화면을 렌더해 PNG 로 저장
        testImplementation("org.robolectric:robolectric:4.18.1")
        testImplementation("io.github.takahirom.roborazzi:roborazzi:1.49.0")
        testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.49.0")
        testImplementation("androidx.compose.ui:ui-test-junit4")
        debugImplementation("androidx.compose.ui:ui-test-manifest")
    }
}
