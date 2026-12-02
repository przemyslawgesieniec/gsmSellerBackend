package pl.gesieniec.gsmseller.receipt.model;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import pl.gesieniec.gsmseller.common.ItemType;

@ToString
@Getter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ItemRequest {
    private UUID technicalId;
    @NotNull(message = "Uzupełnij wymagane pole.")
    private ItemType itemType;
    @Min(value = 0, message = "Gwarancja nie może być ujemna.")
    private Integer warrantyMonths;
    private Boolean used;
    @NotNull(message = "Uzupełnij wymagane pole.") @DecimalMin(value = "0", message = "Kwota nie może być ujemna.") @Digits(integer = 36, fraction = 2, message = "Podaj kwotę z maksymalnie dwoma miejscami po przecinku.")
    private BigDecimal price;
    @NotBlank(message = "Uzupełnij wymagane pole.") @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String description;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String sellingInfo;
}