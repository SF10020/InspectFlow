package sv.edu.ues.inspectflow.ui.inspection;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.List;

import sv.edu.ues.inspectflow.core.Event;
import sv.edu.ues.inspectflow.core.OperationResult;
import sv.edu.ues.inspectflow.data.local.model.CheckpointRow;
import sv.edu.ues.inspectflow.data.local.model.IncidentRow;
import sv.edu.ues.inspectflow.data.local.model.InspectionRow;
import sv.edu.ues.inspectflow.data.repository.IncidentRepository;
import sv.edu.ues.inspectflow.data.repository.InspectionRepository;
import sv.edu.ues.inspectflow.di.ServiceLocator;
import sv.edu.ues.inspectflow.domain.AnswerResult;

/** Ejecución de una inspección: respuestas, observaciones, incidencias y finalización. */
public class InspectionViewModel extends ViewModel {

    public enum Action { COMPLETED, DELETED }

    private final InspectionRepository inspections = ServiceLocator.get().inspectionRepository();
    private final IncidentRepository incidents = ServiceLocator.get().incidentRepository();

    private String inspectionId;
    private LiveData<InspectionRow> row;
    private LiveData<List<IncidentRow>> incidentRows;
    private LiveData<List<CheckpointRow>> checkpoints;
    private String checkpointsTemplateId;

    private final MutableLiveData<Event<String>> messages = new MutableLiveData<>();
    private final MutableLiveData<Event<Action>> actions = new MutableLiveData<>();

    public void init(String id) {
        if (inspectionId != null) {
            return;
        }
        inspectionId = id;
        row = inspections.observeRow(id);
        incidentRows = incidents.observeByInspection(id);
    }

    public String inspectionId() {
        return inspectionId;
    }

    public LiveData<InspectionRow> row() {
        return row;
    }

    public LiveData<List<IncidentRow>> incidents() {
        return incidentRows;
    }

    /** Se crea una sola vez, cuando se conoce la plantilla de la inspección. */
    public LiveData<List<CheckpointRow>> checkpoints(String templateId) {
        if (checkpoints == null || !templateId.equals(checkpointsTemplateId)) {
            checkpointsTemplateId = templateId;
            checkpoints = inspections.observeCheckpoints(inspectionId, templateId);
        }
        return checkpoints;
    }

    public LiveData<Event<String>> messages() {
        return messages;
    }

    public LiveData<Event<Action>> actions() {
        return actions;
    }

    public void saveAnswer(String questionId, String result, String observation) {
        inspections.saveAnswer(inspectionId, questionId, result, observation, this::reportError);
    }

    public void clearAnswer(String questionId) {
        inspections.clearAnswer(inspectionId, questionId, this::reportError);
    }

    /** Casilla del mockup: marca "Cumple" o la desmarca si ya estaba en "Cumple". */
    public void quickToggle(CheckpointRow point) {
        if (AnswerResult.COMPLIES.equals(point.result)) {
            clearAnswer(point.questionId);
        } else {
            saveAnswer(point.questionId, AnswerResult.COMPLIES, point.observation);
        }
    }

    public void saveNotes(String notes) {
        inspections.updateNotes(inspectionId, notes, this::reportError);
    }

    public void complete() {
        inspections.complete(inspectionId, r -> {
            if (r.isSuccess()) {
                actions.setValue(new Event<>(Action.COMPLETED));
            } else {
                messages.setValue(new Event<>(r.error));
            }
        });
    }

    public void delete() {
        inspections.delete(inspectionId, r -> {
            if (r.isSuccess()) {
                actions.setValue(new Event<>(Action.DELETED));
            } else {
                messages.setValue(new Event<>(r.error));
            }
        });
    }

    public void toggleIncident(String incidentId) {
        incidents.toggleStatus(incidentId, this::reportError);
    }

    public void deleteIncident(String incidentId) {
        incidents.delete(incidentId, this::reportError);
    }

    private void reportError(OperationResult<Void> r) {
        if (!r.isSuccess()) {
            messages.setValue(new Event<>(r.error));
        }
    }
}
