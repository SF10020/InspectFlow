package sv.edu.ues.inspectflow.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record AnswerDto(
        @NotNull UUID id,
        @NotNull UUID questionId,
        @NotBlank(message = "El resultado es obligatorio") String result,
        @Size(max = 500, message = "La observación admite máximo 500 caracteres") String observation,
        Long answeredAt) {
}
