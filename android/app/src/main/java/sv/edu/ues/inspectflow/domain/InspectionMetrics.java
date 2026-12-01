package sv.edu.ues.inspectflow.domain;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * Cálculo de progreso y cumplimiento. Es la misma fórmula que aplica el servidor,
 * de modo que la app muestra valores correctos aun sin conexión.
 * <ul>
 *   <li>progreso = respondidas / puntos activos × 100</li>
 *   <li>cumplimiento = CUMPLE / (CUMPLE + NO_CUMPLE) × 100; NO_APLICA no cuenta;
 *       si todas son NO_APLICA el cumplimiento es 100.</li>
 * </ul>
 */
public final class InspectionMetrics {

    /** Punto de control mínimo para el cálculo. */
    public static final class Point {
        public final String questionId;
        public final boolean required;

        public Point(String questionId, boolean required) {
            this.questionId = questionId;
            this.required = required;
        }
    }

    public final int progress;
    public final int compliance;
    public final int answered;
    public final int total;
    public final int missingRequired;

    private InspectionMetrics(int progress, int compliance, int answered, int total, int missingRequired) {
        this.progress = progress;
        this.compliance = compliance;
        this.answered = answered;
        this.total = total;
        this.missingRequired = missingRequired;
    }

    /**
     * @param points  puntos de control activos de la plantilla
     * @param results mapa idPregunta -> resultado (CUMPLE, NO_CUMPLE, NO_APLICA)
     */
    public static InspectionMetrics compute(Collection<Point> points, Map<String, String> results) {
        Map<String, String> safe = results == null ? new HashMap<>() : results;
        int answered = 0;
        int ok = 0;
        int fail = 0;
        int missing = 0;
        for (Point p : points) {
            String r = safe.get(p.questionId);
            if (r == null) {
                if (p.required) {
                    missing++;
                }
                continue;
            }
            answered++;
            if (AnswerResult.COMPLIES.equals(r)) {
                ok++;
            } else if (AnswerResult.NOT_COMPLIES.equals(r)) {
                fail++;
            }
        }
        int total = points.size();
        int progress = total == 0 ? 0 : Math.round(answered * 100f / total);
        int compliance;
        if (answered == 0) {
            compliance = 0;
        } else if (ok + fail == 0) {
            compliance = 100;
        } else {
            compliance = Math.round(ok * 100f / (ok + fail));
        }
        return new InspectionMetrics(progress, compliance, answered, total, missing);
    }
}
