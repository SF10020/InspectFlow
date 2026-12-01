package sv.edu.ues.inspectflow.ui.catalogs;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import sv.edu.ues.inspectflow.R;
import sv.edu.ues.inspectflow.databinding.ItemCatalogBinding;
import sv.edu.ues.inspectflow.ui.common.UiUtils;

public class CatalogAdapter extends ListAdapter<CatalogItem, CatalogAdapter.Holder> {

    public interface Listener {
        void onClick(CatalogItem item);

        void onLongClick(CatalogItem item);
    }

    private final Listener listener;
    private final int icon;
    private final boolean editable;

    public CatalogAdapter(@DrawableRes int icon, boolean editable, Listener listener) {
        super(DIFF);
        this.icon = icon;
        this.editable = editable;
        this.listener = listener;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemCatalogBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        CatalogItem item = getItem(position);
        ItemCatalogBinding b = holder.binding;
        Context c = b.getRoot().getContext();
        b.txtTitle.setText(item.title);
        b.txtSubtitle.setText(item.subtitle);
        b.txtSubtitle.setVisibility(item.subtitle == null || item.subtitle.isEmpty() ? View.GONE : View.VISIBLE);
        b.imgIcon.setImageResource(icon);
        if (item.color != null) {
            int color = UiUtils.parseColor(item.color, UiUtils.color(c, R.color.accent_text));
            b.iconBox.setBackgroundTintList(ColorStateList.valueOf(color));
            b.imgIcon.setImageTintList(ColorStateList.valueOf(UiUtils.color(c, R.color.white)));
        } else {
            b.iconBox.setBackgroundTintList(null);
            b.imgIcon.setImageTintList(ColorStateList.valueOf(UiUtils.color(c, R.color.accent_text)));
        }
        b.imgPending.setVisibility(item.pendingSync ? View.VISIBLE : View.GONE);
        b.imgAction.setVisibility(editable ? View.VISIBLE : View.GONE);
        b.getRoot().setOnClickListener(v -> listener.onClick(item));
        b.getRoot().setOnLongClickListener(v -> {
            listener.onLongClick(item);
            return true;
        });
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemCatalogBinding binding;

        Holder(ItemCatalogBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    private static final DiffUtil.ItemCallback<CatalogItem> DIFF = new DiffUtil.ItemCallback<CatalogItem>() {
        @Override
        public boolean areItemsTheSame(@NonNull CatalogItem a, @NonNull CatalogItem b) {
            return a.id.equals(b.id);
        }

        @Override
        public boolean areContentsTheSame(@NonNull CatalogItem a, @NonNull CatalogItem b) {
            return a.sameContent(b);
        }
    };
}
