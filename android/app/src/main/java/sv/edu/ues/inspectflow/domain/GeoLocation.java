package sv.edu.ues.inspectflow.domain;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.Locale;

/**
 * Reglas y utilidades del punto en el mapa de una ubicación (Google Maps).
 *
 * <p>Las rutas se abren con la app de Google Maps mediante un enlace universal
 * ({@code https://www.google.com/maps/...}): no usa ninguna API de pago.</p>
 */
public final class GeoLocation {

    /** Centro predeterminado del mapa cuando la ubicación aún no tiene punto (San Salvador). */
    public static final double DEFAULT_LATITUDE = 13.6929;
    public static final double DEFAULT_LONGITUDE = -89.2182;

    private GeoLocation() {
    }

    /** true si ambas coordenadas existen. */
    public static boolean hasPoint(Double latitude, Double longitude) {
        return latitude != null && longitude != null;
    }

    /** Ambas nulas (sin punto) o ambas dentro de rango. */
    public static boolean isValid(Double latitude, Double longitude) {
        if (latitude == null && longitude == null) {
            return true;
        }
        return hasPoint(latitude, longitude)
                && !latitude.isNaN() && !longitude.isNaN()
                && latitude >= -90 && latitude <= 90
                && longitude >= -180 && longitude <= 180;
    }

    /** "13.69290, -89.21820" (siempre con punto decimal). */
    public static String format(double latitude, double longitude) {
        return String.format(Locale.US, "%.5f, %.5f", latitude, longitude);
    }

    /**
     * Enlace para "Cómo llegar": ruta al punto si existe; si no, búsqueda por dirección;
     * null si no hay ninguno de los dos.
     */
    public static String directionsUrl(Double latitude, Double longitude, String address) {
        if (hasPoint(latitude, longitude) && isValid(latitude, longitude)) {
            return "https://www.google.com/maps/dir/?api=1&destination="
                    + String.format(Locale.US, "%.6f,%.6f", latitude, longitude);
        }
        if (address != null && !address.trim().isEmpty()) {
            try {
                return "https://www.google.com/maps/search/?api=1&query="
                        + URLEncoder.encode(address.trim(), "UTF-8");
            } catch (UnsupportedEncodingException e) {
                return null;
            }
        }
        return null;
    }
}
