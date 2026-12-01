package sv.edu.ues.inspectflow.ui.catalogs;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import java.util.ArrayList;
import java.util.List;

import sv.edu.ues.inspectflow.R;
import sv.edu.ues.inspectflow.core.OperationResult;
import sv.edu.ues.inspectflow.core.Validators;
import sv.edu.ues.inspectflow.data.local.entity.CategoryEntity;
import sv.edu.ues.inspectflow.data.repository.CatalogRepository;
import sv.edu.ues.inspectflow.databinding.FragmentTemplateFormBinding;
import sv.edu.ues.inspectflow.databinding.ItemQuestionEditBinding;
import sv.edu.ues.inspectflow.ui.common.UiUtils;

/** Alta/edición de plantillas de inspección y sus puntos de control. */
public class TemplateFormFragment extends Fragment {

    private FragmentTemplateFormBinding binding;
    private TemplateFormViewModel viewModel;
    private final List<ItemQuestionEditBinding> rows = new ArrayList<>();
    private List<CategoryEntity> categories = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentTemplateFormBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(TemplateFormViewModel.class);
        String templateId = requireArguments().getString("templateId");
        viewModel.init(templateId);

        binding.back.txtBack.setText(R.string.back);
        binding.back.getRoot().setOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        binding.txtTitle.setText(templateId == null ? R.string.new_template : R.string.edit_template);
        binding.btnDelete.setVisibility(templateId == null ? View.GONE : View.VISIBLE);

        viewModel.loaded().observe(getViewLifecycleOwner(), loaded -> {
            if (Boolean.TRUE.equals(loaded)) {
                renderForm();
            }
        });
        viewModel.categories().observe(getViewLifecycleOwner(), list -> {
            categories = list;
            List<String> names = new ArrayList<>();
            String selected = null;
            for (CategoryEntity c : list) {
                names.add(c.name);
                if (c.id.equals(viewModel.categoryId)) {
                    selected = c.name;
                }
            }
            binding.inputCategory.setSimpleItems(names.toArray(new String[0]));
            if (selected != null) {
                binding.inputCategory.setText(selected, false);
            }
        });
        binding.inputCategory.setOnItemClickListener((parent, v, position, id) -> {
            viewModel.categoryId = categories.get(position).id;
            binding.tilCategory.setError(null);
        });

        binding.btnAddQuestion.setOnClickListener(v -> {
            collectForm();
            viewModel.drafts.add(new CatalogRepository.QuestionDraft(null, "", true));
            renderQuestions();
        });
        binding.btnSave.setOnClickListener(v -> save());
        binding.btnDelete.setOnClickListener(v -> UiUtils.confirm(requireContext(), R.string.action_delete_template,
                getString(R.string.confirm_delete_item, viewModel.name), R.string.action_delete, viewModel::delete));

        viewModel.result().observe(getViewLifecycleOwner(), event -> {
            OperationResult<Void> r = event.getIfNotHandled();
            if (r == null) {
                return;
            }
            if (r.isSuccess()) {
                UiUtils.snackbar(requireActivity().findViewById(android.R.id.content), getString(R.string.saved_locally));
                NavHostFragment.findNavController(this).navigateUp();
            } else {
                binding.btnSave.setEnabled(true);
                UiUtils.showBanner(binding.bannerError, r.error);
            }
        });
    }

    private void renderForm() {
        binding.inputName.setText(viewModel.name);
        binding.inputDescription.setText(viewModel.description);
        binding.inputMinutes.setText(viewModel.minutes);
        for (CategoryEntity c : categories) {
            if (c.id.equals(viewModel.categoryId)) {
                binding.inputCategory.setText(c.name, false);
            }
        }
        renderQuestions();
    }

    private void renderQuestions() {
        binding.containerQuestions.removeAllViews();
        rows.clear();
        LayoutInflater inflater = getLayoutInflater();
        for (int i = 0; i < viewModel.drafts.size(); i++) {
            CatalogRepository.QuestionDraft draft = viewModel.drafts.get(i);
            ItemQuestionEditBinding row = ItemQuestionEditBinding.inflate(inflater, binding.containerQuestions, false);
            row.txtNumber.setText((i + 1) + ".");
            row.inputText.setText(draft.text);
            row.inputText.setSaveEnabled(false);
            row.chkRequired.setChecked(draft.required);
            row.chkRequired.setSaveEnabled(false);
            int index = i;
            row.btnRemove.setOnClickListener(v -> {
                collectForm();
                if (viewModel.drafts.size() > 1) {
                    viewModel.drafts.remove(index);
                } else {
                    viewModel.drafts.get(0).text = "";
                }
                renderQuestions();
            });
            rows.add(row);
            binding.containerQuestions.addView(row.getRoot());
        }
    }

    /** Copia los valores de la pantalla al ViewModel (para rotaciones y altas/bajas de filas). */
    private void collectForm() {
        viewModel.name = UiUtils.text(binding.inputName);
        viewModel.description = UiUtils.text(binding.inputDescription);
        viewModel.minutes = UiUtils.text(binding.inputMinutes);
        for (int i = 0; i < rows.size() && i < viewModel.drafts.size(); i++) {
            viewModel.drafts.get(i).text = UiUtils.text(rows.get(i).inputText);
            viewModel.drafts.get(i).required = rows.get(i).chkRequired.isChecked();
        }
    }

    private void save() {
        UiUtils.hideKeyboard(binding.getRoot());
        UiUtils.hideBanner(binding.bannerError);
        UiUtils.clearErrors(binding.tilName, binding.tilCategory, binding.tilMinutes);
        collectForm();
        boolean valid = true;
        if (Validators.isBlank(viewModel.name)) {
            binding.tilName.setError(getString(R.string.error_name));
            valid = false;
        }
        if (viewModel.categoryId == null) {
            binding.tilCategory.setError(getString(R.string.error_category));
            valid = false;
        }
        int minutes = 0;
        try {
            minutes = Integer.parseInt(viewModel.minutes);
        } catch (NumberFormatException ignored) {
            // se valida abajo
        }
        if (minutes < 1 || minutes > 600) {
            binding.tilMinutes.setError(getString(R.string.error_minutes));
            valid = false;
        }
        if (!valid) {
            UiUtils.showBanner(binding.bannerError, getString(R.string.error_required_fields));
            return;
        }
        binding.btnSave.setEnabled(false);
        viewModel.save(minutes);
    }

    @Override
    public void onDestroyView() {
        if (binding != null && Boolean.TRUE.equals(viewModel.loaded().getValue())) {
            collectForm();
        }
        super.onDestroyView();
        binding = null;
        rows.clear();
    }
}
