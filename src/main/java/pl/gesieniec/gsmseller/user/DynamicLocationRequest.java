package pl.gesieniec.gsmseller.user;

import jakarta.validation.constraints.NotNull;
public record DynamicLocationRequest(@NotNull(message = "Uzupełnij wymagane pole.") Boolean enabled) {}