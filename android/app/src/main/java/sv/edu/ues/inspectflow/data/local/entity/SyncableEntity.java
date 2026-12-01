package sv.edu.ues.inspectflow.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.PrimaryKey;

import sv.edu.ues.inspectflow.domain.SyncState;

/**
 * Campos de control de sincronización comunes a los registros que se editan en el dispositivo.
 */
public abstract class SyncableEntity {

    /** UUID generado en el dispositivo. */
    @PrimaryKey
    @NonNull
    public String id = "";

    /** Última versión conocida del servidor (0 = nunca enviado). */
    public long version;

    /** Borrado lógico pendiente de propagar al servidor. */
    public boolean deleted;

    /** Marca de tiempo del servidor (cursor de sincronización incremental). */
    public long serverUpdatedAt;

    /** Marca de tiempo del último cambio local (resolución de conflictos). */
    public long clientUpdatedAt;

    @NonNull
    public String syncState = SyncState.SYNCED;

    @Nullable
    public String syncError;

    /** Marca el registro como modificado localmente. */
    public void markDirty() {
        clientUpdatedAt = System.currentTimeMillis();
        syncState = SyncState.PENDING;
        syncError = null;
    }
}
