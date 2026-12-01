package sv.edu.ues.inspectflow.ui.sync;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import java.util.Objects;

import sv.edu.ues.inspectflow.R;
import sv.edu.ues.inspectflow.core.Formatters;
import sv.edu.ues.inspectflow.data.local.model.SyncItem;
import sv.edu.ues.inspectflow.databinding.ItemSyncBinding;
import sv.edu.ues.inspectflow.domain.SyncState;
import sv.edu.ues.inspectflow.ui.common.UiUtils;

/** Registros pendientes o con error de sincronización. */
public class SyncItemAdapter extends ListAdapter<SyncItem, SyncItemAdapter.Holder> {

    public interface Listener {
        void onRetry(SyncItem item);

        void onOpen(SyncItem item);
    }

    private final Listener listener;

    public SyncItemAdapter(Listener listener) {
        super(DIFF);
        this.listener = listener;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemSyncBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        SyncItem item = getItem(position);
        ItemSyncBinding b = holder.binding;
        Context c = b.getRoot().getContext();

        String title = item.title == null ? "" : item.title;
        if (item.deleted) {
            title = c.getString(R.string.deleted_label) + ": " + title;
        }
        b.txtTitle.setText(title);
        b.imgType.setImageResource(iconFor(item.type));

        StringBuilder meta = new StringBuilder();
        if (item.updatedAt > 0) {
            meta.append(Formatters.relativeDay(item.updatedAt)).append("  •  ");
        }
        meta.append(c.getString(labelFor(item.type)));
        if (SyncItem.TYPE_INSPECTION.equals(item.type)) {
            meta.append("  •  ").append(c.getString(R.string.progress_percent, item.progress));
        }
        b.txtMeta.setText(meta.toString());

        boolean error = SyncState.ERROR.equals(item.syncState);
        b.txtErrorLabel.setVisibility(error ? View.VISIBLE : View.GONE);
        b.txtError.setVisibility(error && item.syncError != null ? View.VISIBLE : View.GONE);
        b.txtError.setText(item.syncError);
        b.btnRetry.setImageTintList(ColorStateList.valueOf(
                UiUtils.color(c, error ? R.color.error_fg : R.color.text_secondary)));
        b.btnRetry.setOnClickListener(v -> listener.onRetry(item));
        b.getRoot().setOnClickListener(v -> listener.onOpen(item));
    }

    private static int iconFor(String type) {
        switch (type) {
            case SyncItem.TYPE_INCIDENT:
                return R.drawable.ic_report;
            case SyncItem.TYPE_LOCATION:
                return R.drawable.ic_location;
            case SyncItem.TYPE_CATEGORY:
                return R.drawable.ic_category;
            case SyncItem.TYPE_TEMPLATE:
                return R.drawable.ic_list;
            default:
                return R.drawable.ic_inspections;
        }
    }

    private static int labelFor(String type) {
        switch (type) {
            case SyncItem.TYPE_INCIDENT:
                return R.string.type_incident;
            case SyncItem.TYPE_LOCATION:
                return R.string.type_location;
            case SyncItem.TYPE_CATEGORY:
                return R.string.type_category;
            case SyncItem.TYPE_TEMPLATE:
                return R.string.type_template;
            default:
                return R.string.type_inspection;
        }
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemSyncBinding binding;

        Holder(ItemSyncBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    private static final DiffUtil.ItemCallback<SyncItem> DIFF = new DiffUtil.ItemCallback<SyncItem>() {
        @Override
        public boolean areItemsTheSame(@NonNull SyncItem a, @NonNull SyncItem b) {
            return a.id.equals(b.id) && a.type.equals(b.type);
        }

        @Override
        public boolean areContentsTheSame(@NonNull SyncItem a, @NonNull SyncItem b) {
            return a.updatedAt == b.updatedAt && a.progress == b.progress && a.deleted == b.deleted
                    && Objects.equals(a.syncState, b.syncState) && Objects.equals(a.syncError, b.syncError)
                    && Objects.equals(a.title, b.title);
        }
    };
}
