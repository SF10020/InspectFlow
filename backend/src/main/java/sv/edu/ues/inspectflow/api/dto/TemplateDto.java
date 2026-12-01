package sv.edu.ues.inspectflow.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record TemplateDto(
        UUID id,
        @NotBlank(message = "El nombre es obligatorio") @Size(max = 120) String name,
        @Size(max = 255) String description,
        @NotNull(message = "La categoría es obligatoria") UUID categoryId,
        @Min(value = 1, message = "El tiempo estimado debe ser mayor a 0") @Max(600) Integer estimatedMinutes,
        Boolean deleted,
        Long version,
        Long updatedAt,
        Long clientUpdatedAt,
        @Valid List<QuestionDto> questions) {
}
