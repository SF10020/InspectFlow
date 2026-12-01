package sv.edu.ues.inspectflow.data.local.model;

import androidx.room.Embedded;

import sv.edu.ues.inspectflow.data.local.entity.InspectionEntity;

/** Inspección con los nombres de sus referencias (para listas y detalle). */
public class InspectionRow {
    @Embedded
    public InspectionEntity inspection;
    public String templateName;
    public String categoryName;
    public String locationName;
    public String locationAddress;
    public String locationReference;
    public Double locationLatitude;
    public Double locationLongitude;
    public String assigneeName;
    public int questionCount;
    public int incidentCount;
}
