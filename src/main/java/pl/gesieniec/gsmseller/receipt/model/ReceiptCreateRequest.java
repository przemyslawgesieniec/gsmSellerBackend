package pl.gesieniec.gsmseller.receipt.model;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

@ToString
@Getter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class ReceiptCreateRequest {

    private LocalDate sellDate;

    @NotNull(message = "Stawka VAT jest wymagana")
    @Pattern(regexp = "(?i:ZW)|0%|5%|8%|23%", message = "Wybierz prawidłową stawkę VAT.")
    private String vatRate;

    @NotEmpty(message = "Lista przedmiotów nie może być pusta")
    private List<@NotNull(message = "Uzupełnij pozycję dokumentu.") @Valid ItemRequest> items;

    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String customerNote;
}
