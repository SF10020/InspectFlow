package sv.edu.ues.inspectflow.data.remote.dao;

import sv.edu.ues.inspectflow.data.remote.RemoteException;
import sv.edu.ues.inspectflow.data.remote.RemoteWriteResult;

/**
 * Patrón DAO - acceso remoto de lectura/escritura para entidades sincronizables.
 * La implementación concreta usa servicios web REST (ver paquete {@code rest}).
 */
public interface RemoteSyncDao<T> extends RemoteReadDao<T> {

    /** PUT idempotente (crea o actualiza). En conflicto devuelve la copia del servidor. */
    RemoteWriteResult<T> save(String id, T item) throws RemoteException;

    /** Eliminación lógica en el servidor. */
    T delete(String id) throws RemoteException;
}
