package sv.edu.ues.inspectflow.ui.sync;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.List;

import sv.edu.ues.inspectflow.core.Event;
import sv.edu.ues.inspectflow.core.OperationResult;
import sv.edu.ues.inspectflow.data.local.entity.SyncLogEntity;
import sv.edu.ues.inspectflow.data.local.model.SyncCounts;
import sv.edu.ues.inspectflow.data.local.model.SyncItem;
import sv.edu.ues.inspectflow.data.repository.SyncRepository;
import sv.edu.ues.inspectflow.di.ServiceLocator;

/** Módulo Sincronización: estado, envío manual y reintentos. */
public class SyncViewModel extends ViewModel {

    private final SyncRepository repository = ServiceLocator.get().syncRepository();
    private final MutableLiveData<String> failure = new MutableLiveData<>(repository.lastFailure());
    private final MutableLiveData<Event<String>> messages = new MutableLiveData<>();

    public LiveData<SyncCounts> counts() {
        return repository.observeCounts();
    }

    public LiveData<List<SyncItem>> unsynced() {
        return repository.observeUnsynced();
    }

    public LiveData<List<SyncLogEntity>> log() {
        return repository.observeLog();
    }

    public LiveData<Boolean> running() {
        return repository.running();
    }

    public LiveData<Long> lastSync() {
        return repository.lastSync();
    }

    public LiveData<Boolean> online() {
        return repository.online();
    }

    public LiveData<Boolean> offlineMode() {
        return repository.offlineMode();
    }

    public LiveData<Boolean> sessionExpired() {
        return repository.sessionExpired();
    }

    public LiveData<String> failure() {
        return failure;
    }

    public LiveData<Event<String>> messages() {
        return messages;
    }

    public void syncNow() {
        repository.syncNow(this::onResult);
    }

    public void retryAll() {
        repository.retryAll(this::onResult);
    }

    public void retryItem(SyncItem item) {
        repository.retryItem(item, this::onResult);
    }

    private void onResult(OperationResult<String> r) {
        failure.setValue(r.isSuccess() ? null : r.error);
        messages.setValue(new Event<>(r.isSuccess() ? r.data : r.error));
    }
}
