package sv.edu.ues.inspectflow.data.local.entity;

import androidx.room.Entity;

@Entity(tableName = "categories")
public class CategoryEntity extends SyncableEntity {
    public String name;
    public String description;
    public String color;
}
