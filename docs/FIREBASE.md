# Backend en Firebase (Authentication + Cloud Firestore)

InspectFlow usa **Firebase** como backend (MBaaS), siguiendo las guías *2.4 Backend* y *Consumo de
MBaaS* de la materia:

| Servicio de Firebase | Uso en InspectFlow |
|---|---|
| **Authentication** (correo/contraseña) | Registro, inicio de sesión, cambio de contraseña y de correo |
| **Cloud Firestore** | Base de datos remota: datos maestros y transaccionales sincronizados con Room |
| **Reglas de seguridad** | Permisos por usuario y rol, inmutabilidad de inspecciones completadas |

La app sigue siendo **offline‑first**: Room (SQLite) es la base local y el `SyncManager` envía y
recibe los cambios de Firestore mediante los **DAO remotos** (`data/remote/dao/firestore`).

---

## 1. Crear el proyecto de Firebase (una sola vez)

> Todo este documento hasta la sección 4 se hace en la **consola de Firebase (navegador)**, no en
> Android Studio. **Solo un integrante crea el proyecto**; el otro se agrega como miembro en
> *Configuración del proyecto → Usuarios y permisos → Agregar miembro* (rol Editor o Propietario)
> y usa el mismo `google-services.json`.

1. Entre a <https://console.firebase.google.com> con su cuenta de Google → **Crear un proyecto**
   (o *Agregar proyecto*). Nombre sugerido: `InspectFlow`. **Desactive Google Analytics**: la app
   no lo usa y puede activarse después en *Configuración del proyecto → Integraciones*.
2. En la página del proyecto, pulse el ícono de **Android** para registrar la app:
   - **Nombre del paquete de Android:** `sv.edu.ues.inspectflow` (debe ser exacto).
   - Apodo: `InspectFlow`. El certificado SHA‑1 no es necesario para correo/contraseña.
3. **Descargue `google-services.json`** y cópielo en la carpeta del módulo de la app:
   ```
   InspectFlow/android/app/google-services.json
   ```
   Omita los pasos de "Agregar el SDK de Firebase": el proyecto ya incluye el plugin
   `com.google.gms.google-services`, el BoM de Firebase, `firebase-firestore` y `firebase-auth`.

   > **Alternativa (asistente de Android Studio, como en la guía):** *Tools → Firebase → Cloud
   > Firestore → Get started → **Connect your app to Firebase***. Esto crea el mismo archivo.
   > El paso 2 del asistente (*Add Cloud Firestore SDK*) no es necesario; si el asistente propone
   > modificar los archivos `build.gradle.kts`, puede cancelar esos cambios.

   `google-services.json` identifica al proyecto (no contiene contraseñas), pero está excluido
   de Git (`.gitignore`) para que cada equipo use su propio proyecto.

## 2. Habilitar Authentication

Consola → **Compilación → Authentication → Comenzar → Método de acceso → Correo electrónico/
contraseña → Habilitar → Guardar**. (No es necesario el "vínculo del correo electrónico").

## 3. Crear la base de datos Cloud Firestore

1. Consola → **Compilación → Firestore Database → Crear base de datos**. Si pide la edición, elija
   **Standard**; deje el ID de base `(default)`.
2. Ubicación: la más cercana disponible (p. ej. `nam5 (United States)`). No se puede cambiar después.
3. Modo: puede iniciar en **modo de prueba** como indica la guía, pero **publique enseguida las
   reglas del proyecto** (el modo de prueba deja la base abierta a cualquiera y expira en 30 días).

### 3.1 Publicar las reglas de seguridad
Firestore → pestaña **Reglas** → reemplace todo el contenido por el archivo
[`firebase/firestore.rules`](../firebase/firestore.rules) → **Publicar**.

> **Importante:** cada vez que cambie `firestore.rules` en el proyecto (por ejemplo, con las reglas
> de roles y planificación), vuelva a copiarlo y publicarlo; la consola no se actualiza sola.

### 3.2 Crear los índices compuestos
Firestore → pestaña **Índices → Compuesto → Crear índice** → tipo **"Crea un índice estructurado"**
(no el vectorial) → **Siguiente** → ID de colección, los dos campos con su modo y alcance
**Colección** → **Crear**. Uno por fila (respete mayúsculas y minúsculas):

| Colección | Campo 1 | Campo 2 | Alcance |
|---|---|---|---|
| `inspections` | `participants` — **Arrays** (array‑contains) | `updatedAt` — Ascendente | Colección |
| `incidents` | `participants` — **Arrays** (array‑contains) | `updatedAt` — Ascendente | Colección |
| `incidents` | `inspectionId` — Ascendente | `participants` — **Arrays** (array‑contains) | Colección |

Tardan unos minutos en quedar *Habilitados*. Si falta alguno, la pantalla de Sincronización muestra
"Firestore requiere configuración adicional (índice compuesto)…" y Logcat incluye un **enlace
directo** para crearlo.

> Con **Firebase CLI** (opcional) las reglas y los índices se publican juntos desde la carpeta
> `firebase/`: `firebase login` → `firebase use --add` → `firebase deploy --only firestore`.

## 4. Primer administrador y catálogo inicial

1. Ejecute la app y cree su cuenta con **Regístrate** (todo usuario nuevo es `INSPECTOR`).
2. Consola → Firestore → colección **`users`** → abra el documento cuyo id es su *uid* (el mismo
   que aparece en Authentication) → edite el campo `role` y escriba **`ADMIN`** → Actualizar.
3. En la app: **Perfil → Cerrar sesión** y vuelva a iniciar sesión.
4. Al iniciar sesión un ADMIN, la app carga automáticamente el **catálogo inicial** (5 categorías,
   6 ubicaciones, 6 plantillas con 50 puntos de control —entre ellas *Inspección Eléctrica*,
   *Inspección de Equipos* e *Inspección de Aseo*—, desde `assets/catalogo_inicial.json`) y
   crea `meta/catalog` para no repetirlo. Luego se sincroniza con Room.

Los demás usuarios se registran desde la app como inspectores y reciben el catálogo al sincronizar.

## 5. Modelo de datos en Firestore

Todos los ids de documento son UUID generados en el dispositivo (los de `users` son el *uid* de
Authentication). Las fechas se guardan como *timestamp* de Firestore.

| Colección | Campos principales |
|---|---|
| `users/{uid}` | `fullName`, `email`, `role` (`ADMIN`/`INSPECTOR`), `active`, `createdAt`, `updatedAt` |
| `categories/{id}` | `name`, `description`, `color` + campos de sincronización |
| `locations/{id}` | `name`, `address`, `description` + sincronización |
| `templates/{id}` | `name`, `description`, `categoryId`, `estimatedMinutes`, `questions[]` (`id`, `text`, `position`, `required`, `deleted`) + sincronización |
| `inspections/{id}` | `name`, `templateId`, `locationId`, `assignedToId`, `createdById`, `participants[]`, `scheduledAt`, `scheduledDay` (yyyy-MM-dd), `status`, `progress`, `compliance`, `generalNotes`, `startedAt`, `completedAt`, `answers[]` (`id`, `questionId`, `result`, `observation`, `answeredAt`) + sincronización |
| `incidents/{id}` | `inspectionId`, `questionId`, `description`, `priority`, `status`, `createdById`, `participants[]` + sincronización |
| `schedules/{inspectorId}_{yyyy-MM-dd}` | `inspectorId`, `day`, `inspections[]` (máximo 5): cupo diario del inspector |
| `meta/catalog` | `version`, `seededBy`, `seededAt` (control del catálogo inicial) |

**Campos de sincronización** (en cada documento sincronizable): `version` (entero, +1 en cada
escritura), `deleted` (eliminación lógica), `createdAt`, `updatedAt` (hora del **servidor**,
cursor de la descarga incremental) y `clientUpdatedAt` (hora del cambio en el dispositivo, para
resolver conflictos).

`participants` = `[assignedToId]`: permite que un inspector consulte solo sus inspecciones
(`array-contains`) y que las reglas lo verifiquen sin lecturas adicionales. El estado "Vencida" no
se guarda: se calcula (ver [ROLES_Y_PLANIFICACION.md](ROLES_Y_PLANIFICACION.md)).

## 6. Qué garantizan las reglas de seguridad

- Solo usuarios autenticados leen o escriben.
- Un usuario crea **su propio** perfil y solo como `INSPECTOR`; no puede cambiar su rol ni su estado.
- Catálogos: lectura para todos; escritura solo `ADMIN`.
- Inspecciones: solo un `ADMIN` las crea y solo las asigna a un `INSPECTOR` activo; la fecha debe
  estar dentro de la ventana de 8 días según la **hora del servidor** y el cupo diario del
  inspector (`schedules`) no puede superar 5. Asignado, fecha, plantilla, ubicación y nombre no
  cambian. Solo el inspector asignado las lee y ejecuta (el ADMIN las ve todas y solo puede
  eliminarlas). Una inspección `COMPLETADA` ya no se modifica.
- Incidencias: solo el inspector asignado o un `ADMIN`.
- Toda escritura debe incrementar `version` en 1 y usar `updatedAt = request.time`; nunca se borran
  documentos físicamente.

Además de las reglas, cada escritura se hace en una **transacción** que valida las reglas de negocio
(ver [SINCRONIZACION.md](SINCRONIZACION.md)).

## 7. Cambiar de implementación (patrón DAO)

El backend se elige al compilar, en `local.properties`:

```properties
inspectflow.backend=firebase   # predeterminado
# inspectflow.backend=rest     # API REST propia (carpeta backend/, opcional)
```

Los repositorios y el `SyncManager` solo conocen las interfaces DAO; `RemoteBackend` crea las
implementaciones de Firestore (`*FirestoreDao`, `AuthFirebaseDao`) o las REST (`*RestDao`).

## 8. Problemas frecuentes

| Síntoma | Causa y solución |
|---|---|
| La compilación se detiene con "Falta android/app/google-services.json" | Copie el archivo (paso 1.3) y sincronice Gradle (*File → Sync Project with Gradle Files*) |
| `No matching client found for package name 'sv.edu.ues.inspectflow'` | Registró la app con otro paquete: agregue una app Android con el paquete exacto y descargue de nuevo el JSON |
| Al registrarse: "Error de Firebase: This operation is not allowed…" | Falta habilitar **Correo electrónico/contraseña** en Authentication (paso 2) |
| "No tienes permisos para esta operación (reglas de seguridad de Firestore)" | Reglas no publicadas, o la acción requiere rol `ADMIN` |
| "Firestore requiere configuración adicional (índice compuesto)" | Cree los índices del paso 3.2 (o use el enlace de Logcat) y espere a que estén habilitados |
| No aparecen plantillas ni ubicaciones | Aún no inicia sesión ningún `ADMIN` (paso 4) |
| "No se pudo conectar con Cloud Firestore" | Sin Internet; los cambios quedan pendientes y se envían al recuperar la conexión |
| El correo nuevo no cambia | Firebase lo cambia al abrir el enlace de confirmación enviado al nuevo correo; luego inicie sesión con él |

## 9. Costos

El plan gratuito **Spark** de Firebase cubre de sobra el uso del proyecto (tiene límites diarios de
lecturas/escrituras y de almacenamiento). No requiere tarjeta de crédito. La app minimiza lecturas
con la sincronización incremental (`updatedAt >= cursor`).
