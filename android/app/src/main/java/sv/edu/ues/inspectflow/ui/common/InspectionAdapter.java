package sv.edu.ues.inspectflow.ui.common;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import java.util.Objects;

import sv.edu.ues.inspectflow.data.local.model.InspectionRow;
import sv.edu.ues.inspectflow.databinding.ItemInspectionBinding;

public class InspectionAdapter extends ListAdapter<InspectionRow, InspectionAdapter.Holder> {

    public interface OnClick {
        void onClick(InspectionRow row);
    }

    private final OnClick onClick;

    public InspectionAdapter(OnClick onClick) {
        super(DIFF);
        this.onClick = onClick;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemInspectionBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        InspectionRow row = getItem(position);
        InspectionCardBinder.bind(holder.binding, row, false);
        holder.binding.getRoot().setOnClickListener(v -> onClick.onClick(row));
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemInspectionBinding binding;

        Holder(ItemInspectionBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    private static final DiffUtil.ItemCallback<InspectionRow> DIFF = new DiffUtil.ItemCallback<InspectionRow>() {
        @Override
        public boolean areItemsTheSame(@NonNull InspectionRow a, @NonNull InspectionRow b) {
            return a.inspection.id.equals(b.inspection.id);
        }

        @Override
        public boolean areContentsTheSame(@NonNull InspectionRow a, @NonNull InspectionRow b) {
            return a.inspection.clientUpdatedAt == b.inspection.clientUpdatedAt
                    && a.inspection.version == b.inspection.version
                    && a.inspection.progress == b.inspection.progress
                    && Objects.equals(a.inspection.status, b.inspection.status)
                    && Objects.equals(a.inspection.syncState, b.inspection.syncState)
                    && Objects.equals(a.assigneeName, b.assigneeName)
                    && Objects.equals(a.locationName, b.locationName);
        }
    };
}
