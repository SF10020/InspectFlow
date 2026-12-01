package sv.edu.ues.inspectflow.ui.dashboard;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import sv.edu.ues.inspectflow.R;
import sv.edu.ues.inspectflow.core.Formatters;
import sv.edu.ues.inspectflow.core.OperationResult;
import sv.edu.ues.inspectflow.data.local.entity.UserEntity;
import sv.edu.ues.inspectflow.data.local.model.ActivityItem;
import sv.edu.ues.inspectflow.data.local.model.InspectionRow;
import sv.edu.ues.inspectflow.data.local.model.SyncCounts;
import sv.edu.ues.inspectflow.databinding.FragmentDashboardBinding;
import sv.edu.ues.inspectflow.databinding.ItemActivityBinding;
import sv.edu.ues.inspectflow.databinding.ItemDayLoadBinding;
import sv.edu.ues.inspectflow.databinding.ItemInspectionBinding;
import sv.edu.ues.inspectflow.databinding.ItemWorkloadBinding;
import sv.edu.ues.inspectflow.di.ServiceLocator;
import sv.edu.ues.inspectflow.domain.BusinessCalendar;
import sv.edu.ues.inspectflow.domain.InspectionStatus;
import sv.edu.ues.inspectflow.domain.WorkloadSummary;
import sv.edu.ues.inspectflow.ui.common.InspectionCardBinder;
import sv.edu.ues.inspectflow.ui.common.UiUtils;
import sv.edu.ues.inspectflow.ui.inspections.InspectionFilters;
import sv.edu.ues.inspectflow.ui.inspections.InspectionsViewModel;
import sv.edu.ues.inspectflow.ui.main.MainActivity;

/** Pantalla principal: resumen por estado, próximas inspecciones y actividad reciente. */
public class DashboardFragment extends Fragment {

    private static final int MAX_UPCOMING = 3;

    private FragmentDashboardBinding binding;
    private DashboardViewModel viewModel;
    private boolean hasOverdue;
    private boolean hasSyncErrors;
    private List<InspectionRow> lastRows = new ArrayList<>();
    private List<UserEntity> inspectors = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentDashboardBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(DashboardViewModel.class);
        String name = ServiceLocator.get().session().getUserName();
        binding.txtGreeting.setText(getString(R.string.greeting, Formatters.firstName(name)));
        binding.txtDate.setText(Formatters.longDate(System.currentTimeMillis()));

        binding.btnAlerts.setOnClickListener(v -> navigate(R.id.alertsFragment, null));
        binding.btnCreateFirst.setOnClickListener(v -> navigate(R.id.chooseTemplateFragment, null));
        boolean admin = viewModel.isAdmin();
        // El INSPECTOR no crea inspecciones: su estado vacío explica que se las asignará el ADMIN.
        binding.btnCreateFirst.setVisibility(admin ? View.VISIBLE : View.GONE);
        binding.txtEmptyTitle.setText(admin ? R.string.empty_dashboard_title : R.string.empty_dashboard_title_inspector);
        binding.txtEmptyMessage.setText(admin ? R.string.empty_dashboard_message
                : R.string.empty_dashboard_message_inspector);
        if (admin) {
            viewModel.inspectors().observe(getViewLifecycleOwner(), list -> {
                inspectors = list == null ? new ArrayList<>() : list;
                renderAdminSections();
            });
        }
        binding.btnSeeAll.setOnClickListener(v -> ((MainActivity) requireActivity()).selectTab(R.id.inspectionsFragment));

        binding.swipeRefresh.setColorSchemeResources(R.color.accent_text);
        binding.swipeRefresh.setProgressBackgroundColorSchemeResource(R.color.surface);
        binding.swipeRefresh.setOnRefreshListener(viewModel::syncNow);

        viewModel.rows().observe(getViewLifecycleOwner(), this::renderRows);
        viewModel.activity().observe(getViewLifecycleOwner(), this::renderActivity);
        viewModel.syncCounts().observe(getViewLifecycleOwner(), this::renderAlertsBadge);
        viewModel.syncResult().observe(getViewLifecycleOwner(), event -> {
            OperationResult<String> r = event.getIfNotHandled();
            if (r != null) {
                binding.swipeRefresh.setRefreshing(false);
                UiUtils.snackbar(binding.getRoot(), r.isSuccess() ? r.data : r.error);
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        // "Vencida" depende de la fecha actual: se recalcula al volver a la pantalla.
        if (binding != null && viewModel.rows().getValue() != null) {
            renderRows(viewModel.rows().getValue());
        }
    }

    private void renderRows(List<InspectionRow> rows) {
        lastRows = rows;
        long now = System.currentTimeMillis();
        WorkloadSummary summary = WorkloadSummary.compute(toItems(rows), new ArrayList<>(), now);
        hasOverdue = summary.totals.overdue > 0;
        List<InspectionRow> upcoming = new ArrayList<>();
        for (InspectionRow row : rows) {
            if (!InspectionStatus.COMPLETED.equals(row.inspection.status)) {
                upcoming.add(row);
            }
        }
        UiUtils.bindTile(binding.tilePending, summary.totals.pending, R.string.status_pending_plural,
                R.drawable.bg_tile_pending, R.color.pending_fg);
        UiUtils.bindTile(binding.tileProgress, summary.totals.inProgress, R.string.status_in_progress_plural,
                R.drawable.bg_tile_progress, R.color.progress_fg);
        UiUtils.bindTile(binding.tileDone, summary.totals.completed, R.string.status_completed_plural,
                R.drawable.bg_tile_done, R.color.done_fg);
        UiUtils.bindTile(binding.tileOverdue, summary.totals.overdue, R.string.status_overdue_plural,
                R.drawable.bg_tile_error, R.color.error_fg);
        UiUtils.bindTile(binding.tileTotal, summary.totals.total(), R.string.total_label,
                R.drawable.bg_tile_neutral, R.color.neutral_fg);
        binding.tileOverdue.getRoot().setOnClickListener(v -> {
            InspectionFilters.requestTab(InspectionsViewModel.Tab.OVERDUE);
            ((MainActivity) requireActivity()).selectTab(R.id.inspectionsFragment);
        });
        renderAdminSections();

        boolean empty = rows.isEmpty();
        binding.cardEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.sectionUpcoming.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.sectionActivity.setVisibility(empty ? View.GONE : View.VISIBLE);

        // Próximas: pendientes / en progreso ordenadas por fecha programada
        upcoming.sort((a, b) -> Long.compare(a.inspection.scheduledAt, b.inspection.scheduledAt));
        binding.containerUpcoming.removeAllViews();
        LayoutInflater inflater = getLayoutInflater();
        for (int i = 0; i < Math.min(MAX_UPCOMING, upcoming.size()); i++) {
            InspectionRow row = upcoming.get(i);
            ItemInspectionBinding item = ItemInspectionBinding.inflate(inflater, binding.containerUpcoming, false);
            InspectionCardBinder.bind(item, row, true);
            item.getRoot().setOnClickListener(v -> openInspection(row.inspection.id));
            binding.containerUpcoming.addView(item.getRoot());
        }
        binding.txtNoUpcoming.setVisibility(upcoming.isEmpty() ? View.VISIBLE : View.GONE);
        refreshBadge();
        viewModel.refreshActivity();
    }

    private static List<WorkloadSummary.Item> toItems(List<InspectionRow> rows) {
        List<WorkloadSummary.Item> items = new ArrayList<>();
        for (InspectionRow row : rows) {
            items.add(new WorkloadSummary.Item(row.inspection.assignedToId, row.inspection.status,
                    row.inspection.scheduledAt));
        }
        return items;
    }

    /** ADMIN: carga por inspector y programación de los próximos días. */
    private void renderAdminSections() {
        boolean admin = viewModel.isAdmin();
        binding.sectionWorkload.setVisibility(admin ? View.VISIBLE : View.GONE);
        binding.sectionByDate.setVisibility(admin ? View.VISIBLE : View.GONE);
        if (!admin) {
            return;
        }
        List<String> ids = new ArrayList<>();
        for (UserEntity u : inspectors) {
            ids.add(u.id);
        }
        WorkloadSummary summary = WorkloadSummary.compute(toItems(lastRows), ids, System.currentTimeMillis());
        LayoutInflater inflater = getLayoutInflater();

        binding.containerWorkload.removeAllViews();
        if (inspectors.isEmpty()) {
            ItemActivityBinding empty = ItemActivityBinding.inflate(inflater, binding.containerWorkload, false);
            empty.txtMessage.setText(R.string.no_inspectors);
            empty.dot.setVisibility(View.INVISIBLE);
            binding.containerWorkload.addView(empty.getRoot());
        }
        int max = BusinessCalendar.MAX_PER_INSPECTOR_PER_DAY;
        for (int i = 0; i < inspectors.size(); i++) {
            UserEntity inspector = inspectors.get(i);
            WorkloadSummary.Counts c = summary.byInspector.get(inspector.id);
            ItemWorkloadBinding b = ItemWorkloadBinding.inflate(inflater, binding.containerWorkload, false);
            b.txtName.setText(inspector.fullName);
            b.txtCounts.setText(getString(R.string.workload_counts, c.pending, c.inProgress, c.overdue, c.completed));
            boolean full = c.today >= max;
            UiUtils.bindChip(b.txtToday, getString(R.string.workload_today, c.today, max),
                    full ? R.drawable.bg_chip_error : R.drawable.bg_chip_neutral,
                    full ? R.color.error_fg : R.color.neutral_fg);
            b.divider.setVisibility(i == inspectors.size() - 1 ? View.GONE : View.VISIBLE);
            String id = inspector.id;
            b.getRoot().getChildAt(0).setOnClickListener(v -> {
                InspectionFilters.setInspector(id);
                ((MainActivity) requireActivity()).selectTab(R.id.inspectionsFragment);
            });
            binding.containerWorkload.addView(b.getRoot());
        }

        binding.containerByDate.removeAllViews();
        int busiest = 1;
        for (int n : summary.byDay.values()) {
            busiest = Math.max(busiest, n);
        }
        for (Map.Entry<LocalDate, Integer> day : summary.byDay.entrySet()) {
            ItemDayLoadBinding b = ItemDayLoadBinding.inflate(inflater, binding.containerByDate, false);
            b.txtDay.setText(Formatters.shortDate(BusinessCalendar.startOfDay(day.getKey())));
            b.progressDay.setProgressCompat(Math.round(day.getValue() * 100f / busiest), false);
            b.txtCount.setText(getString(R.string.schedule_day_count, day.getValue()));
            binding.containerByDate.addView(b.getRoot());
        }
    }

    private void renderActivity(List<ActivityItem> items) {
        binding.containerActivity.removeAllViews();
        LayoutInflater inflater = getLayoutInflater();
        if (items == null || items.isEmpty()) {
            ItemActivityBinding empty = ItemActivityBinding.inflate(inflater, binding.containerActivity, false);
            empty.txtMessage.setText(R.string.no_activity);
            empty.dot.setVisibility(View.INVISIBLE);
            binding.containerActivity.addView(empty.getRoot());
            return;
        }
        int[] colors = {R.color.done_fg, R.color.accent_text, R.color.progress_fg};
        for (int i = 0; i < items.size(); i++) {
            ActivityItem item = items.get(i);
            ItemActivityBinding b = ItemActivityBinding.inflate(inflater, binding.containerActivity, false);
            b.txtMessage.setText(item.message);
            b.txtTime.setText(Formatters.ago(item.timestamp));
            UiUtils.tintBackground(b.dot, UiUtils.color(requireContext(), colors[i % colors.length]));
            binding.containerActivity.addView(b.getRoot());
        }
    }

    private void renderAlertsBadge(SyncCounts counts) {
        hasSyncErrors = counts != null && counts.errors > 0;
        refreshBadge();
    }

    private void refreshBadge() {
        binding.alertBadge.setVisibility(hasOverdue || hasSyncErrors ? View.VISIBLE : View.GONE);
    }

    private void openInspection(String id) {
        Bundle args = new Bundle();
        args.putString("inspectionId", id);
        navigate(R.id.inspectionFragment, args);
    }

    private void navigate(int destination, Bundle args) {
        NavHostFragment.findNavController(this).navigate(destination, args);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
