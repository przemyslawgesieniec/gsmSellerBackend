package pl.gesieniec.gsmseller.user;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
public record FontSizeRequest(@NotNull(message = "Uzupełnij wymagane pole.") @Min(value = 0, message = "Wybierz poziom od 0 do 3.") @Max(value = 3, message = "Wybierz poziom od 0 do 3.") Integer level) {
}
