package sv.edu.ues.inspectflow;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.content.Context;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;

import sv.edu.ues.inspectflow.data.local.AppDatabase;
import sv.edu.ues.inspectflow.data.local.entity.AnswerEntity;
import sv.edu.ues.inspectflow.data.local.entity.InspectionEntity;
import sv.edu.ues.inspectflow.data.local.entity.QuestionEntity;
import sv.edu.ues.inspectflow.domain.InspectionStatus;
import sv.edu.ues.inspectflow.domain.SyncState;

/**
 * Pruebas instrumentadas de la capa DAO local (Room). Ejecutar en emulador o dispositivo:
 * ./gradlew connectedDebugAndroidTest
 */
@RunWith(AndroidJUnit4.class)
public class LocalDatabaseTest {

    private AppDatabase db;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase.class).allowMainThreadQueries().build();
    }

    @After
    public void tearDown() {
        db.close();
    }

    @Test
    public void unsyncedInspectionsAreDetected() {
        InspectionEntity e = new InspectionEntity();
        e.id = "i-1";
        e.name = "Inspección Eléctrica";
        e.templateId = "t-1";
        e.status = InspectionStatus.PENDING;
        e.markDirty();
        db.inspectionDao().upsert(e);

        assertEquals(1, db.inspectionDao().findUnsynced().size());
        assertEquals(1, db.syncDao().countUnsynced());

        e.syncState = SyncState.SYNCED;
        db.inspectionDao().upsert(e);
        assertEquals(0, db.syncDao().countUnsynced());
    }

    @Test
    public void answerIsUniquePerQuestion() {
        QuestionEntity q = new QuestionEntity();
        q.id = "q-1";
        q.templateId = "t-1";
        q.text = "Verificar cuadro eléctrico principal";
        q.position = 1;
        q.required = true;
        db.questionDao().upsertAll(Arrays.asList(q));

        AnswerEntity a1 = new AnswerEntity();
        a1.id = "a-1";
        a1.inspectionId = "i-1";
        a1.questionId = "q-1";
        a1.result = "CUMPLE";
        db.answerDao().upsert(a1);

        AnswerEntity a2 = new AnswerEntity();
        a2.id = "a-2";
        a2.inspectionId = "i-1";
        a2.questionId = "q-1";
        a2.result = "NO_CUMPLE";
        db.answerDao().upsert(a2);

        assertEquals(1, db.answerDao().findByInspection("i-1").size());
        assertEquals("NO_CUMPLE", db.answerDao().find("i-1", "q-1").result);

        db.answerDao().delete("i-1", "q-1");
        assertNull(db.answerDao().find("i-1", "q-1"));
    }
}
