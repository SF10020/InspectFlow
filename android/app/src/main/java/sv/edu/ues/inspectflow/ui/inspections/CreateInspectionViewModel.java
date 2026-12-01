package sv.edu.ues.inspectflow.ui.inspections;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import sv.edu.ues.inspectflow.core.Event;
import sv.edu.ues.inspectflow.core.OperationResult;
import sv.edu.ues.inspectflow.data.local.entity.LocationEntity;
import sv.edu.ues.inspectflow.data.local.entity.UserEntity;
import sv.edu.ues.inspectflow.data.local.model.TemplateRow;
import sv.edu.ues.inspectflow.data.repository.CatalogRepository;
import sv.edu.ues.inspectflow.data.repository.InspectionRepository;
import sv.edu.ues.inspectflow.di.ServiceLocator;
import sv.edu.ues.inspectflow.domain.BusinessCalendar;

/** Estado del formulario "Crear Inspección" (sobrevive a rotaciones). */
public class CreateInspectionViewModel extends ViewModel {

    private final CatalogRepository catalogs = ServiceLocator.get().catalogRepository();
    private final InspectionRepository inspections = ServiceLocator.get().inspectionRepository();

    private final MutableLiveData<TemplateRow> template = new MutableLiveData<>();
    private final MutableLiveData<Event<OperationResult<String>>> saved = new MutableLiveData<>();
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);
    private boolean templateRequested;

    public String templateId;
    public String locationId;
    public String inspectorId;
    public LocalDate date;
    public LocalTime time;

    public void init(String templateId) {
        this.templateId = templateId;
        if (!templateRequested) {
            templateRequested = true;
            catalogs.getTemplateRow(templateId, r -> template.setValue(r.data));
        }
        // Ya no se preselecciona al usuario actual: el ADMIN no puede recibir inspecciones.
    }

    public LiveData<TemplateRow> template() {
        return template;
    }

    public LiveData<List<LocationEntity>> locations() {
        return catalogs.observeLocations();
    }

    /** Solo usuarios activos con rol INSPECTOR. */
    public LiveData<List<UserEntity>> users() {
        return catalogs.observeInspectors();
    }

    private final MutableLiveData<Integer> sameDayCount = new MutableLiveData<>();

    /** Inspecciones que el inspector seleccionado ya tiene en la fecha elegida (null si falta un dato). */
    public LiveData<Integer> sameDayCount() {
        return sameDayCount;
    }

    public void refreshCapacity() {
        if (inspectorId == null || date == null) {
            sameDayCount.setValue(null);
            return;
        }
        inspections.countForInspectorOnDay(inspectorId, scheduledAt(), r -> sameDayCount.setValue(r.data));
    }

    /** Fecha y hora en la zona horaria de la operación (la misma que validan Firestore y la API). */
    private long scheduledAt() {
        LocalTime t = time != null ? time : LocalTime.of(9, 0);
        return date.atTime(t).atZone(BusinessCalendar.ZONE).toInstant().toEpochMilli();
    }

    public LiveData<Boolean> saving() {
        return saving;
    }

    public LiveData<Event<OperationResult<String>>> saved() {
        return saved;
    }

    public void save(String name) {
        saving.setValue(true);
        inspections.create(name, templateId, locationId, inspectorId, scheduledAt(), r -> {
            saving.setValue(false);
            saved.setValue(new Event<>(r));
        });
    }
}
