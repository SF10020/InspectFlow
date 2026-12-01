package sv.edu.ues.inspectflow.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Catálogo de usuarios (dato maestro de solo lectura en el dispositivo). */
@Entity(tableName = "users")
public class UserEntity {

    @PrimaryKey
    @NonNull
    public String id = "";
    public String fullName;
    public String email;
    public String role;
    public boolean active;
    public long updatedAt;
}
