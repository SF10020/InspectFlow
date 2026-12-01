package sv.edu.ues.inspectflow.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

import sv.edu.ues.inspectflow.data.local.entity.CategoryEntity;

@Dao
public interface CategoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(CategoryEntity entity);

    @Query("SELECT * FROM categories WHERE id = :id")
    CategoryEntity findById(String id);

    @Query("SELECT * FROM categories WHERE deleted = 0 ORDER BY name COLLATE NOCASE")
    LiveData<List<CategoryEntity>> observeAll();

    @Query("SELECT * FROM categories WHERE deleted = 0 ORDER BY name COLLATE NOCASE")
    List<CategoryEntity> getAll();

    @Query("SELECT * FROM categories WHERE syncState != 'SYNCED'")
    List<CategoryEntity> findUnsynced();

    @Query("DELETE FROM categories WHERE id = :id")
    void deleteById(String id);
}
