package sv.edu.ues.inspectflow.data.remote.dao.rest;

import java.util.List;

import sv.edu.ues.inspectflow.data.remote.ApiCaller;
import sv.edu.ues.inspectflow.data.remote.ApiService;
import sv.edu.ues.inspectflow.data.remote.RemoteException;
import sv.edu.ues.inspectflow.data.remote.dao.UserRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dto.UserDto;

public class UserRestDao implements UserRemoteDao {

    private final ApiService api;
    private final ApiCaller caller;

    public UserRestDao(ApiService api, ApiCaller caller) {
        this.api = api;
        this.caller = caller;
    }

    @Override
    public List<UserDto> fetchChangedSince(long since) throws RemoteException {
        return caller.execute(api.users(since));
    }
}
