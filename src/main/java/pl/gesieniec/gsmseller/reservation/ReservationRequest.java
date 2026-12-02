package pl.gesieniec.gsmseller.reservation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record ReservationRequest(
    @NotBlank(message = "Uzupełnij wymagane pole.") @Size(max = 255, message = "Maksymalnie 255 znaków.") String phoneNumber,
    @NotBlank(message = "Uzupełnij wymagane pole.") @Size(max = 255, message = "Maksymalnie 255 znaków.") String name,
    @NotNull(message = "Uzupełnij wymagane pole.") UUID technicalId
) {}
