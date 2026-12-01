package sv.edu.ues.inspectflow.data.remote.dao.rest;

import java.util.List;

import sv.edu.ues.inspectflow.data.remote.ApiCaller;
import sv.edu.ues.inspectflow.data.remote.ApiService;
import sv.edu.ues.inspectflow.data.remote.RemoteException;
import sv.edu.ues.inspectflow.data.remote.RemoteWriteResult;
import sv.edu.ues.inspectflow.data.remote.dao.LocationRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dto.LocationDto;

/** Implementación REST (Retrofit) del DAO remoto de ubicaciones. */
public class LocationRestDao implements LocationRemoteDao {

    private final ApiService api;
    private final ApiCaller caller;

    public LocationRestDao(ApiService api, ApiCaller caller) {
        this.api = api;
        this.caller = caller;
    }

    @Override
    public List<LocationDto> fetchChangedSince(long since) throws RemoteException {
        return caller.execute(api.locations(since));
    }

    @Override
    public RemoteWriteResult<LocationDto> save(String id, LocationDto item) throws RemoteException {
        return caller.executeWrite(api.putLocation(id, item), LocationDto.class);
    }

    @Override
    public LocationDto delete(String id) throws RemoteException {
        return caller.execute(api.deleteLocation(id));
    }
}
