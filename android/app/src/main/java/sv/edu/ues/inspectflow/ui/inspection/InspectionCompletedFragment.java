package sv.edu.ues.inspectflow.ui.inspection;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;

import sv.edu.ues.inspectflow.R;
import sv.edu.ues.inspectflow.databinding.FragmentInspectionCompletedBinding;
import sv.edu.ues.inspectflow.di.ServiceLocator;

/** Confirmación: "Inspección completada exitosamente". */
public class InspectionCompletedFragment extends Fragment {

    private FragmentInspectionCompletedBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentInspectionCompletedBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        String id = requireArguments().getString("inspectionId");
        ServiceLocator.get().inspectionRepository().observeRow(id).observe(getViewLifecycleOwner(), row -> {
            if (row != null) {
                binding.txtSummary.setText(getString(R.string.completed_summary,
                        row.inspection.compliance, row.incidentCount));
            }
        });
        binding.btnContinue.setOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        binding.btnViewDetail.setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putString("inspectionId", id);
            NavOptions options = new NavOptions.Builder().setPopUpTo(R.id.inspectionCompletedFragment, true).build();
            NavHostFragment.findNavController(this).navigate(R.id.inspectionFragment, args, options);
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
