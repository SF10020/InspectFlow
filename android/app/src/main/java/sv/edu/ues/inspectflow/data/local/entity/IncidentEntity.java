package sv.edu.ues.inspectflow.data.local.entity;

import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;

@Entity(tableName = "incidents", indices = {@Index("inspectionId")})
public class IncidentEntity extends SyncableEntity {
    public String inspectionId;
    @Nullable
    public String questionId;
    public String description;
    public String priority;
    public String status;
    public String createdById;
    public long createdAt;
}
