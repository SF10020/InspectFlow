package sv.edu.ues.inspectflow.domain;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Verifica que la app calcule progreso y cumplimiento igual que el servidor. */
public class InspectionMetricsTest {

    private final List<InspectionMetrics.Point> points = Arrays.asList(
            new InspectionMetrics.Point("q1", true),
            new InspectionMetrics.Point("q2", true),
            new InspectionMetrics.Point("q3", true),
            new InspectionMetrics.Point("q4", false),
            new InspectionMetrics.Point("q5", true),
            new InspectionMetrics.Point("q6", true));

    @Test
    public void noAnswersMeansZeroProgressAndAllRequiredMissing() {
        InspectionMetrics m = InspectionMetrics.compute(points, new HashMap<>());
        assertEquals(0, m.progress);
        assertEquals(0, m.compliance);
        assertEquals(5, m.missingRequired);
    }

    @Test
    public void partialAnswersRoundProgress() {
        Map<String, String> r = new HashMap<>();
        r.put("q1", AnswerResult.COMPLIES);
        InspectionMetrics m = InspectionMetrics.compute(points, r);
        assertEquals(17, m.progress);
        assertEquals(100, m.compliance);
        assertEquals(4, m.missingRequired);
    }

    @Test
    public void notApplicableDoesNotAffectCompliance() {
        Map<String, String> r = new HashMap<>();
        r.put("q1", AnswerResult.COMPLIES);
        r.put("q2", AnswerResult.NOT_COMPLIES);
        r.put("q3", AnswerResult.COMPLIES);
        r.put("q4", AnswerResult.NOT_APPLICABLE);
        r.put("q5", AnswerResult.COMPLIES);
        r.put("q6", AnswerResult.COMPLIES);
        InspectionMetrics m = InspectionMetrics.compute(points, r);
        assertEquals(100, m.progress);
        assertEquals(80, m.compliance);
        assertEquals(0, m.missingRequired);
    }

    @Test
    public void allNotApplicableIsFullCompliance() {
        Map<String, String> r = new HashMap<>();
        r.put("q1", AnswerResult.NOT_APPLICABLE);
        InspectionMetrics m = InspectionMetrics.compute(points, r);
        assertEquals(100, m.compliance);
    }

    @Test
    public void optionalQuestionsAreNotRequiredToComplete() {
        Map<String, String> r = new HashMap<>();
        for (String id : new String[]{"q1", "q2", "q3", "q5", "q6"}) {
            r.put(id, AnswerResult.COMPLIES);
        }
        InspectionMetrics m = InspectionMetrics.compute(points, r);
        assertEquals(0, m.missingRequired);
        assertEquals(83, m.progress);
    }
}
