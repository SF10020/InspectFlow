package sv.edu.ues.inspectflow.data.remote.dto;

import java.util.List;

public class TemplateDto {
    public String id;
    public String name;
    public String description;
    public String categoryId;
    public Integer estimatedMinutes;
    public Boolean deleted;
    public Long version;
    public Long updatedAt;
    public Long clientUpdatedAt;
    public List<QuestionDto> questions;
}
