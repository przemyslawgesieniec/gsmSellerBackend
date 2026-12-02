package pl.gesieniec.gsmseller.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
public record RegisterRequest(
    @NotBlank(message = "Uzupełnij wymagane pole.") @Email(message = "Podaj poprawny adres e-mail.") @Size(max = 255, message = "Maksymalnie 255 znaków.") String email,
    @NotBlank(message = "Uzupełnij wymagane pole.") @Size(max = 72, message = "Hasło może mieć maksymalnie 72 znaki.") String password,
    @NotBlank(message = "Uzupełnij wymagane pole.") String confirmPassword
) {}
