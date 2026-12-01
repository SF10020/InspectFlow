package sv.edu.ues.inspectflow.ui.inspections;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

/**
 * Filtro compartido de la lista de inspecciones (solo ADMIN): permite que el dashboard abra la
 * lista ya filtrada por un inspector. {@code null} = todos los inspectores.
 */
public final class InspectionFilters {

    private static final MutableLiveData<String> INSPECTOR_ID = new MutableLiveData<>(null);

    private InspectionFilters() {
    }

    public static LiveData<String> inspectorId() {
        return INSPECTOR_ID;
    }

    public static void setInspector(String inspectorId) {
        INSPECTOR_ID.setValue(inspectorId);
    }

    private static InspectionsViewModel.Tab requestedTab;

    /** Pestaña que la lista debe mostrar la próxima vez que se abra (p. ej. "Vencidas"). */
    public static void requestTab(InspectionsViewModel.Tab tab) {
        requestedTab = tab;
    }

    static InspectionsViewModel.Tab consumeRequestedTab() {
        InspectionsViewModel.Tab tab = requestedTab;
        requestedTab = null;
        return tab;
    }
}
