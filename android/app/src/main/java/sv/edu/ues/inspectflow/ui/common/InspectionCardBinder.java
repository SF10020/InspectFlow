package sv.edu.ues.inspectflow.ui.common;

import android.view.View;

import sv.edu.ues.inspectflow.R;
import sv.edu.ues.inspectflow.domain.BusinessCalendar;
import sv.edu.ues.inspectflow.core.Formatters;
import sv.edu.ues.inspectflow.data.local.entity.InspectionEntity;
import sv.edu.ues.inspectflow.data.local.model.InspectionRow;
import sv.edu.ues.inspectflow.databinding.ItemInspectionBinding;
import sv.edu.ues.inspectflow.domain.SyncState;

/** Pinta una tarjeta de inspección (lista de inspecciones y dashboard). */
public final class InspectionCardBinder {

    private InspectionCardBinder() {
    }

    public static void bind(ItemInspectionBinding b, InspectionRow row, boolean relativeDate) {
        InspectionEntity i = row.inspection;
        b.txtTitle.setText(i.name);
        UiUtils.bindInspectionStatus(b.txtStatus, i);
        b.txtAssignee.setText(row.assigneeName != null ? row.assigneeName
                : b.getRoot().getContext().getString(R.string.unassigned));
        String date = relativeDate ? Formatters.schedule(i.scheduledAt) : Formatters.shortDate(i.scheduledAt);
        if (BusinessCalendar.isCompletedLate(i.status, i.scheduledAt, i.completedAt)) {
            date += b.getRoot().getContext().getString(R.string.late_suffix);
        }
        b.txtDate.setText(date);
        // Vencida: la fecha se resalta en rojo (la inspección sigue disponible para completarse).
        b.txtDate.setTextColor(UiUtils.color(b.getRoot().getContext(),
                UiUtils.isOverdue(i) ? R.color.error_fg : R.color.text_secondary));
        String location = row.locationName == null ? "" : row.locationName;
        if (row.locationAddress != null) {
            location = location + ", " + row.locationAddress;
        }
        b.txtLocation.setText(location);
        UiUtils.bindProgress(b.progressBar, b.txtProgress, i.status, i.progress);
        b.imgSyncPending.setVisibility(SyncState.SYNCED.equals(i.syncState) ? View.GONE : View.VISIBLE);
    }
}
