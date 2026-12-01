package sv.edu.ues.inspectflow.ui.inspection;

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
import sv.edu.ues.inspectflow.data.local.model.CheckpointRow;
import sv.edu.ues.inspectflow.databinding.ItemCheckpointBinding;
import sv.edu.ues.inspectflow.domain.AnswerResult;
import sv.edu.ues.inspectflow.ui.common.UiUtils;

/** Puntos de control con su resultado (Cumple / No cumple / No aplica). */
public class CheckpointAdapter extends ListAdapter<CheckpointRow, CheckpointAdapter.Holder> {

    public interface Listener {
        void onOpen(CheckpointRow row);

        void onQuickCheck(CheckpointRow row);
    }

    private final Listener listener;
    private boolean readOnly;

    public CheckpointAdapter(Listener listener) {
        super(DIFF);
        this.listener = listener;
    }

    public void setReadOnly(boolean readOnly) {
        if (this.readOnly != readOnly) {
            this.readOnly = readOnly;
            notifyDataSetChanged();
        }
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemCheckpointBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        CheckpointRow row = getItem(position);
        ItemCheckpointBinding b = holder.binding;
        Context c = b.getRoot().getContext();

        String text = row.text;
        if (!row.required) {
            text = text + " (" + c.getString(R.string.optional) + ")";
        }
        b.txtQuestion.setText(text);

        int icon;
        int tint;
        if (AnswerResult.COMPLIES.equals(row.result)) {
            icon = R.drawable.ic_check_circle;
            tint = R.color.done_fg;
            b.txtResult.setText(R.string.result_complies);
        } else if (AnswerResult.NOT_COMPLIES.equals(row.result)) {
            icon = R.drawable.ic_cancel;
            tint = R.color.error_fg;
            b.txtResult.setText(R.string.result_fails);
        } else if (AnswerResult.NOT_APPLICABLE.equals(row.result)) {
            icon = R.drawable.ic_remove_circle;
            tint = R.color.neutral_fg;
            b.txtResult.setText(R.string.result_na);
        } else {
            icon = R.drawable.ic_checkbox_empty;
            tint = 0;
        }
        b.btnQuickCheck.setImageResource(icon);
        b.btnQuickCheck.setImageTintList(tint == 0 ? null : ColorStateList.valueOf(UiUtils.color(c, tint)));
        b.txtResult.setVisibility(row.isAnswered() ? View.VISIBLE : View.GONE);
        if (tint != 0) {
            b.txtResult.setTextColor(UiUtils.color(c, tint));
        }
        boolean hasObservation = row.observation != null && !row.observation.isEmpty();
        b.txtObservation.setVisibility(hasObservation ? View.VISIBLE : View.GONE);
        b.txtObservation.setText(hasObservation ? "“" + row.observation + "”" : null);
        b.imgComment.setVisibility(hasObservation ? View.VISIBLE : View.GONE);

        b.getRoot().setOnClickListener(v -> listener.onOpen(row));
        b.btnQuickCheck.setEnabled(!readOnly);
        b.btnQuickCheck.setOnClickListener(v -> listener.onQuickCheck(row));
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemCheckpointBinding binding;

        Holder(ItemCheckpointBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    private static final DiffUtil.ItemCallback<CheckpointRow> DIFF = new DiffUtil.ItemCallback<CheckpointRow>() {
        @Override
        public boolean areItemsTheSame(@NonNull CheckpointRow a, @NonNull CheckpointRow b) {
            return a.questionId.equals(b.questionId);
        }

        @Override
        public boolean areContentsTheSame(@NonNull CheckpointRow a, @NonNull CheckpointRow b) {
            return Objects.equals(a.result, b.result) && Objects.equals(a.observation, b.observation)
                    && Objects.equals(a.text, b.text) && a.required == b.required;
        }
    };
}
