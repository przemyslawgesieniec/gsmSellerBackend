package pl.gesieniec.gsmseller.location;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PRIVATE)
@AllArgsConstructor
public class LocationRequest {
    @NotBlank(message = "Uzupełnij wymagane pole.") @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String name;
    private String address;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String city;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String phoneNumber;
}
