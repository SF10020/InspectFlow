package sv.edu.ues.inspectflow.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import java.util.List;

import sv.edu.ues.inspectflow.data.local.entity.SyncLogEntity;
import sv.edu.ues.inspectflow.data.local.model.SyncCounts;
import sv.edu.ues.inspectflow.data.local.model.SyncItem;

/** Consultas transversales del estado de sincronización. */
@Dao
public interface SyncDao {

    @Query("SELECT "
            + "(SELECT COUNT(*) FROM inspections WHERE syncState = 'PENDING') "
            + "+ (SELECT COUNT(*) FROM incidents WHERE syncState = 'PENDING') "
            + "+ (SELECT COUNT(*) FROM locations WHERE syncState = 'PENDING') "
            + "+ (SELECT COUNT(*) FROM categories WHERE syncState = 'PENDING') "
            + "+ (SELECT COUNT(*) FROM templates WHERE syncState = 'PENDING') AS pending, "
            + "(SELECT COUNT(*) FROM inspections WHERE syncState = 'SYNCED' AND deleted = 0) AS synced, "
            + "(SELECT COUNT(*) FROM inspections WHERE syncState = 'ERROR') "
            + "+ (SELECT COUNT(*) FROM incidents WHERE syncState = 'ERROR') "
            + "+ (SELECT COUNT(*) FROM locations WHERE syncState = 'ERROR') "
            + "+ (SELECT COUNT(*) FROM categories WHERE syncState = 'ERROR') "
            + "+ (SELECT COUNT(*) FROM templates WHERE syncState = 'ERROR') AS errors")
    LiveData<SyncCounts> observeCounts();

    @Query("SELECT "
            + "(SELECT COUNT(*) FROM inspections WHERE syncState != 'SYNCED') "
            + "+ (SELECT COUNT(*) FROM incidents WHERE syncState != 'SYNCED') "
            + "+ (SELECT COUNT(*) FROM locations WHERE syncState != 'SYNCED') "
            + "+ (SELECT COUNT(*) FROM categories WHERE syncState != 'SYNCED') "
            + "+ (SELECT COUNT(*) FROM templates WHERE syncState != 'SYNCED')")
    int countUnsynced();

    /** Registros modificados localmente después de {@code since} (p. ej. durante una sincronización). */
    @Query("SELECT "
            + "(SELECT COUNT(*) FROM inspections WHERE syncState != 'SYNCED' AND clientUpdatedAt > :since) "
            + "+ (SELECT COUNT(*) FROM incidents WHERE syncState != 'SYNCED' AND clientUpdatedAt > :since) "
            + "+ (SELECT COUNT(*) FROM locations WHERE syncState != 'SYNCED' AND clientUpdatedAt > :since) "
            + "+ (SELECT COUNT(*) FROM categories WHERE syncState != 'SYNCED' AND clientUpdatedAt > :since) "
            + "+ (SELECT COUNT(*) FROM templates WHERE syncState != 'SYNCED' AND clientUpdatedAt > :since)")
    int countChangedSince(long since);

    String UNSYNCED_QUERY =
            "SELECT id, 'INSPECTION' AS type, name AS title, clientUpdatedAt AS updatedAt, syncState, syncError, progress, deleted "
                    + "FROM inspections WHERE syncState != 'SYNCED' "
                    + "UNION ALL SELECT id, 'INCIDENT', description, clientUpdatedAt, syncState, syncError, 0, deleted "
                    + "FROM incidents WHERE syncState != 'SYNCED' "
                    + "UNION ALL SELECT id, 'LOCATION', name, clientUpdatedAt, syncState, syncError, 0, deleted "
                    + "FROM locations WHERE syncState != 'SYNCED' "
                    + "UNION ALL SELECT id, 'CATEGORY', name, clientUpdatedAt, syncState, syncError, 0, deleted "
                    + "FROM categories WHERE syncState != 'SYNCED' "
                    + "UNION ALL SELECT id, 'TEMPLATE', name, clientUpdatedAt, syncState, syncError, 0, deleted "
                    + "FROM templates WHERE syncState != 'SYNCED' "
                    + "ORDER BY updatedAt DESC";

    @Query(UNSYNCED_QUERY)
    LiveData<List<SyncItem>> observeUnsynced();

    // ---- Reintentos: los registros con ERROR vuelven a PENDING ----

    @Query("UPDATE inspections SET syncState = 'PENDING', syncError = NULL WHERE syncState = 'ERROR'")
    void retryInspections();

    @Query("UPDATE incidents SET syncState = 'PENDING', syncError = NULL WHERE syncState = 'ERROR'")
    void retryIncidents();

    @Query("UPDATE locations SET syncState = 'PENDING', syncError = NULL WHERE syncState = 'ERROR'")
    void retryLocations();

    @Query("UPDATE categories SET syncState = 'PENDING', syncError = NULL WHERE syncState = 'ERROR'")
    void retryCategories();

    @Query("UPDATE templates SET syncState = 'PENDING', syncError = NULL WHERE syncState = 'ERROR'")
    void retryTemplates();

    @Query("UPDATE inspections SET syncState = 'PENDING', syncError = NULL WHERE id = :id")
    void retryInspection(String id);

    @Query("UPDATE incidents SET syncState = 'PENDING', syncError = NULL WHERE id = :id")
    void retryIncident(String id);

    @Query("UPDATE locations SET syncState = 'PENDING', syncError = NULL WHERE id = :id")
    void retryLocation(String id);

    @Query("UPDATE categories SET syncState = 'PENDING', syncError = NULL WHERE id = :id")
    void retryCategory(String id);

    @Query("UPDATE templates SET syncState = 'PENDING', syncError = NULL WHERE id = :id")
    void retryTemplate(String id);

    // ---- Bitácora ----

    @Insert
    void insertLog(SyncLogEntity log);

    @Query("SELECT * FROM sync_log ORDER BY timestamp DESC LIMIT :limit")
    LiveData<List<SyncLogEntity>> observeLog(int limit);

    @Query("DELETE FROM sync_log WHERE timestamp < :before")
    void purgeLog(long before);
}
