package sv.edu.ues.inspectflow.data.remote.dao;

import java.util.List;

import sv.edu.ues.inspectflow.data.remote.RemoteException;

/**
 * Patrón DAO - acceso remoto de solo lectura.
 * Devuelve los registros modificados en el servidor desde {@code since} (sincronización incremental).
 */
public interface RemoteReadDao<T> {
    List<T> fetchChangedSince(long since) throws RemoteException;
}
