package sv.edu.ues.inspectflow.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** Punto de control de una plantilla. */
@Entity(tableName = "questions", indices = {@Index("templateId")})
public class QuestionEntity {

    @PrimaryKey
    @NonNull
    public String id = "";
    public String templateId;
    public String text;
    public int position;
    public boolean required;
    public boolean deleted;
}
