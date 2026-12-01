package sv.edu.ues.inspectflow.data.local.model;

import androidx.room.Embedded;

import sv.edu.ues.inspectflow.data.local.entity.IncidentEntity;

public class IncidentRow {
    @Embedded
    public IncidentEntity incident;
    public String questionText;
    public String inspectionName;
}
