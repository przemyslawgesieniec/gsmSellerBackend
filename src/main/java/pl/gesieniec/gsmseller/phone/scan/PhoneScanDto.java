package pl.gesieniec.gsmseller.phone.scan;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.jspecify.annotations.NonNull;
import java.util.UUID;
import pl.gesieniec.gsmseller.phone.stock.model.PurchaseType;

@ToString
@Getter
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class PhoneScanDto {
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String model;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String ram;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String memory;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String color;
    @Setter
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String simCardType;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String imei;
    @Setter
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String source;
    @Setter
    @NotBlank(message = "Uzupełnij wymagane pole.") @DecimalMin(value = "0", message = "Kwota nie może być ujemna.") @Digits(integer = 36, fraction = 2, message = "Podaj kwotę z maksymalnie dwoma miejscami po przecinku.")
    private String initialPrice;
    @Setter
    @NotBlank(message = "Uzupełnij wymagane pole.") @DecimalMin(value = "0", message = "Kwota nie może być ujemna.") @Digits(integer = 36, fraction = 2, message = "Podaj kwotę z maksymalnie dwoma miejscami po przecinku.")
    private String sellingPrice;
    @Setter
    @NotBlank(message = "Uzupełnij wymagane pole.") @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String name;
    @Setter
    @NotNull(message = "Uzupełnij wymagane pole.")
    private PurchaseType purchaseType;
    @Setter
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String comment;
    @Setter
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String description;
    @Setter
    @Pattern(regexp = "|[0-9]{1,2}|100", message = "Podaj całkowity procent od 0 do 100.")
    private String batteryCondition;
    @Setter
    private boolean used;
    @Setter
    private boolean damaged;
    @Setter
    private UUID phoneModelTechnicalId;


    public PhoneScanDto(String model, String ram, String memory, String color, String imei) {
        this.model = model;
        this.ram = ram;
        this.memory = memory;
        this.color = color;
        this.imei = imei;
    }

    public void normalizeData(){
        if (ram != null) {
            ram = ram.replaceAll("\\D", "");
        }
        if (memory != null) {
            memory = memory.replaceAll("\\D", "");
        }
    }

}
