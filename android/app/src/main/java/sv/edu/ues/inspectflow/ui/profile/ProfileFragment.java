package sv.edu.ues.inspectflow.ui.profile;

import android.content.res.Configuration;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import sv.edu.ues.inspectflow.BuildConfig;
import sv.edu.ues.inspectflow.R;
import sv.edu.ues.inspectflow.core.Formatters;
import sv.edu.ues.inspectflow.data.repository.AuthRepository;
import sv.edu.ues.inspectflow.data.session.SessionManager;
import sv.edu.ues.inspectflow.data.sync.SyncScheduler;
import sv.edu.ues.inspectflow.databinding.FragmentProfileBinding;
import sv.edu.ues.inspectflow.databinding.LayoutStatTileBinding;
import sv.edu.ues.inspectflow.di.ServiceLocator;
import sv.edu.ues.inspectflow.ui.catalogs.CatalogListFragment;
import sv.edu.ues.inspectflow.ui.common.UiUtils;
import sv.edu.ues.inspectflow.ui.main.MainActivity;

/** Módulo Perfil/Ajustes: datos de la cuenta, catálogos, modo offline, modo oscuro y cierre de sesión. */
public class ProfileFragment extends Fragment {

    private FragmentProfileBinding binding;
    private ProfileViewModel viewModel;
    private SessionManager session;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(ProfileViewModel.class);
        session = ServiceLocator.get().session();

        bindUser();
        binding.txtServer.setText(getString(R.string.server_label, ServiceLocator.get().backendLabel()));
        binding.txtVersion.setText(getString(R.string.app_version, BuildConfig.VERSION_NAME));

        binding.rowEditProfile.setOnClickListener(v -> navigate(R.id.editProfileFragment, null));
        binding.rowNotifications.setOnClickListener(v -> navigate(R.id.alertsFragment, null));
        binding.rowLocations.setOnClickListener(v -> openCatalog(CatalogListFragment.TYPE_LOCATIONS));
        binding.rowCategories.setOnClickListener(v -> openCatalog(CatalogListFragment.TYPE_CATEGORIES));
        binding.rowTemplates.setOnClickListener(v -> openCatalog(CatalogListFragment.TYPE_TEMPLATES));

        // Modo offline: pausa la sincronización
        binding.switchOffline.setChecked(session.isOfflineMode());
        binding.switchOffline.setOnCheckedChangeListener((b, checked) -> {
            session.setOfflineMode(checked);
            if (!checked) {
                SyncScheduler.requestSync(requireContext());
            }
        });

        // Modo oscuro
        int nightMask = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        binding.switchDark.setChecked(nightMask == Configuration.UI_MODE_NIGHT_YES);
        binding.switchDark.setOnCheckedChangeListener((b, checked) -> {
            session.setDarkMode(checked);
            AppCompatDelegate.setDefaultNightMode(checked
                    ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
        });

        binding.btnLogout.setOnClickListener(v -> viewModel.requestLogout());

        viewModel.rows().observe(getViewLifecycleOwner(), rows -> {
            ProfileViewModel.Stats s = ProfileViewModel.computeStats(rows);
            bindStat(binding.statCompleted, String.valueOf(s.completed), R.string.stat_completed, R.color.text_primary);
            bindStat(binding.statMonth, String.valueOf(s.thisMonth), R.string.stat_month, R.color.priority_medium);
            bindStat(binding.statOnTime, s.onTimePercent + "%", R.string.stat_on_time, R.color.done_fg);
        });
        viewModel.unsyncedBeforeLogout().observe(getViewLifecycleOwner(), event -> {
            Integer count = event.getIfNotHandled();
            if (count == null) {
                return;
            }
            if (count == 0) {
                UiUtils.confirm(requireContext(), R.string.logout_title, getString(R.string.logout_message),
                        R.string.logout, viewModel::logout);
                return;
            }
            // Con cambios pendientes nunca se borran: se envían o se conservan en el dispositivo.
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.logout_title)
                    .setMessage(getString(R.string.logout_unsynced_message, count))
                    .setPositiveButton(R.string.logout_sync_and_exit, (d, w) -> viewModel.syncAndLogout())
                    .setNeutralButton(R.string.logout_keep_and_exit, (d, w) -> viewModel.logoutKeepingData())
                    .setNegativeButton(R.string.action_cancel, null)
                    .show();
        });
        viewModel.syncLogoutFailed().observe(getViewLifecycleOwner(), event -> {
            AuthRepository.LogoutResult result = event.getIfNotHandled();
            if (result == null) {
                return;
            }
            String reason = result.syncMessage == null ? "" : result.syncMessage;
            String message = result.remaining > 0
                    ? getString(R.string.logout_sync_failed_message, result.remaining, reason)
                    : getString(R.string.logout_sync_failed_generic, reason);
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.logout_sync_failed_title)
                    .setMessage(message)
                    .setPositiveButton(R.string.logout_keep_and_exit, (d, w) -> viewModel.logoutKeepingData())
                    .setNegativeButton(R.string.logout_stay, null)
                    .show();
        });
        viewModel.loggingOut().observe(getViewLifecycleOwner(), busy -> {
            boolean b = busy != null && busy;
            binding.btnLogout.setEnabled(!b);
            binding.btnLogout.setText(b ? R.string.logout_in_progress : R.string.logout);
        });
        viewModel.loggedOut().observe(getViewLifecycleOwner(), event -> {
            if (event.getIfNotHandled() != null) {
                MainActivity.openAuth(requireActivity());
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        bindUser();
    }

    private void bindUser() {
        if (binding == null) {
            return;
        }
        String name = session.getUserName();
        binding.txtAvatar.setText(Formatters.initials(name));
        binding.txtName.setText(name);
        binding.txtEmail.setText(session.getUserEmail());
        binding.txtRole.setText(session.isAdmin() ? R.string.role_admin : R.string.role_inspector);
    }

    private void bindStat(LayoutStatTileBinding tile, String value, int label, int color) {
        tile.txtValue.setText(value);
        tile.txtValue.setTextColor(UiUtils.color(requireContext(), color));
        tile.txtLabel.setText(label);
    }

    private void openCatalog(String type) {
        Bundle args = new Bundle();
        args.putString("catalogType", type);
        navigate(R.id.catalogListFragment, args);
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
