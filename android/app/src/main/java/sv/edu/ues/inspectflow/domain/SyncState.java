package sv.edu.ues.inspectflow.domain;

/**
 * Estado de sincronización de un registro local.
 * <ul>
 *   <li>SYNCED: igual a la versión del servidor.</li>
 *   <li>PENDING: tiene cambios locales que aún no se envían.</li>
 *   <li>ERROR: el servidor rechazó el cambio (validación/permisos); requiere revisión o reintento.</li>
 * </ul>
 */
public final class SyncState {
    public static final String SYNCED = "SYNCED";
    public static final String PENDING = "PENDING";
    public static final String ERROR = "ERROR";

    private SyncState() {
    }
}
