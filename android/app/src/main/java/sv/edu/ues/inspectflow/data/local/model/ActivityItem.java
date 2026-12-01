package sv.edu.ues.inspectflow.data.local.model;

/** Evento para "Actividad reciente" del Dashboard. */
public class ActivityItem {
    public final String message;
    public final long timestamp;

    public ActivityItem(String message, long timestamp) {
        this.message = message;
        this.timestamp = timestamp;
    }
}
