package sv.edu.ues.inspectflow.data.remote.dto;

import java.util.List;

public class InspectionDto {
    public String id;
    public String name;
    public String templateId;
    public String locationId;
    public String assignedToId;
    public String createdById;
    public Long scheduledAt;
    public String status;
    public Integer progress;
    public Integer compliance;
    public String generalNotes;
    public Long startedAt;
    public Long completedAt;
    public Boolean deleted;
    public Long version;
    public Long createdAt;
    public Long updatedAt;
    public Long clientUpdatedAt;
    public List<AnswerDto> answers;
}
