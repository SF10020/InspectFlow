package sv.edu.ues.inspectflow.ui.profile;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import sv.edu.ues.inspectflow.R;
import sv.edu.ues.inspectflow.core.Validators;
import sv.edu.ues.inspectflow.data.session.SessionManager;
import sv.edu.ues.inspectflow.databinding.FragmentEditProfileBinding;
import sv.edu.ues.inspectflow.di.ServiceLocator;
import sv.edu.ues.inspectflow.ui.common.UiUtils;

/** Edición del perfil (dato maestro "Usuarios"). Requiere conexión con el servidor. */
public class EditProfileFragment extends Fragment {

    private FragmentEditProfileBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentEditProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        SessionManager session = ServiceLocator.get().session();
        binding.back.txtBack.setText(R.string.back_to_profile);
        binding.back.getRoot().setOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        if (savedInstanceState == null) {
            binding.inputName.setText(session.getUserName());
            binding.inputEmail.setText(session.getUserEmail());
        }
        binding.btnSave.setOnClickListener(v -> save());
    }

    private void save() {
        UiUtils.hideKeyboard(binding.getRoot());
        UiUtils.clearErrors(binding.tilName, binding.tilEmail, binding.tilNewPassword, binding.tilCurrentPassword);
        UiUtils.hideBanner(binding.bannerError);
        String name = UiUtils.text(binding.inputName);
        String email = UiUtils.text(binding.inputEmail);
        String newPassword = binding.inputNewPassword.getText() == null ? "" : binding.inputNewPassword.getText().toString();
        String current = binding.inputCurrentPassword.getText() == null ? "" : binding.inputCurrentPassword.getText().toString();
        boolean valid = true;
        if (Validators.isBlank(name)) {
            binding.tilName.setError(getString(R.string.error_required_name));
            valid = false;
        }
        if (!Validators.isEmail(email)) {
            binding.tilEmail.setError(getString(R.string.error_invalid_email));
            valid = false;
        }
        if (!newPassword.isEmpty()) {
            if (!Validators.isValidPassword(newPassword)) {
                binding.tilNewPassword.setError(getString(R.string.error_short_password));
                valid = false;
            }
            if (current.isEmpty()) {
                binding.tilCurrentPassword.setError(getString(R.string.error_current_password));
                valid = false;
            }
        }
        // Cambiar el correo también exige confirmar la contraseña actual.
        boolean emailChanged = !email.equalsIgnoreCase(ServiceLocator.get().session().getUserEmail());
        if (emailChanged && newPassword.isEmpty() && current.isEmpty()) {
            binding.tilCurrentPassword.setError(getString(R.string.error_current_password_email));
            valid = false;
        }
        if (!valid) {
            UiUtils.showBanner(binding.bannerError, getString(R.string.error_required_fields));
            return;
        }
        binding.btnSave.setEnabled(false);
        ServiceLocator.get().authRepository().updateProfile(name, email, current, newPassword, r -> {
            if (binding == null) {
                return;
            }
            binding.btnSave.setEnabled(true);
            if (r.isSuccess()) {
                UiUtils.snackbar(requireActivity().findViewById(android.R.id.content),
                        r.data != null ? r.data : getString(R.string.profile_updated));
                NavHostFragment.findNavController(this).navigateUp();
            } else {
                UiUtils.showBanner(binding.bannerError, r.error);
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
