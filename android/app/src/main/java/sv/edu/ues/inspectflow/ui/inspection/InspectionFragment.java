package sv.edu.ues.inspectflow.ui.inspection;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMapOptions;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;
import java.util.Objects;

import sv.edu.ues.inspectflow.R;
import sv.edu.ues.inspectflow.core.Formatters;
import sv.edu.ues.inspectflow.data.local.entity.InspectionEntity;
import sv.edu.ues.inspectflow.data.local.model.CheckpointRow;
import sv.edu.ues.inspectflow.data.local.model.IncidentRow;
import sv.edu.ues.inspectflow.data.local.model.InspectionRow;
import sv.edu.ues.inspectflow.data.session.SessionManager;
import sv.edu.ues.inspectflow.databinding.FragmentInspectionBinding;
import sv.edu.ues.inspectflow.databinding.ItemIncidentBinding;
import sv.edu.ues.inspectflow.di.ServiceLocator;
import sv.edu.ues.inspectflow.domain.AnswerResult;
import sv.edu.ues.inspectflow.domain.IncidentPriority;
import sv.edu.ues.inspectflow.domain.IncidentStatus;
import sv.edu.ues.inspectflow.domain.BusinessCalendar;
import sv.edu.ues.inspectflow.domain.GeoLocation;
import sv.edu.ues.inspectflow.domain.InspectionStatus;
import sv.edu.ues.inspectflow.domain.SyncState;
import sv.edu.ues.inspectflow.ui.common.MapsUtils;
import sv.edu.ues.inspectflow.ui.common.UiUtils;

/**
 * Módulos Inspecciones / Incidencias / Historial:
 * ejecución de la lista de verificación y, si la inspección está completada, su detalle de solo lectura.
 */
public class InspectionFragment extends Fragment implements AnswerBottomSheet.Listener {

    private FragmentInspectionBinding binding;
    private InspectionViewModel viewModel;
    private CheckpointAdapter adapter;
    private InspectionEntity current;
    private boolean readOnly;
    private String lastNotesSaved;
    /** Punto mostrado en la vista previa del mapa (para no redibujarlo en cada cambio). */
    private LatLng shownPoint;
    private static final String MAP_PREVIEW_TAG = "mapPreview";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentInspectionBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(InspectionViewModel.class);
        viewModel.init(requireArguments().getString("inspectionId"));

        binding.back.txtBack.setText(R.string.back_to_inspections);
        binding.back.getRoot().setOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());

        adapter = new CheckpointAdapter(new CheckpointAdapter.Listener() {
            @Override
            public void onOpen(CheckpointRow row) {
                AnswerBottomSheet.newInstance(row.questionId, row.text, row.result, row.observation, readOnly)
                        .show(getChildFragmentManager(), "answer");
            }

            @Override
            public void onQuickCheck(CheckpointRow row) {
                if (!readOnly) {
                    viewModel.quickToggle(row);
                }
            }
        });
        binding.recyclerCheckpoints.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerCheckpoints.setAdapter(adapter);

        binding.btnAddIncident.setOnClickListener(v -> openIncidentForm(null));
        binding.btnComplete.setOnClickListener(v -> confirmComplete());
        binding.btnDelete.setOnClickListener(v -> UiUtils.confirm(requireContext(), R.string.confirm_delete_title,
                getString(R.string.confirm_delete_message), R.string.action_delete, viewModel::delete));
        binding.inputNotes.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                saveNotesIfChanged();
            }
        });

        viewModel.row().observe(getViewLifecycleOwner(), this::renderInspection);
        viewModel.incidents().observe(getViewLifecycleOwner(), this::renderIncidents);
        viewModel.messages().observe(getViewLifecycleOwner(), event -> {
            String message = event.getIfNotHandled();
            if (message != null) {
                UiUtils.snackbar(binding.getRoot(), message);
            }
        });
        viewModel.actions().observe(getViewLifecycleOwner(), event -> {
            InspectionViewModel.Action action = event.getIfNotHandled();
            if (action == InspectionViewModel.Action.COMPLETED) {
                Bundle args = new Bundle();
                args.putString("inspectionId", viewModel.inspectionId());
                NavOptions options = new NavOptions.Builder().setPopUpTo(R.id.inspectionFragment, true).build();
                NavHostFragment.findNavController(this).navigate(R.id.inspectionCompletedFragment, args, options);
            } else if (action == InspectionViewModel.Action.DELETED) {
                NavHostFragment.findNavController(this).navigateUp();
            }
        });
    }

    /**
     * Punto de referencia, mapa (modo lite) y "Cómo llegar". Visible para ambos roles; el mapa
     * solo aparece si la ubicación tiene punto y la app tiene API key de Google Maps.
     */
    private void renderLocation(InspectionRow row) {
        if (row.locationReference != null) {
            binding.txtLocationReference.setText(getString(R.string.location_reference_value, row.locationReference));
            binding.txtLocationReference.setVisibility(View.VISIBLE);
        } else {
            binding.txtLocationReference.setVisibility(View.GONE);
        }

        String url = GeoLocation.directionsUrl(row.locationLatitude, row.locationLongitude, row.locationAddress);
        binding.btnDirections.setVisibility(url == null ? View.GONE : View.VISIBLE);
        binding.btnDirections.setOnClickListener(v -> openDirections(url));

        boolean hasPoint = GeoLocation.hasPoint(row.locationLatitude, row.locationLongitude)
                && GeoLocation.isValid(row.locationLatitude, row.locationLongitude);
        if (!hasPoint || !MapsUtils.isMapEnabled()) {
            binding.mapPreviewContainer.setVisibility(View.GONE);
            return;
        }
        binding.mapPreviewContainer.setVisibility(View.VISIBLE);
        LatLng point = new LatLng(row.locationLatitude, row.locationLongitude);
        if (point.equals(shownPoint)) {
            return;
        }
        shownPoint = point;
        SupportMapFragment fragment =
                (SupportMapFragment) getChildFragmentManager().findFragmentByTag(MAP_PREVIEW_TAG);
        if (fragment == null) {
            // Modo lite: imagen ligera del mapa, sin gestos (adecuada dentro de una lista que se desplaza).
            fragment = SupportMapFragment.newInstance(new GoogleMapOptions().liteMode(true).mapToolbarEnabled(false));
            getChildFragmentManager().beginTransaction()
                    .replace(R.id.mapPreviewContainer, fragment, MAP_PREVIEW_TAG)
                    .commitNow();
        }
        String name = row.locationName;
        fragment.getMapAsync(map -> {
            map.clear();
            map.addMarker(new MarkerOptions().position(point).title(name));
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(point, 15f));
            map.setOnMapClickListener(ll -> openDirections(url));
        });
    }

    private void openDirections(String url) {
        if (!MapsUtils.open(requireContext(), url)) {
            UiUtils.snackbar(binding.getRoot(), getString(R.string.maps_app_missing));
        }
    }

    private void renderInspection(InspectionRow row) {
        if (row == null) {
            // Eliminada (localmente o por sincronización)
            return;
        }
        boolean firstLoad = current == null;
        current = row.inspection;
        SessionManager session = ServiceLocator.get().session();
        boolean completed = InspectionStatus.COMPLETED.equals(current.status);
        // Solo el inspector asignado ejecuta; el ADMIN la ve en modo de supervisión.
        boolean assignee = Objects.equals(current.assignedToId, session.getUserId());
        readOnly = completed || !assignee;
        adapter.setReadOnly(readOnly);

        binding.txtTitle.setText(current.name);
        UiUtils.bindInspectionStatus(binding.txtStatus, current);
        binding.txtAssignee.setText(getString(R.string.assigned_suffix,
                row.assigneeName != null ? row.assigneeName : getString(R.string.unassigned)));
        binding.txtSchedule.setText(Formatters.dateTime(current.scheduledAt));
        renderScheduleStatus();
        String location = row.locationName == null ? "" : row.locationName;
        if (row.locationAddress != null) {
            location += ", " + row.locationAddress;
        }
        binding.txtLocation.setText(location);
        renderLocation(row);
        String template = row.templateName == null ? "" : row.templateName;
        if (row.categoryName != null) {
            template += " • " + row.categoryName;
        }
        binding.txtTemplate.setText(template);
        renderSyncState();

        binding.txtProgress.setText(current.progress + "%");
        binding.progressBar.setProgressCompat(current.progress, true);
        binding.txtCompliance.setText(getString(R.string.compliance_value, current.compliance));

        binding.txtReadOnly.setVisibility(readOnly ? View.VISIBLE : View.GONE);
        if (completed) {
            binding.txtReadOnly.setText(R.string.read_only_completed);
            binding.txtReadOnly.setBackgroundResource(R.drawable.bg_banner_success);
            binding.txtReadOnly.setTextColor(UiUtils.color(requireContext(), R.color.success_banner_fg));
        } else if (!assignee) {
            binding.txtReadOnly.setText(R.string.supervision_read_only);
            binding.txtReadOnly.setBackgroundResource(R.drawable.bg_banner_warning);
            binding.txtReadOnly.setTextColor(UiUtils.color(requireContext(), R.color.warning_fg));
        }
        binding.btnComplete.setVisibility(readOnly ? View.GONE : View.VISIBLE);
        binding.btnAddIncident.setVisibility(readOnly ? View.GONE : View.VISIBLE);
        binding.txtCheckpointsHint.setVisibility(readOnly ? View.GONE : View.VISIBLE);
        binding.inputNotes.setEnabled(!readOnly);
        if (!binding.inputNotes.hasFocus()) {
            String notes = current.generalNotes == null ? "" : current.generalNotes;
            if (!notes.equals(UiUtils.text(binding.inputNotes))) {
                binding.inputNotes.setText(notes);
            }
            lastNotesSaved = notes;
        }

        // Eliminar (y liberar el cupo del día) es exclusivo del ADMIN.
        binding.btnDelete.setVisibility(session.isAdmin() ? View.VISIBLE : View.GONE);

        if (firstLoad) {
            viewModel.checkpoints(current.templateId).observe(getViewLifecycleOwner(), this::renderCheckpoints);
        }
    }

    /** Vencida (aún puede completarse) o completada después de la fecha programada. */
    private void renderScheduleStatus() {
        long now = System.currentTimeMillis();
        String day = Formatters.shortDate(current.scheduledAt);
        if (BusinessCalendar.isOverdue(current.status, current.scheduledAt, now)) {
            binding.txtScheduleStatus.setText(getString(R.string.overdue_detail, day,
                    (int) BusinessCalendar.daysLate(current.scheduledAt, now)));
            binding.txtScheduleStatus.setVisibility(View.VISIBLE);
        } else if (BusinessCalendar.isCompletedLate(current.status, current.scheduledAt, current.completedAt)) {
            binding.txtScheduleStatus.setText(getString(R.string.completed_late_detail,
                    Formatters.shortDate(current.completedAt),
                    (int) BusinessCalendar.daysLate(current.scheduledAt, current.completedAt)));
            binding.txtScheduleStatus.setVisibility(View.VISIBLE);
        } else {
            binding.txtScheduleStatus.setVisibility(View.GONE);
        }
    }

    private void renderSyncState() {
        int color;
        String text;
        if (SyncState.SYNCED.equals(current.syncState)) {
            text = getString(R.string.sync_state_synced);
            color = R.color.done_fg;
        } else if (SyncState.ERROR.equals(current.syncState)) {
            text = getString(R.string.sync_state_error, String.valueOf(current.syncError));
            color = R.color.error_fg;
        } else {
            text = getString(R.string.sync_state_pending);
            color = R.color.warning_fg;
        }
        binding.txtSyncState.setText(text);
        binding.txtSyncState.setTextColor(UiUtils.color(requireContext(), color));
    }

    private void renderCheckpoints(List<CheckpointRow> points) {
        adapter.submitList(points);
        binding.txtCheckpointsTitle.setText(getString(R.string.checkpoints_title, points.size()));
        int ok = 0;
        int fail = 0;
        int na = 0;
        for (CheckpointRow p : points) {
            if (AnswerResult.COMPLIES.equals(p.result)) {
                ok++;
            } else if (AnswerResult.NOT_COMPLIES.equals(p.result)) {
                fail++;
            } else if (AnswerResult.NOT_APPLICABLE.equals(p.result)) {
                na++;
            }
        }
        binding.txtResultsSummary.setText(getString(R.string.summary_results, ok, fail, na));
    }

    private void renderIncidents(List<IncidentRow> incidents) {
        binding.containerIncidents.removeAllViews();
        binding.txtIncidentsTitle.setText(getString(R.string.incidents_title, incidents.size()));
        binding.txtNoIncidents.setVisibility(incidents.isEmpty() ? View.VISIBLE : View.GONE);
        LayoutInflater inflater = getLayoutInflater();
        for (IncidentRow row : incidents) {
            ItemIncidentBinding b = ItemIncidentBinding.inflate(inflater, binding.containerIncidents, false);
            b.txtDescription.setText(row.incident.description);
            String priority = priorityLabel(row.incident.priority);
            String point = row.questionText != null ? row.questionText : getString(R.string.general_incident);
            b.txtMeta.setText(priority + " • " + point + " • " + Formatters.relativeDay(row.incident.createdAt));
            UiUtils.tintBackground(b.priorityDot, UiUtils.color(requireContext(), priorityColor(row.incident.priority)));
            boolean open = IncidentStatus.OPEN.equals(row.incident.status);
            UiUtils.bindChip(b.txtStatus, getString(open ? R.string.incident_open : R.string.incident_resolved),
                    open ? R.drawable.bg_chip_error : R.drawable.bg_chip_done,
                    open ? R.color.error_fg : R.color.done_fg);
            b.imgSyncPending.setVisibility(SyncState.SYNCED.equals(row.incident.syncState) ? View.GONE : View.VISIBLE);
            b.getRoot().setOnClickListener(v -> showIncidentActions(row, open));
            binding.containerIncidents.addView(b.getRoot());
        }
    }

    private void showIncidentActions(IncidentRow row, boolean open) {
        String toggle = getString(open ? R.string.action_mark_resolved : R.string.action_mark_open);
        // El ADMIN puede dar seguimiento (resolver/reabrir y eliminar) aunque no ejecute la inspección.
        boolean admin = ServiceLocator.get().session().isAdmin();
        CharSequence[] options = readOnly && !admin
                ? new CharSequence[]{toggle}
                : new CharSequence[]{toggle, getString(R.string.action_delete)};
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(row.incident.description)
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        viewModel.toggleIncident(row.incident.id);
                    } else {
                        viewModel.deleteIncident(row.incident.id);
                    }
                })
                .show();
    }

    private String priorityLabel(String priority) {
        if (IncidentPriority.HIGH.equals(priority)) {
            return getString(R.string.priority_high);
        }
        if (IncidentPriority.LOW.equals(priority)) {
            return getString(R.string.priority_low);
        }
        return getString(R.string.priority_medium);
    }

    private static int priorityColor(String priority) {
        if (IncidentPriority.HIGH.equals(priority)) {
            return R.color.priority_high;
        }
        if (IncidentPriority.LOW.equals(priority)) {
            return R.color.priority_low;
        }
        return R.color.priority_medium;
    }

    private void confirmComplete() {
        saveNotesIfChanged();
        int compliance = current != null ? current.compliance : 0;
        UiUtils.confirm(requireContext(), R.string.confirm_complete_title,
                getString(R.string.confirm_complete_message, compliance), R.string.action_complete,
                viewModel::complete);
    }

    private void openIncidentForm(@Nullable String questionId) {
        Bundle args = new Bundle();
        args.putString("inspectionId", viewModel.inspectionId());
        args.putString("questionId", questionId);
        NavHostFragment.findNavController(this).navigate(R.id.incidentFormFragment, args);
    }

    private void saveNotesIfChanged() {
        if (binding == null || readOnly || current == null) {
            return;
        }
        String notes = UiUtils.text(binding.inputNotes);
        if (!notes.equals(lastNotesSaved == null ? "" : lastNotesSaved)) {
            lastNotesSaved = notes;
            viewModel.saveNotes(notes);
        }
    }

    // ---- AnswerBottomSheet.Listener ----

    @Override
    public void onSaveAnswer(String questionId, String result, String observation) {
        viewModel.saveAnswer(questionId, result, observation);
    }

    @Override
    public void onClearAnswer(String questionId) {
        viewModel.clearAnswer(questionId);
    }

    @Override
    public void onIncidentForQuestion(String questionId) {
        openIncidentForm(questionId);
    }

    @Override
    public void onPause() {
        super.onPause();
        saveNotesIfChanged();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        current = null;
        shownPoint = null;
    }
}
