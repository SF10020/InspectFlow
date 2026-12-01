package sv.edu.ues.inspectflow.domain;

/** Estados de una inspección (mismos valores que la API). */
public final class InspectionStatus {
    public static final String PENDING = "PENDIENTE";
    public static final String IN_PROGRESS = "EN_PROGRESO";
    public static final String COMPLETED = "COMPLETADA";
    /**
     * Solo para mostrar: "Vencida/Atrasada" no se almacena. Se calcula con
     * {@link BusinessCalendar#isOverdue} a partir del estado y la fecha programada.
     */
    public static final String OVERDUE = "VENCIDA";

    private InspectionStatus() {
    }
}
