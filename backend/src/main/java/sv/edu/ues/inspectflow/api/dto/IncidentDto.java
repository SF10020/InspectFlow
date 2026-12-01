package sv.edu.ues.inspectflow.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record IncidentDto(
        UUID id,
        @NotNull(message = "La inspección es obligatoria") UUID inspectionId,
        UUID questionId,
        @NotBlank(message = "La descripción es obligatoria") @Size(max = 500) String description,
        @NotBlank(message = "La prioridad es obligatoria") String priority,
        String status,
        UUID createdById,
        Boolean deleted,
        Long version,
        Long createdAt,
        Long updatedAt,
        Long clientUpdatedAt) {
}
