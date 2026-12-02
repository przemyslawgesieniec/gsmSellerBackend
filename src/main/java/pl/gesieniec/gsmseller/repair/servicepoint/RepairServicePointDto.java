package pl.gesieniec.gsmseller.repair.servicepoint;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record RepairServicePointDto(UUID technicalId, @NotBlank(message = "Uzupełnij wymagane pole.") @Size(max = 255, message = "Maksymalnie 255 znaków.") String name) {
}
