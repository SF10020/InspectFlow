package sv.edu.ues.inspectflow.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

import sv.edu.ues.inspectflow.data.local.entity.LocationEntity;

@Dao
public interface LocationDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(LocationEntity entity);

    @Query("SELECT * FROM locations WHERE id = :id")
    LocationEntity findById(String id);

    @Query("SELECT * FROM locations WHERE deleted = 0 ORDER BY name COLLATE NOCASE")
    LiveData<List<LocationEntity>> observeAll();

    @Query("SELECT * FROM locations WHERE deleted = 0 ORDER BY name COLLATE NOCASE")
    List<LocationEntity> getAll();

    @Query("SELECT * FROM locations WHERE syncState != 'SYNCED'")
    List<LocationEntity> findUnsynced();

    @Query("DELETE FROM locations WHERE id = :id")
    void deleteById(String id);
}
