package sv.edu.ues.inspectflow.api.common;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Reglas de calendario (mismas que la app y las reglas de Firestore). Los días se calculan en la
 * zona horaria de la operación (El Salvador, UTC-6) con el reloj del SERVIDOR.
 */
public final class BusinessCalendar {

    public static final ZoneId ZONE = ZoneId.of("America/El_Salvador");
    public static final int MAX_DAYS_AHEAD = 8;
    public static final int MAX_PER_INSPECTOR_PER_DAY = 5;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private BusinessCalendar() {
    }

    public static LocalDate dayOf(Instant instant) {
        return instant.atZone(ZONE).toLocalDate();
    }

    public static Instant startOfDay(LocalDate day) {
        return day.atStartOfDay(ZONE).toInstant();
    }

    /**
     * Ventana de planificación: de hoy a hoy + 8 días. Se tolera un día hacia atrás para altas
     * hechas sin conexión que se sincronizan después (igual que en las reglas de Firestore).
     */
    public static String checkPlanningWindow(Instant scheduledAt, Instant now) {
        LocalDate today = dayOf(now);
        LocalDate day = dayOf(scheduledAt);
        LocalDate last = today.plusDays(MAX_DAYS_AHEAD);
        if (day.isBefore(today.minusDays(1)) || day.isAfter(last)) {
            return "Solo se pueden programar inspecciones del " + today.format(DAY) + " al " + last.format(DAY)
                    + " (máximo " + MAX_DAYS_AHEAD + " días hacia adelante)";
        }
        return null;
    }
}
