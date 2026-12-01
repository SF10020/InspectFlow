package sv.edu.ues.inspectflow.ui.catalogs;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.ArrayList;
import java.util.List;

import sv.edu.ues.inspectflow.core.Event;
import sv.edu.ues.inspectflow.core.OperationResult;
import sv.edu.ues.inspectflow.data.local.entity.CategoryEntity;
import sv.edu.ues.inspectflow.data.local.entity.QuestionEntity;
import sv.edu.ues.inspectflow.data.repository.CatalogRepository;
import sv.edu.ues.inspectflow.di.ServiceLocator;

/** Formulario de plantilla con sus puntos de control (solo ADMIN). */
public class TemplateFormViewModel extends ViewModel {

    private final CatalogRepository repository = ServiceLocator.get().catalogRepository();
    private final MutableLiveData<Boolean> loaded = new MutableLiveData<>(false);
    private final MutableLiveData<Event<OperationResult<Void>>> result = new MutableLiveData<>();

    public String templateId;
    public String name = "";
    public String description = "";
    public String categoryId;
    public String minutes = "10";
    public final List<CatalogRepository.QuestionDraft> drafts = new ArrayList<>();
    private boolean started;

    public void init(String templateId) {
        if (started) {
            return;
        }
        started = true;
        this.templateId = templateId;
        if (templateId == null) {
            drafts.add(new CatalogRepository.QuestionDraft(null, "", true));
            loaded.setValue(true);
            return;
        }
        repository.getTemplateDetail(templateId, r -> {
            if (r.data != null) {
                name = r.data.template.name;
                description = r.data.template.description == null ? "" : r.data.template.description;
                categoryId = r.data.template.categoryId;
                minutes = String.valueOf(r.data.template.estimatedMinutes);
                for (QuestionEntity q : r.data.questions) {
                    drafts.add(new CatalogRepository.QuestionDraft(q.id, q.text, q.required));
                }
            }
            if (drafts.isEmpty()) {
                drafts.add(new CatalogRepository.QuestionDraft(null, "", true));
            }
            loaded.setValue(true);
        });
    }

    public LiveData<Boolean> loaded() {
        return loaded;
    }

    public LiveData<List<CategoryEntity>> categories() {
        return repository.observeCategories();
    }

    public LiveData<Event<OperationResult<Void>>> result() {
        return result;
    }

    public void save(int estimatedMinutes) {
        repository.saveTemplate(templateId, name, description, categoryId, estimatedMinutes,
                new ArrayList<>(drafts), r -> result.setValue(new Event<>(r)));
    }

    public void delete() {
        repository.deleteTemplate(templateId, r -> result.setValue(new Event<>(r)));
    }
}
