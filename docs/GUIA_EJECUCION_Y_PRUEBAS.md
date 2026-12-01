# Guía de ejecución y pruebas

## Requisitos en su PC
- **Android Studio** Ladybug (2024.2) o superior (incluye JDK 21). SDK Platform 35 (Android Studio lo descarga).
- Una cuenta de Google para la **consola de Firebase** (plan gratuito Spark).
- Emulador con imagen **Google APIs** o **Google Play**, o un teléfono Android 8.0+ con *Depuración USB*.
- Ya **no** se necesita Docker ni PostgreSQL (solo para la API REST alternativa, sección 6).

## 1. Configurar Firebase (una sola vez)

Siga [FIREBASE.md](FIREBASE.md). Resumen:

1. Crear el proyecto en la consola y registrar la app Android con el paquete `sv.edu.ues.inspectflow`.
2. Copiar `google-services.json` en `InspectFlow/android/app/`.
3. Authentication → habilitar **Correo electrónico/contraseña**.
4. Firestore Database → crear la base → publicar `firebase/firestore.rules` → crear los 3 índices compuestos.

## 2. App Android

1. Android Studio → **Open** → carpeta raíz `InspectFlow/` (o `android/`). Acepte la sincronización
   de Gradle (descarga Gradle 9.4.1, el plugin de Google Services y el SDK de Firebase la primera vez).
2. Si Android Studio sugiere actualizar el *Android Gradle Plugin*, puede posponerlo.
3. **Run ▶ app**.
4. **Regístrate** con su correo → en la consola, `users/{su uid}` → `role` = `ADMIN` → en la app,
   **Cerrar sesión** e iniciar sesión otra vez: se carga el catálogo inicial.

Pruebas:
```bash
cd android
gradlew test                        # pruebas unitarias JVM (métricas, validaciones, conflictos, mapeo, roles y planificación)
gradlew connectedDebugAndroidTest   # pruebas de Room en emulador/dispositivo
```

## 3. Guion de pruebas funcionales (y del video de 5 min)

Tenga abierta la consola de Firebase (Firestore → Datos) para mostrar los documentos.

| # | Caso | Pasos | Resultado esperado |
|---|---|---|---|
| 1 | Registro | Regístrate → datos válidos | "Tu cuenta ha sido registrada con éxito" → Dashboard. En la consola: usuario en Authentication y documento en `users` |
| 2 | Login inválido | Contraseña incorrecta | Banner rojo "Correo o contraseña incorrectos", campos marcados, botón "Volver a Intentar" |
| 3 | Recuperar contraseña | Escribir el correo → "¿Olvidaste tu contraseña?" → Enviar enlace | Llega el correo de Firebase para restablecerla |
| 4 | Validaciones | Crear inspección sin datos → Guardar | Banner "Completa los campos obligatorios" + error por campo |
| 5 | Crear inspección | + → elegir plantilla → completar formulario | Abre la ejecución; aparece en Pendientes; en segundos aparece en `inspections` |
| 6 | Ejecutar | Marcar casillas y abrir un punto → No cumple + observación | Progreso y cumplimiento se actualizan; estado EN PROGRESO; `answers` en el documento |
| 7 | Incidencia | "Registrar incidencia" → descripción + prioridad | Se lista con estado ABIERTA; documento en `incidents` |
| 8 | Completar | Completar Inspección | Pantalla de éxito; pasa a Completadas (historial) en solo lectura; `status = COMPLETADA` |
| 9 | **Offline** | Activar modo avión → crear y completar otra inspección | Banner "Sin conexión"; Sincronización muestra Pendientes |
| 10 | **Sincronización automática** | Desactivar modo avión | En segundos "Todo está sincronizado"; los documentos aparecen en Firestore |
| 11 | Error y reintento | Modo avión → "Sincronizar con Servidor" | "Falló la sincronización" + elementos con ERROR → quitar modo avión → "Reintentar" |
| 12 | Cambios remotos | En la consola, cambiar el `name` de una ubicación **y** aumentar `version` en 1 → en la app, deslizar para actualizar | El cambio llega a la app (el cursor usa `updatedAt`; edite también `updatedAt` con la hora actual) |
| 13 | Conflicto | Misma inspección en 2 dispositivos: completar en uno y editar en otro | El segundo recibe la versión del servidor; la bitácora registra el conflicto |
| 14 | Catálogos (ADMIN) | Perfil → Ubicaciones → + | Se crea localmente y se sincroniza; los inspectores la ven al sincronizar |
| 15 | Seguridad | Iniciar sesión como INSPECTOR | No ve opciones de mantenimiento; las reglas rechazan escrituras de catálogos |
| 16 | Modo oscuro | Perfil → Modo Oscuro | Toda la app cambia (fondos, tarjetas, formularios, menús) |
| 17 | Perfil | Editar perfil (nombre / contraseña con la actual / correo con la actual) | Nombre y contraseña se actualizan; el correo cambia al confirmar el enlace enviado |
| 18 | Cerrar sesión | Con cambios pendientes | Advierte la cantidad de cambios sin sincronizar |

### 3.1 Roles, planificación y seguimiento
Requiere dos cuentas: un ADMIN y al menos un INSPECTOR (regístrelo desde la app). Publique antes
las reglas actualizadas de `firebase/firestore.rules`.

| # | Caso | Pasos | Resultado esperado |
|---|---|---|---|
| R1 | Solo inspectores | ADMIN → + → plantilla → selector "Inspector asignado" | Solo aparecen usuarios con rol Inspector; nunca el ADMIN |
| R2 | Quinta inspección (caso 1) | Inspector con 4 inspecciones el mismo día → crear otra | Se guarda; el formulario indicaba "tiene 4 de 5" |
| R3 | Sexta inspección (caso 2) | Mismo inspector y fecha con 5 | Error "ya tiene 5 inspecciones… Elige otro inspector u otra fecha"; no se guarda |
| R4 | Otro día (caso 3) | Mismo inspector, día siguiente | Se guarda |
| R5 | Ventana de 8 días (caso 5) | Abrir el calendario | Solo se pueden elegir de hoy a hoy + 8; el rango se muestra bajo el campo |
| R6 | Inspector sin funciones de ADMIN | Iniciar sesión como inspector | Sin botón +, sin "Eliminar", sin carga por inspector ni catálogos editables; solo ve sus inspecciones |
| R7 | Vencida (caso 6) | En Firestore, cambie `scheduledAt` de una inspección pendiente a ayer (solo para la prueba) y sincronice | Aparece en la pestaña **Vencidas** con chip rojo, en el inspector y en el ADMIN; se puede abrir y completar |
| R8 | Completada con retraso (caso 7) | Completar la inspección vencida | Pasa a Completadas; el detalle indica "Completada … N día(s) después de la fecha programada" |
| R9 | Supervisión | ADMIN abre una inspección de un inspector | Vista de solo lectura con aviso de supervisión; puede eliminarla |
| R10 | Dashboard ADMIN | Inicio como ADMIN | Totales (incluye Vencidas), carga por inspector con "Hoy n/5" y programadas por fecha; tocar un inspector filtra la lista |
| R11 | Sin conexión (caso 9) | Inspector en modo avión responde y completa; luego reconecta | Se sincroniza sin duplicados y sin cambiar de inspector |

> Para R7 basta editar el campo en la consola: las reglas no aplican a la consola. Las pruebas de
> los casos 4 y 8 "por API" están automatizadas en la API REST alternativa (`ApiIntegrationTest`)
> y, en Firebase, las impiden las reglas de seguridad (ver [ROLES_Y_PLANIFICACION.md](ROLES_Y_PLANIFICACION.md)).

## 4. Instalación en dispositivo físico
1. Teléfono: *Ajustes → Acerca del teléfono →* tocar 7 veces "Número de compilación" → *Opciones de
   desarrollador → Depuración USB*.
2. Conectar por USB, aceptar la huella del equipo y elegir el dispositivo en Android Studio → Run.
3. Firebase funciona desde cualquier red con Internet (no requiere IP ni puertos del equipo).

## 5. Problemas frecuentes
| Síntoma | Solución |
|---|---|
| "Falta android/app/google-services.json" al compilar | Copie el archivo descargado de la consola en `android/app/` y sincronice Gradle |
| "No se pudo conectar con Cloud Firestore" | El dispositivo no tiene Internet (en el emulador, revise el Wi‑Fi del emulador) |
| "No tienes permisos… (reglas de seguridad de Firestore)" | Publique `firebase/firestore.rules`; mantenimiento de catálogos requiere ADMIN |
| "Firestore requiere configuración adicional (índice compuesto)" | Cree los índices de [FIREBASE.md](FIREBASE.md#32-crear-los-índices-compuestos) |
| No hay plantillas ni ubicaciones | Inicie sesión con un usuario ADMIN (carga el catálogo inicial) |
| Más casos | [FIREBASE.md → Problemas frecuentes](FIREBASE.md#8-problemas-frecuentes) |

## 6. (Opcional) API REST alternativa
La implementación REST original se conserva. Para usarla en lugar de Firebase:

1. En `local.properties` agregue `inspectflow.backend=rest` (y, si aplica, `inspectflow.apiUrl.debug=http://10.0.2.2:8081/`).
2. Levante el backend con Docker desde `deploy/`:
   ```bash
   cp .env.example .env    # defina DB_PASSWORD, JWT_SECRET (32+ caracteres), ADMIN_EMAIL, ADMIN_PASSWORD
   docker compose -f docker-compose.local.yml --env-file .env up -d --build
   ```
3. Documentación: [API_REST.md](API_REST.md) y [DESPLIEGUE_IAAS.md](DESPLIEGUE_IAAS.md).
