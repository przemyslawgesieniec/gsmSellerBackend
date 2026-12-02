package pl.gesieniec.gsmseller.cart;

import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import pl.gesieniec.gsmseller.common.OperationNotAllowedException;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.gesieniec.gsmseller.cart.service.CartService;
import pl.gesieniec.gsmseller.phone.stock.model.PhoneStockDto;

@RestController
@RequestMapping("/api/v1/cart")
@RequiredArgsConstructor
@Slf4j
public class CartController {

    private final CartService cartService;

    @PostMapping("/add")
    public ResponseEntity<Cart> addToCart(Principal principal, @RequestParam UUID technicalId) {

        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        try {
            Cart updated = cartService.addPhoneToCart(principal.getName(), technicalId);
            return ResponseEntity.ok(updated);
        } catch (OperationNotAllowedException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
        }
    }

    @PostMapping("/add/misc")
    public ResponseEntity<Cart> addMiscToCart(Principal principal, @Valid @RequestBody CartItemDto request) {

        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        String username = principal.getName();

        log.info("🛒 [{}] Dodaje przedmiot MISC do koszyka: '{}', {} zł",
            username, request.getDescription(), request.getPrice());

        Cart updated = cartService.addMiscItem(
            username,
            request.getDescription(),
            request.getPrice(),
            request.getTechnicalId()
        );

        log.info("🛒 [{}] Koszyk po dodaniu MISC zawiera {} przedmiotów",
            username,
            updated.getItems().size());

        return ResponseEntity.ok(updated);
    }


    @GetMapping
    public ResponseEntity<Cart> getCart(Principal principal) {

        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        String username = principal.getName();
        log.info("📥 [{}] Pobiera koszyk", username);

        Cart cart = cartService.getCart(username);

        log.info("📥 [{}] Koszyk zawiera {} elementów",
            username, cart.getItems().size());

        return ResponseEntity.ok(cart);
    }

    @PatchMapping("/item/{technicalId}/price")
    public ResponseEntity<Cart> updateItemPrice(
        Principal principal,
        @PathVariable UUID technicalId,
        @Valid @RequestBody UpdateCartItemPriceRequest req
    ) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        Cart updated = cartService.updateItemPrice(
            principal.getName(),
            technicalId,
            req.price()
        );

        return ResponseEntity.ok(updated);
    }


    @DeleteMapping("/{technicalId}")
    public ResponseEntity<Cart> removeFromCart(Principal principal, @PathVariable UUID technicalId) {

        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        String username = principal.getName();
        log.info("🗑 [{}] Usuwa telefon (technicalId={}) z koszyka", username, technicalId);

        Cart after = cartService.removeFromCart(username, technicalId);

        log.info("🗑 [{}] Koszyk po usunięciu zawiera {} elementów",
            username, after.getItems().size());

        return ResponseEntity.ok(after);
    }

    @GetMapping("/full")
    public ResponseEntity<FullCartViewDto> getCartPhones(Principal principal) {

        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        String username = principal.getName();
        log.info("🛒  [{}] Pobiera cały koszyk)", username);

        List<PhoneStockDto> phones = cartService.getPhonesInCart(username);
        List<CartItemDto> misc = cartService.getMiscInCart(username);
        FullCartViewDto fullCartViewDto = new FullCartViewDto(misc, phones);

        log.info("🛒  [{}] Cały koszyk zawiera: {})", username, fullCartViewDto);

        return ResponseEntity.ok(fullCartViewDto);
    }
}
