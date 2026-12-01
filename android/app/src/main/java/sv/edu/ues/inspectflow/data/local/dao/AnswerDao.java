package sv.edu.ues.inspectflow.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

import sv.edu.ues.inspectflow.data.local.entity.AnswerEntity;
import sv.edu.ues.inspectflow.data.local.model.CheckpointRow;

@Dao
public interface AnswerDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(AnswerEntity answer);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertAll(List<AnswerEntity> answers);

    @Query("SELECT * FROM answers WHERE inspectionId = :inspectionId")
    List<AnswerEntity> findByInspection(String inspectionId);

    @Query("SELECT * FROM answers WHERE inspectionId = :inspectionId AND questionId = :questionId")
    AnswerEntity find(String inspectionId, String questionId);

    @Query("DELETE FROM answers WHERE inspectionId = :inspectionId AND questionId = :questionId")
    void delete(String inspectionId, String questionId);

    @Query("DELETE FROM answers WHERE inspectionId = :inspectionId")
    void deleteByInspection(String inspectionId);

    /** Puntos de control de la plantilla con la respuesta de esta inspección (si existe). */
    @Query("SELECT q.id AS questionId, q.text AS text, q.position AS position, q.required AS required, "
            + "a.id AS answerId, a.result AS result, a.observation AS observation "
            + "FROM questions q "
            + "LEFT JOIN answers a ON a.questionId = q.id AND a.inspectionId = :inspectionId "
            + "WHERE q.templateId = :templateId AND (q.deleted = 0 OR a.id IS NOT NULL) "
            + "ORDER BY q.position")
    LiveData<List<CheckpointRow>> observeCheckpoints(String inspectionId, String templateId);
}
