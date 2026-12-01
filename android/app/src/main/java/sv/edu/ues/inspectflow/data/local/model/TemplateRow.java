package sv.edu.ues.inspectflow.data.local.model;

import androidx.room.Embedded;

import sv.edu.ues.inspectflow.data.local.entity.TemplateEntity;

public class TemplateRow {
    @Embedded
    public TemplateEntity template;
    public String categoryName;
    public String categoryColor;
    public int questionCount;
}
