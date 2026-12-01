package sv.edu.ues.inspectflow.api.common;

import java.time.Instant;

public final class Times {

    private Times() {
    }

    public static Long toMillis(Instant instant) {
        return instant == null ? null : instant.toEpochMilli();
    }

    public static Instant toInstant(Long millis) {
        return millis == null ? null : Instant.ofEpochMilli(millis);
    }

    /** Cursor de sincronización: sin valor se devuelve todo. */
    public static Instant since(Long millis) {
        return millis == null || millis <= 0 ? Instant.EPOCH : Instant.ofEpochMilli(millis);
    }
}
