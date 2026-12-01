package sv.edu.ues.inspectflow.data.remote.dao.rest;

import java.util.List;

import sv.edu.ues.inspectflow.data.remote.ApiCaller;
import sv.edu.ues.inspectflow.data.remote.ApiService;
import sv.edu.ues.inspectflow.data.remote.RemoteException;
import sv.edu.ues.inspectflow.data.remote.RemoteWriteResult;
import sv.edu.ues.inspectflow.data.remote.dao.InspectionRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dto.InspectionDto;

/** Implementación REST (Retrofit) del DAO remoto de inspecciones. */
public class InspectionRestDao implements InspectionRemoteDao {

    private final ApiService api;
    private final ApiCaller caller;

    public InspectionRestDao(ApiService api, ApiCaller caller) {
        this.api = api;
        this.caller = caller;
    }

    @Override
    public List<InspectionDto> fetchChangedSince(long since) throws RemoteException {
        return caller.execute(api.inspections(since));
    }

    @Override
    public RemoteWriteResult<InspectionDto> save(String id, InspectionDto item) throws RemoteException {
        return caller.executeWrite(api.putInspection(id, item), InspectionDto.class);
    }

    @Override
    public InspectionDto delete(String id) throws RemoteException {
        return caller.execute(api.deleteInspection(id));
    }
}
