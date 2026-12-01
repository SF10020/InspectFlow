package sv.edu.ues.inspectflow.api.service;

import sv.edu.ues.inspectflow.api.domain.Answer;
import sv.edu.ues.inspectflow.api.domain.AnswerResult;
import sv.edu.ues.inspectflow.api.domain.Question;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Cálculo de progreso y cumplimiento (misma fórmula que la app Android):
 * <ul>
 *   <li>progreso = respondidas / preguntas activas × 100</li>
 *   <li>cumplimiento = CUMPLE / (CUMPLE + NO_CUMPLE) × 100 (NO_APLICA no cuenta);
 *       si todo es NO_APLICA, el cumplimiento es 100.</li>
 * </ul>
 */
public record InspectionMetrics(int progress, int compliance, int missingRequired) {

    public static InspectionMetrics compute(Collection<Question> activeQuestions, Collection<Answer> answers) {
        Set<UUID> answered = new HashSet<>();
        int ok = 0;
        int fail = 0;
        Set<UUID> activeIds = new HashSet<>();
        for (Question q : activeQuestions) {
            activeIds.add(q.getId());
        }
        for (Answer a : answers) {
            UUID qid = a.getQuestion().getId();
            if (!activeIds.contains(qid)) {
                continue;
            }
            answered.add(qid);
            if (a.getResult() == AnswerResult.CUMPLE) {
                ok++;
            } else if (a.getResult() == AnswerResult.NO_CUMPLE) {
                fail++;
            }
        }
        int total = activeIds.size();
        int progress = total == 0 ? 0 : Math.round(answered.size() * 100f / total);
        int compliance;
        if (answered.isEmpty()) {
            compliance = 0;
        } else if (ok + fail == 0) {
            compliance = 100;
        } else {
            compliance = Math.round(ok * 100f / (ok + fail));
        }
        int missing = 0;
        for (Question q : activeQuestions) {
            if (q.isRequired() && !answered.contains(q.getId())) {
                missing++;
            }
        }
        return new InspectionMetrics(progress, compliance, missing);
    }
}
