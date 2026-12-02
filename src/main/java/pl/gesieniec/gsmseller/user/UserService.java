package pl.gesieniec.gsmseller.user;

import pl.gesieniec.gsmseller.common.EntityNotFoundException;
import pl.gesieniec.gsmseller.common.OperationNotAllowedException;
import pl.gesieniec.gsmseller.common.InvalidFieldsException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.gesieniec.gsmseller.location.LocationEntity;
import pl.gesieniec.gsmseller.location.LocationService;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final LocationService locationService;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public void assignUserToLocation(String username, UUID technicalId) {

        log.info(username);
        User user = userRepository.findByUsername(username)
            .orElseThrow(() -> new EntityNotFoundException("Nie znaleziono użytkownika."));

        if (technicalId == null) {
            user.setLocation(null);
        } else {
            LocationEntity location = locationService.getLocationByTechnicalId(technicalId);
            user.setLocation(location);
        }

        userRepository.save(user);
    }

    public Optional<User> getUserByUsername(String username) {
        return userRepository.findByUsername(username);
    }

    @Transactional
    public void setFontSizeLevel(String username, int level) {
        if (level < 0 || level > 3) {
            throw new IllegalArgumentException("Nieprawidłowy poziom wielkości tekstu");
        }

        User user = userRepository.findByUsername(username)
            .orElseThrow(() -> new EntityNotFoundException("Nie znaleziono użytkownika."));
        user.setFontSizeLevel(level);
    }

    public void register(RegisterRequest req) {
        if (!req.password().equals(req.confirmPassword())) {
            throw new InvalidFieldsException("confirmPassword", "Hasła muszą być identyczne.");
        }

        if (userRepository.existsByUsername(req.email())) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT, "Konto o tym adresie e-mail już istnieje.");
        }

        User user = new User(
            req.email(),
            passwordEncoder.encode(req.password()),
            "ROLE_SELLER"
        );

        userRepository.save(user);
        log.info("Użytkownik {} zarejestrowany poprawnie. Wymaga aktywacji",user);
    }

    public void activateUser(Long id) {
        User user = userRepository.findById(id)
            .orElseThrow(() -> new EntityNotFoundException("Nie znaleziono użytkownika."));

        user.setStatus(UserStatus.ACTIVE);
        userRepository.save(user);
    }


    @Transactional
    public void resetPassword(RegisterRequest req) {

        log.info("Hasło użytkownika {} jest resetowane...", req.email());

        if (!req.password().equals(req.confirmPassword())) {
            throw new InvalidFieldsException("confirmPassword", "Hasła muszą być identyczne.");
        }

        User user = userRepository.findByUsername(req.email())
            .orElseThrow(() -> new OperationNotAllowedException("Użytkownik nie istnieje"));

        user.setPassword(passwordEncoder.encode(req.password()));
        user.setStatus(UserStatus.INACTIVE);

        userRepository.save(user);

        log.info("Hasło użytkownika {} zostało zresetowane. Konto dezaktywowane.", user.getUsername());
    }

    public List<UserDto> getAllUsers() {
        return userRepository.findAll()
            .stream()
            .map(u -> new UserDto(
                u.getId(),
                u.getUsername(),
                u.getStatus(),
                u.getRole(),
                u.getLocation() != null ? u.getLocation().getName() : null,
                u.getFontSizeLevel()))
            .toList();
    }


    @Transactional
    public void setUserActive(Long id, boolean active) {
        User user = userRepository.findById(id).orElseThrow(() -> new EntityNotFoundException("Nie znaleziono użytkownika."));

        if (active) {
            user.activate();
        } else {
            user.deactivate();
        }
    }


    @Transactional
    public void setDynamicLocation(Long id, boolean enabled) {
        User user = userRepository.findById(id).orElseThrow(() -> new EntityNotFoundException("Nie znaleziono użytkownika."));

        if (enabled) {
            user.enableDynamicLocation();
        } else {
            user.disableDynamicLocation();
        }
    }

}
