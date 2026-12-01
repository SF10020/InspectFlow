# InspectFlow — Análisis y arquitectura

## 1. Fuentes analizadas

| Documento | Uso |
|---|---|
| *Entregable Proyecto DAM235 – GT01* (.docx y PDF, 29/08/2026) | Objetivos, alcance, delimitaciones, módulos, datos maestros y transaccionales |
| *Laboratorio 2 – Diseño UI* (.docx y PDF, 19/09/2026) | 18 pantallas en modo claro y oscuro (36 imágenes) |
| *Proyecto / Indicaciones generales DAM‑235* | Requisitos académicos y criterios de evaluación |
| Guías *2.4 Backend* y *Consumo de MBaaS* | Backend con **Firebase / Cloud Firestore** (nueva indicación de la materia) |
| Imagen de referencia (ChatGPT) | Referencia secundaria de recursos REST y despliegue; **no** es fuente oficial |

## 2. Funcionalidades (según el Entregable)

Autenticación básica · consulta de ubicaciones, categorías y plantillas · creación y ejecución de
inspecciones · respuestas y observaciones · incidencias · historial y detalle · estado de
sincronización · almacenamiento local (Room) · backend en la nube (Firebase Authentication + Cloud
Firestore) · sincronización automática y manual · pruebas en dispositivo físico.

**Fuera de alcance (delimitaciones):** chat/tiempo real, geolocalización, subida de archivos/fotos,
pagos/integraciones, firma electrónica, notificaciones push.

## 3. Módulos → pantallas implementadas

| Módulo (Entregable) | Pantallas | Clases principales |
|---|---|---|
| Autenticación | Login, Login con error, Registro, Registro exitoso | `ui/auth/*`, `AuthRepository`, `AuthFirebaseDao` |
| Dashboard | Vacío (usuario nuevo) y con actividad; alertas (campana) | `DashboardFragment`, `AlertsFragment` |
| Ubicaciones | Listado (todos) + alta/edición/baja (ADMIN) | `CatalogListFragment(LOCATIONS)` |
| Plantillas | Elegir plantilla; listado y editor con puntos de control (ADMIN) | `ChooseTemplateFragment`, `TemplateFormFragment` |
| Inspecciones | Lista Pendientes/Completadas, Crear inspección, Ejecutar, Completada | `InspectionsFragment`, `CreateInspectionFragment`, `InspectionFragment`, `InspectionCompletedFragment` |
| Incidencias | Registro (general o por punto), cambio de estado, eliminación | `IncidentFormFragment`, `InspectionFragment` |
| Historial | Pestaña "Completadas" + detalle de solo lectura | `InspectionsFragment`, `InspectionFragment` (modo lectura) |
| Sincronización | Estado, sincronización exitosa, fallida con reintentos, bitácora | `SyncFragment`, `SyncManager`, `SyncWorker` |
| Perfil/Ajustes | Perfil, estadísticas, editar perfil, modo offline, modo oscuro, cerrar sesión | `ProfileFragment`, `EditProfileFragment` |

## 4. Entidades

| Tipo | Entidad | Local (Room) | Remoto (Cloud Firestore) |
|---|---|---|---|
| Maestro | Usuario | `users` (copia de lectura) | `users/{uid}` (contraseña en Firebase Authentication) |
| Maestro | Categoría | `categories` | `categories` |
| Maestro | Ubicación | `locations` | `locations` |
| Maestro | Plantilla + Preguntas (puntos de control) | `templates`, `questions` | `templates` (preguntas dentro del documento) |
| Transaccional | Inspección | `inspections` | `inspections` |
| Transaccional | Respuesta + Observación | `answers` (resultado + observación) | `inspections.answers[]` |
| Transaccional | Observación general | `inspections.generalNotes` | `inspections.generalNotes` |
| Transaccional | Incidencia | `incidents` | `incidents` |
| Local | Bitácora de sincronización | `sync_log` | — |

Campos de sincronización en cada registro editable: `id` (UUID del dispositivo), `version`,
`deleted`, `serverUpdatedAt`, `clientUpdatedAt`, `syncState` (SYNCED / PENDING / ERROR), `syncError`.

**Qué se guarda dónde:** en el dispositivo se guarda todo lo necesario para trabajar sin conexión
(catálogos completos, inspecciones propias o asignadas, respuestas, incidencias y la cola de cambios).
En Cloud Firestore está la fuente de verdad centralizada de todos los usuarios. El indicador de
sesión se guarda cifrado con AES‑256/GCM y una llave del Android Keystore; la sesión de Firebase
la administra su SDK.

## 5. Inconsistencias detectadas y resolución

| # | Hallazgo | Resolución aplicada |
|---|---|---|
| 1 | Las secciones 4 (Arquitectura) y 5 (Diseño UI) del Entregable están vacías | Se definió la arquitectura de este documento; se sugiere copiarla al entregable |
| 2 | La imagen de referencia menciona **Jetpack Compose**, que requiere Kotlin; la materia exige Java | UI con **Views/XML + Material 3** en Java |
| 3 | "Credenciales **asignadas**" vs. pantalla de **Registro** del mockup | Se conserva el registro (rol INSPECTOR); el rol ADMIN se asigna en la consola de Firebase (las reglas impiden que un usuario se lo asigne) |
| 4 | Objetivo 1 pide **administrar** ubicaciones, categorías y plantillas; los módulos solo "listan" | Listado para todos y mantenimiento **solo ADMIN**, con almacenamiento local, remoto y sincronización (requisito académico 2) |
| 4b | Separación de responsabilidades ADMIN / INSPECTOR, planificación y seguimiento | ADMIN asigna y supervisa (ventana de 8 días, 5 por inspector y día); INSPECTOR solo ve y ejecuta las suyas; "Vencida" es un estado calculado. Detalle: [ROLES_Y_PLANIFICACION.md](ROLES_Y_PLANIFICACION.md) |
| 5 | "Dirección" en *Crear Inspección* vs. módulo **Ubicaciones** | El campo es un selector de **Ubicación** (muestra nombre y dirección) |
| 6 | No hay mockups de Incidencias ni de Detalle/Historial | Se diseñaron con los mismos componentes; sin foto adjunta (fuera de alcance) |
| 7 | "¿Olvidaste tu contraseña?", campana y "Notificaciones" sin backend de correo/push | Con Firebase: enlace de restablecimiento enviado por Firebase Authentication. Campana y notificaciones: alertas locales |
| 8 | Tamaños en MB en la lista de sincronización | No aplican (no hay archivos); se muestra tipo, fecha, progreso y error |
| 9 | Modo oscuro del mockup con tarjetas y campos blancos | Superficies oscuras (#17171A) con texto claro; se conserva fondo negro, marrón y amarillo de marca |
| 10 | "Resumen de hoy" con totales generales | Se rotuló "Resumen de inspecciones" |
| 11 | Observaciones como dato transaccional separado | Se modelan en la respuesta de cada punto + observación general de la inspección |
| 12 | Los requisitos iniciales pedían API REST en IaaS; la nueva indicación de la materia es usar **Firebase / Firestore** | Firebase es el backend predeterminado. La API REST se conserva como implementación alternativa de los DAO remotos (`inspectflow.backend=rest`), sin afectar a la app |

## 6. Arquitectura

```mermaid
flowchart LR
  subgraph Android["App Android (Java)"]
    UI["UI: Activities/Fragments + XML<br/>Material 3 DayNight"] --> VM["ViewModel + LiveData"]
    VM --> REPO["Repositorios"]
    REPO --> LDAO["DAO locales (Room)"]
    LDAO --> ROOM[("SQLite")]
    SYNC["SyncManager + WorkManager"] --> LDAO
    SYNC --> RDAO["DAO remotos (interfaces)"]
    REPO --> RDAO
    RDAO --> FSDAO["Implementación Firebase<br/>(*FirestoreDao, AuthFirebaseDao)"]
    RDAO -. alternativa .-> REST["Implementación REST<br/>(*RestDao, Retrofit)"]
  end
  FSDAO -- "HTTPS (SDK de Firebase)" --> FB
  subgraph FB["Firebase (MBaaS, Google Cloud)"]
    AUTH["Authentication<br/>correo/contraseña"]
    FS[("Cloud Firestore<br/>colecciones + reglas")]
  end
  REST -. "HTTPS / JSON" .-> API["API REST Spring Boot + PostgreSQL<br/>(opcional, VM IaaS)"]
```

### Backend: Firebase (MBaaS)
Según las indicaciones de la materia (guías *2.4 Backend* y *Consumo de MBaaS*), el backend es
**Firebase**: **Authentication** administra las cuentas y contraseñas, y **Cloud Firestore** guarda
los datos maestros y transaccionales en colecciones (`users`, `categories`, `locations`,
`templates`, `inspections`, `incidents`). Las **reglas de seguridad** aplican los permisos en el
servidor y las **transacciones** aplican las reglas de negocio y la política de conflictos.
Detalles y configuración: [FIREBASE.md](FIREBASE.md).

La API REST (Spring Boot + PostgreSQL, carpetas `backend/` y `deploy/`) se conserva como
**implementación alternativa** de los mismos DAO; no es necesaria para ejecutar la app.

### Patrón DAO (requisito 3)
- **DAO de acceso a datos local**: interfaces `@Dao` de Room (`data/local/dao`).
- **DAO de servicios web**: interfaces `RemoteReadDao<T>`, `RemoteSyncDao<T>`, `AuthRemoteDao`
  (`data/remote/dao`) con dos implementaciones:
  - **Firebase** (predeterminada): `data/remote/dao/firestore/*FirestoreDao` y `AuthFirebaseDao`
    sobre el SDK de Cloud Firestore y Firebase Authentication.
  - **REST** (alternativa): `data/remote/dao/rest/*RestDao` sobre Retrofit.
- `RemoteBackend` (fábrica) crea una u otra según `inspectflow.backend`. Los **repositorios** y el
  **SyncManager** dependen solo de las interfaces, por lo que la migración a Firebase no modificó la
  UI, Room ni el motor de sincronización.

### Paquetes Android
```
sv.edu.ues.inspectflow
├── core/                    utilidades (hilos, formatos, validaciones, red)
├── domain/                  constantes de negocio y cálculo de métricas
├── di/                      ServiceLocator (inyección manual)
├── data/local/              Room: entidades, DAO, modelos de consulta
├── data/remote/             RemoteBackend, DTO, interfaces DAO remotas
│   ├── dao/firestore/       implementación Firebase (Firestore + Authentication)
│   └── dao/rest/            implementación REST alternativa (Retrofit)
├── data/session/            sesión y token cifrado
├── data/repository/         repositorios (fuente única para la UI)
├── data/sync/               motor de sincronización y WorkManager
└── ui/                      pantallas por módulo
```

### Tecnologías
| Capa | Elección | Motivo |
|---|---|---|
| App | Java 17, minSdk 26, targetSdk 35, AGP 9.2.1, Gradle 9.4.1 | Requisito de lenguaje; minSdk 26 cubre >95 % de dispositivos |
| UI | Material Components 1.12 (Material 3), ViewBinding, Navigation | Modo claro/oscuro nativo, componentes del mockup |
| Local | Room 2.6.1 | Requerido por el Entregable |
| Backend | Firebase BoM 34.2.0: `firebase-auth`, `firebase-firestore` | Indicado por la materia (MBaaS); sin servidores que administrar |
| Segundo plano | WorkManager 2.9 | Ejecuta la sincronización al recuperar la red |
| Alternativa REST | Retrofit 2.11 + OkHttp 4.12; Spring Boot 3.3 + PostgreSQL 16 en VM IaaS | Conservada como segunda implementación del patrón DAO |

### Seguridad (criterio de evaluación 10 %)
Contraseñas administradas por **Firebase Authentication** (nunca se guardan en la app ni en
Firestore) · **reglas de seguridad** de Firestore por usuario, rol y propiedad del registro · el rol
ADMIN solo se asigna desde la consola · validación en cliente y en transacciones · comunicación
HTTPS (SDK de Firebase; Network Security Config sin tráfico en claro en release) · token de sesión
cifrado con Android Keystore · respaldo en la nube deshabilitado para datos locales · R8/ProGuard
en release · `google-services.json` fuera del control de versiones.
