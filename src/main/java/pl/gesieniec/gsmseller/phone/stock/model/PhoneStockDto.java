package pl.gesieniec.gsmseller.phone.stock.model;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

@ToString
@AllArgsConstructor
@Getter
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class PhoneStockDto {
    private UUID technicalId;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String model;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String ram;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String memory;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String color;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String simCardType;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String imei;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String name;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String source;
    private Status status;
    @DecimalMin(value = "0", message = "Kwota nie może być ujemna.") @Digits(integer = 36, fraction = 2, message = "Podaj kwotę z maksymalnie dwoma miejscami po przecinku.")
    private BigDecimal purchasePrice;
    @DecimalMin(value = "0", message = "Kwota nie może być ujemna.") @Digits(integer = 36, fraction = 2, message = "Podaj kwotę z maksymalnie dwoma miejscami po przecinku.")
    private BigDecimal sellingPrice;
    private BigDecimal soldFor;
    private String createDateTime;
    private String locationName;
    private PurchaseType purchaseType;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String comment;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String description;
    @Pattern(regexp = "|[0-9]{1,2}|100", message = "Podaj całkowity procent od 0 do 100.")
    private String batteryCondition;
    private boolean used;
    private Boolean isReserved;
    private Boolean hasOffer;
    private boolean afterService;
    private UUID phoneModelTechnicalId;
    private String phoneModelDisplayName;

}
