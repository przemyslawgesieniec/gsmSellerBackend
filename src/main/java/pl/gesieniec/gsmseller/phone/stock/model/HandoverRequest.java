package pl.gesieniec.gsmseller.phone.stock.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

@ToString
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PRIVATE)
@Getter
public class HandoverRequest {
    @Size(max = 255, message = "Maksymalnie 255 znaków.")
    private String comment;
    @NotBlank(message = "Podaj cenę wydania telefonu.")
    @Pattern(regexp = "[0-9]{1,36}([.][0-9]{1,2})?", message = "Podaj prawidłową kwotę z maksymalnie dwoma miejscami po przecinku.")
    private String price;
}
