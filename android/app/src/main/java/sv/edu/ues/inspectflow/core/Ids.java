package sv.edu.ues.inspectflow.core;

import java.util.UUID;

public final class Ids {

    private Ids() {
    }

    /** Los registros se identifican con UUID generado en el dispositivo (evita duplicados al sincronizar). */
    public static String newId() {
        return UUID.randomUUID().toString();
    }
}
