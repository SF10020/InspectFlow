package sv.edu.ues.inspectflow.ui.templates;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.List;

import sv.edu.ues.inspectflow.data.local.model.TemplateRow;
import sv.edu.ues.inspectflow.di.ServiceLocator;

public class ChooseTemplateViewModel extends ViewModel {

    private final LiveData<List<TemplateRow>> templates = ServiceLocator.get().catalogRepository().observeTemplates();
    private final MutableLiveData<String> selected = new MutableLiveData<>();

    public LiveData<List<TemplateRow>> templates() {
        return templates;
    }

    public LiveData<String> selected() {
        return selected;
    }

    public void select(String templateId) {
        selected.setValue(templateId);
    }
}
