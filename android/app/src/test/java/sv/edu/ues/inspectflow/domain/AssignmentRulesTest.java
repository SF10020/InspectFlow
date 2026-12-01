package sv.edu.ues.inspectflow.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Reglas de asignación y planificación (casos de prueba 1 a 7 del requerimiento).
 * "Hoy" = 10/10/2026 12:00 en la zona horaria de la operación (El Salvador).
 */
public class AssignmentRulesTest {

    private static final long NOW = at(2026, 10, 10, 12, 0);

    private static long at(int y, int m, int d, int h, int min) {
        return LocalDateTime.of(y, m, d, h, min).atZone(BusinessCalendar.ZONE).toInstant().toEpochMilli();
    }

    private static String validate(String assigneeRole, long scheduledAt, int alreadyScheduled) {
        return AssignmentRules.validateNewAssignment(Roles.ADMIN, assigneeRole, true, "Ana",
                scheduledAt, NOW, alreadyScheduled);
    }

    // ---- Casos 1, 2 y 3: máximo 5 por inspector y día

    @Test
    public void caso1_inspectorWithFourCanReceiveFifth() {
        assertNull(validate(Roles.INSPECTOR, at(2026, 10, 15, 9, 0), 4));
    }

    @Test
    public void caso2_inspectorWithFiveCannotReceiveSixth() {
        String error = validate(Roles.INSPECTOR, at(2026, 10, 15, 9, 0), 5);
        assertNotNull(error);
        assertTrue(error.contains("Ana ya tiene 5 inspecciones programadas para el 15/10/2026"));
    }

    @Test
    public void caso3_fullTodayButFreeTomorrow() {
        assertNotNull(validate(Roles.INSPECTOR, at(2026, 10, 10, 15, 0), 5));
        assertNull(validate(Roles.INSPECTOR, at(2026, 10, 11, 9, 0), 0));
    }

    // ---- Caso 4: solo INSPECTOR recibe; solo ADMIN asigna

    @Test
    public void caso4_adminCannotReceiveInspections() {
        assertEquals("Solo se pueden asignar inspecciones a usuarios con rol Inspector",
                validate(Roles.ADMIN, at(2026, 10, 12, 9, 0), 0));
        assertNotNull(validate(null, at(2026, 10, 12, 9, 0), 0));
    }

    @Test
    public void inspectorCannotCreateOrAssign() {
        assertNotNull(AssignmentRules.validateNewAssignment(Roles.INSPECTOR, Roles.INSPECTOR, true, "Ana",
                at(2026, 10, 12, 9, 0), NOW, 0));
    }

    @Test
    public void inactiveInspectorCannotReceive() {
        assertNotNull(AssignmentRules.validateNewAssignment(Roles.ADMIN, Roles.INSPECTOR, false, "Ana",
                at(2026, 10, 12, 9, 0), NOW, 0));
    }

    // ---- Caso 5: ventana de 8 días (hoy … hoy + 8, ambos incluidos)

    @Test
    public void caso5_planningWindowBounds() {
        assertNull(validate(Roles.INSPECTOR, at(2026, 10, 10, 23, 59), 0));      // hoy
        assertNull(validate(Roles.INSPECTOR, at(2026, 10, 18, 23, 59), 0));      // hoy + 8
        assertNotNull(validate(Roles.INSPECTOR, at(2026, 10, 19, 0, 0), 0));     // hoy + 9
        assertNotNull(validate(Roles.INSPECTOR, at(2026, 10, 9, 23, 59), 0));    // ayer
        assertEquals(LocalDate.of(2026, 10, 18), BusinessCalendar.lastPlannableDay(NOW));
    }

    // ---- Casos 6 y 7: vencida (calculada) y completada con retraso

    @Test
    public void caso6_notCompletedAfterScheduledDayIsOverdue() {
        long scheduled = at(2026, 10, 9, 9, 0);
        assertTrue(BusinessCalendar.isOverdue(InspectionStatus.PENDING, scheduled, NOW));
        assertTrue(BusinessCalendar.isOverdue(InspectionStatus.IN_PROGRESS, scheduled, NOW));
        assertEquals(1, BusinessCalendar.daysLate(scheduled, NOW));
        // El mismo día programado todavía no está vencida (aunque ya pasó la hora)
        assertFalse(BusinessCalendar.isOverdue(InspectionStatus.PENDING, at(2026, 10, 10, 8, 0), NOW));
        // Medianoche: a partir de las 00:00 del día siguiente
        assertTrue(BusinessCalendar.isOverdue(InspectionStatus.PENDING, at(2026, 10, 10, 8, 0),
                at(2026, 10, 11, 0, 0)));
    }

    @Test
    public void caso7_completedLateKeepsDelayInformation() {
        long scheduled = at(2026, 10, 7, 9, 0);
        long completedAt = at(2026, 10, 10, 11, 0);
        assertFalse(BusinessCalendar.isOverdue(InspectionStatus.COMPLETED, scheduled, NOW));
        assertTrue(BusinessCalendar.isCompletedLate(InspectionStatus.COMPLETED, scheduled, completedAt));
        assertEquals(3, BusinessCalendar.daysLate(scheduled, completedAt));
        assertFalse(BusinessCalendar.isCompletedLate(InspectionStatus.COMPLETED, scheduled, at(2026, 10, 7, 18, 0)));
    }

    @Test
    public void dayKeyUsesOperationTimeZone() {
        // 23:30 del 15/10 en El Salvador ya es 16/10 en UTC: la clave debe ser el día local.
        assertEquals("2026-10-15", BusinessCalendar.dayKey(at(2026, 10, 15, 23, 30)));
    }

    // ---- Dashboard: carga por inspector y por día

    @Test
    public void workloadSummaryCountsByStateInspectorAndDay() {
        List<WorkloadSummary.Item> items = new ArrayList<>(Arrays.asList(
                new WorkloadSummary.Item("a", InspectionStatus.PENDING, at(2026, 10, 10, 9, 0)),
                new WorkloadSummary.Item("a", InspectionStatus.IN_PROGRESS, at(2026, 10, 12, 9, 0)),
                new WorkloadSummary.Item("a", InspectionStatus.PENDING, at(2026, 10, 8, 9, 0)),      // vencida
                new WorkloadSummary.Item("b", InspectionStatus.COMPLETED, at(2026, 10, 8, 9, 0)),
                new WorkloadSummary.Item("b", InspectionStatus.PENDING, at(2026, 10, 10, 15, 0))));
        WorkloadSummary s = WorkloadSummary.compute(items, Arrays.asList("a", "b", "c"), NOW);
        assertEquals(5, s.totals.total());
        assertEquals(2, s.totals.pending);
        assertEquals(1, s.totals.inProgress);
        assertEquals(1, s.totals.overdue);
        assertEquals(1, s.totals.completed);
        assertEquals(2, s.totals.today);
        assertEquals(1, s.byInspector.get("a").overdue);
        assertEquals(1, s.byInspector.get("a").today);
        assertEquals(0, s.byInspector.get("c").total());
        assertEquals(9, s.byDay.size());
        assertEquals(Integer.valueOf(2), s.byDay.get(LocalDate.of(2026, 10, 10)));
    }
}
