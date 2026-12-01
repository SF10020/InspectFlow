package sv.edu.ues.inspectflow.data.local.entity;

import androidx.room.Entity;
import androidx.room.Index;

@Entity(tableName = "templates", indices = {@Index("categoryId")})
public class TemplateEntity extends SyncableEntity {
    public String name;
    public String description;
    public String categoryId;
    public int estimatedMinutes;
}
