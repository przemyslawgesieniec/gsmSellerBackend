package pl.gesieniec.gsmseller.repair.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class RepairClientDto {
    private UUID technicalId;
    @NotBlank(message = "Uzupełnij wymagane pole.") @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String name;
    @NotBlank(message = "Uzupełnij wymagane pole.") @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String surname;
    @NotBlank(message = "Uzupełnij wymagane pole.") @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String phoneNumber;
}
