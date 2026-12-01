# Estrategia de sincronización (offline‑first)

## Principio
La app **siempre escribe primero en Room**. Cada cambio marca el registro como `PENDING` y solicita
una sincronización. Así la inspección se puede ejecutar completa sin Internet.

```mermaid
sequenceDiagram
  participant UI
  participant Repo as Repositorio
  participant Room
  participant WM as WorkManager
  participant Sync as SyncManager
  participant FS as Cloud Firestore
  UI->>Repo: guardar respuesta
  Repo->>Room: upsert + syncState=PENDING + clientUpdatedAt=ahora
  Repo->>WM: requestSync() (restricción: red disponible)
  WM-->>Sync: se ejecuta al haber conexión
  Sync->>FS: PUSH (transacción sobre coleccion/{uuid}, version base)
  FS-->>Sync: aplicado (version+1) | conflicto: copia del servidor
  Sync->>Room: guarda copia del servidor, SYNCED
  Sync->>FS: PULL (consulta updatedAt >= cursor)
  FS-->>Sync: cambios de otros usuarios/dispositivos
  Sync->>Room: aplica cambios (sin pisar PENDING)
```

El motor (`SyncManager`) no conoce Firestore: usa las interfaces DAO remotas. La implementación
predeterminada es **Cloud Firestore** (`data/remote/dao/firestore`); la API REST
(`data/remote/dao/rest`) es una implementación alternativa con el mismo contrato.

## Disparadores
| Tipo | Cuándo |
|---|---|
| Automática inmediata | Tras cada cambio local (`SyncScheduler.requestSync`, trabajo único con 3 s de espera) |
| Al recuperar conectividad | Restricción `NetworkType.CONNECTED` de WorkManager + `NetworkMonitor` |
| Periódica | Cada 15 min con red (mínimo permitido por Android) |
| Al abrir la app | `MainActivity.onResume` |
| Manual | Botón "Sincronizar con Servidor", deslizar para actualizar en Inicio, "Reintentar" por elemento |

El **modo offline** (Perfil) pausa toda sincronización; los cambios quedan en cola.

## Registros pendientes
Cada tabla editable tiene `syncState`: `SYNCED`, `PENDING` (cambio local sin enviar) o `ERROR`
(rechazado o sin conexión, con `syncError`). La pantalla de Sincronización los cuenta y lista.

## Orden del envío (dependencias)
Categorías → Ubicaciones → Plantillas (+ preguntas) → Inspecciones (+ respuestas) → Incidencias.
Así Firestore siempre recibe primero los documentos referenciados.

## Prevención de duplicados
- El **UUID se genera en el dispositivo** y es el **id del documento** en Firestore
  (`coleccion.document(uuid)`), por lo que cada envío es idempotente (equivale al PUT de REST).
- Si la respuesta se pierde y la app reintenta, se escribe el mismo documento: nunca hay duplicados.
- Las respuestas son únicas por `(inspección, pregunta)` en Room y en la transacción de Firestore.

## Detección y resolución de conflictos
Cada envío incluye `version` (última versión del servidor conocida) y `clientUpdatedAt`. La escritura
se hace en una **transacción de Firestore** (`runTransaction`) que lee el documento actual, decide con
`ConflictPolicy`, valida las reglas de negocio y escribe con `version + 1` y
`updatedAt = serverTimestamp()`. Si otro dispositivo escribe a la vez, Firestore reintenta la
transacción, de modo que la decisión siempre se toma sobre la versión más reciente.

| Situación en Firestore | Resultado |
|---|---|
| El documento no existe | Se crea (`version = 1`) |
| `version` coincide | Se aplica el cambio, `version + 1` |
| `version` distinta y el cambio del cliente es más reciente | Gana el cliente (*last‑writer‑wins*) |
| `version` distinta y el servidor es igual o más reciente | Gana el servidor (se devuelve su copia) |
| El documento fue eliminado (`deleted = true`) | Prevalece la eliminación |
| La inspección ya está **COMPLETADA** | Es inmutable: gana el servidor |

Cuando gana el servidor la app guarda su copia, marca `SYNCED` y registra el conflicto en la
bitácora. Si el usuario editó el registro **mientras** se enviaba, se conserva su cambio y solo se
actualiza la versión base para el siguiente envío.

Reglas de negocio validadas en la transacción (antes las aplicaba la API REST): la plantilla, la
ubicación y el inspector asignado existen; la plantilla de una inspección no cambia; no se completa
con puntos obligatorios sin responder; progreso y cumplimiento se recalculan; una incidencia
pertenece a una inspección existente y su punto de control a la plantilla; las categorías con
plantillas activas no se eliminan. Las **reglas de seguridad** de Firestore
(`firebase/firestore.rules`) repiten en el servidor los permisos y la regla de versiones.

## Asignación, cupos y fuente de verdad
- El servidor es la fuente de verdad de la **planificación**: asignado, fecha, plantilla y ubicación
  no cambian después de crear la inspección, así que la sincronización nunca cambia a una
  inspección de inspector.
- El cupo de **5 inspecciones por inspector y día** se registra en `schedules/{inspector}_{día}`
  dentro de la misma transacción que crea la inspección (idempotente por id: reintentar no ocupa
  otro cupo). Dos asignaciones simultáneas no pueden superar el máximo.
- **Vencida** no se guarda: se calcula al mostrar (no hay cambios de estado por la fecha que
  sincronizar). Detalle: [ROLES_Y_PLANIFICACION.md](ROLES_Y_PLANIFICACION.md).

## Descarga incremental (PULL)
Consulta `whereGreaterThanOrEqualTo("updatedAt", cursor).orderBy("updatedAt")` con
`Source.SERVER`. `updatedAt` lo asigna el servidor de Firestore, lo que evita problemas de hora del
dispositivo. Los inspectores solo consultan sus inspecciones e incidencias
(`whereArrayContains("participants", uid)`, requiere índices compuestos). Un registro local
`PENDING` o `ERROR` no se sobrescribe: primero debe enviarse. Los borrados llegan como `deleted=true`.

La caché propia de Firestore se configura **solo en memoria**: la persistencia local es Room.

## Cierre de sesión y cambio de cuenta (sin pérdida de cambios)
Los cambios sin sincronizar **nunca se borran** del dispositivo:

| Situación | Comportamiento |
|---|---|
| Cerrar sesión sin pendientes | Se borran los datos locales y se cierra la sesión (como antes) |
| Cerrar sesión con pendientes | Diálogo con **Sincronizar y salir** (envía todo y solo sale si no queda nada pendiente), **Salir y conservar** (cierra la sesión pero deja los datos en Room) o Cancelar |
| "Sincronizar y salir" no puede enviar todo | La sesión sigue abierta y se muestra el motivo; se puede reintentar o salir conservando |
| Vuelve a entrar la misma cuenta | Recupera sus datos y envía los pendientes |
| Entra **otra** cuenta y hay pendientes | Se rechaza el inicio de sesión: "Este dispositivo tiene N cambio(s) sin sincronizar de <correo>…" |
| Entra otra cuenta y no hay pendientes | Se borran los datos locales de la cuenta anterior (no se mezclan datos) |
| La sesión expira | Los datos se conservan (ver tabla siguiente) |

`SessionManager` guarda la **cuenta dueña de los datos** (`data_owner_id`, `data_owner_email`), que
se mantiene al salir conservando. El borrado local se hace con `SyncManager.runLocked` para que no
coincida con una sincronización en curso. Si el usuario modifica cualquier registro durante una
sincronización, se hace una segunda pasada de envío en la misma ronda.

## Manejo de errores
`FirestoreCaller` traduce los errores de Firebase al mismo `RemoteException` que usaba la API REST:

| Error de Firebase | Equivale a | Tratamiento |
|---|---|---|
| `UNAVAILABLE`, `DEADLINE_EXCEEDED`, sin red, 30 s sin respuesta | Sin red | Se detiene la ronda, el elemento queda `ERROR` ("No se pudo conectar…"), WorkManager reintenta con espera exponencial y la UI muestra "Falló la sincronización" + "Reintentar" |
| Regla de negocio (transacción) / `INVALID_ARGUMENT` | 400 / 422 | Solo ese registro queda `ERROR` con el mensaje; el resto continúa |
| Sin sesión de Firebase / `UNAUTHENTICATED` | 401 | La sesión se marca como expirada **sin borrar datos locales**; se pide iniciar sesión de nuevo |
| `PERMISSION_DENIED` (reglas de seguridad) | 403 | El registro queda `ERROR` ("No tienes permisos…") |
| `FAILED_PRECONDITION` (falta índice) | 5xx | Se detiene la ronda con el mensaje y el enlace para crear el índice |

## Cálculo consistente
Progreso y cumplimiento se calculan con `domain/InspectionMetrics` en la app y se **recalculan en la
transacción** de Firestore con los puntos de control vigentes de la plantilla; ese valor es el
definitivo. (La API REST alternativa usa la misma fórmula en `service/InspectionMetrics`.)
