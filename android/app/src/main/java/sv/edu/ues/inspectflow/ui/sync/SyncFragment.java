package sv.edu.ues.inspectflow.ui.sync;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import java.util.List;

import sv.edu.ues.inspectflow.R;
import sv.edu.ues.inspectflow.core.Formatters;
import sv.edu.ues.inspectflow.data.local.entity.SyncLogEntity;
import sv.edu.ues.inspectflow.data.local.model.SyncCounts;
import sv.edu.ues.inspectflow.data.local.model.SyncItem;
import sv.edu.ues.inspectflow.databinding.FragmentSyncBinding;
import sv.edu.ues.inspectflow.databinding.ItemLogBinding;
import sv.edu.ues.inspectflow.domain.SyncState;
import sv.edu.ues.inspectflow.ui.common.UiUtils;
import sv.edu.ues.inspectflow.ui.main.MainActivity;

/** Módulo Sincronización (pantallas "Estado", "Sincronización exitosa" y "Sincronización fallida"). */
public class SyncFragment extends Fragment {

    private FragmentSyncBinding binding;
    private SyncViewModel viewModel;
    private SyncItemAdapter adapter;
    private boolean online = true;
    private boolean offlineMode;
    private boolean running;
    private String failure;
    private long lastSync;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSyncBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(SyncViewModel.class);

        adapter = new SyncItemAdapter(new SyncItemAdapter.Listener() {
            @Override
            public void onRetry(SyncItem item) {
                viewModel.retryItem(item);
            }

            @Override
            public void onOpen(SyncItem item) {
                if (SyncItem.TYPE_INSPECTION.equals(item.type) && !item.deleted) {
                    Bundle args = new Bundle();
                    args.putString("inspectionId", item.id);
                    NavHostFragment.findNavController(SyncFragment.this).navigate(R.id.inspectionFragment, args);
                }
            }
        });
        binding.recyclerItems.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerItems.setAdapter(adapter);

        binding.btnSync.setOnClickListener(v -> {
            if (failure != null) {
                viewModel.retryAll();
            } else {
                viewModel.syncNow();
            }
        });
        binding.btnRelogin.setOnClickListener(v -> MainActivity.openAuth(requireActivity()));

        viewModel.counts().observe(getViewLifecycleOwner(), this::renderCounts);
        viewModel.unsynced().observe(getViewLifecycleOwner(), this::renderItems);
        viewModel.log().observe(getViewLifecycleOwner(), this::renderLog);
        viewModel.running().observe(getViewLifecycleOwner(), r -> {
            running = r != null && r;
            renderButton();
        });
        viewModel.failure().observe(getViewLifecycleOwner(), f -> {
            failure = f;
            binding.bannerFailure.setVisibility(f != null ? View.VISIBLE : View.GONE);
            binding.txtFailureMessage.setText(f);
            renderButton();
        });
        viewModel.lastSync().observe(getViewLifecycleOwner(), ts -> {
            lastSync = ts == null ? 0 : ts;
            String text = lastSync > 0
                    ? getString(R.string.last_sync, Formatters.relativeDay(lastSync))
                    : getString(R.string.never_synced);
            binding.txtLastSync.setText(text);
            binding.txtAllSyncedLast.setText(text);
        });
        viewModel.online().observe(getViewLifecycleOwner(), o -> {
            online = o == null || o;
            renderOfflineBanner();
        });
        viewModel.offlineMode().observe(getViewLifecycleOwner(), m -> {
            offlineMode = m != null && m;
            renderOfflineBanner();
            renderButton();
        });
        viewModel.sessionExpired().observe(getViewLifecycleOwner(), expired ->
                binding.bannerSession.setVisibility(Boolean.TRUE.equals(expired) ? View.VISIBLE : View.GONE));
        viewModel.messages().observe(getViewLifecycleOwner(), event -> {
            String message = event.getIfNotHandled();
            if (message != null) {
                UiUtils.snackbar(binding.getRoot(), message);
            }
        });
    }

    private void renderCounts(SyncCounts c) {
        int pending = c == null ? 0 : c.pending;
        int synced = c == null ? 0 : c.synced;
        int errors = c == null ? 0 : c.errors;
        UiUtils.bindTile(binding.tilePending, pending, R.string.sync_pending, R.drawable.bg_tile_pending, R.color.pending_fg);
        UiUtils.bindTile(binding.tileSynced, synced, R.string.sync_synced, R.drawable.bg_tile_done, R.color.done_fg);
        UiUtils.bindTile(binding.tileErrors, errors, R.string.sync_errors, R.drawable.bg_tile_error, R.color.error_fg);
    }

    private void renderItems(List<SyncItem> items) {
        adapter.submitList(items);
        boolean empty = items == null || items.isEmpty();
        binding.cardAllSynced.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.recyclerItems.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.txtItemsTitle.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (!empty) {
            int errors = 0;
            for (SyncItem i : items) {
                if (SyncState.ERROR.equals(i.syncState)) {
                    errors++;
                }
            }
            binding.txtItemsTitle.setText(errors > 0
                    ? getString(R.string.errors_title, errors)
                    : getString(R.string.unsynced_title, items.size()));
        }
    }

    private void renderLog(List<SyncLogEntity> logs) {
        binding.containerLog.removeAllViews();
        LayoutInflater inflater = getLayoutInflater();
        if (logs == null || logs.isEmpty()) {
            ItemLogBinding b = ItemLogBinding.inflate(inflater, binding.containerLog, false);
            b.txtMessage.setText(R.string.no_log);
            b.dot.setVisibility(View.INVISIBLE);
            binding.containerLog.addView(b.getRoot());
            return;
        }
        for (SyncLogEntity log : logs) {
            ItemLogBinding b = ItemLogBinding.inflate(inflater, binding.containerLog, false);
            b.txtMessage.setText(log.message);
            b.txtTime.setText(Formatters.relativeDay(log.timestamp));
            int color = SyncLogEntity.ERROR.equals(log.level) ? R.color.error_fg
                    : SyncLogEntity.WARN.equals(log.level) ? R.color.warning_fg : R.color.done_fg;
            UiUtils.tintBackground(b.dot, UiUtils.color(requireContext(), color));
            binding.containerLog.addView(b.getRoot());
        }
    }

    /** Botón normal ("Sincronizar con Servidor") o rojo ("Reintentar sincronización") como en el mockup. */
    private void renderButton() {
        binding.progressSync.setVisibility(running ? View.VISIBLE : View.GONE);
        binding.btnSync.setEnabled(!running && !offlineMode);
        if (running) {
            binding.btnSync.setText(R.string.action_syncing);
        } else if (failure != null) {
            binding.btnSync.setText(R.string.action_retry_sync);
        } else {
            binding.btnSync.setText(R.string.action_sync_now);
        }
        binding.btnSync.setBackgroundTintList(ContextCompat.getColorStateList(requireContext(),
                failure != null && !running ? R.color.button_danger_bg : R.color.button_bg));
    }

    private void renderOfflineBanner() {
        if (offlineMode) {
            binding.bannerOffline.setText(R.string.banner_offline_mode);
            binding.bannerOffline.setVisibility(View.VISIBLE);
        } else if (!online) {
            binding.bannerOffline.setText(R.string.banner_offline);
            binding.bannerOffline.setVisibility(View.VISIBLE);
        } else {
            binding.bannerOffline.setVisibility(View.GONE);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
