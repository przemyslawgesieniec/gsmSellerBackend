package pl.gesieniec.gsmseller.repair.model;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RepairDto {
    private UUID technicalId;
    private UUID clientTechnicalId;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String clientName;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String clientSurname;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String clientPhoneNumber;
    private UUID servicePointTechnicalId;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String servicePointName;

    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String manufacturer;
    @NotBlank(message = "Uzupełnij wymagane pole.") @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String model;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String imei;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String deviceType;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String color;

    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String deviceCondition;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String problemDescription;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String remarks;

    private boolean moistureTraces;
    private boolean warrantyRepair;
    private boolean turnsOn;
    private boolean anonymous;

    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String lockCode;

    private LocalDateTime receiptDate;
    private LocalDateTime estimatedRepairDate;
    @DecimalMin(value = "0", message = "Kwota nie może być ujemna.") @Digits(integer = 36, fraction = 2, message = "Podaj kwotę z maksymalnie dwoma miejscami po przecinku.")
    private BigDecimal estimatedCost;
    @DecimalMin(value = "0", message = "Kwota nie może być ujemna.") @Digits(integer = 36, fraction = 2, message = "Podaj kwotę z maksymalnie dwoma miejscami po przecinku.")
    private BigDecimal advancePayment;
    private String businessId;

    private RepairStatus status;
    private boolean archived;

    public boolean isArchived() {
        return archived;
    }

    public void setArchived(boolean archived) {
        this.archived = archived;
    }

    private boolean forCustomer;
    private UUID phoneTechnicalId;
    private LocalDateTime createDateTime;
    private LocalDateTime handoverDate;

    // For compatibility with old fields if necessary
    @DecimalMin(value = "0", message = "Kwota nie może być ujemna.") @Digits(integer = 36, fraction = 2, message = "Podaj kwotę z maksymalnie dwoma miejscami po przecinku.")
    private BigDecimal purchasePrice;
    @DecimalMin(value = "0", message = "Kwota nie może być ujemna.") @Digits(integer = 36, fraction = 2, message = "Podaj kwotę z maksymalnie dwoma miejscami po przecinku.")
    private BigDecimal repairPrice;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String location;
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String repairDescription;
    private String damageDescription;
    private String repairOrderDescription;
    private String pinPassword;
    private List<RepairNoteDto> notes;
}
