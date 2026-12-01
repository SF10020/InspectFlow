package sv.edu.ues.inspectflow.data.remote.dao.firestore;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import sv.edu.ues.inspectflow.data.remote.dao.firestore.ConflictPolicy.Decision;

/** Política de conflictos aplicada en las transacciones de Firestore. */
public class ConflictPolicyTest {

    @Test
    public void missingDocumentIsCreated() {
        assertEquals(Decision.CREATE, ConflictPolicy.decide(false, false, 0, null, 0L, 1000L));
    }

    @Test
    public void sameBaseVersionIsApplied() {
        assertEquals(Decision.APPLY, ConflictPolicy.decide(true, false, 3, 500L, 3L, 400L));
    }

    @Test
    public void deletedOnServerAlwaysWins() {
        assertEquals(Decision.SERVER_WINS, ConflictPolicy.decide(true, true, 3, 500L, 3L, 9999L));
    }

    @Test
    public void newerClientChangeWinsWhenVersionsDiffer() {
        assertEquals(Decision.CLIENT_WINS, ConflictPolicy.decide(true, false, 5, 1000L, 4L, 2000L));
    }

    @Test
    public void olderClientChangeLosesWhenVersionsDiffer() {
        assertEquals(Decision.SERVER_WINS, ConflictPolicy.decide(true, false, 5, 3000L, 4L, 2000L));
    }

    @Test
    public void tieFavorsServer() {
        assertEquals(Decision.SERVER_WINS, ConflictPolicy.decide(true, false, 5, 2000L, 4L, 2000L));
    }

    @Test
    public void nullBaseVersionIsTreatedAsNew() {
        assertEquals(Decision.APPLY, ConflictPolicy.decide(true, false, 0, null, null, null));
    }
}
