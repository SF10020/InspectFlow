package sv.edu.ues.inspectflow.core;

/** Se invoca siempre en el hilo principal. */
public interface ResultCallback<T> {
    void onResult(OperationResult<T> result);
}
