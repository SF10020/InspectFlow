package sv.edu.ues.inspectflow.ui.catalogs;

import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import sv.edu.ues.inspectflow.R;
import sv.edu.ues.inspectflow.core.OperationResult;
import sv.edu.ues.inspectflow.core.Validators;
import sv.edu.ues.inspectflow.data.local.entity.CategoryEntity;
import sv.edu.ues.inspectflow.data.local.entity.LocationEntity;
import sv.edu.ues.inspectflow.data.local.entity.QuestionEntity;
import sv.edu.ues.inspectflow.data.local.model.TemplateRow;
import sv.edu.ues.inspectflow.data.repository.CatalogRepository;
import sv.edu.ues.inspectflow.databinding.DialogCategoryFormBinding;
import sv.edu.ues.inspectflow.databinding.FragmentCatalogListBinding;
import sv.edu.ues.inspectflow.di.ServiceLocator;
import sv.edu.ues.inspectflow.domain.GeoLocation;
import sv.edu.ues.inspectflow.domain.SyncState;
import sv.edu.ues.inspectflow.ui.common.MapsUtils;
import sv.edu.ues.inspectflow.ui.common.UiUtils;

/**
 * Datos maestros (Ubicaciones, Categorías y Plantillas).
 * Todos los usuarios los consultan; solo el rol ADMIN puede crearlos, editarlos o eliminarlos.
 * Los cambios se guardan en Room y se sincronizan con la API.
 */
public class CatalogListFragment extends Fragment {

    public static final String TYPE_LOCATIONS = "LOCATIONS";
    public static final String TYPE_CATEGORIES = "CATEGORIES";
    public static final String TYPE_TEMPLATES = "TEMPLATES";

    private static final String[] PRESET_COLORS = {"#059669", "#D97706", "#2563EB", "#7C3AED",
            "#0891B2", "#DC2626", "#522504", "#4B5563"};

    private FragmentCatalogListBinding binding;
    private CatalogRepository repository;
    private String type;
    private boolean admin;
    private final Map<String, LocationEntity> locations = new HashMap<>();
    private final Map<String, CategoryEntity> categories = new HashMap<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentCatalogListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        repository = ServiceLocator.get().catalogRepository();
        admin = ServiceLocator.get().session().isAdmin();
        type = requireArguments().getString("catalogType", TYPE_LOCATIONS);

        binding.back.txtBack.setText(R.string.back_to_profile);
        binding.back.getRoot().setOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        binding.txtSubtitle.setText(admin ? R.string.catalog_admin_hint : R.string.catalog_read_only_hint);
        binding.fabAdd.setVisibility(admin ? View.VISIBLE : View.GONE);
        binding.recycler.setLayoutManager(new LinearLayoutManager(requireContext()));

        CatalogAdapter.Listener listener = new CatalogAdapter.Listener() {
            @Override
            public void onClick(CatalogItem item) {
                openItem(item);
            }

            @Override
            public void onLongClick(CatalogItem item) {
                if (admin) {
                    confirmDelete(item);
                }
            }
        };

        switch (type) {
            case TYPE_CATEGORIES:
                binding.txtTitle.setText(R.string.catalog_categories);
                setupCategories(new CatalogAdapter(R.drawable.ic_category, admin, listener));
                binding.fabAdd.setOnClickListener(v -> showCategoryDialog(null));
                break;
            case TYPE_TEMPLATES:
                binding.txtTitle.setText(R.string.catalog_templates);
                setupTemplates(new CatalogAdapter(R.drawable.ic_list, admin, listener));
                binding.fabAdd.setOnClickListener(v -> openTemplateForm(null));
                break;
            default:
                binding.txtTitle.setText(R.string.catalog_locations);
                setupLocations(new CatalogAdapter(R.drawable.ic_location, admin, listener));
                binding.fabAdd.setOnClickListener(v -> openLocationForm(null));
                break;
        }
    }

    // ------------------------------------------------------------------ listas

    private void setupLocations(CatalogAdapter adapter) {
        binding.recycler.setAdapter(adapter);
        repository.observeLocations().observe(getViewLifecycleOwner(), list -> {
            locations.clear();
            List<CatalogItem> items = new ArrayList<>();
            for (LocationEntity l : list) {
                locations.put(l.id, l);
                String subtitle = l.address != null ? l.address : getString(R.string.location_subtitle_none);
                items.add(new CatalogItem(l.id, l.name, subtitle, !SyncState.SYNCED.equals(l.syncState), null));
            }
            show(adapter, items);
        });
    }

    private void setupCategories(CatalogAdapter adapter) {
        binding.recycler.setAdapter(adapter);
        repository.observeCategories().observe(getViewLifecycleOwner(), list -> {
            categories.clear();
            List<CatalogItem> items = new ArrayList<>();
            for (CategoryEntity c : list) {
                categories.put(c.id, c);
                items.add(new CatalogItem(c.id, c.name, c.description, !SyncState.SYNCED.equals(c.syncState),
                        c.color != null ? c.color : "#522504"));
            }
            show(adapter, items);
        });
    }

    private void setupTemplates(CatalogAdapter adapter) {
        binding.recycler.setAdapter(adapter);
        repository.observeTemplates().observe(getViewLifecycleOwner(), list -> {
            List<CatalogItem> items = new ArrayList<>();
            for (TemplateRow t : list) {
                String subtitle = getString(R.string.template_subtitle,
                        t.categoryName == null ? "" : t.categoryName, t.questionCount, t.template.estimatedMinutes);
                items.add(new CatalogItem(t.template.id, t.template.name, subtitle,
                        !SyncState.SYNCED.equals(t.template.syncState), t.categoryColor));
            }
            show(adapter, items);
        });
    }

    private void show(CatalogAdapter adapter, List<CatalogItem> items) {
        adapter.submitList(items);
        binding.txtEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
    }

    // ------------------------------------------------------------------ acciones

    private void openItem(CatalogItem item) {
        switch (type) {
            case TYPE_CATEGORIES:
                if (admin) {
                    showCategoryDialog(categories.get(item.id));
                }
                break;
            case TYPE_TEMPLATES:
                if (admin) {
                    openTemplateForm(item.id);
                } else {
                    showTemplateQuestions(item);
                }
                break;
            default:
                if (admin) {
                    openLocationForm(item.id);
                } else {
                    showLocationInfo(item, locations.get(item.id));
                }
                break;
        }
    }

    private void showTemplateQuestions(CatalogItem item) {
        repository.getTemplateDetail(item.id, r -> {
            if (!isAdded() || r.data == null) {
                return;
            }
            StringBuilder sb = new StringBuilder();
            int n = 1;
            for (QuestionEntity q : r.data.questions) {
                sb.append(n++).append(". ").append(q.text).append('\n');
            }
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(item.title)
                    .setMessage(sb.toString().trim())
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
        });
    }

    private void confirmDelete(CatalogItem item) {
        UiUtils.confirm(requireContext(), R.string.action_delete, getString(R.string.confirm_delete_item, item.title),
                R.string.action_delete, () -> {
                    switch (type) {
                        case TYPE_CATEGORIES:
                            repository.deleteCategory(item.id, r -> onDeleted(r));
                            break;
                        case TYPE_TEMPLATES:
                            repository.deleteTemplate(item.id, r -> onDeleted(r));
                            break;
                        default:
                            repository.deleteLocation(item.id, r -> onDeleted(r));
                            break;
                    }
                });
    }

    private void openTemplateForm(@Nullable String templateId) {
        Bundle args = new Bundle();
        args.putString("templateId", templateId);
        NavHostFragment.findNavController(this).navigate(R.id.templateFormFragment, args);
    }

    private void openLocationForm(@Nullable String locationId) {
        Bundle args = new Bundle();
        args.putString("locationId", locationId);
        NavHostFragment.findNavController(this).navigate(R.id.locationFormFragment, args);
    }

    /** INSPECTOR: datos de la ubicación y "Cómo llegar" (abre la app de Google Maps). */
    private void showLocationInfo(CatalogItem item, @Nullable LocationEntity l) {
        StringBuilder message = new StringBuilder();
        if (l != null) {
            if (l.address != null) {
                message.append(l.address);
            }
            if (l.reference != null) {
                message.append(message.length() > 0 ? "\n" : "")
                        .append(getString(R.string.location_reference_value, l.reference));
            }
            if (l.description != null) {
                message.append(message.length() > 0 ? "\n\n" : "").append(l.description);
            }
        }
        if (message.length() == 0) {
            message.append(item.subtitle);
        }
        String url = l == null ? null : GeoLocation.directionsUrl(l.latitude, l.longitude, l.address);
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(item.title)
                .setMessage(message.toString())
                .setPositiveButton(android.R.string.ok, null);
        if (url != null) {
            builder.setNeutralButton(R.string.action_directions, (d, w) -> {
                if (!MapsUtils.open(requireContext(), url)) {
                    UiUtils.snackbar(binding.getRoot(), getString(R.string.maps_app_missing));
                }
            });
        }
        builder.show();
    }

    private void showCategoryDialog(@Nullable CategoryEntity existing) {
        DialogCategoryFormBinding form = DialogCategoryFormBinding.inflate(getLayoutInflater());
        if (existing != null) {
            form.inputName.setText(existing.name);
            form.inputDescription.setText(existing.description);
            form.inputColor.setText(existing.color);
        }
        // Muestras de color predefinidas
        int size = UiUtils.dp(requireContext(), 28);
        int margin = UiUtils.dp(requireContext(), 6);
        for (String hex : PRESET_COLORS) {
            View swatch = new View(requireContext());
            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(UiUtils.parseColor(hex, 0));
            swatch.setBackground(circle);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMarginEnd(margin);
            swatch.setLayoutParams(lp);
            swatch.setContentDescription(hex);
            swatch.setOnClickListener(v -> form.inputColor.setText(hex));
            form.containerColors.addView(swatch);
        }
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(existing == null ? R.string.new_category : R.string.edit_category)
                .setView(form.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            form.tilName.setError(null);
            form.tilColor.setError(null);
            String name = UiUtils.text(form.inputName);
            String color = UiUtils.text(form.inputColor);
            boolean valid = true;
            if (Validators.isBlank(name)) {
                form.tilName.setError(getString(R.string.error_name));
                valid = false;
            }
            if (!color.isEmpty() && !Validators.isHexColor(color)) {
                form.tilColor.setError(getString(R.string.error_color));
                valid = false;
            }
            if (!valid) {
                return;
            }
            repository.saveCategory(existing == null ? null : existing.id, name,
                    UiUtils.text(form.inputDescription), color.isEmpty() ? null : color.toUpperCase(), this::onSaved);
            dialog.dismiss();
        });
    }

    private void onSaved(OperationResult<Void> r) {
        if (binding != null) {
            UiUtils.snackbar(binding.getRoot(), r.isSuccess() ? getString(R.string.saved_locally) : r.error);
        }
    }

    private void onDeleted(OperationResult<Void> r) {
        if (binding != null) {
            UiUtils.snackbar(binding.getRoot(), r.isSuccess() ? getString(R.string.deleted_locally) : r.error);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
