package sv.edu.ues.inspectflow.api.dto;

import sv.edu.ues.inspectflow.api.common.Times;
import sv.edu.ues.inspectflow.api.domain.Answer;
import sv.edu.ues.inspectflow.api.domain.Category;
import sv.edu.ues.inspectflow.api.domain.Incident;
import sv.edu.ues.inspectflow.api.domain.Inspection;
import sv.edu.ues.inspectflow.api.domain.InspectionTemplate;
import sv.edu.ues.inspectflow.api.domain.Location;
import sv.edu.ues.inspectflow.api.domain.Question;
import sv.edu.ues.inspectflow.api.domain.User;

import java.util.Comparator;
import java.util.List;

/** Conversión entidad -> DTO. Las fechas viajan como milisegundos epoch (UTC). */
public final class Mappers {

    private Mappers() {
    }

    public static UserDto toDto(User u) {
        return new UserDto(u.getId(), u.getFullName(), u.getEmail(), u.getRole().name(), u.isActive(),
                Times.toMillis(u.getUpdatedAt()));
    }

    public static CategoryDto toDto(Category c) {
        return new CategoryDto(c.getId(), c.getName(), c.getDescription(), c.getColor(), c.isDeleted(),
                c.getVersion(), Times.toMillis(c.getUpdatedAt()), Times.toMillis(c.getClientUpdatedAt()));
    }

    public static LocationDto toDto(Location l) {
        return new LocationDto(l.getId(), l.getName(), l.getAddress(), l.getDescription(), l.isDeleted(),
                l.getVersion(), Times.toMillis(l.getUpdatedAt()), Times.toMillis(l.getClientUpdatedAt()));
    }

    public static QuestionDto toDto(Question q) {
        return new QuestionDto(q.getId(), q.getText(), q.getPosition(), q.isRequired(), q.isDeleted());
    }

    public static TemplateDto toDto(InspectionTemplate t) {
        List<QuestionDto> questions = t.getQuestions().stream()
                .sorted(Comparator.comparingInt(Question::getPosition))
                .map(Mappers::toDto)
                .toList();
        return new TemplateDto(t.getId(), t.getName(), t.getDescription(), t.getCategory().getId(),
                t.getEstimatedMinutes(), t.isDeleted(), t.getVersion(), Times.toMillis(t.getUpdatedAt()),
                Times.toMillis(t.getClientUpdatedAt()), questions);
    }

    public static AnswerDto toDto(Answer a) {
        return new AnswerDto(a.getId(), a.getQuestion().getId(), a.getResult().name(), a.getObservation(),
                Times.toMillis(a.getAnsweredAt()));
    }

    public static InspectionDto toDto(Inspection i) {
        List<AnswerDto> answers = i.getAnswers().stream().map(Mappers::toDto).toList();
        return new InspectionDto(i.getId(), i.getName(), i.getTemplate().getId(), i.getLocation().getId(),
                i.getAssignedTo().getId(), i.getCreatedBy().getId(), Times.toMillis(i.getScheduledAt()),
                i.getStatus().name(), i.getProgress(), i.getCompliance(), i.getGeneralNotes(),
                Times.toMillis(i.getStartedAt()), Times.toMillis(i.getCompletedAt()), i.isDeleted(),
                i.getVersion(), Times.toMillis(i.getCreatedAt()), Times.toMillis(i.getUpdatedAt()),
                Times.toMillis(i.getClientUpdatedAt()), answers);
    }

    public static IncidentDto toDto(Incident x) {
        return new IncidentDto(x.getId(), x.getInspection().getId(),
                x.getQuestion() != null ? x.getQuestion().getId() : null, x.getDescription(),
                x.getPriority().name(), x.getStatus().name(), x.getCreatedBy().getId(), x.isDeleted(),
                x.getVersion(), Times.toMillis(x.getCreatedAt()), Times.toMillis(x.getUpdatedAt()),
                Times.toMillis(x.getClientUpdatedAt()));
    }
}
