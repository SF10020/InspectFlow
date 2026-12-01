package sv.edu.ues.inspectflow.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record LocationDto(
        UUID id,
        @NotBlank(message = "El nombre es obligatorio") @Size(max = 120) String name,
        @Size(max = 200) String address,
        @Size(max = 255) String description,
        Boolean deleted,
        Long version,
        Long updatedAt,
        Long clientUpdatedAt) {
}
