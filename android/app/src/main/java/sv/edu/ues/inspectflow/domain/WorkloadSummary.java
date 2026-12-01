package sv.edu.ues.inspectflow.domain;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Indicadores de seguimiento para el dashboard: totales por estado (incluida "Vencida", que se
 * calcula), carga por inspector y cantidad de inspecciones programadas por día.
 */
public final class WorkloadSummary {

    /** Datos mínimos de una inspección para el cálculo. */
    public static final class Item {
        public final String assigneeId;
        public final String status;
        public final long scheduledAt;

        public Item(String assigneeId, String status, long scheduledAt) {
            this.assigneeId = assigneeId;
            this.status = status;
            this.scheduledAt = scheduledAt;
        }
    }

    /** Conteo por estado efectivo (pendiente y en progreso excluyen las vencidas). */
    public static final class Counts {
        public int pending;
        public int inProgress;
        public int overdue;
        public int completed;
        /** Programadas para hoy (cualquier estado). */
        public int today;

        public int total() {
            return pending + inProgress + overdue + completed;
        }

        void add(Item item, long now, LocalDate today) {
            if (InspectionStatus.COMPLETED.equals(item.status)) {
                completed++;
            } else if (BusinessCalendar.isOverdue(item.status, item.scheduledAt, now)) {
                overdue++;
            } else if (InspectionStatus.IN_PROGRESS.equals(item.status)) {
                inProgress++;
            } else {
                pending++;
            }
            if (BusinessCalendar.dayOf(item.scheduledAt).equals(today)) {
                this.today++;
            }
        }
    }

    public final Counts totals = new Counts();
    /** Carga por inspector (id → conteos), en el orden de la lista de inspectores recibida. */
    public final Map<String, Counts> byInspector = new LinkedHashMap<>();
    /** Inspecciones programadas por día, de hoy a hoy + 8 (ventana de planificación). */
    public final Map<LocalDate, Integer> byDay = new LinkedHashMap<>();

    private WorkloadSummary() {
    }

    public static WorkloadSummary compute(Collection<Item> items, List<String> inspectorIds, long now) {
        WorkloadSummary s = new WorkloadSummary();
        LocalDate today = BusinessCalendar.today(now);
        for (String id : inspectorIds == null ? new ArrayList<String>() : inspectorIds) {
            s.byInspector.put(id, new Counts());
        }
        for (int d = 0; d <= BusinessCalendar.MAX_DAYS_AHEAD; d++) {
            s.byDay.put(today.plusDays(d), 0);
        }
        for (Item item : items) {
            s.totals.add(item, now, today);
            Counts c = s.byInspector.get(item.assigneeId);
            if (c != null) {
                c.add(item, now, today);
            }
            LocalDate day = BusinessCalendar.dayOf(item.scheduledAt);
            Integer n = s.byDay.get(day);
            if (n != null) {
                s.byDay.put(day, n + 1);
            }
        }
        return s;
    }
}
