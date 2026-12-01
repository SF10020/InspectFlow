package sv.edu.ues.inspectflow.ui.profile;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;

import sv.edu.ues.inspectflow.core.Event;
import sv.edu.ues.inspectflow.data.local.model.InspectionRow;
import sv.edu.ues.inspectflow.data.repository.AuthRepository;
import sv.edu.ues.inspectflow.di.ServiceLocator;
import sv.edu.ues.inspectflow.domain.InspectionStatus;

public class ProfileViewModel extends ViewModel {

    /** Estadísticas del perfil (mockup: Completadas, Este mes, A tiempo). */
    public static class Stats {
        public int completed;
        public int thisMonth;
        public int onTimePercent;
    }

    private final AuthRepository auth = ServiceLocator.get().authRepository();
    private final LiveData<List<InspectionRow>> rows = ServiceLocator.get().inspectionRepository().observeRows();
    private final MutableLiveData<Event<Integer>> unsyncedBeforeLogout = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> loggedOut = new MutableLiveData<>();
    private final MutableLiveData<Event<AuthRepository.LogoutResult>> syncLogoutFailed = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loggingOut = new MutableLiveData<>(false);

    public LiveData<List<InspectionRow>> rows() {
        return rows;
    }

    public LiveData<Event<Integer>> unsyncedBeforeLogout() {
        return unsyncedBeforeLogout;
    }

    public LiveData<Event<Boolean>> loggedOut() {
        return loggedOut;
    }

    /** "Sincronizar y salir" no pudo enviar todo: la sesión sigue abierta. */
    public LiveData<Event<AuthRepository.LogoutResult>> syncLogoutFailed() {
        return syncLogoutFailed;
    }

    /** true mientras se sincroniza o se cierra la sesión. */
    public LiveData<Boolean> loggingOut() {
        return loggingOut;
    }

    public static Stats computeStats(List<InspectionRow> rows) {
        Stats s = new Stats();
        ZoneId zone = ZoneId.systemDefault();
        YearMonth month = YearMonth.now();
        int onTime = 0;
        for (InspectionRow row : rows) {
            if (!InspectionStatus.COMPLETED.equals(row.inspection.status) || row.inspection.completedAt == null) {
                continue;
            }
            s.completed++;
            LocalDate done = Instant.ofEpochMilli(row.inspection.completedAt).atZone(zone).toLocalDate();
            LocalDate scheduled = Instant.ofEpochMilli(row.inspection.scheduledAt).atZone(zone).toLocalDate();
            if (YearMonth.from(done).equals(month)) {
                s.thisMonth++;
            }
            if (!done.isAfter(scheduled)) {
                onTime++;
            }
        }
        s.onTimePercent = s.completed == 0 ? 0 : Math.round(onTime * 100f / s.completed);
        return s;
    }

    /** Primero se consulta si hay cambios sin sincronizar para advertir al usuario. */
    public void requestLogout() {
        auth.countUnsynced(r -> unsyncedBeforeLogout.setValue(new Event<>(r.data == null ? 0 : r.data)));
    }

    /** Sin cambios pendientes: borra los datos locales y sale. */
    public void logout() {
        loggingOut.setValue(true);
        auth.logout(r -> {
            loggingOut.setValue(false);
            loggedOut.setValue(new Event<>(true));
        });
    }

    /** Con cambios pendientes: los envía y solo sale si se enviaron todos. */
    public void syncAndLogout() {
        loggingOut.setValue(true);
        auth.syncAndLogout(r -> {
            loggingOut.setValue(false);
            if (r.data != null && r.data.loggedOut) {
                loggedOut.setValue(new Event<>(true));
            } else {
                AuthRepository.LogoutResult result = r.data != null ? r.data
                        : new AuthRepository.LogoutResult(false, -1, r.error);
                syncLogoutFailed.setValue(new Event<>(result));
            }
        });
    }

    /** Sale conservando los cambios pendientes en el dispositivo. */
    public void logoutKeepingData() {
        loggingOut.setValue(true);
        auth.logoutKeepingData(r -> {
            loggingOut.setValue(false);
            loggedOut.setValue(new Event<>(true));
        });
    }
}
