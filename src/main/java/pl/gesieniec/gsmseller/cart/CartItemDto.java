package pl.gesieniec.gsmseller.cart;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import pl.gesieniec.gsmseller.common.ItemType;

@Getter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class CartItemDto {
    private UUID technicalId;
    @NotBlank(message = "Uzupełnij wymagane pole.") @Size(max = 500, message = "Opis może mieć maksymalnie 500 znaków.")
    private String description;
    @NotNull(message = "Uzupełnij wymagane pole.") @DecimalMin(value = "0.01", message = "Cena musi wynosić co najmniej 0,01 zł.") @Digits(integer = 8, fraction = 2, message = "Podaj cenę do 99 999 999,99 zł z maksymalnie dwoma miejscami po przecinku.")
    private BigDecimal price;
    private ItemType itemType;
}
