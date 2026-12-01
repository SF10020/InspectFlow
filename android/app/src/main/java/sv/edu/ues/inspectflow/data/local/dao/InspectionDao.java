package sv.edu.ues.inspectflow.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

import sv.edu.ues.inspectflow.data.local.entity.InspectionEntity;
import sv.edu.ues.inspectflow.data.local.model.InspectionRow;

@Dao
public interface InspectionDao {

    String ROW_QUERY = "SELECT i.*, t.name AS templateName, c.name AS categoryName, "
            + "l.name AS locationName, l.address AS locationAddress, l.reference AS locationReference, "
            + "l.latitude AS locationLatitude, l.longitude AS locationLongitude, u.fullName AS assigneeName, "
            + "(SELECT COUNT(*) FROM questions q WHERE q.templateId = i.templateId AND q.deleted = 0) AS questionCount, "
            + "(SELECT COUNT(*) FROM incidents x WHERE x.inspectionId = i.id AND x.deleted = 0) AS incidentCount "
            + "FROM inspections i "
            + "LEFT JOIN templates t ON t.id = i.templateId "
            + "LEFT JOIN categories c ON c.id = t.categoryId "
            + "LEFT JOIN locations l ON l.id = i.locationId "
            + "LEFT JOIN users u ON u.id = i.assignedToId ";

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(InspectionEntity entity);

    @Query("SELECT * FROM inspections WHERE id = :id")
    InspectionEntity findById(String id);

    @Query(ROW_QUERY + "WHERE i.id = :id")
    LiveData<InspectionRow> observeRow(String id);

    @Query(ROW_QUERY + "WHERE i.deleted = 0 ORDER BY i.scheduledAt DESC")
    LiveData<List<InspectionRow>> observeRows();

    @Query(ROW_QUERY + "WHERE i.deleted = 0 ORDER BY i.scheduledAt DESC")
    List<InspectionRow> getRows();

    /** Inspecciones asignadas a un inspector (visibilidad del rol INSPECTOR). */
    @Query(ROW_QUERY + "WHERE i.deleted = 0 AND i.assignedToId = :assigneeId ORDER BY i.scheduledAt DESC")
    LiveData<List<InspectionRow>> observeRowsForAssignee(String assigneeId);

    @Query(ROW_QUERY + "WHERE i.deleted = 0 AND i.assignedToId = :assigneeId ORDER BY i.scheduledAt DESC")
    List<InspectionRow> getRowsForAssignee(String assigneeId);

    /** Inspecciones del inspector programadas en [start, end) (regla de máximo 5 por día). */
    @Query("SELECT COUNT(*) FROM inspections WHERE deleted = 0 AND assignedToId = :assigneeId "
            + "AND scheduledAt >= :start AND scheduledAt < :end")
    int countForAssigneeBetween(String assigneeId, long start, long end);

    @Query("SELECT * FROM inspections WHERE syncState != 'SYNCED'")
    List<InspectionEntity> findUnsynced();

    @Query("SELECT COUNT(*) FROM inspections WHERE syncState != 'SYNCED' AND clientUpdatedAt > :since")
    int countChangedSince(long since);

    @Query("DELETE FROM inspections WHERE id = :id")
    void deleteById(String id);
}
