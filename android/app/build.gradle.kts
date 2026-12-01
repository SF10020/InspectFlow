import java.util.Properties

plugins {
    id("com.android.application")
}

// ---------------------------------------------------------------------------------------------
// Backend remoto (patrón DAO: la app tiene dos implementaciones de los DAO remotos)
//   inspectflow.backend=firebase   (predeterminado) Firebase Authentication + Cloud Firestore
//   inspectflow.backend=rest       API REST propia (carpeta backend/, opcional)
// Para Firebase se requiere app/google-services.json (se descarga de la consola de Firebase o
// se genera con Tools > Firebase > Cloud Firestore > Connect to Firebase). No se versiona.
// ---------------------------------------------------------------------------------------------
// La URL del API REST (solo si inspectflow.backend=rest) se configura en local.properties (no versionado) o en gradle.properties:
//   inspectflow.apiUrl.debug=http://10.0.2.2:8080/        (emulador + backend local)
//   inspectflow.apiUrl.release=https://TU-IP.sslip.io/     (servidor en la nube)
// Se leen android/local.properties y, si existe, local.properties de la carpeta abierta en
// Android Studio (raíz InspectFlow/ o android/). El segundo tiene prioridad.
val localProps = Properties().apply {
    listOf(file("../local.properties"), rootProject.file("local.properties"))
        .map { it.canonicalFile }
        .distinct()
        .filter { it.exists() }
        .forEach { f -> f.inputStream().use { load(it) } }
}

fun config(name: String, default: String): String =
    localProps.getProperty(name) ?: (project.findProperty(name) as String?) ?: default

val backend = config("inspectflow.backend", "firebase").trim().lowercase()

// Google Maps: API key en local.properties (no versionado):  MAPS_API_KEY=AIza...
// Sin key la app compila y funciona; solo se ocultan los mapas integrados.
val mapsApiKey = config("MAPS_API_KEY", "").trim()
require(backend == "firebase" || backend == "rest") {
    "inspectflow.backend debe ser 'firebase' o 'rest' (valor actual: '$backend')"
}
val googleServicesJson = file("google-services.json")
if (backend == "firebase" && googleServicesJson.exists()) {
    apply(plugin = "com.google.gms.google-services")
}

android {
    namespace = "sv.edu.ues.inspectflow"
    compileSdk = 35

    defaultConfig {
        applicationId = "sv.edu.ues.inspectflow"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "BACKEND", "\"$backend\"")
        buildConfigField("boolean", "MAPS_ENABLED", (mapsApiKey.isNotEmpty()).toString())
        manifestPlaceholders["MAPS_API_KEY"] = mapsApiKey

        javaCompileOptions {
            annotationProcessorOptions {
                arguments["room.schemaLocation"] = "$projectDir/schemas"
                arguments["room.incremental"] = "true"
            }
        }
    }

    buildTypes {
        debug {
            buildConfigField("String", "API_BASE_URL",
                "\"${config("inspectflow.apiUrl.debug", "http://10.0.2.2:8080/")}\"")
        }
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            buildConfigField("String", "API_BASE_URL",
                "\"${config("inspectflow.apiUrl.release", "https://inspectflow.example.com/")}\"")
            // Firma de depuración para poder instalar el APK release en un dispositivo de pruebas.
            // Para publicar en Google Play, configure su propio keystore.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    // UI
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.2.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")

    // Arquitectura MVVM + navegación
    implementation("androidx.lifecycle:lifecycle-viewmodel:2.8.7")
    implementation("androidx.lifecycle:lifecycle-livedata:2.8.7")
    implementation("androidx.navigation:navigation-fragment:2.8.5")
    implementation("androidx.navigation:navigation-ui:2.8.5")

    // Persistencia local (Room / SQLite)
    implementation("androidx.room:room-runtime:2.6.1")
    annotationProcessor("androidx.room:room-compiler:2.6.1")

    // Google Maps (mapa integrado de las ubicaciones)
    implementation("com.google.android.gms:play-services-maps:19.2.0")

    // Sincronización en segundo plano
    implementation("androidx.work:work-runtime:2.9.1")
    implementation("com.google.guava:guava:33.3.1-android")

    // Firebase (BoM: todas las bibliotecas de Firebase con versiones compatibles entre sí)
    implementation(platform("com.google.firebase:firebase-bom:34.2.0"))
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-auth")

    // Servicios REST (implementación alternativa de los DAO remotos)
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // Pruebas
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:core:1.6.1")
    androidTestImplementation("androidx.room:room-testing:2.6.1")
    androidTestImplementation("androidx.arch.core:core-testing:2.2.0")
}

// Sin google-services.json la app no puede conectarse a Firebase: la sincronización de Gradle
// funciona (para poder usar el asistente de Firebase), pero la compilación se detiene con
// instrucciones claras.
if (backend == "firebase" && !googleServicesJson.exists()) {
    val message = "Falta android/app/google-services.json.\n" +
        "  1) Cree el proyecto en https://console.firebase.google.com y registre la app Android " +
        "con el paquete sv.edu.ues.inspectflow.\n" +
        "  2) Descargue google-services.json y cópielo en la carpeta android/app/ " +
        "(o use Tools > Firebase > Cloud Firestore > Connect to Firebase).\n" +
        "  3) Vuelva a sincronizar Gradle (File > Sync Project with Gradle Files). Vea docs/FIREBASE.md."
    logger.warn("InspectFlow: $message")
    tasks.matching { it.name == "preBuild" }.configureEach {
        doFirst { throw GradleException(message) }
    }
}
