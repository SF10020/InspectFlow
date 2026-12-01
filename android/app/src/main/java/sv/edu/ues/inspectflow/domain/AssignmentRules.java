package sv.edu.ues.inspectflow.domain;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Reglas de asignación y planificación de inspecciones. Es lógica pura (sin Android ni Firebase)
 * para poder usarla igual en el repositorio local, en el DAO de Firestore y en pruebas unitarias.
 * Las mismas reglas se aplican en el servidor (reglas de seguridad de Firestore y API REST).
 */
public final class AssignmentRules {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private AssignmentRules() {
    }

    /** Solo un ADMIN crea y asigna inspecciones. */
    public static String checkCreator(String creatorRole) {
        return Roles.ADMIN.equals(creatorRole) ? null : "Solo un administrador puede crear y asignar inspecciones";
    }

    /** Solo un usuario activo con rol INSPECTOR puede recibir inspecciones. */
    public static String checkAssignee(String assigneeRole, boolean assigneeActive) {
        if (assigneeRole == null) {
            return "El inspector seleccionado no existe";
        }
        if (!Roles.INSPECTOR.equals(assigneeRole)) {
            return "Solo se pueden asignar inspecciones a usuarios con rol Inspector";
        }
        if (!assigneeActive) {
            return "El inspector seleccionado está inactivo";
        }
        return null;
    }

    /** La fecha programada debe estar entre hoy y hoy + 8 días (zona horaria de la operación). */
    public static String checkPlanningWindow(long scheduledAt, long nowMillis) {
        if (BusinessCalendar.isWithinPlanningWindow(scheduledAt, nowMillis)) {
            return null;
        }
        LocalDate first = BusinessCalendar.today(nowMillis);
        LocalDate last = BusinessCalendar.lastPlannableDay(nowMillis);
        return "Solo se pueden programar inspecciones del " + first.format(DAY) + " al " + last.format(DAY)
                + " (máximo " + BusinessCalendar.MAX_DAYS_AHEAD + " días hacia adelante)";
    }

    /**
     * @param alreadyScheduled inspecciones que el inspector ya tiene ese día (sin contar la nueva)
     */
    public static String checkDailyCapacity(int alreadyScheduled, String inspectorName, long scheduledAt) {
        if (alreadyScheduled < BusinessCalendar.MAX_PER_INSPECTOR_PER_DAY) {
            return null;
        }
        String who = inspectorName == null || inspectorName.trim().isEmpty() ? "El inspector" : inspectorName.trim();
        return who + " ya tiene " + BusinessCalendar.MAX_PER_INSPECTOR_PER_DAY
                + " inspecciones programadas para el " + BusinessCalendar.dayOf(scheduledAt).format(DAY)
                + " (capacidad máxima). Elige otro inspector u otra fecha.";
    }

    /** Valida todas las reglas de una nueva asignación; devuelve el primer error o null. */
    public static String validateNewAssignment(String creatorRole, String assigneeRole, boolean assigneeActive,
                                               String inspectorName, long scheduledAt, long nowMillis,
                                               int alreadyScheduled) {
        String error = checkCreator(creatorRole);
        if (error == null) {
            error = checkAssignee(assigneeRole, assigneeActive);
        }
        if (error == null) {
            error = checkPlanningWindow(scheduledAt, nowMillis);
        }
        if (error == null) {
            error = checkDailyCapacity(alreadyScheduled, inspectorName, scheduledAt);
        }
        return error;
    }
}
