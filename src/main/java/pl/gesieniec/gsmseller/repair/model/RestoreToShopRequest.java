package pl.gesieniec.gsmseller.repair.model;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.Data;

@Data
public class RestoreToShopRequest {
    @DecimalMin(value = "0", message = "Kwota nie może być ujemna.") @Digits(integer = 36, fraction = 2, message = "Podaj kwotę z maksymalnie dwoma miejscami po przecinku.")
    private BigDecimal repairPrice;
    @DecimalMin(value = "0", message = "Kwota nie może być ujemna.") @Digits(integer = 36, fraction = 2, message = "Podaj kwotę z maksymalnie dwoma miejscami po przecinku.")
    private BigDecimal sellingPrice;
    @NotNull(message = "Uzupełnij wymagane pole.")
    private UUID locationTechnicalId;
}
