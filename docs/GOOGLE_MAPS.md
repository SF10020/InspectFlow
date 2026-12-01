# Google Maps en InspectFlow

## Qué hace

| Rol | Pantalla | Funcionalidad |
|---|---|---|
| ADMIN | Perfil → Ubicaciones → nueva/editar | Formulario con nombre, **dirección**, **punto de referencia**, descripción y un **mapa de Google**: tocar el mapa coloca el marcador (se puede arrastrar); "Quitar punto" lo elimina |
| INSPECTOR (y ADMIN) | Detalle de la inspección | Dirección, punto de referencia, **mapa pequeño** (modo lite) con el marcador y botón **"Cómo llegar"**, que abre la app de Google Maps con la ruta |
| INSPECTOR | Perfil → Ubicaciones → tocar una | Dirección, referencia y "Cómo llegar" |

El punto se guarda en la **ubicación** (catálogo), no en cada inspección: todas las inspecciones de
ese lugar lo muestran automáticamente.

## Datos

| Campo | Room (`locations`) | Firestore (`locations/{id}`) |
|---|---|---|
| Punto de referencia | `reference` TEXT | `reference` string |
| Latitud / longitud | `latitude`, `longitude` REAL (null = sin punto) | `latitude`, `longitude` number (ambas o ninguna) |

- La base local pasa a la **versión 2** con una migración que solo agrega columnas
  (`AppDatabase.MIGRATION_1_2`): los datos y los cambios pendientes se conservan.
- Se sincronizan como el resto de la ubicación (pendiente → Firestore, conflictos por versión).
- `firestore.rules` valida que las coordenadas vengan juntas y dentro de rango
  (latitud −90…90, longitud −180…180). Hay que **publicar las reglas** de nuevo.
- La API REST alternativa no guarda estos campos (solo Firebase).

## Costo: qué se usa y qué no

| Se usa | Costo |
|---|---|
| Maps SDK for Android (mapa del formulario y vista previa en modo lite) | Según Google, el uso móvil del SDK es ilimitado; requiere cuenta de facturación activa |
| "Cómo llegar" (enlace `https://www.google.com/maps/dir/?api=1&destination=lat,lng`) | Ninguno: lo resuelve la app de Google Maps, no es una llamada a una API |

**No se usan** (son las que se cobran): Places API (buscador de direcciones), Geocoding API y
Directions API. Sin conexión: los datos de la ubicación siguen visibles; el mapa necesita Internet.

## Configuración (una vez por proyecto)

1. **Google Cloud Console** → seleccionar el proyecto de Firebase (`inspectflow-…`).
2. *APIs y servicios → Biblioteca* → **Maps SDK for Android** → *Habilitar*.
   (Google pide tener una cuenta de facturación vinculada; ver la nota de la guía 2.9).
3. *APIs y servicios → Credenciales → Crear credenciales → Clave de API*.
4. **Restringir la clave** (evita que otros la usen):
   - *Restricciones de aplicaciones*: **Apps para Android** → agregar el paquete
     `sv.edu.ues.inspectflow` y la huella **SHA-1**. Para obtenerla: en Android Studio, pestaña
     *Gradle* → `app` → *Tasks* → *android* → **signingReport** (o `gradlew signingReport`).
     Cada integrante agrega la SHA-1 de **su** computadora (la clave de depuración es distinta).
   - *Restricciones de API*: **Restringir clave** → marcar solo **Maps SDK for Android**.
5. **Alerta de presupuesto** (protección extra): *Facturación → Presupuestos y alertas → Crear
   presupuesto* con un monto pequeño (p. ej. US$1) y alertas al 50 % / 100 %.
6. En `local.properties` (raíz del proyecto; **no se versiona**) agregar:
   ```
   MAPS_API_KEY=pega_aqui_tu_clave
   ```
7. *File → Sync Project with Gradle Files* y ejecutar la app.

Sin `MAPS_API_KEY` la app compila y funciona: los mapas se ocultan y el formulario lo indica;
"Cómo llegar" sigue disponible.

## Archivos

- `domain/GeoLocation.java` (+ prueba `GeoLocationTest`): validación de coordenadas y enlace "Cómo llegar".
- `ui/catalogs/LocationFormFragment.java`, `LocationFormViewModel.java`, `layout/fragment_location_form.xml`.
- `ui/common/MapsUtils.java`, `ui/common/MapTouchWrapper.java` (mapa dentro de un ScrollView).
- `ui/inspection/InspectionFragment.java` + `layout/fragment_inspection.xml` (mapa lite y "Cómo llegar").
- Datos: `LocationEntity`, `LocationDto`, `EntityMapper`, `LocationFirestoreDao`, `CatalogRepository`,
  `InspectionDao`/`InspectionRow`, `AppDatabase` (v2).
- `app/build.gradle.kts` (dependencia `play-services-maps` y la key desde `local.properties`),
  `AndroidManifest.xml` (meta-data de la key), `firebase/firestore.rules`.
