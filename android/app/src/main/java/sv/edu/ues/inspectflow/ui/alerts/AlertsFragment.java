package sv.edu.ues.inspectflow.ui.alerts;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import sv.edu.ues.inspectflow.R;
import sv.edu.ues.inspectflow.core.Formatters;
import sv.edu.ues.inspectflow.data.local.model.InspectionRow;
import sv.edu.ues.inspectflow.data.local.model.SyncCounts;
import sv.edu.ues.inspectflow.databinding.FragmentAlertsBinding;
import sv.edu.ues.inspectflow.databinding.ItemAlertBinding;
import sv.edu.ues.inspectflow.di.ServiceLocator;
import sv.edu.ues.inspectflow.domain.BusinessCalendar;
import sv.edu.ues.inspectflow.domain.InspectionStatus;
import sv.edu.ues.inspectflow.ui.common.UiUtils;
import sv.edu.ues.inspectflow.ui.main.MainActivity;

/**
 * Notificaciones dentro de la app (las notificaciones push están fuera del alcance):
 * errores/pendientes de sincronización e inspecciones vencidas o programadas para hoy.
 */
public class AlertsFragment extends Fragment {

    private FragmentAlertsBinding binding;
    private List<InspectionRow> rows = new ArrayList<>();
    private SyncCounts counts;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAlertsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        binding.back.txtBack.setText(R.string.back);
        binding.back.getRoot().setOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        ServiceLocator.get().inspectionRepository().observeRows().observe(getViewLifecycleOwner(), list -> {
            rows = list;
            render();
        });
        ServiceLocator.get().syncRepository().observeCounts().observe(getViewLifecycleOwner(), c -> {
            counts = c;
            render();
        });
    }

    private void render() {
        binding.containerAlerts.removeAllViews();
        int total = 0;
        if (counts != null && counts.errors > 0) {
            addAlert(R.drawable.ic_error_outline, R.color.error_fg,
                    getString(R.string.alert_sync_errors, counts.errors), getString(R.string.alert_sync_errors_msg),
                    v -> ((MainActivity) requireActivity()).selectTab(R.id.syncFragment));
            total++;
        }
        if (counts != null && counts.pending > 0) {
            addAlert(R.drawable.ic_cloud_upload, R.color.warning_fg,
                    getString(R.string.alert_pending_changes, counts.pending),
                    getString(R.string.alert_pending_changes_msg),
                    v -> ((MainActivity) requireActivity()).selectTab(R.id.syncFragment));
            total++;
        }
        // Mismo criterio de día que las reglas de negocio (zona horaria de la operación).
        LocalDate today = BusinessCalendar.today(System.currentTimeMillis());
        long startToday = BusinessCalendar.startOfDay(today);
        long startTomorrow = BusinessCalendar.startOfDay(today.plusDays(1));
        for (InspectionRow row : rows) {
            if (InspectionStatus.COMPLETED.equals(row.inspection.status)) {
                continue;
            }
            long at = row.inspection.scheduledAt;
            String id = row.inspection.id;
            if (at < startToday) {
                addAlert(R.drawable.ic_warning, R.color.error_fg,
                        getString(R.string.alert_overdue, row.inspection.name),
                        Formatters.dateTime(at) + " • " + (row.locationName == null ? "" : row.locationName),
                        v -> openInspection(id));
                total++;
            } else if (at < startTomorrow) {
                addAlert(R.drawable.ic_schedule, R.color.progress_fg,
                        getString(R.string.alert_today, row.inspection.name),
                        Formatters.time(at) + " • " + (row.locationName == null ? "" : row.locationName),
                        v -> openInspection(id));
                total++;
            }
        }
        binding.txtEmpty.setVisibility(total == 0 ? View.VISIBLE : View.GONE);
    }

    private void addAlert(int icon, int color, String title, String message, View.OnClickListener onClick) {
        ItemAlertBinding b = ItemAlertBinding.inflate(getLayoutInflater(), binding.containerAlerts, false);
        b.imgIcon.setImageResource(icon);
        b.imgIcon.setImageTintList(ColorStateList.valueOf(UiUtils.color(requireContext(), color)));
        b.txtTitle.setText(title);
        b.txtMessage.setText(message);
        b.getRoot().setOnClickListener(onClick);
        binding.containerAlerts.addView(b.getRoot());
    }

    private void openInspection(String id) {
        Bundle args = new Bundle();
        args.putString("inspectionId", id);
        NavHostFragment.findNavController(this).navigate(R.id.inspectionFragment, args);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
