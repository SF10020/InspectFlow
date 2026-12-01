package sv.edu.ues.inspectflow.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

import sv.edu.ues.inspectflow.data.local.entity.TemplateEntity;
import sv.edu.ues.inspectflow.data.local.model.TemplateRow;

@Dao
public interface TemplateDao {

    String ROW_QUERY = "SELECT t.*, c.name AS categoryName, c.color AS categoryColor, "
            + "(SELECT COUNT(*) FROM questions q WHERE q.templateId = t.id AND q.deleted = 0) AS questionCount "
            + "FROM templates t LEFT JOIN categories c ON c.id = t.categoryId ";

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(TemplateEntity entity);

    @Query("SELECT * FROM templates WHERE id = :id")
    TemplateEntity findById(String id);

    @Query(ROW_QUERY + "WHERE t.deleted = 0 ORDER BY t.name COLLATE NOCASE")
    LiveData<List<TemplateRow>> observeRows();

    @Query(ROW_QUERY + "WHERE t.id = :id")
    TemplateRow getRow(String id);

    @Query("SELECT * FROM templates WHERE syncState != 'SYNCED'")
    List<TemplateEntity> findUnsynced();

    @Query("SELECT COUNT(*) FROM templates WHERE categoryId = :categoryId AND deleted = 0")
    int countActiveByCategory(String categoryId);

    @Query("DELETE FROM templates WHERE id = :id")
    void deleteById(String id);
}
