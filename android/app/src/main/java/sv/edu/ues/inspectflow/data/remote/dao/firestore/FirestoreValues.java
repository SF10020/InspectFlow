package sv.edu.ues.inspectflow.data.remote.dao.firestore;

import com.google.firebase.Timestamp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * Nombres de colecciones/campos de Cloud Firestore y conversiones de tipos.
 *
 * <p>Las fechas se guardan como {@link Timestamp} de Firestore (legibles en la consola) y en la
 * app se manejan como milisegundos. Los números enteros llegan desde Firestore como {@code Long}.</p>
 */
public final class FirestoreValues {

    // Colecciones
    public static final String USERS = "users";
    public static final String CATEGORIES = "categories";
    public static final String LOCATIONS = "locations";
    public static final String TEMPLATES = "templates";
    public static final String INSPECTIONS = "inspections";
    public static final String INCIDENTS = "incidents";
    public static final String META = "meta";
    /** Cupos diarios: schedules/{inspectorId}_{yyyy-MM-dd} con la lista de inspecciones del día. */
    public static final String SCHEDULES = "schedules";

    // Campos comunes de sincronización
    public static final String VERSION = "version";
    public static final String DELETED = "deleted";
    public static final String CREATED_AT = "createdAt";
    /** Marca de tiempo del servidor (FieldValue.serverTimestamp): cursor de la sincronización. */
    public static final String UPDATED_AT = "updatedAt";
    public static final String CLIENT_UPDATED_AT = "clientUpdatedAt";
    /** Usuario con acceso de inspector a una inspección ([assignedToId]); lo usan las consultas y las reglas. */
    public static final String PARTICIPANTS = "participants";

    private FirestoreValues() {
    }

    public static Timestamp timestamp(Long millis) {
        return millis == null ? null : new Timestamp(new Date(millis));
    }

    /** Acepta Timestamp, Date o número (milisegundos). */
    public static Long millis(Object value) {
        if (value instanceof Timestamp) {
            return ((Timestamp) value).toDate().getTime();
        }
        if (value instanceof Date) {
            return ((Date) value).getTime();
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        return null;
    }

    public static Long longValue(Object value) {
        return value instanceof Number ? ((Number) value).longValue() : null;
    }

    public static long longOrZero(Object value) {
        Long v = longValue(value);
        return v == null ? 0L : v;
    }

    public static Integer intValue(Object value) {
        return value instanceof Number ? ((Number) value).intValue() : null;
    }

    public static Boolean bool(Object value) {
        return value instanceof Boolean ? (Boolean) value : null;
    }

    public static boolean isTrue(Object value) {
        return Boolean.TRUE.equals(value);
    }

    public static String string(Object value) {
        return value instanceof String ? (String) value : null;
    }

    public static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String t = value.trim();
        return t.isEmpty() ? null : t;
    }

    public static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    /** Lista de mapas (arreglo de objetos en Firestore); ignora elementos de otro tipo. */
    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> mapList(Object value) {
        if (!(value instanceof List)) {
            return Collections.emptyList();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object o : (List<Object>) value) {
            if (o instanceof Map) {
                result.add((Map<String, Object>) o);
            }
        }
        return result;
    }

    /** Lista de cadenas (arreglo de strings en Firestore). */
    public static List<String> stringList(Object value) {
        if (!(value instanceof List)) {
            return Collections.emptyList();
        }
        List<String> result = new ArrayList<>();
        for (Object o : (List<?>) value) {
            if (o instanceof String) {
                result.add((String) o);
            }
        }
        return result;
    }
}
