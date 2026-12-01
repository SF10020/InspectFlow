package sv.edu.ues.inspectflow.api.common;

import sv.edu.ues.inspectflow.api.domain.SyncableEntity;

import java.time.Instant;

/**
 * Política de resolución de conflictos para PUT idempotentes.
 *
 * <ol>
 *   <li>Si el registro no existe: se crea (el UUID del cliente evita duplicados).</li>
 *   <li>Si fue eliminado en el servidor: prevalece la eliminación.</li>
 *   <li>Si la versión base del cliente coincide con la del servidor: se aplica el cambio.</li>
 *   <li>Si no coincide (otro dispositivo modificó el registro): gana el cambio más reciente
 *       según clientUpdatedAt ("last writer wins"); en empate gana el servidor.</li>
 * </ol>
 */
public final class SyncPolicy {

    public enum Decision { CREATE, APPLY, CLIENT_WINS, SERVER_WINS }

    private SyncPolicy() {
    }

    public static Decision decide(SyncableEntity current, Long baseVersion, Long clientUpdatedAt) {
        if (current == null) {
            return Decision.CREATE;
        }
        if (current.isDeleted()) {
            return Decision.SERVER_WINS;
        }
        long base = baseVersion == null ? 0 : baseVersion;
        if (current.getVersion() == base) {
            return Decision.APPLY;
        }
        Instant serverTs = current.getClientUpdatedAt() != null ? current.getClientUpdatedAt() : current.getUpdatedAt();
        long server = serverTs == null ? 0 : serverTs.toEpochMilli();
        long client = clientUpdatedAt == null ? 0 : clientUpdatedAt;
        return client > server ? Decision.CLIENT_WINS : Decision.SERVER_WINS;
    }
}
