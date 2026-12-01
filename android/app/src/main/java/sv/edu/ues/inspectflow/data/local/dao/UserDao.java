package sv.edu.ues.inspectflow.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

import sv.edu.ues.inspectflow.data.local.entity.UserEntity;

@Dao
public interface UserDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(UserEntity user);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertAll(List<UserEntity> users);

    @Query("SELECT * FROM users WHERE id = :id")
    UserEntity findById(String id);

    @Query("SELECT * FROM users WHERE active = 1 ORDER BY fullName COLLATE NOCASE")
    LiveData<List<UserEntity>> observeActive();

    @Query("SELECT * FROM users WHERE active = 1 ORDER BY fullName COLLATE NOCASE")
    List<UserEntity> getActive();

    /** Solo usuarios activos con rol INSPECTOR: los únicos que pueden recibir inspecciones. */
    @Query("SELECT * FROM users WHERE active = 1 AND role = 'INSPECTOR' ORDER BY fullName COLLATE NOCASE")
    LiveData<List<UserEntity>> observeInspectors();
}
