package pl.gesieniec.gsmseller.phone.stock.model;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record MovePhoneRequest(@NotNull(message = "Uzupełnij wymagane pole.") UUID locationTechnicalId) {
}
