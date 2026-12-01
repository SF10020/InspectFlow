package sv.edu.ues.inspectflow.ui.common;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.util.TypedValue;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;

import sv.edu.ues.inspectflow.R;
import sv.edu.ues.inspectflow.databinding.LayoutErrorBannerBinding;
import sv.edu.ues.inspectflow.databinding.LayoutSummaryTileBinding;
import sv.edu.ues.inspectflow.data.local.entity.InspectionEntity;
import sv.edu.ues.inspectflow.domain.BusinessCalendar;
import sv.edu.ues.inspectflow.domain.InspectionStatus;

/** Utilidades de presentación compartidas por las pantallas. */
public final class UiUtils {

    private UiUtils() {
    }

    public static String text(EditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }

    public static void clearErrors(TextInputLayout... layouts) {
        for (TextInputLayout l : layouts) {
            l.setError(null);
        }
    }

    public static void showBanner(LayoutErrorBannerBinding banner, String message) {
        banner.txtMessage.setText(message);
        banner.getRoot().setVisibility(View.VISIBLE);
    }

    public static void hideBanner(LayoutErrorBannerBinding banner) {
        banner.getRoot().setVisibility(View.GONE);
    }

    public static void hideKeyboard(View view) {
        InputMethodManager imm = (InputMethodManager) view.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }

    public static void snackbar(View anchor, String message) {
        if (anchor != null && message != null) {
            Snackbar.make(anchor, message, Snackbar.LENGTH_LONG).show();
        }
    }

    public static void confirm(Context context, @StringRes int title, String message, @StringRes int positive,
                               Runnable onConfirm) {
        new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(positive, (d, w) -> onConfirm.run())
                .show();
    }

    public static int color(Context context, @ColorRes int res) {
        return ContextCompat.getColor(context, res);
    }

    public static int dp(Context context, int value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                context.getResources().getDisplayMetrics()));
    }

    public static int parseColor(String hex, int fallback) {
        if (hex == null) {
            return fallback;
        }
        try {
            return Color.parseColor(hex);
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    // ------------------------------------------------------------------ estados de inspección

    @ColorRes
    public static int statusColorRes(String status) {
        if (InspectionStatus.COMPLETED.equals(status)) {
            return R.color.done_fg;
        }
        if (InspectionStatus.IN_PROGRESS.equals(status)) {
            return R.color.progress_fg;
        }
        return R.color.pending_fg;
    }

    @DrawableRes
    public static int statusChipRes(String status) {
        if (InspectionStatus.COMPLETED.equals(status)) {
            return R.drawable.bg_chip_done;
        }
        if (InspectionStatus.IN_PROGRESS.equals(status)) {
            return R.drawable.bg_chip_progress;
        }
        return R.drawable.bg_chip_pending;
    }

    @StringRes
    public static int statusLabel(String status) {
        if (InspectionStatus.COMPLETED.equals(status)) {
            return R.string.status_completed;
        }
        if (InspectionStatus.IN_PROGRESS.equals(status)) {
            return R.string.status_in_progress;
        }
        return R.string.status_pending;
    }

    public static void bindStatusChip(TextView chip, String status) {
        chip.setText(statusLabel(status));
        chip.setBackgroundResource(statusChipRes(status));
        chip.setTextColor(color(chip.getContext(), statusColorRes(status)));
    }

    /** Vencida/Atrasada (calculado): no completada y su día programado ya terminó. */
    public static boolean isOverdue(InspectionEntity inspection) {
        return BusinessCalendar.isOverdue(inspection.status, inspection.scheduledAt, System.currentTimeMillis());
    }

    /** Chip de estado considerando el estado calculado "Vencida". */
    public static void bindInspectionStatus(TextView chip, InspectionEntity inspection) {
        if (isOverdue(inspection)) {
            bindChip(chip, chip.getContext().getString(R.string.status_overdue), R.drawable.bg_chip_error,
                    R.color.error_fg);
        } else {
            bindStatusChip(chip, inspection.status);
        }
    }

    public static void bindChip(TextView chip, String text, @DrawableRes int background, @ColorRes int textColor) {
        chip.setText(text);
        chip.setBackgroundResource(background);
        chip.setTextColor(color(chip.getContext(), textColor));
    }

    public static void bindProgress(LinearProgressIndicator bar, TextView percent, String status, int progress) {
        int c = color(bar.getContext(), statusColorRes(status));
        bar.setIndicatorColor(c);
        bar.setProgressCompat(progress, false);
        percent.setText(progress + "%");
        percent.setTextColor(c);
    }

    public static void bindTile(LayoutSummaryTileBinding tile, int count, @StringRes int label,
                                @DrawableRes int background, @ColorRes int textColor) {
        Context c = tile.getRoot().getContext();
        tile.getRoot().setBackgroundResource(background);
        tile.txtCount.setText(String.valueOf(count));
        tile.txtCount.setTextColor(color(c, textColor));
        tile.txtLabel.setText(label);
        tile.txtLabel.setTextColor(color(c, textColor));
    }

    public static void tintBackground(View view, int color) {
        view.setBackgroundTintList(ColorStateList.valueOf(color));
    }
}
