package pl.gesieniec.gsmseller.phone.stock.model;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class PhoneModelAssignmentRequest {
    @NotNull(message = "Uzupełnij wymagane pole.")
    private UUID phoneModelTechnicalId;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String ram;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String memory;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String color;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String simCardType;
}
