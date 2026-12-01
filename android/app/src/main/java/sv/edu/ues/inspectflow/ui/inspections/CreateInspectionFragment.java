package sv.edu.ues.inspectflow.ui.inspections;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.CompositeDateValidator;
import com.google.android.material.datepicker.DateValidatorPointBackward;
import com.google.android.material.datepicker.DateValidatorPointForward;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import sv.edu.ues.inspectflow.R;
import sv.edu.ues.inspectflow.core.OperationResult;
import sv.edu.ues.inspectflow.core.Validators;
import sv.edu.ues.inspectflow.data.local.entity.LocationEntity;
import sv.edu.ues.inspectflow.data.local.entity.UserEntity;
import sv.edu.ues.inspectflow.databinding.FragmentCreateInspectionBinding;
import sv.edu.ues.inspectflow.di.ServiceLocator;
import sv.edu.ues.inspectflow.domain.BusinessCalendar;
import sv.edu.ues.inspectflow.ui.common.UiUtils;

/** Módulo Inspecciones: creación de una inspección a partir de la plantilla elegida. */
public class CreateInspectionFragment extends Fragment {

    private FragmentCreateInspectionBinding binding;
    private CreateInspectionViewModel viewModel;
    private List<LocationEntity> locations = new ArrayList<>();
    private List<UserEntity> users = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentCreateInspectionBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(CreateInspectionViewModel.class);
        if (!ServiceLocator.get().session().isAdmin()) {
            // Protección adicional: solo el ADMIN llega a esta pantalla (el repositorio y el servidor
            // también lo validan).
            UiUtils.snackbar(requireActivity().findViewById(android.R.id.content), getString(R.string.admin_only_create));
            NavHostFragment.findNavController(this).navigateUp();
            return;
        }
        viewModel.init(requireArguments().getString("templateId"));
        long now = System.currentTimeMillis();
        binding.tilDate.setHelperText(getString(R.string.planning_window_hint,
                formatDay(BusinessCalendar.today(now)), formatDay(BusinessCalendar.lastPlannableDay(now)),
                BusinessCalendar.MAX_DAYS_AHEAD));

        binding.back.txtBack.setText(R.string.back_to_inspections);
        binding.back.getRoot().setOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());

        viewModel.template().observe(getViewLifecycleOwner(), row -> {
            if (row == null) {
                return;
            }
            binding.txtTemplate.setText(getString(R.string.template_selected,
                    row.template.name + " • " + getString(R.string.template_meta, row.questionCount,
                            row.template.estimatedMinutes)));
            if (UiUtils.text(binding.inputName).isEmpty()) {
                binding.inputName.setText(row.template.name);
            }
        });

        viewModel.locations().observe(getViewLifecycleOwner(), list -> {
            locations = list;
            List<String> names = new ArrayList<>();
            String selectedName = null;
            for (LocationEntity l : list) {
                String label = l.address != null ? l.name + " — " + l.address : l.name;
                names.add(label);
                if (l.id.equals(viewModel.locationId)) {
                    selectedName = label;
                }
            }
            binding.inputLocation.setSimpleItems(names.toArray(new String[0]));
            if (selectedName != null) {
                binding.inputLocation.setText(selectedName, false);
            }
        });
        binding.inputLocation.setOnItemClickListener((parent, v, position, id) -> {
            viewModel.locationId = locations.get(position).id;
            binding.tilLocation.setError(null);
        });

        viewModel.users().observe(getViewLifecycleOwner(), list -> {
            users = list;
            List<String> names = new ArrayList<>();
            String selectedName = null;
            for (UserEntity u : list) {
                names.add(u.fullName);
                if (u.id.equals(viewModel.inspectorId)) {
                    selectedName = u.fullName;
                }
            }
            binding.inputInspector.setAdapter(new ArrayAdapter<>(requireContext(),
                    android.R.layout.simple_list_item_1, names));
            if (selectedName != null) {
                binding.inputInspector.setText(selectedName, false);
            } else {
                viewModel.inspectorId = null;  // el seleccionado ya no es un inspector activo
            }
            viewModel.refreshCapacity();
        });
        binding.inputInspector.setOnItemClickListener((parent, v, position, id) -> {
            viewModel.inspectorId = users.get(position).id;
            binding.tilInspector.setError(null);
            viewModel.refreshCapacity();
        });
        viewModel.sameDayCount().observe(getViewLifecycleOwner(), this::renderCapacity);

        renderDateTime();
        binding.inputDate.setOnClickListener(v -> pickDate());
        binding.tilDate.setStartIconOnClickListener(v -> pickDate());
        binding.inputTime.setOnClickListener(v -> pickTime());
        binding.tilTime.setStartIconOnClickListener(v -> pickTime());

        binding.btnSave.setOnClickListener(v -> save());
        viewModel.saving().observe(getViewLifecycleOwner(), s -> binding.btnSave.setEnabled(s == null || !s));
        viewModel.saved().observe(getViewLifecycleOwner(), event -> {
            OperationResult<String> r = event.getIfNotHandled();
            if (r == null) {
                return;
            }
            if (!r.isSuccess()) {
                UiUtils.showBanner(binding.bannerError, r.error);
                return;
            }
            Bundle args = new Bundle();
            args.putString("inspectionId", r.data);
            NavOptions options = new NavOptions.Builder()
                    .setPopUpTo(R.id.chooseTemplateFragment, true)
                    .build();
            NavHostFragment.findNavController(this).navigate(R.id.inspectionFragment, args, options);
        });
    }

    private void pickDate() {
        // Ventana de planificación: de hoy a hoy + 8 días (el picker trabaja con días en UTC).
        long now = System.currentTimeMillis();
        long first = BusinessCalendar.today(now).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        long last = BusinessCalendar.lastPlannableDay(now).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        List<CalendarConstraints.DateValidator> validators = new ArrayList<>();
        validators.add(DateValidatorPointForward.from(first));
        validators.add(DateValidatorPointBackward.before(last + 1));
        CalendarConstraints constraints = new CalendarConstraints.Builder()
                .setStart(first)
                .setEnd(last)
                .setOpenAt(first)
                .setValidator(CompositeDateValidator.allOf(validators))
                .build();
        long selection = viewModel.date != null
                ? viewModel.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                : first;
        if (selection < first || selection > last) {
            selection = first;
        }
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.label_date)
                .setSelection(selection)
                .setCalendarConstraints(constraints)
                .build();
        picker.addOnPositiveButtonClickListener(value -> {
            viewModel.date = Instant.ofEpochMilli(value).atZone(ZoneOffset.UTC).toLocalDate();
            binding.tilDate.setError(null);
            renderDateTime();
            viewModel.refreshCapacity();
        });
        picker.show(getChildFragmentManager(), "date");
    }

    private void pickTime() {
        LocalTime initial = viewModel.time != null ? viewModel.time : LocalTime.of(9, 0);
        MaterialTimePicker picker = new MaterialTimePicker.Builder()
                .setTimeFormat(TimeFormat.CLOCK_12H)
                .setHour(initial.getHour())
                .setMinute(initial.getMinute())
                .setTitleText(R.string.label_time)
                .build();
        picker.addOnPositiveButtonClickListener(v -> {
            viewModel.time = LocalTime.of(picker.getHour(), picker.getMinute());
            binding.tilTime.setError(null);
            renderDateTime();
        });
        picker.show(getChildFragmentManager(), "time");
    }

    /** Aviso de capacidad: n de 5 inspecciones del inspector en la fecha elegida. */
    private void renderCapacity(Integer count) {
        if (binding == null) {
            return;
        }
        String name = selectedInspectorName();
        if (count == null || name == null) {
            binding.tilInspector.setHelperText(null);
            return;
        }
        int max = BusinessCalendar.MAX_PER_INSPECTOR_PER_DAY;
        if (count >= max) {
            binding.tilInspector.setError(getString(R.string.capacity_full, name, max));
        } else {
            binding.tilInspector.setError(null);
            binding.tilInspector.setHelperText(getString(R.string.capacity_hint, name, count, max));
        }
    }

    private String selectedInspectorName() {
        for (UserEntity u : users) {
            if (u.id.equals(viewModel.inspectorId)) {
                return u.fullName;
            }
        }
        return null;
    }

    private static String formatDay(LocalDate d) {
        return String.format(Locale.US, "%02d/%02d/%d", d.getDayOfMonth(), d.getMonthValue(), d.getYear());
    }

    private void renderDateTime() {
        LocalDate d = viewModel.date;
        if (d != null) {
            binding.inputDate.setText(String.format(Locale.US, "%02d/%02d/%d",
                    d.getDayOfMonth(), d.getMonthValue(), d.getYear()));
        }
        LocalTime t = viewModel.time;
        if (t != null) {
            int h12 = t.getHour() % 12 == 0 ? 12 : t.getHour() % 12;
            binding.inputTime.setText(String.format(Locale.US, "%d:%02d %s", h12, t.getMinute(),
                    t.getHour() < 12 ? "AM" : "PM"));
        }
    }

    private void save() {
        UiUtils.hideKeyboard(binding.getRoot());
        UiUtils.clearErrors(binding.tilName, binding.tilLocation, binding.tilDate, binding.tilTime,
                binding.tilInspector);
        UiUtils.hideBanner(binding.bannerError);
        String name = UiUtils.text(binding.inputName);
        boolean valid = true;
        if (Validators.isBlank(name)) {
            binding.tilName.setError(getString(R.string.error_inspection_name));
            valid = false;
        }
        if (viewModel.locationId == null) {
            binding.tilLocation.setError(getString(R.string.error_location));
            valid = false;
        }
        if (viewModel.date == null) {
            binding.tilDate.setError(getString(R.string.error_date));
            valid = false;
        }
        if (viewModel.time == null) {
            binding.tilTime.setError(getString(R.string.error_time));
            valid = false;
        }
        if (viewModel.inspectorId == null) {
            binding.tilInspector.setError(getString(R.string.error_inspector));
            valid = false;
        }
        if (!valid) {
            UiUtils.showBanner(binding.bannerError, getString(R.string.error_required_fields));
            binding.getRoot().smoothScrollTo(0, 0);
            return;
        }
        viewModel.save(name);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
