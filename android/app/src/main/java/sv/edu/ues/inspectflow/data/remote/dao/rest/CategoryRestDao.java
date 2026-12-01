package sv.edu.ues.inspectflow.data.remote.dao.rest;

import java.util.List;

import sv.edu.ues.inspectflow.data.remote.ApiCaller;
import sv.edu.ues.inspectflow.data.remote.ApiService;
import sv.edu.ues.inspectflow.data.remote.RemoteException;
import sv.edu.ues.inspectflow.data.remote.RemoteWriteResult;
import sv.edu.ues.inspectflow.data.remote.dao.CategoryRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dto.CategoryDto;

/** Implementación REST (Retrofit) del DAO remoto de categorías. */
public class CategoryRestDao implements CategoryRemoteDao {

    private final ApiService api;
    private final ApiCaller caller;

    public CategoryRestDao(ApiService api, ApiCaller caller) {
        this.api = api;
        this.caller = caller;
    }

    @Override
    public List<CategoryDto> fetchChangedSince(long since) throws RemoteException {
        return caller.execute(api.categories(since));
    }

    @Override
    public RemoteWriteResult<CategoryDto> save(String id, CategoryDto item) throws RemoteException {
        return caller.executeWrite(api.putCategory(id, item), CategoryDto.class);
    }

    @Override
    public CategoryDto delete(String id) throws RemoteException {
        return caller.execute(api.deleteCategory(id));
    }
}
