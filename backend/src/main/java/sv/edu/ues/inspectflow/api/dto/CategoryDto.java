package sv.edu.ues.inspectflow.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CategoryDto(
        UUID id,
        @NotBlank(message = "El nombre es obligatorio") @Size(max = 80) String name,
        @Size(max = 255) String description,
        @Pattern(regexp = "^#[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?$", message = "Color inválido (#RRGGBB)") String color,
        Boolean deleted,
        Long version,
        Long updatedAt,
        Long clientUpdatedAt) {
}
