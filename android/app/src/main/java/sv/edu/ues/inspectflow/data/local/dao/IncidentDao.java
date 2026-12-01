package sv.edu.ues.inspectflow.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

import sv.edu.ues.inspectflow.data.local.entity.IncidentEntity;
import sv.edu.ues.inspectflow.data.local.model.IncidentRow;

@Dao
public interface IncidentDao {

    String ROW_QUERY = "SELECT x.*, q.text AS questionText, i.name AS inspectionName "
            + "FROM incidents x "
            + "LEFT JOIN questions q ON q.id = x.questionId "
            + "LEFT JOIN inspections i ON i.id = x.inspectionId ";

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(IncidentEntity entity);

    @Query("SELECT * FROM incidents WHERE id = :id")
    IncidentEntity findById(String id);

    @Query(ROW_QUERY + "WHERE x.inspectionId = :inspectionId AND x.deleted = 0 ORDER BY x.createdAt DESC")
    LiveData<List<IncidentRow>> observeByInspection(String inspectionId);

    @Query(ROW_QUERY + "WHERE x.deleted = 0 ORDER BY x.createdAt DESC LIMIT :limit")
    List<IncidentRow> getRecent(int limit);

    @Query("SELECT * FROM incidents WHERE syncState != 'SYNCED' ORDER BY createdAt")
    List<IncidentEntity> findUnsynced();

    @Query("DELETE FROM incidents WHERE id = :id")
    void deleteById(String id);

    @Query("DELETE FROM incidents WHERE inspectionId = :inspectionId")
    void deleteByInspection(String inspectionId);
}
