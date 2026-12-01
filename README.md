<h1 align="center">InspectFlow</h1>

<p align="center">
  <b>App Android para planificar y ejecutar inspecciones con listas de verificación, que funciona sin conexión y sincroniza con Firebase.</b>
</p>

<p align="center">
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?logo=android&logoColor=white">
  <img alt="Java 17" src="https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white">
  <img alt="Firebase" src="https://img.shields.io/badge/Firebase-Auth%20%2B%20Firestore-FFCA28?logo=firebase&logoColor=black">
  <img alt="Room" src="https://img.shields.io/badge/Room-SQLite-4285F4">
  <img alt="Google Maps" src="https://img.shields.io/badge/Google%20Maps-SDK-34A853?logo=googlemaps&logoColor=white">
  <img alt="Versión" src="https://img.shields.io/badge/versi%C3%B3n-1.0.0-522504">
</p>

<p align="center">
  Proyecto de ciclo · <b>Desarrollo de Aplicaciones Móviles II (DAM235)</b> · Grupo GT01 · Universidad de El Salvador
</p>

---

## Equipo

| Integrante | Carnet | Responsabilidad principal |
|---|---|---|
| **Carlos Manuel Solís Flores** | SF10020 | Arquitectura y capa de datos: Room, Firebase, sincronización offline y reglas de negocio |
| **Moises Isaac Molina Corado** | MC23152 | Experiencia de usuario: pantallas y diseño, Google Maps, pruebas/QA y API REST alternativa |

El reparto detallado por módulo está en [docs/CONTRIBUCIONES.md](docs/CONTRIBUCIONES.md) y se refleja en el historial de commits.

## Contenido

- [Descripción](#descripción)
- [Funcionalidades](#funcionalidades)
- [Capturas](#capturas)
- [Arquitectura](#arquitectura)
- [Tecnologías](#tecnologías)
- [Estructura del repositorio](#estructura-del-repositorio)
- [Dónde se configura cada cosa](#dónde-se-configura-cada-cosa)
- [Puesta en marcha](#puesta-en-marcha)
- [Sincronización sin conexión](#sincronización-sin-conexión)
- [Seguridad](#seguridad)
- [Pruebas y calidad](#pruebas-y-calidad)
- [Documentación](#documentación)
- [Estado y limitaciones conocidas](#estado-y-limitaciones-conocidas)

## Descripción

Los inspectores trabajan en campo (bodegas, plantas, oficinas), muchas veces sin señal. InspectFlow les permite ejecutar
listas de verificación aunque no haya internet: **todo se guarda primero en el teléfono** (Room/SQLite) y se sincroniza
con **Cloud Firestore** cuando vuelve la conexión, sin perder ni duplicar cambios.

La app tiene dos roles:

- **ADMIN**: planifica, asigna y supervisa.
- **INSPECTOR**: ejecuta únicamente las inspecciones que le asignan.

## Funcionalidades

| Módulo | ADMIN | INSPECTOR |
|---|---|---|
| Autenticación | Inicio de sesión, registro, recuperación de contraseña, sesión persistente | Igual |
| Dashboard | Totales por estado, vencidas, **carga por inspector** (hoy n/5) y programadas por fecha | Resumen de sus propias inspecciones |
| Inspecciones | Crea y asigna solo a inspectores, dentro de una ventana de **8 días** y con **máximo 5 por inspector y día**; elimina | Ve y ejecuta solo las suyas: Cumple / No cumple / No aplica, observaciones, completar |
| Vencidas | Pestaña Vencidas; se pueden completar con atraso registrado | Igual, para las suyas |
| Incidencias | Resolver, reabrir y eliminar | Registrar (general o por punto de control) con prioridad |
| Catálogos | Ubicaciones (con **punto en Google Maps** y punto de referencia), categorías y plantillas | Solo lectura |
| Google Maps | Marca el punto de cada ubicación en el mapa | Ve el mapa en la inspección y usa **"Cómo llegar"** |
| Sincronización | Pendientes, errores, reintentos y bitácora | Igual |
| Perfil | Editar perfil, modo offline, **modo oscuro**, cierre de sesión sin pérdida de datos | Igual |

## Capturas

<table>
  <tr>
    <td align="center"><img src="docs/img/01-dashboard-admin.png" width="200"><br><sub>Dashboard del ADMIN</sub></td>
    <td align="center"><img src="docs/img/02-crear-inspeccion.png" width="200"><br><sub>Crear inspección (8 días, cupo n de 5)</sub></td>
    <td align="center"><img src="docs/img/03-ubicacion-mapa.png" width="200"><br><sub>Ubicación con punto en Google Maps</sub></td>
    <td align="center"><img src="docs/img/04-detalle-inspeccion.png" width="200"><br><sub>Detalle con mapa y "Cómo llegar"</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/img/05-checklist.png" width="200"><br><sub>Ejecución del checklist</sub></td>
    <td align="center"><img src="docs/img/06-sincronizacion-offline.png" width="200"><br><sub>Cambio pendiente sin conexión</sub></td>
    <td align="center"><img src="docs/img/07-inspeccion-vencida.png" width="200"><br><sub>Inspección vencida</sub></td>
    <td align="center"><img src="docs/img/08-modo-oscuro.png" width="200"><br><sub>Modo oscuro</sub></td>
  </tr>
</table>

## Arquitectura

MVVM con repositorios y **patrón DAO**. Los repositorios dependen de interfaces: la implementación remota puede ser
**Firebase** (predeterminada) o una **API REST** propia, sin cambiar el resto de la app.

```mermaid
flowchart LR
    UI["Fragments + ViewModels<br/>(Material 3)"] --> REPO["Repositorios"]
    REPO --> ROOM[("Room / SQLite<br/>inspectflow.db")]
    REPO -. "solicita sync" .-> WM["WorkManager<br/>SyncScheduler"]
    WM --> SYNC["SyncManager<br/>push → pull"]
    SYNC --> ROOM
    SYNC --> DAO{{"DAO remotos<br/>(interfaces)"}}
    DAO --> FS["Firebase Auth +<br/>Cloud Firestore"]
    DAO -.-> REST["API REST alternativa<br/>(Spring Boot)"]
```

## Tecnologías

| Área | Tecnología |
|---|---|
| Lenguaje y SDK | Java 17 · minSdk 26 (Android 8.0) · compile/target SDK 35 |
| Build | Android Gradle Plugin 9.2.1 · Gradle 9.4.1 · ViewBinding |
| Interfaz | Material 3 (DayNight) · Navigation Component · RecyclerView |
| Arquitectura | MVVM (ViewModel, LiveData) · repositorios · patrón DAO · `ServiceLocator` |
| Base local | Room 2.6.1 (SQLite), esquema versión 2 con migración |
| Segundo plano | WorkManager |
| Backend | Firebase BoM 34.2.0: Authentication + Cloud Firestore (reglas e índices en `firebase/`) |
| Mapas | Google Maps SDK for Android (`play-services-maps` 19.2.0) |
| Pruebas | JUnit 4.13.2 · Room testing (instrumentada) |
| Alternativa (opcional) | Spring Boot · PostgreSQL · JWT · Docker + Caddy |

## Estructura del repositorio

```
InspectFlow/
├── android/          Proyecto Android Studio (módulo app)
│   └── app/src/main/java/sv/edu/ues/inspectflow/
│       ├── core/         Utilidades (ejecutores, validaciones, formatos, red)
│       ├── di/           ServiceLocator (creación de dependencias)
│       ├── domain/       Reglas de negocio: roles, planificación, métricas, mapa
│       ├── data/local/   Room: entidades, DAO y AppDatabase
│       ├── data/remote/  DAO remotos: Firestore (predeterminado) y REST
│       ├── data/sync/    SyncManager, SyncScheduler, SyncWorker
│       ├── data/repository/  Repositorios usados por los ViewModels
│       └── ui/           Pantallas (auth, dashboard, inspecciones, catálogos, perfil…)
├── firebase/         Reglas de seguridad e índices de Cloud Firestore
├── docs/             Documentación técnica (ver tabla más abajo)
├── QA_Entregables/   Plan de pruebas, casos, registro de defectos y evidencias
├── backend/          (Opcional) API REST alternativa en Spring Boot
└── deploy/           (Opcional) Despliegue de la API REST en una VM con Docker
```

## Dónde se configura cada cosa

`J` = `android/app/src/main/java/sv/edu/ues/inspectflow`

| Qué | Dónde |
|---|---|
| Versiones de Android, dependencias y API key de Maps | [`android/app/build.gradle.kts`](android/app/build.gradle.kts) |
| Plugins (AGP, Google Services) | [`build.gradle.kts`](build.gradle.kts) |
| Conexión con Firebase | `android/app/google-services.json` (se descarga de la consola; **no se versiona**) |
| Firebase o API REST | `inspectflow.backend` en `local.properties` → [`J/data/remote/RemoteBackend.java`](android/app/src/main/java/sv/edu/ues/inspectflow/data/remote/RemoteBackend.java) |
| Creación de dependencias | [`J/di/ServiceLocator.java`](android/app/src/main/java/sv/edu/ues/inspectflow/di/ServiceLocator.java) |
| Base de datos local y migraciones | [`J/data/local/AppDatabase.java`](android/app/src/main/java/sv/edu/ues/inspectflow/data/local/AppDatabase.java) |
| Programación de la sincronización | [`J/data/sync/SyncScheduler.java`](android/app/src/main/java/sv/edu/ues/inspectflow/data/sync/SyncScheduler.java) |
| Motor de sincronización y conflictos | [`J/data/sync/SyncManager.java`](android/app/src/main/java/sv/edu/ues/inspectflow/data/sync/SyncManager.java), `data/remote/dao/firestore/ConflictPolicy.java` |
| Permisos por rol en el servidor | [`firebase/firestore.rules`](firebase/firestore.rules) (publicadas en la consola) |
| Índices de Firestore | [`firebase/firestore.indexes.json`](firebase/firestore.indexes.json) |
| Reglas de planificación (8 días, 5 por día, zona horaria) | [`J/domain/BusinessCalendar.java`](android/app/src/main/java/sv/edu/ues/inspectflow/domain/BusinessCalendar.java), `AssignmentRules.java` |
| Rol de cada usuario | Firestore → `users/{uid}` → campo `role` (`ADMIN` / `INSPECTOR`) |
| Permisos de la app y meta-data de Maps | [`android/app/src/main/AndroidManifest.xml`](android/app/src/main/AndroidManifest.xml) |
| Navegación, tema y modo oscuro | `res/navigation/main_nav.xml`, `res/values/themes.xml`, `res/values-night/colors.xml` |
| Catálogo inicial | `android/app/src/main/assets/catalogo_inicial.json` |

## Puesta en marcha

### Requisitos

- Android Studio reciente (incluye JDK) con SDK Platform 35.
- Un proyecto de Firebase (plan gratuito Spark).
- Emulador con Google Play o un teléfono Android 8.0+ con Google Play Services.

### Pasos

1. **Clonar** el repositorio (botón **Code** de GitHub) y abrir la carpeta `InspectFlow/` en Android Studio.
2. **Firebase** (una vez), detalle en [docs/FIREBASE.md](docs/FIREBASE.md):
   - Registrar la app Android con el paquete `sv.edu.ues.inspectflow`.
   - Habilitar *Authentication → Correo electrónico/contraseña*.
   - Crear *Firestore Database*, publicar [`firebase/firestore.rules`](firebase/firestore.rules) y crear los índices de [`firebase/firestore.indexes.json`](firebase/firestore.indexes.json).
   - Descargar `google-services.json` y copiarlo en `android/app/`.
3. **Google Maps** (opcional; sin clave la app funciona y oculta los mapas), detalle en [docs/GOOGLE_MAPS.md](docs/GOOGLE_MAPS.md). Agregar a `local.properties`:
   ```properties
   MAPS_API_KEY=su_clave
   ```
4. **Ejecutar** ▶ `app`, crear una cuenta con *Regístrate* y, en la consola de Firebase, cambiar `users/{uid}.role` a `ADMIN` para el primer administrador. Al volver a iniciar sesión se carga el catálogo inicial.

Para generar el APK: *Build → Generate App Bundles or APKs → Generate APKs* (`android/app/build/outputs/apk/debug/app-debug.apk`).

## Sincronización sin conexión

- Cada cambio se guarda primero en Room con estado `PENDING` y se programa una sincronización con **WorkManager**, que espera a que haya red y se repite cada 15 minutos.
- El `SyncManager` **envía** los pendientes en orden de dependencias y luego **descarga** solo lo nuevo (`updatedAt`); nunca sobrescribe un cambio local sin enviar.
- Los ids se generan en el teléfono (UUID), así que un reintento no duplica registros.
- Los conflictos se resuelven por versión y "gana el cambio más reciente"; una inspección completada es inmutable.
- Cerrar sesión o cambiar de cuenta nunca borra cambios pendientes.

Detalle: [docs/SINCRONIZACION.md](docs/SINCRONIZACION.md).

## Seguridad

- Contraseñas gestionadas por **Firebase Authentication**; el token de sesión se guarda cifrado con **Android Keystore**.
- Las **reglas de Firestore** aplican en el servidor los permisos por rol, la ventana de planificación y el cupo diario, aunque alguien intente saltarse la app.
- La visibilidad del inspector se limita en Room, en las consultas y en las reglas (`participants`).
- `local.properties`, `google-services.json`, `.env` y keystores están excluidos en [`.gitignore`](.gitignore); la API key de Maps está restringida al paquete y a la huella SHA-1 de la app.

Detalle de roles y reglas: [docs/ROLES_Y_PLANIFICACION.md](docs/ROLES_Y_PLANIFICACION.md).

## Pruebas y calidad

```bash
# Desde la raíz del repositorio
./gradlew :app:testDebugUnitTest            # pruebas unitarias (Windows: gradlew.bat)
./gradlew :app:connectedDebugAndroidTest    # prueba de Room en emulador o dispositivo
```

| Tipo | Contenido |
|---|---|
| Unitarias | Reglas de asignación y planificación, métricas de cumplimiento, política de conflictos, mapeo de Firestore, validaciones y coordenadas del mapa (`android/app/src/test`) |
| Instrumentada | Base de datos local Room (`android/app/src/androidTest`) |
| QA | Plan y estrategia de pruebas, matriz de casos con su ejecución, registro de defectos y evidencias en [`QA_Entregables/`](QA_Entregables/) |

## Documentación

| Documento | Contenido |
|---|---|
| [ANALISIS_Y_ARQUITECTURA.md](docs/ANALISIS_Y_ARQUITECTURA.md) | Análisis de requisitos, módulos, entidades y arquitectura |
| [FIREBASE.md](docs/FIREBASE.md) | Configuración de Firebase paso a paso, modelo de datos, reglas e índices |
| [SINCRONIZACION.md](docs/SINCRONIZACION.md) | Estrategia offline-first, duplicados, conflictos y cierre de sesión |
| [ROLES_Y_PLANIFICACION.md](docs/ROLES_Y_PLANIFICACION.md) | Roles, ventana de 8 días, máximo 5 por día y vencidas |
| [GOOGLE_MAPS.md](docs/GOOGLE_MAPS.md) | Integración de Google Maps y configuración de la API key sin costo |
| [GUIA_EJECUCION_Y_PRUEBAS.md](docs/GUIA_EJECUCION_Y_PRUEBAS.md) | Cómo compilar y ejecutar, y guion de pruebas funcionales |
| [MATRIZ_REQUISITOS.md](docs/MATRIZ_REQUISITOS.md) | Requisitos académicos y funcionales ↔ componentes |
| [CONTRIBUCIONES.md](docs/CONTRIBUCIONES.md) | Reparto de responsabilidades del equipo |
| [API_REST.md](docs/API_REST.md) · [DESPLIEGUE_IAAS.md](docs/DESPLIEGUE_IAAS.md) | (Opcional) API REST alternativa y su despliegue |

## Estado y limitaciones conocidas

**Versión 1.0.0**, entregada para DAM235.

- El dibujo del mapa necesita internet; sin conexión se muestran la dirección y el punto de referencia.
- La API REST alternativa no guarda el punto en el mapa de las ubicaciones (solo Firebase).
- Los defectos encontrados en QA y su estado están en el registro de defectos de [`QA_Entregables/`](QA_Entregables/).
