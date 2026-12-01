# Roles, planificación y seguimiento de inspecciones

Este documento describe las reglas de negocio de asignación y seguimiento, y dónde se aplica
cada una. Cada regla se valida en **tres niveles**: interfaz, lógica local (repositorio/DAO) y
servidor (transacción y reglas de seguridad de Firestore o, si se usa, la API REST). Ninguna regla
depende solo del selector de la interfaz.

## 1. Roles

| Acción | ADMIN | INSPECTOR |
|---|---|---|
| Ver inspectores registrados (solo rol INSPECTOR) | ✅ | — |
| Crear y asignar inspecciones | ✅ (solo a INSPECTOR activos) | ❌ |
| Reasignar o reprogramar | ❌ para nadie (asignado y fecha son inmutables; para corregir, se elimina y se crea otra) | ❌ |
| Ver inspecciones | Todas | Solo las asignadas a él |
| Ejecutar (responder, observaciones, completar) | ❌ (vista de supervisión) | ✅ las suyas, aunque estén vencidas |
| Registrar incidencias | — | ✅ en sus inspecciones |
| Resolver/reabrir y eliminar incidencias | ✅ (seguimiento) | ✅ las suyas (eliminar: quien la registró) |
| Eliminar inspecciones (lógico, libera el cupo) | ✅ | ❌ |
| Dashboard de seguimiento (carga por inspector, por fecha) | ✅ | ❌ (ve su propio resumen) |
| Catálogos (ubicaciones, categorías, plantillas) | ✅ | Solo lectura |

Un ADMIN **nunca** aparece como candidato para recibir una inspección y el servidor rechaza
cualquier intento de asignárselas.

## 2. Estados

| Estado | Cómo se determina | ¿Se guarda? |
|---|---|---|
| Pendiente | Asignada, sin respuestas y su día programado no ha terminado | Sí (`PENDIENTE`) |
| En progreso | El inspector registró la primera respuesta (se guarda `startedAt`) | Sí (`EN_PROGRESO`) |
| Completada | Finalizó con todos los puntos obligatorios (se guarda `completedAt`) | Sí (`COMPLETADA`) |
| **Vencida/Atrasada** | **No completada y su día programado ya terminó** (desde las 00:00 del día siguiente) | **No: se calcula** |

**Decisión:** "Vencida" es una **propiedad calculada** (`BusinessCalendar.isOverdue`) y no un
estado almacenado. Ventajas:

- No hace falta un proceso que cambie estados a medianoche (no hay servidor propio con Firebase).
- No hay escrituras masivas ni conflictos de sincronización por el cambio de día.
- Una inspección vencida conserva su estado real (pendiente o en progreso), su inspector y sus
  datos; nunca se oculta, se elimina ni se desasigna, y puede completarse.

Al completarse, `completedAt` (fecha real) frente a `scheduledAt` permite saber que terminó con
retraso ("Completada con N día(s) de atraso"). Datos disponibles para medir cumplimiento, sin
campos nuevos en Room: `createdAt` (asignación), `scheduledAt` (programada), `startedAt` (inicio),
`completedAt` (fin real) y `status`.

## 3. Reglas de planificación

Todas las fechas se comparan por **día** en la zona horaria de la operación (**El Salvador, UTC-6,
sin horario de verano**), no en la del teléfono: así la app, Firestore y la API calculan el mismo día.

### 3.1 Ventana de 8 días
Una inspección nueva puede programarse **desde hoy hasta hoy + 8 días, ambos incluidos**
(ej.: hoy 10/oct → del 10 al 18/oct). Solo limita la **creación**: no oculta ni elimina nada.

| Nivel | Validación |
|---|---|
| Interfaz | El calendario solo permite esos días y muestra el rango permitido |
| Repositorio local | `AssignmentRules.checkPlanningWindow` |
| DAO Firestore | Misma regla, tomando como referencia la hora en que el ADMIN la programó (para altas sin conexión) |
| Reglas de Firestore | `scheduledAt < inicio del día local de hoy + 9 días` usando `request.time` (**hora del servidor**); se tolera 1 día hacia atrás para altas hechas sin conexión |
| API REST | `BusinessCalendar.checkPlanningWindow` con el reloj del servidor |

### 3.2 Máximo 5 inspecciones por inspector y día
Cuentan todas las inspecciones no eliminadas del inspector en ese día (cualquier estado).

| Nivel | Validación |
|---|---|
| Interfaz | Al elegir inspector y fecha muestra "tiene n de 5"; con 5 muestra el error y sugiere otro inspector u otra fecha |
| Repositorio local | Cuenta en Room antes de guardar |
| DAO Firestore | Documento de cupo `schedules/{inspectorId}_{yyyy-MM-dd}` con la lista de inspecciones del día, leído y escrito **en la misma transacción** que crea la inspección |
| Reglas de Firestore | El cupo nunca puede tener más de 5 elementos y la inspección creada debe estar registrada en él (`getAfter`) |
| API REST | `SELECT … FOR UPDATE` sobre el inspector y conteo dentro de la transacción |

**Concurrencia:** si dos administradores asignan a la vez la 5.ª y 6.ª inspección, ambas
transacciones leen el mismo documento de cupo. Firestore confirma la primera y obliga a reintentar
la segunda, que ahora ve 5 elementos y es rechazada. En la API REST el bloqueo de la fila del
inspector serializa ambas transacciones. En los dos casos es imposible superar el máximo, aun con
varios dispositivos, sincronización diferida o llamadas directas.

## 4. Visibilidad

- **Room:** las consultas del INSPECTOR filtran `assignedToId = usuario` (aunque la base local
  tuviera otros datos, p. ej. tras un cambio de rol).
- **Firestore:** `participants = [assignedToId]`. Las reglas solo permiten al inspector leer
  documentos donde figura, y su consulta de sincronización filtra por ese campo. Leer por id una
  inspección ajena devuelve `PERMISSION_DENIED`.
- **API REST:** listados y lectura por id solo devuelven inspecciones asignadas (403 en otro caso).

## 5. Sincronización y fuente de verdad

- El **servidor (Firestore o la API) es la fuente de verdad** para asignación, fecha y cupos.
  Asignado, fecha, plantilla, ubicación y nombre **no cambian** después de crear la inspección: si
  un dispositivo envía otros valores, el servidor conserva los suyos. Por eso una inspección nunca
  cambia de inspector por sincronizar.
- La **ejecución** (respuestas, observaciones, estado) la decide el inspector asignado con la
  política existente (versión + "último cambio gana"; una completada es inmutable).
- Sin duplicados: el id es el UUID del dispositivo; reintentar un envío no crea otra inspección ni
  ocupa otro cupo (el cupo se registra una sola vez por id).
- Si un ADMIN crea sin conexión y al sincronizar el cupo ya está lleno (otro ADMIN asignó
  mientras tanto), el servidor rechaza esa inspección: queda con **error** en la pantalla de
  Sincronización con el mensaje de capacidad, y el ADMIN puede eliminarla y crearla para otra fecha
  u otro inspector.

## 6. Datos existentes (pruebas anteriores)

Las inspecciones creadas antes de este cambio (por inspectores, sin cupo registrado) siguen
funcionando, pero no cumplen las nuevas reglas de creación. Para pruebas limpias se recomienda,
en la consola de Firebase, eliminar las colecciones `inspections`, `incidents` y `schedules`, y en
el emulador borrar los datos de la app (o cerrar sesión).
