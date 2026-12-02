package pl.gesieniec.gsmseller.phone.scan;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pl.gesieniec.gsmseller.phone.stock.model.PurchaseType;

@RestController
@RequestMapping("/api/v1/phones")
public class PhoneScanController {

    private final PhoneScanService phoneScanService;

    public PhoneScanController(PhoneScanService phoneScanService) {
        this.phoneScanService = phoneScanService;
    }

    @PostMapping(consumes = {"multipart/form-data"})
    public List<PhoneScanDto> uploadFiles(
        @RequestParam("name") @NotBlank(message = "Uzupełnij wymagane pole.") @Size(max = 255, message = "Maksymalnie 255 znaków.") String name,
        @RequestParam("initialPrice") @NotBlank(message = "Uzupełnij wymagane pole.") @DecimalMin(value = "0", message = "Kwota nie może być ujemna.") @Digits(integer = 36, fraction = 2, message = "Podaj kwotę z maksymalnie dwoma miejscami po przecinku.") String initialPrice,
        @RequestParam("sellingPrice") @NotBlank(message = "Uzupełnij wymagane pole.") @DecimalMin(value = "0", message = "Kwota nie może być ujemna.") @Digits(integer = 36, fraction = 2, message = "Podaj kwotę z maksymalnie dwoma miejscami po przecinku.") String sellingPrice,
        @RequestParam("source") @Size(max = 255, message = "Maksymalnie 255 znaków.") String source,
        @RequestParam("purchaseType") PurchaseType purchaseType,
        @RequestParam("description") @Size(max = 255, message = "Maksymalnie 255 znaków.") String description,
        @RequestParam("batteryCondition") @Pattern(regexp = "|[0-9]{1,2}|100", message = "Podaj całkowity procent od 0 do 100.") String batteryCondition,
        @RequestParam("used") boolean used,
        @RequestParam(required = false) UUID phoneModelTechnicalId,
        @RequestParam("photos") @NotEmpty(message = "Dodaj przynajmniej jedno zdjęcie.") List<MultipartFile> photos
    ) {
        return phoneScanService.getPhoneScanDtos(name, source, initialPrice, sellingPrice, photos, purchaseType,
            description, batteryCondition, used, phoneModelTechnicalId);
    }

}
