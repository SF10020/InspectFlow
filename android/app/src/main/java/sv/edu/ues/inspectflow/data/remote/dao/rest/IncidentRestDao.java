package sv.edu.ues.inspectflow.data.remote.dao.rest;

import java.util.List;

import sv.edu.ues.inspectflow.data.remote.ApiCaller;
import sv.edu.ues.inspectflow.data.remote.ApiService;
import sv.edu.ues.inspectflow.data.remote.RemoteException;
import sv.edu.ues.inspectflow.data.remote.RemoteWriteResult;
import sv.edu.ues.inspectflow.data.remote.dao.IncidentRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dto.IncidentDto;

/** Implementación REST (Retrofit) del DAO remoto de incidencias. */
public class IncidentRestDao implements IncidentRemoteDao {

    private final ApiService api;
    private final ApiCaller caller;

    public IncidentRestDao(ApiService api, ApiCaller caller) {
        this.api = api;
        this.caller = caller;
    }

    @Override
    public List<IncidentDto> fetchChangedSince(long since) throws RemoteException {
        return caller.execute(api.incidents(since));
    }

    @Override
    public RemoteWriteResult<IncidentDto> save(String id, IncidentDto item) throws RemoteException {
        return caller.executeWrite(api.putIncident(id, item), IncidentDto.class);
    }

    @Override
    public IncidentDto delete(String id) throws RemoteException {
        return caller.execute(api.deleteIncident(id));
    }
}
