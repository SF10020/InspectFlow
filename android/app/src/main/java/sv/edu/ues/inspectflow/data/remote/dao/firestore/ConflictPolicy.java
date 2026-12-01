package sv.edu.ues.inspectflow.data.remote.dao.firestore;

/**
 * Política de resolución de conflictos aplicada dentro de cada transacción de Firestore
 * (misma política que usaba la API REST, ver docs/SINCRONIZACION.md).
 *
 * <ol>
 *   <li>Si el documento no existe: se crea (el UUID generado en el dispositivo evita duplicados).</li>
 *   <li>Si fue eliminado en el servidor: prevalece la eliminación.</li>
 *   <li>Si la versión base del cliente coincide con la del servidor: se aplica el cambio.</li>
 *   <li>Si no coincide (otro dispositivo lo modificó): gana el cambio más reciente según
 *       clientUpdatedAt ("last writer wins"); en empate gana el servidor.</li>
 * </ol>
 */
public final class ConflictPolicy {

    public enum Decision { CREATE, APPLY, CLIENT_WINS, SERVER_WINS }

    private ConflictPolicy() {
    }

    /**
     * @param exists                 el documento existe en Firestore
     * @param serverDeleted          el documento está marcado como eliminado
     * @param serverVersion          versión actual en Firestore
     * @param serverClientUpdatedAt  clientUpdatedAt guardado en Firestore (o updatedAt si falta)
     * @param baseVersion            versión sobre la que el dispositivo hizo el cambio
     * @param clientUpdatedAt        momento del cambio en el dispositivo
     */
    public static Decision decide(boolean exists, boolean serverDeleted, long serverVersion,
                                  Long serverClientUpdatedAt, Long baseVersion, Long clientUpdatedAt) {
        if (!exists) {
            return Decision.CREATE;
        }
        if (serverDeleted) {
            return Decision.SERVER_WINS;
        }
        long base = baseVersion == null ? 0 : baseVersion;
        if (serverVersion == base) {
            return Decision.APPLY;
        }
        long server = serverClientUpdatedAt == null ? 0 : serverClientUpdatedAt;
        long client = clientUpdatedAt == null ? 0 : clientUpdatedAt;
        return client > server ? Decision.CLIENT_WINS : Decision.SERVER_WINS;
    }
}
