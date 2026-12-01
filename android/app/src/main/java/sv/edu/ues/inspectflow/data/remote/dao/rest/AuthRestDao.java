package sv.edu.ues.inspectflow.data.remote.dao.rest;

import sv.edu.ues.inspectflow.data.remote.ApiCaller;
import sv.edu.ues.inspectflow.data.remote.ApiService;
import sv.edu.ues.inspectflow.data.remote.RemoteException;
import sv.edu.ues.inspectflow.data.remote.dao.AuthRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dto.AuthResponseDto;
import sv.edu.ues.inspectflow.data.remote.dto.HealthDto;
import sv.edu.ues.inspectflow.data.remote.dto.LoginRequestDto;
import sv.edu.ues.inspectflow.data.remote.dto.RegisterRequestDto;
import sv.edu.ues.inspectflow.data.remote.dto.UpdateProfileRequestDto;
import sv.edu.ues.inspectflow.data.remote.dto.UserDto;

/** Implementación REST del DAO de autenticación. */
public class AuthRestDao implements AuthRemoteDao {

    private final ApiService api;
    private final ApiCaller caller;

    public AuthRestDao(ApiService api, ApiCaller caller) {
        this.api = api;
        this.caller = caller;
    }

    @Override
    public AuthResponseDto login(String email, String password) throws RemoteException {
        return caller.execute(api.login(new LoginRequestDto(email, password)));
    }

    @Override
    public AuthResponseDto register(String fullName, String email, String password) throws RemoteException {
        return caller.execute(api.register(new RegisterRequestDto(fullName, email, password)));
    }

    @Override
    public UserDto me() throws RemoteException {
        return caller.execute(api.me());
    }

    @Override
    public AuthResponseDto updateProfile(UpdateProfileRequestDto request) throws RemoteException {
        return caller.execute(api.updateMe(request));
    }

    @Override
    public HealthDto health() throws RemoteException {
        return caller.execute(api.health());
    }
}
