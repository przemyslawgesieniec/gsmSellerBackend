package pl.gesieniec.gsmseller.user;

import jakarta.validation.constraints.NotNull;
public record ActiveRequest(@NotNull(message = "Uzupełnij wymagane pole.") Boolean active) {}
