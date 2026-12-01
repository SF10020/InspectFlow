# API REST de InspectFlow

> **Implementación alternativa (opcional).** El backend predeterminado de InspectFlow es
> **Firebase (Authentication + Cloud Firestore)**, ver [FIREBASE.md](FIREBASE.md). Este documento
> aplica solo si compila la app con `inspectflow.backend=rest`.

Base: `https://<dominio>/api` · JSON · fechas en **milisegundos epoch (UTC)** · autenticación
`Authorization: Bearer <JWT>` · documentación interactiva: `/swagger-ui.html`.

## Endpoints

| Método | Ruta | Descripción | Rol |
|---|---|---|---|
| GET | `/health` | Estado del servicio y de la base de datos | Público |
| POST | `/auth/register` | Crea cuenta INSPECTOR y devuelve token | Público |
| POST | `/auth/login` | Inicia sesión y devuelve token | Público |
| GET | `/auth/me` | Usuario autenticado | Autenticado |
| GET | `/users?since=` | Catálogo de usuarios (asignación de inspectores) | Autenticado |
| PUT | `/users/me` | Edita nombre, correo y contraseña propios | Autenticado |
| PUT | `/users/{id}` | Cambia rol, estado o restablece contraseña | ADMIN |
| GET | `/categories?since=` · `/categories/{id}` | Categorías | Autenticado |
| PUT / DELETE | `/categories/{id}` | Crea/actualiza (idempotente) · elimina (lógico) | ADMIN |
| GET | `/locations?since=` · `/locations/{id}` | Ubicaciones | Autenticado |
| PUT / DELETE | `/locations/{id}` | Crea/actualiza · elimina | ADMIN |
| GET | `/templates?since=` · `/templates/{id}` · `/templates/{id}/questions` | Plantillas con puntos de control | Autenticado |
| PUT / DELETE | `/templates/{id}` | Crea/actualiza plantilla + preguntas · elimina | ADMIN |
| GET | `/inspections?since=` · `/inspections/{id}` | Inspecciones visibles (creadas o asignadas; ADMIN: todas) | Autenticado |
| PUT | `/inspections/{id}` | Crea/actualiza inspección con respuestas | Creador / asignado / ADMIN |
| DELETE | `/inspections/{id}` | Elimina (no completadas; ADMIN cualquiera) | Creador / ADMIN |
| GET | `/incidents?since=&inspectionId=` · `/incidents/{id}` | Incidencias | Autenticado |
| PUT / DELETE | `/incidents/{id}` | Crea/actualiza · elimina | Participante / creador |

## Ejemplo: guardar una inspección

```http
PUT /api/inspections/5f0c1c1e-8a55-4a0e-9d7c-1f2b8d7e1a11
Authorization: Bearer eyJ...
Content-Type: application/json

{
  "name": "Inspección Eléctrica — Edificio Norte",
  "templateId": "b0000000-0000-0000-0000-000000000001",
  "locationId": "a0000000-0000-0000-0000-000000000001",
  "assignedToId": "8c3e...",
  "scheduledAt": 1792072800000,
  "status": "EN_PROGRESO",
  "version": 1,
  "clientUpdatedAt": 1792073000000,
  "answers": [
    { "id": "e1d...", "questionId": "d0000000-0000-0000-0001-000000000001",
      "result": "CUMPLE", "observation": null, "answeredAt": 1792072900000 }
  ]
}
```

Respuesta `200` (o `201` si se creó): la inspección canónica con `version`, `progress`,
`compliance`, `updatedAt` calculados por el servidor.

## Códigos de respuesta

| Código | Significado |
|---|---|
| 200 / 201 | Actualizado / creado |
| 400 | Formato o validación de campos (`fieldErrors`) |
| 401 | Token ausente, inválido o expirado |
| 403 | Sin permisos |
| 404 | No existe |
| 409 | Conflicto de sincronización; `current` contiene la versión vigente del servidor |
| 422 | Regla de negocio (p. ej. "Faltan 2 puntos de control obligatorios por responder") |

Formato de error:
```json
{ "timestamp": 1792073000000, "status": 422, "error": "BUSINESS_RULE",
  "message": "Faltan 2 puntos de control obligatorios por responder", "path": "/api/inspections/..." }
```

Valores válidos: `status` PENDIENTE · EN_PROGRESO · COMPLETADA — `result` CUMPLE · NO_CUMPLE · NO_APLICA —
`priority` ALTA · MEDIA · BAJA — incidencia `status` ABIERTA · RESUELTA.
