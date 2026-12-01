package sv.edu.ues.inspectflow.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Reglas de calendario de InspectFlow. Todas las comparaciones de "día" se hacen en la zona
 * horaria de la operación (El Salvador, UTC-6, sin horario de verano), no en la del teléfono,
 * para que la app, las reglas de Firestore y la API REST calculen exactamente el mismo día.
 *
 * <ul>
 *   <li><b>Ventana de planificación:</b> una inspección nueva puede programarse desde hoy hasta
 *       hoy + {@value #MAX_DAYS_AHEAD} días (ambos incluidos). Ej.: hoy 10/oct → del 10 al 18/oct.</li>
 *   <li><b>Capacidad:</b> máximo {@value #MAX_PER_INSPECTOR_PER_DAY} inspecciones por inspector y día.</li>
 *   <li><b>Vencida:</b> una inspección no completada cuyo día programado ya terminó (desde las
 *       00:00 del día siguiente). Es un estado calculado: no se guarda ni modifica el estado.</li>
 *   <li><b>Completada con retraso:</b> completada después del día programado.</li>
 * </ul>
 */
public final class BusinessCalendar {

    /** Zona horaria de la operación (misma que usan las reglas de Firestore: UTC-6). */
    public static final ZoneId ZONE = ZoneId.of("America/El_Salvador");
    public static final int MAX_DAYS_AHEAD = 8;
    public static final int MAX_PER_INSPECTOR_PER_DAY = 5;

    private BusinessCalendar() {
    }

    public static LocalDate dayOf(long millis) {
        return Instant.ofEpochMilli(millis).atZone(ZONE).toLocalDate();
    }

    /** Clave del día programado (yyyy-MM-dd), usada para los cupos por inspector. */
    public static String dayKey(long millis) {
        return dayOf(millis).toString();
    }

    public static long startOfDay(LocalDate day) {
        return day.atStartOfDay(ZONE).toInstant().toEpochMilli();
    }

    public static LocalDate today(long nowMillis) {
        return dayOf(nowMillis);
    }

    public static LocalDate lastPlannableDay(long nowMillis) {
        return today(nowMillis).plusDays(MAX_DAYS_AHEAD);
    }

    /** true si el día de {@code scheduledAt} está entre hoy y hoy + 8 días. */
    public static boolean isWithinPlanningWindow(long scheduledAt, long nowMillis) {
        LocalDate day = dayOf(scheduledAt);
        return !day.isBefore(today(nowMillis)) && !day.isAfter(lastPlannableDay(nowMillis));
    }

    /** Vencida: no completada y su día programado ya terminó. */
    public static boolean isOverdue(String status, long scheduledAt, long nowMillis) {
        if (InspectionStatus.COMPLETED.equals(status)) {
            return false;
        }
        return dayOf(scheduledAt).isBefore(today(nowMillis));
    }

    /** Completada después del día programado. */
    public static boolean isCompletedLate(String status, long scheduledAt, Long completedAt) {
        if (!InspectionStatus.COMPLETED.equals(status) || completedAt == null) {
            return false;
        }
        return dayOf(completedAt).isAfter(dayOf(scheduledAt));
    }

    /** Días de atraso respecto del día programado (0 si no hay atraso). */
    public static long daysLate(long scheduledAt, long referenceMillis) {
        long days = dayOf(referenceMillis).toEpochDay() - dayOf(scheduledAt).toEpochDay();
        return Math.max(0, days);
    }
}
