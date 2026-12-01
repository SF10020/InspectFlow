package sv.edu.ues.inspectflow.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** Respuesta y observación de un punto de control (parte de la inspección). */
@Entity(tableName = "answers",
        indices = {@Index(value = {"inspectionId", "questionId"}, unique = true)})
public class AnswerEntity {

    @PrimaryKey
    @NonNull
    public String id = "";
    public String inspectionId;
    public String questionId;
    public String result;
    @Nullable
    public String observation;
    public long answeredAt;
}
