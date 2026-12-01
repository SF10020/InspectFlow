package sv.edu.ues.inspectflow.data.local.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Bitácora local de sincronización (visible en la pantalla de Sincronización). */
@Entity(tableName = "sync_log")
public class SyncLogEntity {

    public static final String INFO = "INFO";
    public static final String WARN = "WARN";
    public static final String ERROR = "ERROR";

    @PrimaryKey(autoGenerate = true)
    public long id;
    public long timestamp;
    public String level;
    public String message;
}
