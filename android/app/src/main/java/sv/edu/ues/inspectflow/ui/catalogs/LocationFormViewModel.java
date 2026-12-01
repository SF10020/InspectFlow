package sv.edu.ues.inspectflow.ui.catalogs;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import sv.edu.ues.inspectflow.core.Event;
import sv.edu.ues.inspectflow.data.local.entity.LocationEntity;
import sv.edu.ues.inspectflow.data.repository.CatalogRepository;
import sv.edu.ues.inspectflow.di.ServiceLocator;

/** Alta/edición de una ubicación con su punto en el mapa (solo ADMIN). */
public class LocationFormViewModel extends ViewModel {

    private final CatalogRepository repository = ServiceLocator.get().catalogRepository();
    private final MutableLiveData<Boolean> ready = new MutableLiveData<>(false);
    private final MutableLiveData<Event<String>> errors = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> saved = new MutableLiveData<>();

    private boolean initialized;
    private String locationId;
    /** Ubicación existente (null si es nueva). */
    LocationEntity existing;
    /** El formulario ya se llenó con los datos existentes (no repetir al rotar la pantalla). */
    boolean formFilled;
    /** Punto marcado en el mapa (null si no hay). */
    Double latitude;
    Double longitude;

    public void init(String id) {
        if (initialized) {
            return;
        }
        initialized = true;
        locationId = id;
        if (id == null) {
            ready.setValue(true);
            return;
        }
        repository.getLocation(id, r -> {
            existing = r.data;
            if (existing != null) {
                latitude = existing.latitude;
                longitude = existing.longitude;
            }
            ready.setValue(true);
        });
    }

    public boolean isNew() {
        return locationId == null;
    }

    public LiveData<Boolean> ready() {
        return ready;
    }

    public LiveData<Event<String>> errors() {
        return errors;
    }

    public LiveData<Event<Boolean>> saved() {
        return saved;
    }

    public void save(String name, String address, String reference, String description) {
        repository.saveLocation(locationId, name, address, reference, description, latitude, longitude, r -> {
            if (r.isSuccess()) {
                saved.setValue(new Event<>(true));
            } else {
                errors.setValue(new Event<>(r.error));
            }
        });
    }
}
