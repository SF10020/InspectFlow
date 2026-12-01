package sv.edu.ues.inspectflow.api.dto;

/** Resultado de un PUT idempotente: el recurso canónico y si fue creado. */
public record UpsertResult<T>(T body, boolean created) {
}
