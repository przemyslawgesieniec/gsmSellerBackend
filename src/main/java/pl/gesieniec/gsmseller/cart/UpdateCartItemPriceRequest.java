package pl.gesieniec.gsmseller.cart;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import java.math.BigDecimal;

public record UpdateCartItemPriceRequest(
    @NotNull(message = "Uzupełnij wymagane pole.") @DecimalMin(value = "0.01", message = "Cena musi wynosić co najmniej 0,01 zł.") @Digits(integer = 8, fraction = 2, message = "Podaj cenę do 99 999 999,99 zł z maksymalnie dwoma miejscami po przecinku.") BigDecimal price
) {}
