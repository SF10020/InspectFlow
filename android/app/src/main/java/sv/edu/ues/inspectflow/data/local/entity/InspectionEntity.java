package sv.edu.ues.inspectflow.data.local.entity;

import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;

@Entity(tableName = "inspections", indices = {@Index("templateId"), @Index("status")})
public class InspectionEntity extends SyncableEntity {
    public String name;
    public String templateId;
    public String locationId;
    public String assignedToId;
    public String createdById;
    public long scheduledAt;
    public String status;
    public int progress;
    public int compliance;
    @Nullable
    public String generalNotes;
    @Nullable
    public Long startedAt;
    @Nullable
    public Long completedAt;
    public long createdAt;
}
