package sv.edu.ues.inspectflow.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record InspectionDto(
        UUID id,
        @NotBlank(message = "El nombre de la inspección es obligatorio") @Size(max = 150) String name,
        @NotNull(message = "La plantilla es obligatoria") UUID templateId,
        @NotNull(message = "La ubicación es obligatoria") UUID locationId,
        @NotNull(message = "El inspector asignado es obligatorio") UUID assignedToId,
        UUID createdById,
        @NotNull(message = "La fecha programada es obligatoria") Long scheduledAt,
        String status,
        Integer progress,
        Integer compliance,
        @Size(max = 1000) String generalNotes,
        Long startedAt,
        Long completedAt,
        Boolean deleted,
        Long version,
        Long createdAt,
        Long updatedAt,
        Long clientUpdatedAt,
        @Valid List<AnswerDto> answers) {
}
