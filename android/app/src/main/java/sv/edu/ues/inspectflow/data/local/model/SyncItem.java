package sv.edu.ues.inspectflow.data.local.model;

/** Registro local aún no sincronizado (inspección, incidencia o catálogo). */
public class SyncItem {
    public static final String TYPE_INSPECTION = "INSPECTION";
    public static final String TYPE_INCIDENT = "INCIDENT";
    public static final String TYPE_LOCATION = "LOCATION";
    public static final String TYPE_CATEGORY = "CATEGORY";
    public static final String TYPE_TEMPLATE = "TEMPLATE";

    public String id;
    public String type;
    public String title;
    public long updatedAt;
    public String syncState;
    public String syncError;
    public int progress;
    public boolean deleted;
}
