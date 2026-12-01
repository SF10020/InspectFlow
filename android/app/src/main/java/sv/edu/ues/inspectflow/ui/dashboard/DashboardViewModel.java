package sv.edu.ues.inspectflow.ui.dashboard;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.List;

import sv.edu.ues.inspectflow.core.Event;
import sv.edu.ues.inspectflow.core.OperationResult;
import sv.edu.ues.inspectflow.data.local.entity.UserEntity;
import sv.edu.ues.inspectflow.data.local.model.ActivityItem;
import sv.edu.ues.inspectflow.data.local.model.InspectionRow;
import sv.edu.ues.inspectflow.data.local.model.SyncCounts;
import sv.edu.ues.inspectflow.data.repository.InspectionRepository;
import sv.edu.ues.inspectflow.data.repository.SyncRepository;
import sv.edu.ues.inspectflow.di.ServiceLocator;

public class DashboardViewModel extends ViewModel {

    private final InspectionRepository inspections = ServiceLocator.get().inspectionRepository();
    private final SyncRepository sync = ServiceLocator.get().syncRepository();

    private final LiveData<List<InspectionRow>> rows = inspections.observeRows();
    private final MutableLiveData<List<ActivityItem>> activity = new MutableLiveData<>();
    private final MutableLiveData<Event<OperationResult<String>>> syncResult = new MutableLiveData<>();

    public LiveData<List<InspectionRow>> rows() {
        return rows;
    }

    private final boolean admin = ServiceLocator.get().session().isAdmin();
    private final LiveData<List<UserEntity>> inspectors =
            ServiceLocator.get().catalogRepository().observeInspectors();

    public boolean isAdmin() {
        return admin;
    }

    /** Usuarios con rol INSPECTOR (para la carga de trabajo del ADMIN). */
    public LiveData<List<UserEntity>> inspectors() {
        return inspectors;
    }

    public LiveData<List<ActivityItem>> activity() {
        return activity;
    }

    public LiveData<SyncCounts> syncCounts() {
        return sync.observeCounts();
    }

    public LiveData<Event<OperationResult<String>>> syncResult() {
        return syncResult;
    }

    public void refreshActivity() {
        inspections.loadActivity(5, r -> activity.setValue(r.data));
    }

    public void syncNow() {
        sync.syncNow(r -> syncResult.setValue(new Event<>(r)));
    }
}
