package sv.edu.ues.inspectflow.ui.templates;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import sv.edu.ues.inspectflow.R;
import sv.edu.ues.inspectflow.databinding.FragmentChooseTemplateBinding;

/** Módulo Plantillas: selección de la plantilla para una nueva inspección. */
public class ChooseTemplateFragment extends Fragment {

    private FragmentChooseTemplateBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentChooseTemplateBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        if (!sv.edu.ues.inspectflow.di.ServiceLocator.get().session().isAdmin()) {
            // Crear y asignar inspecciones es exclusivo del ADMIN.
            sv.edu.ues.inspectflow.ui.common.UiUtils.snackbar(requireActivity().findViewById(android.R.id.content),
                    getString(R.string.admin_only_create));
            NavHostFragment.findNavController(this).navigateUp();
            return;
        }
        ChooseTemplateViewModel viewModel = new ViewModelProvider(this).get(ChooseTemplateViewModel.class);
        binding.back.txtBack.setText(R.string.choose_template);
        binding.back.getRoot().setOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());

        TemplateAdapter adapter = new TemplateAdapter(row -> viewModel.select(row.template.id));
        binding.recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recycler.setAdapter(adapter);

        viewModel.templates().observe(getViewLifecycleOwner(), list -> {
            adapter.submitList(list);
            binding.txtEmpty.setVisibility(list == null || list.isEmpty() ? View.VISIBLE : View.GONE);
        });
        viewModel.selected().observe(getViewLifecycleOwner(), id -> {
            adapter.setSelectedId(id);
            binding.btnContinue.setEnabled(id != null);
        });
        binding.btnContinue.setOnClickListener(v -> {
            String id = viewModel.selected().getValue();
            if (id == null) {
                return;
            }
            Bundle args = new Bundle();
            args.putString("templateId", id);
            NavHostFragment.findNavController(this).navigate(R.id.createInspectionFragment, args);
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
