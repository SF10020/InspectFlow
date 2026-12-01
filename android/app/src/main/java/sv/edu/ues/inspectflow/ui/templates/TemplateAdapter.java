package sv.edu.ues.inspectflow.ui.templates;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import java.util.Objects;

import sv.edu.ues.inspectflow.R;
import sv.edu.ues.inspectflow.data.local.model.TemplateRow;
import sv.edu.ues.inspectflow.databinding.ItemTemplateBinding;
import sv.edu.ues.inspectflow.ui.common.UiUtils;

/** Tarjetas de plantilla seleccionables ("Elegir plantilla"). */
public class TemplateAdapter extends ListAdapter<TemplateRow, TemplateAdapter.Holder> {

    public interface OnSelect {
        void onSelect(TemplateRow row);
    }

    private final OnSelect onSelect;
    private String selectedId;

    public TemplateAdapter(OnSelect onSelect) {
        super(DIFF);
        this.onSelect = onSelect;
    }

    public void setSelectedId(String id) {
        if (!Objects.equals(selectedId, id)) {
            selectedId = id;
            notifyDataSetChanged();
        }
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemTemplateBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        TemplateRow row = getItem(position);
        ItemTemplateBinding b = holder.binding;
        Context c = b.getRoot().getContext();
        b.txtName.setText(row.template.name);
        b.txtMeta.setText(c.getString(R.string.template_meta, row.questionCount, row.template.estimatedMinutes));
        int categoryColor = UiUtils.parseColor(row.categoryColor, UiUtils.color(c, R.color.done_fg));
        b.txtCategory.setText(row.categoryName);
        b.txtCategory.setTextColor(categoryColor);
        UiUtils.tintBackground(b.iconBox, categoryColor);

        boolean selected = row.template.id.equals(selectedId);
        b.card.setStrokeColor(UiUtils.color(c, selected ? R.color.accent_text : R.color.border));
        b.card.setStrokeWidth(UiUtils.dp(c, selected ? 2 : 1));
        b.imgState.setImageResource(selected ? R.drawable.ic_check_circle : R.drawable.ic_chevron_right);
        b.imgState.setImageTintList(android.content.res.ColorStateList.valueOf(
                UiUtils.color(c, selected ? R.color.accent_text : R.color.text_secondary)));
        b.getRoot().setOnClickListener(v -> onSelect.onSelect(row));
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemTemplateBinding binding;

        Holder(ItemTemplateBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    private static final DiffUtil.ItemCallback<TemplateRow> DIFF = new DiffUtil.ItemCallback<TemplateRow>() {
        @Override
        public boolean areItemsTheSame(@NonNull TemplateRow a, @NonNull TemplateRow b) {
            return a.template.id.equals(b.template.id);
        }

        @Override
        public boolean areContentsTheSame(@NonNull TemplateRow a, @NonNull TemplateRow b) {
            return a.template.version == b.template.version
                    && a.template.clientUpdatedAt == b.template.clientUpdatedAt
                    && a.questionCount == b.questionCount
                    && Objects.equals(a.categoryName, b.categoryName)
                    && Objects.equals(a.categoryColor, b.categoryColor);
        }
    };
}
