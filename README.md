# InspectFlow

Aplicación móvil Android (Java) para **ejecutar inspecciones mediante listas de verificación**, con
almacenamiento local (Room), backend en **Firebase (Authentication + Cloud Firestore)** y
sincronización offline‑first.

Proyecto de ciclo — **Desarrollo de Aplicaciones Móviles II (DAM235) · UES FMOcc · GT01**
Integrantes: Carlos Manuel Solís Flores (SF10020) · Moises Isaac Molina Corado (MC23152)

---

## Estructura

```
InspectFlow/
├── android/     Proyecto Android Studio (Java, MVVM, Room, Firebase, WorkManager, Material 3)
├── firebase/    Reglas de seguridad e índices de Cloud Firestore (firebase.json para Firebase CLI)
├── docs/        Análisis, arquitectura, Firebase, sincronización, pruebas y matriz de requisitos
├── backend/     (Opcional) API REST alternativa: Spring Boot, PostgreSQL, JWT
└── deploy/      (Opcional) Despliegue de la API REST en una VM IaaS con Docker + Caddy
```

| Documento | Contenido |
|---|---|
| [docs/FIREBASE.md](docs/FIREBASE.md) | **Configuración de Firebase paso a paso**, modelo de datos, reglas, índices y problemas frecuentes |
| [docs/ANALISIS_Y_ARQUITECTURA.md](docs/ANALISIS_Y_ARQUITECTURA.md) | Análisis de los documentos, módulos, pantallas, entidades, inconsistencias resueltas y arquitectura |
| [docs/SINCRONIZACION.md](docs/SINCRONIZACION.md) | Estrategia de sincronización Room ↔ Firestore, duplicados y conflictos |
| [docs/ROLES_Y_PLANIFICACION.md](docs/ROLES_Y_PLANIFICACION.md) | Roles ADMIN/INSPECTOR, ventana de 8 días, máximo 5 por día, inspecciones vencidas y seguimiento |
| [docs/GOOGLE_MAPS.md](docs/GOOGLE_MAPS.md) | Google Maps: punto de cada ubicación (ADMIN), mapa y "Cómo llegar" (INSPECTOR), API key sin costo |
| [docs/CONTRIBUCIONES.md](docs/CONTRIBUCIONES.md) | Integrantes del equipo y reparto de responsabilidades por módulo |
| [docs/GUIA_EJECUCION_Y_PRUEBAS.md](docs/GUIA_EJECUCION_Y_PRUEBAS.md) | Cómo abrir, compilar y ejecutar; guion de pruebas y del video |
| [docs/MATRIZ_REQUISITOS.md](docs/MATRIZ_REQUISITOS.md) | Requisitos académicos y funcionales ↔ componentes que los cumplen |
| [docs/API_REST.md](docs/API_REST.md) · [docs/DESPLIEGUE_IAAS.md](docs/DESPLIEGUE_IAAS.md) | (Opcional) API REST alternativa y su despliegue |

---

## Inicio rápido

1. **Firebase** (una vez): cree el proyecto en <https://console.firebase.google.com>, registre la app
   Android con el paquete `sv.edu.ues.inspectflow`, habilite *Authentication → Correo/contraseña*,
   cree *Firestore Database*, publique [`firebase/firestore.rules`](firebase/firestore.rules) y los
   índices. Detalle: [docs/FIREBASE.md](docs/FIREBASE.md).
2. Copie **`google-services.json`** en `android/app/` (no se versiona).
3. Abra en Android Studio la carpeta raíz `InspectFlow/` **o** `android/` y espere la sincronización de Gradle.
4. **Run ▶ app** → *Regístrate*. Para el primer administrador cambie `role` a `ADMIN` en
   `users/{uid}` desde la consola y vuelva a iniciar sesión: se carga el catálogo inicial.

La API REST ya no es necesaria. Para usarla como alternativa: `inspectflow.backend=rest` en
`local.properties` (ver sección 6 de la guía de ejecución).

---

## Estado de verificación (honesto)

El entorno donde se generó el proyecto **no tiene acceso a Google Maven, Maven Central ni Gradle**,
por lo que no fue posible compilar el APK allí ni conectarse a un proyecto de Firebase real.

| Componente | Implementado | Verificado estáticamente | Pruebas ejecutadas | Pendiente (en su equipo) |
|---|---|---|---|---|
| DAO de Firestore / Firebase Auth (14 clases + `RemoteBackend`) | ✅ | ✅ `javac` contra *stubs* con las firmas del SDK de Firebase | ✅ **12 pruebas JUnit** nuevas (conflictos y mapeo) | **Compilar en Android Studio** y probar con su proyecto Firebase |
| Reglas e índices de Firestore | ✅ | ✅ JSON válido | — | Publicarlas en la consola (el editor valida la sintaxis) |
| Cálculo de progreso/cumplimiento y validaciones | ✅ | ✅ | ✅ **8 pruebas JUnit** | — |
| Recursos Android (XML, colores claro/oscuro, íconos, layouts) | ✅ | ✅ 868 referencias verificadas | — | Revisión visual |
| Resto del código Java Android | ✅ | ✅ Sintaxis + símbolos propios (R, ViewBinding, clases del proyecto) | — | **Compilar en Android Studio** |
| Room DAO (prueba instrumentada) | ✅ | ✅ | — | `connectedDebugAndroidTest` |
| API REST alternativa (opcional) | ✅ | ✅ | SQL de Flyway ejecutado en PostgreSQL 16 | Solo si se usa `inspectflow.backend=rest` |

> Si al compilar o al sincronizar aparece algún error, compártalo y se corrige de inmediato.
