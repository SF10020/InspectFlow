package sv.edu.ues.inspectflow.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record QuestionDto(
        @NotNull(message = "El id de la pregunta es obligatorio") UUID id,
        @NotBlank(message = "El texto de la pregunta es obligatorio") @Size(max = 255) String text,
        Integer position,
        Boolean required,
        Boolean deleted) {
}
