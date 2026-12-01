package sv.edu.ues.inspectflow.ui.inspections;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import sv.edu.ues.inspectflow.data.local.entity.UserEntity;
import sv.edu.ues.inspectflow.data.local.model.InspectionRow;
import sv.edu.ues.inspectflow.di.ServiceLocator;
import sv.edu.ues.inspectflow.domain.BusinessCalendar;
import sv.edu.ues.inspectflow.domain.InspectionStatus;

/**
 * Lista de inspecciones. El repositorio ya entrega solo lo que el rol puede ver (INSPECTOR: las
 * suyas; ADMIN: todas). Pestañas: Pendientes (pendientes y en progreso dentro de plazo),
 * Vencidas (no completadas con el día programado ya terminado) y Completadas (historial).
 */
public class InspectionsViewModel extends ViewModel {

    public enum Tab { ACTIVE, OVERDUE, COMPLETED }

    /** Conteos por pestaña (después de aplicar el filtro por inspector). */
    public static class Counts {
        public int active;
        public int overdue;
        public int completed;
    }

    private final boolean admin = ServiceLocator.get().session().isAdmin();
    private final LiveData<List<InspectionRow>> rows = ServiceLocator.get().inspectionRepository().observeRows();
    private final LiveData<List<UserEntity>> inspectors = ServiceLocator.get().catalogRepository().observeInspectors();
    private final MutableLiveData<Tab> tab = new MutableLiveData<>(Tab.ACTIVE);
    private final MutableLiveData<String> query = new MutableLiveData<>("");
    private final MediatorLiveData<List<InspectionRow>> filtered = new MediatorLiveData<>();
    private final MutableLiveData<Counts> counts = new MutableLiveData<>();

    public InspectionsViewModel() {
        filtered.addSource(rows, r -> apply());
        filtered.addSource(tab, v -> apply());
        filtered.addSource(query, q -> apply());
        filtered.addSource(InspectionFilters.inspectorId(), id -> apply());
    }

    public boolean isAdmin() {
        return admin;
    }

    public LiveData<List<InspectionRow>> filtered() {
        return filtered;
    }

    public LiveData<Counts> counts() {
        return counts;
    }

    public LiveData<List<UserEntity>> inspectors() {
        return inspectors;
    }

    public LiveData<Tab> tab() {
        return tab;
    }

    public void setTab(Tab value) {
        tab.setValue(value);
    }

    public void setQuery(String value) {
        query.setValue(value == null ? "" : value.trim());
    }

    public boolean hasQuery() {
        String q = query.getValue();
        return q != null && !q.isEmpty();
    }

    /** Vuelve a evaluar los estados calculados (p. ej. al volver a la pantalla después de medianoche). */
    public void refresh() {
        apply();
    }

    public static Tab tabOf(InspectionRow row, long now) {
        if (InspectionStatus.COMPLETED.equals(row.inspection.status)) {
            return Tab.COMPLETED;
        }
        return BusinessCalendar.isOverdue(row.inspection.status, row.inspection.scheduledAt, now)
                ? Tab.OVERDUE : Tab.ACTIVE;
    }

    private void apply() {
        List<InspectionRow> all = rows.getValue();
        if (all == null) {
            return;
        }
        long now = System.currentTimeMillis();
        Tab selected = tab.getValue() == null ? Tab.ACTIVE : tab.getValue();
        String inspector = admin ? InspectionFilters.inspectorId().getValue() : null;
        String q = query.getValue() == null ? "" : query.getValue().toLowerCase(Locale.ROOT);
        Counts c = new Counts();
        List<InspectionRow> result = new ArrayList<>();
        for (InspectionRow row : all) {
            if (inspector != null && !inspector.equals(row.inspection.assignedToId)) {
                continue;
            }
            Tab rowTab = tabOf(row, now);
            if (rowTab == Tab.COMPLETED) {
                c.completed++;
            } else if (rowTab == Tab.OVERDUE) {
                c.overdue++;
            } else {
                c.active++;
            }
            if (rowTab != selected) {
                continue;
            }
            if (!q.isEmpty() && !matches(row, q)) {
                continue;
            }
            result.add(row);
        }
        if (selected == Tab.COMPLETED) {
            // Historial: lo más reciente primero
            result.sort((a, b) -> Long.compare(b.inspection.scheduledAt, a.inspection.scheduledAt));
        } else {
            // Pendientes y vencidas: por fecha programada (las más atrasadas / próximas primero)
            result.sort((a, b) -> Long.compare(a.inspection.scheduledAt, b.inspection.scheduledAt));
        }
        counts.setValue(c);
        filtered.setValue(result);
    }

    private static boolean matches(InspectionRow row, String q) {
        return contains(row.inspection.name, q) || contains(row.locationName, q)
                || contains(row.assigneeName, q) || contains(row.templateName, q);
    }

    private static boolean contains(String value, String q) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(q);
    }
}
