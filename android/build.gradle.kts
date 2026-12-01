// Archivo de construcción raíz: las dependencias se declaran en app/build.gradle.kts
plugins {
    id("com.android.application") version "9.2.1" apply false
    // Firebase: procesa app/google-services.json (se aplica en app/build.gradle.kts)
    id("com.google.gms.google-services") version "4.4.2" apply false
}
