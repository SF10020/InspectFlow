package sv.edu.ues.inspectflow.ui.inspections;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import java.util.ArrayList;
import java.util.List;

import sv.edu.ues.inspectflow.R;
import sv.edu.ues.inspectflow.data.local.entity.UserEntity;
import sv.edu.ues.inspectflow.data.local.model.InspectionRow;
import sv.edu.ues.inspectflow.databinding.FragmentInspectionsBinding;
import sv.edu.ues.inspectflow.ui.common.InspectionAdapter;
import sv.edu.ues.inspectflow.ui.common.UiUtils;

public class InspectionsFragment extends Fragment {

    private FragmentInspectionsBinding binding;
    private InspectionsViewModel viewModel;
    private InspectionAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentInspectionsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(InspectionsViewModel.class);
        adapter = new InspectionAdapter(row -> {
            Bundle args = new Bundle();
            args.putString("inspectionId", row.inspection.id);
            NavHostFragment.findNavController(this).navigate(R.id.inspectionFragment, args);
        });
        binding.recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recycler.setAdapter(adapter);

        binding.pillPending.setOnClickListener(v -> viewModel.setTab(InspectionsViewModel.Tab.ACTIVE));
        binding.pillOverdue.setOnClickListener(v -> viewModel.setTab(InspectionsViewModel.Tab.OVERDUE));
        binding.pillCompleted.setOnClickListener(v -> viewModel.setTab(InspectionsViewModel.Tab.COMPLETED));
        // Crear y asignar inspecciones es exclusivo del ADMIN.
        binding.fabAdd.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.chooseTemplateFragment));
        setupInspectorFilter();

        binding.btnSearch.setOnClickListener(v -> {
            boolean show = binding.tilSearch.getVisibility() != View.VISIBLE;
            binding.tilSearch.setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) {
                binding.inputSearch.requestFocus();
            } else {
                binding.inputSearch.setText(null);
                UiUtils.hideKeyboard(binding.getRoot());
            }
        });
        binding.inputSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                viewModel.setQuery(s == null ? "" : s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        viewModel.counts().observe(getViewLifecycleOwner(), this::renderCounts);
        viewModel.tab().observe(getViewLifecycleOwner(), tab -> {
            binding.pillPending.setSelected(tab == InspectionsViewModel.Tab.ACTIVE);
            binding.pillOverdue.setSelected(tab == InspectionsViewModel.Tab.OVERDUE);
            binding.pillCompleted.setSelected(tab == InspectionsViewModel.Tab.COMPLETED);
            binding.fabAdd.setVisibility(viewModel.isAdmin() && tab == InspectionsViewModel.Tab.ACTIVE
                    ? View.VISIBLE : View.GONE);
        });
        viewModel.filtered().observe(getViewLifecycleOwner(), list -> {
            adapter.submitList(list);
            boolean empty = list == null || list.isEmpty();
            binding.txtEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
            if (empty) {
                binding.txtEmpty.setText(emptyMessage());
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        // "Vencida" depende de la fecha actual: se recalcula al volver a la pantalla.
        InspectionsViewModel.Tab requested = InspectionFilters.consumeRequestedTab();
        if (requested != null) {
            viewModel.setTab(requested);
        }
        viewModel.refresh();
        adapter.notifyDataSetChanged();
    }

    private int emptyMessage() {
        if (viewModel.hasQuery()) {
            return R.string.empty_search;
        }
        InspectionsViewModel.Tab tab = viewModel.tab().getValue();
        if (tab == InspectionsViewModel.Tab.OVERDUE) {
            return R.string.empty_overdue;
        }
        if (tab == InspectionsViewModel.Tab.COMPLETED) {
            return viewModel.isAdmin() ? R.string.empty_completed : R.string.empty_completed_inspector;
        }
        return viewModel.isAdmin() ? R.string.empty_pending : R.string.empty_pending_inspector;
    }

    /** ADMIN: filtro por inspector (solo usuarios con rol INSPECTOR). */
    private void setupInspectorFilter() {
        if (!viewModel.isAdmin()) {
            binding.tilInspectorFilter.setVisibility(View.GONE);
            return;
        }
        binding.tilInspectorFilter.setVisibility(View.VISIBLE);
        viewModel.inspectors().observe(getViewLifecycleOwner(), list -> {
            List<String> ids = new ArrayList<>();
            List<String> names = new ArrayList<>();
            ids.add(null);
            names.add(getString(R.string.filter_all_inspectors));
            for (UserEntity u : list) {
                ids.add(u.id);
                names.add(u.fullName);
            }
            binding.inputInspectorFilter.setAdapter(new ArrayAdapter<>(requireContext(),
                    android.R.layout.simple_list_item_1, names));
            binding.inputInspectorFilter.setOnItemClickListener((parent, v, position, id) ->
                    InspectionFilters.setInspector(ids.get(position)));
            String current = InspectionFilters.inspectorId().getValue();
            int index = Math.max(0, ids.indexOf(current));
            binding.inputInspectorFilter.setText(names.get(index), false);
        });
    }

    private void renderCounts(InspectionsViewModel.Counts counts) {
        binding.pillPending.setText(getString(R.string.tab_pending, counts.active));
        binding.pillOverdue.setText(getString(R.string.tab_overdue, counts.overdue));
        binding.pillCompleted.setText(getString(R.string.tab_completed, counts.completed));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
