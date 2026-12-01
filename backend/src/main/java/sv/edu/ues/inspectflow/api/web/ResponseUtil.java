package sv.edu.ues.inspectflow.api.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import sv.edu.ues.inspectflow.api.dto.UpsertResult;

final class ResponseUtil {

    private ResponseUtil() {
    }

    /** 201 si el recurso se creó, 200 si se actualizó. */
    static <T> ResponseEntity<T> upsert(UpsertResult<T> result) {
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.body());
    }
}
