# Matriz de cumplimiento

## Requisitos académicos obligatorios

| # | Requisito | Cómo se cumple | Componentes |
|---|---|---|---|
| 1 | Todas las características del diseño técnico funcionan | Los 9 módulos del Entregable tienen pantallas y lógica completas (ver tabla siguiente) | `ui/*`, repositorios, DAO remotos |
| 2 | Datos maestros y transaccionales en local y remoto con sincronización | Usuarios, categorías, ubicaciones, plantillas/preguntas, inspecciones/respuestas/observaciones e incidencias existen en Room y en **Cloud Firestore**; todos se sincronizan (usuarios: solo lectura en el dispositivo; su edición es en línea) | `data/local`, `data/remote/dao/firestore`, `SyncManager` |
| 3 | Patrón DAO con implementaciones de acceso a datos y de servicios web | DAO locales (Room) + interfaces DAO remotas con **implementación Firebase** (Firestore/Authentication) y una implementación REST alternativa; los repositorios dependen de las interfaces | `data/local/dao/*Dao`, `data/remote/dao/*RemoteDao`, `data/remote/dao/firestore/*`, `data/remote/dao/rest/*`, `RemoteBackend` |
| 4 | Backend / servicios web para la gestión de datos | **Firebase (MBaaS)**: Authentication + Cloud Firestore con reglas de seguridad, índices y transacciones (guías *2.4 Backend* y *Consumo de MBaaS*) | [FIREBASE.md](FIREBASE.md), `firebase/firestore.rules` |
| 5 | UI/UX profesional y consistente | Diseño del Laboratorio 2 (paleta marrón, tarjetas, chips de estado, navegación inferior), validaciones visibles, estados vacíos y de error | `res/layout`, `res/values/styles.xml` |
| 5b | Modo claro y oscuro | Tema Material 3 DayNight con paleta completa en `values-night` (fondos, texto, tarjetas, formularios, botones, chips, menús, diálogos, selectores de fecha/hora); interruptor en Perfil | `values/colors.xml`, `values-night/colors.xml`, `themes.xml` |
| 6 | Servicios en la nube | Firebase se ejecuta en la infraestructura de Google Cloud (no requiere VM). La API REST alternativa conserva su guía de despliegue en IaaS | [FIREBASE.md](FIREBASE.md); opcional: `deploy/*`, [DESPLIEGUE_IAAS.md](DESPLIEGUE_IAAS.md) |

> Los requisitos 4 y 6 se redactaron originalmente como "API REST" y "WS en IaaS". Con la nueva
> indicación de la materia el backend es Firebase; la API REST y su despliegue en IaaS quedan como
> alternativa documentada (`inspectflow.backend=rest`).

## Criterios de evaluación de la guía

| Criterio | Peso | Evidencia |
|---|---|---|
| Diseño avanzado UI/UX | 20 % | Mockups respetados, modo oscuro, estados vacíos/errores, retroalimentación (snackbars, banners) |
| Funcionalidad completa | 40 % | Tabla de módulos; guion de pruebas en [GUIA_EJECUCION_Y_PRUEBAS.md](GUIA_EJECUCION_Y_PRUEBAS.md) |
| Implementación de WS / backend | 25 % | Firebase Authentication + Cloud Firestore (colecciones, reglas, índices, transacciones, sincronización incremental) |
| Seguridad | 10 % | Contraseñas en Firebase Authentication, reglas de seguridad por usuario/rol, validación en transacciones, HTTPS, token cifrado (Keystore), sin secretos en el código |
| Dispositivo físico | 5 % | Pasos en la guía; pendiente de ejecutar por el equipo |

## Módulos funcionales del Entregable

| Módulo | Funcionalidad | Estado |
|---|---|---|
| Autenticación | Login, errores de credenciales, registro, confirmación, sesión persistente, expiración de sesión sin pérdida de datos, **recuperación de contraseña por correo (Firebase)** | Implementado |
| Dashboard | Resumen Pendientes/En progreso/Completadas/**Vencidas**/Total, próximas inspecciones, actividad reciente, alertas. **ADMIN:** carga por inspector (hoy n/5) y programadas por fecha | Implementado |
| Ubicaciones | Listado; alta/edición/eliminación para ADMIN | Implementado |
| Plantillas | Selección con categoría, n.º de preguntas y tiempo; editor de puntos de control (ADMIN) | Implementado |
| Inspecciones | **ADMIN** crea y asigna solo a INSPECTOR (ventana de 8 días, máximo 5 por inspector y día) y elimina; **INSPECTOR** ve y ejecuta solo las suyas: puntos (Cumple/No cumple/No aplica + observación), observaciones generales, completar con validación de obligatorios. Pestañas Pendientes / **Vencidas** / Completadas; filtro por inspector (ADMIN) | Implementado — ver [ROLES_Y_PLANIFICACION.md](ROLES_Y_PLANIFICACION.md) |
| Incidencias | Registro general o por punto de control, prioridad Alta/Media/Baja, abrir/resolver, eliminar | Implementado |
| Historial | Pestaña Completadas con búsqueda y detalle de solo lectura (respuestas, observaciones, incidencias, cumplimiento) | Implementado |
| Sincronización | Contadores, lista de pendientes/errores, sincronizar, reintentar (todo o por elemento), bitácora, última sincronización, avisos sin conexión | Implementado |
| Perfil/Ajustes | Datos y estadísticas, editar perfil (nombre, correo con verificación, contraseña), notificaciones (alertas locales), modo offline, modo oscuro, cerrar sesión | Implementado |

*"Implementado" significa código completo y verificado estáticamente; la compilación y la prueba en
dispositivo deben ejecutarse en Android Studio (ver README → Estado de verificación).*
