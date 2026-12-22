import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.gms.google-services")
}

val localProperties = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val holidayApiKey: String = localProperties.getProperty("HOLIDAY_API_KEY", "")
val kakaoNativeAppKey: String = localProperties.getProperty("KAKAO_NATIVE_APP_KEY", "")
// 카카오맵 SDK 네이티브 앱 키 — 카카오맵 무료 쿼터가 적용된 OctaLink 앱(1453976)의 키.
// 로그인 키(KAKAO_NATIVE_APP_KEY)는 테스트 앱(1455062, 지도 쿼터 없음)이라 대신 쓰지 않는다.
// 비어 있으면 교류전 지도 자리에 안내만 표시(주변 체육관 목록은 그대로 동작).
val kakaoMapAppKey: String = localProperties.getProperty("KAKAO_MAP_NATIVE_APP_KEY", "")

val releaseKeystoreFile: String? = localProperties.getProperty("RELEASE_KEYSTORE_FILE")
val releaseKeystorePassword: String? = localProperties.getProperty("RELEASE_KEYSTORE_PASSWORD")
val releaseKeyAlias: String? = localProperties.getProperty("RELEASE_KEY_ALIAS")
val releaseKeyPassword: String? = localProperties.getProperty("RELEASE_KEY_PASSWORD")
val hasReleaseSigning = listOf(
    releaseKeystoreFile,
    releaseKeystorePassword,
    releaseKeyAlias,
    releaseKeyPassword,
).all { !it.isNullOrBlank() }

android {
    namespace = "com.unboundapex.octalink"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.unboundapex.octalink"
        minSdk = 26
        targetSdk = 36
        versionCode = 20
        versionName = "0.9.8"
        vectorDrawables { useSupportLibrary = true }
        buildConfigField("String", "HOLIDAY_API_KEY", "\"$holidayApiKey\"")
        buildConfigField("String", "KAKAO_NATIVE_APP_KEY", "\"$kakaoNativeAppKey\"")
        buildConfigField("String", "KAKAO_MAP_APP_KEY", "\"$kakaoMapAppKey\"")
        // AndroidManifest 의 카카오 AuthCodeHandlerActivity intent-filter scheme 에 주입
        manifestPlaceholders["KAKAO_NATIVE_APP_KEY"] = kakaoNativeAppKey

        // AdMob — Phase 1 배너 MVP. **정식 출시 전까지 false** — 테스트 광고(Google 공식 샘플 ID)도
        // 회원에게 노출하지 않음. 정식 출시 시점에 실제 ad unit ID 로 swap 후 true 로 토글.
        buildConfigField("boolean", "SHOW_ADS", "false")
        buildConfigField("String", "BANNER_AD_UNIT_ID", "\"ca-app-pub-3940256099942544/6300978111\"")
        // 가상 스파링 홈 카드를 전 회원에게 보임. 2026-12-22 사장님 결정으로 코치 감수 없이 공개.
        // 문제가 생기면 false 로 되돌리면 운영진·debug 빌드에만 보인다.
        buildConfigField("boolean", "SPARRING_OPEN", "true")
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseKeystoreFile!!)
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.00")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.2")
    implementation("androidx.activity:activity-compose:1.9.0")
    // WorkManager — CLASS_REMINDER 알림 스케줄링 (수업 30분 전 local notification).
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.7.7")

    // Firebase BOM — 모든 Firebase 라이브러리 버전 일괄 관리
    // 주의: BOM 33.0+ 부터 `-ktx` 접미사 라이브러리 폐지 (KTX 확장이 메인 라이브러리에 통합).
    //       firebase-xxx-ktx → firebase-xxx 로 이름 변경됨
    implementation(platform("com.google.firebase:firebase-bom:34.13.0"))

    // Firebase products (BOM이 버전 결정, 이름에서 -ktx 제거)
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-messaging")
    implementation("com.google.firebase:firebase-storage")
    implementation("com.google.firebase:firebase-analytics")
    // Cloud Functions Callable — Kakao 토큰 ↔ Firebase Custom Token 교환용
    implementation("com.google.firebase:firebase-functions")

    // AdMob — Phase 1 배너 광고. Home / Curriculum / Info 하단에 320×50 배너.
    // 베타 단계는 BuildConfig.SHOW_ADS 토글로 On/Off.
    implementation("com.google.android.gms:play-services-ads:23.6.0")

    // 이미지 로딩 (HTTPS URL → Compose) — CommunityScreen post 이미지, Firebase Storage download URL.
    implementation("io.coil-kt:coil-compose:2.7.0")

    // Media3 — 영상 재생(ExoPlayer + PlayerView) + 업로드 전 720p 재인코딩(Transformer + effect).
    // 도장 클립 (≤90초) 대상이라 1.4.x 안정 라인 사용. ffmpeg-kit 은 2025 deprecation 이후 Media3 가 사실상 표준.
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")
    implementation("androidx.media3:media3-transformer:1.4.1")
    implementation("androidx.media3:media3-effect:1.4.1")
    implementation("androidx.media3:media3-common:1.4.1")

    // Shadow Coach — 온디바이스 실시간 자세 분석 (격투기 쉐도우 코칭).
    //  - CameraX: 카메라 프리뷰 + ImageAnalysis 프레임 스트림.
    //  - MediaPipe Tasks Vision PoseLandmarker: 온디바이스 33개 관절 추정 (LIVE_STREAM, GPU delegate).
    //    영상은 단말 밖으로 나가지 않음 — 프라이버시. 모델 파일(pose_landmarker_*.task)은 assets 에 배치.
    implementation("androidx.camera:camera-core:1.4.1")
    implementation("androidx.camera:camera-camera2:1.4.1")
    implementation("androidx.camera:camera-lifecycle:1.4.1")
    implementation("androidx.camera:camera-view:1.4.1")
    // 0.10.35: 16KB 페이지 정렬 .so 포함 (Android 15+ / Play 16KB 요구 대응). 0.10.20 은 미정렬.
    implementation("com.google.mediapipe:tasks-vision:0.10.35")

    // 카카오 로그인 SDK (v2-user) — Kakao OAuth → Firebase Custom Token 교환 진입점
    implementation("com.kakao.sdk:v2-user:2.20.6")
    // 카카오맵 SDK v2 — 교류전 지도(우리 체육관 반경 1·2·3km). arm64-v8a·armeabi-v7a 만 지원.
    implementation("com.kakao.maps.open:android:2.15.2")
    // suspend 코루틴 어댑터용 — Tasks.await() 등에서 사용
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")

    testImplementation("junit:junit:4.13.2")
    // 로컬 단위 시험에서 안드로이드 org.json 은 빈 껍데기라 실제 구현을 넣는다(앱에는 안 들어감).
    testImplementation("org.json:json:20240303")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
