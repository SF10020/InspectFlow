package sv.edu.ues.inspectflow.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

import sv.edu.ues.inspectflow.data.local.entity.QuestionEntity;

@Dao
public interface QuestionDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertAll(List<QuestionEntity> questions);

    /** Puntos de control activos de una plantilla, en orden. */
    @Query("SELECT * FROM questions WHERE templateId = :templateId AND deleted = 0 ORDER BY position")
    List<QuestionEntity> findActiveByTemplate(String templateId);

    /** Incluye las preguntas eliminadas (se envían al servidor al editar la plantilla). */
    @Query("SELECT * FROM questions WHERE templateId = :templateId ORDER BY position")
    List<QuestionEntity> findAllByTemplate(String templateId);

    @Query("SELECT * FROM questions WHERE id = :id")
    QuestionEntity findById(String id);

    @Query("DELETE FROM questions WHERE templateId = :templateId")
    void deleteByTemplate(String templateId);
}
