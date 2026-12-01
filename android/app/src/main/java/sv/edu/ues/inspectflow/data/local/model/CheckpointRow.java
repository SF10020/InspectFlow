package sv.edu.ues.inspectflow.data.local.model;

/** Punto de control con su respuesta (si existe) dentro de una inspección. */
public class CheckpointRow {
    public String questionId;
    public String text;
    public int position;
    public boolean required;
    public String answerId;
    public String result;
    public String observation;

    public boolean isAnswered() {
        return result != null;
    }
}
