import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.canchapp.movil"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.canchapp.movil"
        minSdk = 26 // Android 8.0 (RNF-06)
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Push (RF-16): datos de la app Android en el proyecto de Firebase, leídos de local.properties
        // (no se versiona). Vacíos = la app funciona sin push.
        buildConfigField("String", "FIREBASE_APP_ID", "\"${propiedadLocal("canchapp.firebase.app_id")}\"")
        buildConfigField("String", "FIREBASE_API_KEY", "\"${propiedadLocal("canchapp.firebase.api_key")}\"")
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"${propiedadLocal("canchapp.firebase.project_id")}\"")
        buildConfigField("String", "FIREBASE_SENDER_ID", "\"${propiedadLocal("canchapp.firebase.sender_id")}\"")
    }

    // Firma del APK de entrega con una clave propia (DERCAS §8.3). El archivo y las contraseñas se leen de
    // local.properties, que no se versiona; la clave (*.jks) tampoco se sube. Sin ellas, el release sale
    // sin firmar.
    val archivoFirma = propiedadLocal("canchapp.firma.archivo")
    if (archivoFirma.isNotEmpty()) {
        signingConfigs {
            create("entrega") {
                storeFile = file(archivoFirma)
                storePassword = propiedadLocal("canchapp.firma.clave")
                keyAlias = propiedadLocal("canchapp.firma.alias")
                keyPassword = propiedadLocal("canchapp.firma.clave_alias").ifEmpty { propiedadLocal("canchapp.firma.clave") }
            }
        }
    }

    buildTypes {
        debug {
            // Por defecto, 10.0.2.2: el localhost de la computadora visto desde el emulador.
            // En un celular físico se usa `adb reverse tcp:8080 tcp:8080` y, en local.properties
            // (no se versiona), canchapp.api.url=http://localhost:8080/api/v1/
            buildConfigField("String", "API_URL", "\"${urlApiDebug()}\"")
        }
        release {
            // URL HTTPS del backend desplegado (RNF-02), de canchapp.api.url.release en local.properties.
            buildConfigField("String", "API_URL", "\"${urlApiRelease()}\"")
            if (archivoFirma.isNotEmpty()) signingConfig = signingConfigs.getByName("entrega")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
        unitTests.isReturnDefaultValues = true
        // Contrato de la API (app_cancha/AGENTS.md §4): ContratoApiTest compara la app con el openapi.json
        // del backend. En CI se descarga y es obligatorio; en local se usa la carpeta hermana del backend.
        unitTests.all {
            it.systemProperty(
                "canchapp.contrato",
                System.getenv("CANCHAPP_CONTRATO")
                    ?: rootProject.file("../APP_CANCHA_BACKEND/contrato/openapi.json").absolutePath,
            )
            it.systemProperty("canchapp.contrato.obligatorio", System.getenv("CANCHAPP_CONTRATO_OBLIGATORIO") ?: "false")
        }
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    // Cliente STOMP del tiempo real (RNF-14) sobre el mismo OkHttp de la API.
    implementation(libs.krossbow.stomp.core)
    implementation(libs.krossbow.websocket.okhttp)
    debugImplementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)

    // Notificaciones push (RF-16)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)

    // Fotos de canchas (RF-04): Coil las carga con el mismo OkHttp de la API, que lleva el JWT.
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
    // Compose trae una versión vieja de Espresso que falla en Android 17 (InputManager.getInstance).
    androidTestImplementation(libs.androidx.test.espresso)
}

/** Una clave de local.properties, o vacío si no está. */
fun propiedadLocal(clave: String): String {
    val propiedades = Properties()
    val archivo = rootProject.file("local.properties")
    if (archivo.exists()) archivo.reader(Charsets.UTF_8).use { propiedades.load(it) }
    return propiedades.getProperty(clave)?.trim().orEmpty()
}

/**
 * URL de la API en debug. Se lee de `canchapp.api.url` en local.properties, que no se versiona,
 * para que cada quien apunte a su backend sin cambiar este archivo. Sin esa clave, el emulador.
 */
fun urlApiDebug(): String {
    val propiedades = Properties()
    val archivo = rootProject.file("local.properties")
    if (archivo.exists()) archivo.reader(Charsets.UTF_8).use { propiedades.load(it) }
    val url = propiedades.getProperty("canchapp.api.url")?.trim().orEmpty()
    return url.ifEmpty { "http://10.0.2.2:8080/api/v1/" }.let { if (it.endsWith("/")) it else "$it/" }
}

/**
 * URL de la API en release: la del backend desplegado, de `canchapp.api.url.release` en local.properties
 * (por ejemplo https://canchapp-api.onrender.com/api/v1/). Debe ser HTTPS (RNF-02): la versión release no
 * permite HTTP. Sin esa clave queda una dirección de ejemplo y la app no podrá conectarse.
 */
fun urlApiRelease(): String {
    val url = propiedadLocal("canchapp.api.url.release").ifEmpty { "https://api.canchapp.example/api/v1/" }
    require(url.startsWith("https://")) { "canchapp.api.url.release debe empezar con https:// (RNF-02)" }
    return if (url.endsWith("/")) url else "$url/"
}

