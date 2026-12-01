package sv.edu.ues.inspectflow.data.remote.dao.rest;

import java.util.List;

import sv.edu.ues.inspectflow.data.remote.ApiCaller;
import sv.edu.ues.inspectflow.data.remote.ApiService;
import sv.edu.ues.inspectflow.data.remote.RemoteException;
import sv.edu.ues.inspectflow.data.remote.RemoteWriteResult;
import sv.edu.ues.inspectflow.data.remote.dao.TemplateRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dto.TemplateDto;

/** Implementación REST (Retrofit) del DAO remoto de plantillas. */
public class TemplateRestDao implements TemplateRemoteDao {

    private final ApiService api;
    private final ApiCaller caller;

    public TemplateRestDao(ApiService api, ApiCaller caller) {
        this.api = api;
        this.caller = caller;
    }

    @Override
    public List<TemplateDto> fetchChangedSince(long since) throws RemoteException {
        return caller.execute(api.templates(since));
    }

    @Override
    public RemoteWriteResult<TemplateDto> save(String id, TemplateDto item) throws RemoteException {
        return caller.executeWrite(api.putTemplate(id, item), TemplateDto.class);
    }

    @Override
    public TemplateDto delete(String id) throws RemoteException {
        return caller.execute(api.deleteTemplate(id));
    }
}
