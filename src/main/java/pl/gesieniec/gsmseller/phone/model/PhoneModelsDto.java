package pl.gesieniec.gsmseller.phone.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@Getter
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class PhoneModelsDto {
    private UUID technicalId;
    @NotBlank(message = "Uzupełnij wymagane pole.") @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String model;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String screen;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String screenResolution;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String displayType;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String memory;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String ram;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String simCardType;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String portType;
    private Boolean dualSim;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String colors;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String frontCameras;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String backCameras;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String batteryCapacity;
    @NotBlank(message = "Uzupełnij wymagane pole.") @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String brand;
    private String displayName;
    @Min(value = 0, message = "Minimalny priorytet to 0.") @Max(value = 10, message = "Maksymalny priorytet to 10.")
    private Integer displayPriority;
}
