package pl.gesieniec.gsmseller.repair;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pl.gesieniec.gsmseller.repair.model.RepairDto;
import pl.gesieniec.gsmseller.repair.model.RepairStatus;
import pl.gesieniec.gsmseller.repair.model.RestoreToShopRequest;

@Slf4j
@RestController
@RequestMapping("/api/v1/repairs")
@RequiredArgsConstructor
public class RepairController {

    private final RepairService service;

    @GetMapping
    public List<RepairDto> getAllRepairs(@RequestParam(required = false) String location) {
        return service.getAllRepairs(location);
    }

    @GetMapping("/history")
    public Page<RepairDto> getHistory(
        @RequestParam(required = false) String query,
        @RequestParam(required = false) String location,
        @RequestParam(required = false) Boolean archived,
        @RequestParam(required = false) Boolean inHouseRepair,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime receiptDateFrom,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime receiptDateTo,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime handoverDateFrom,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime handoverDateTo,
        @PageableDefault(sort = "createDateTime", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        Specification<Repair> spec = Specification.allOf(
            RepairSpecifications.hasClientNameOrPhoneOrRmaOrModel(query),
            RepairSpecifications.hasLocation(location),
            RepairSpecifications.archived(archived),
            RepairSpecifications.inHouseRepair(inHouseRepair),
            RepairSpecifications.receiptDateBetween(receiptDateFrom, receiptDateTo),
            RepairSpecifications.handoverDateBetween(handoverDateFrom, handoverDateTo)
        );

        return service.getHistory(spec, pageable);
    }

    @GetMapping("/{technicalId}")
    public RepairDto getRepair(@PathVariable UUID technicalId) {
        return service.getRepair(technicalId);
    }

    @PostMapping
    public RepairDto addRepair(@Valid @RequestBody RepairDto dto) {
        log.info("Dodawanie nowej naprawy");
        return service.addRepair(dto);
    }

    @DeleteMapping("/{technicalId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRepair(@PathVariable UUID technicalId, @RequestBody(required = false) DeleteRepairRequest request) {
        service.deleteRepair(technicalId, request == null ? null : request.rma());
    }

    public record DeleteRepairRequest(String rma) {}

    @PutMapping("/{technicalId}")
    public RepairDto updateRepair(@PathVariable UUID technicalId, @Valid @RequestBody RepairDto dto) {
        log.info("Aktualizacja naprawy {}", technicalId);
        return service.updateRepair(technicalId, dto);
    }

    @PatchMapping("/{technicalId}/status")
    public RepairDto updateStatus(
        @PathVariable UUID technicalId,
        @RequestParam RepairStatus status,
        @RequestParam(required = false) UUID servicePointTechnicalId,
        @RequestParam(required = false) @Size(max = 255, message = "Maksymalnie 255 znaków.") String servicePointName
    ) {
        log.info("Zmiana statusu naprawy {} na {}", technicalId, status);
        return service.updateStatus(technicalId, status, servicePointTechnicalId, servicePointName);
    }

    @PatchMapping("/{technicalId}/unarchive")
    public RepairDto unarchiveRepair(@PathVariable UUID technicalId) {
        log.info("Przywracanie naprawy z archiwum: {}", technicalId);
        return service.unarchiveRepair(technicalId);
    }

    @GetMapping(value = "/{technicalId}/receipt", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> getRepairReceipt(@PathVariable UUID technicalId) {
        log.info("Generowanie pokwitowania przyjęcia dla naprawy: {}", technicalId);
        byte[] pdf = service.generateReceiptPdf(technicalId);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=pokwitowanie_przyjecia_" + technicalId + ".pdf")
            .contentType(MediaType.APPLICATION_PDF)
            .body(pdf);
    }

    @GetMapping(value = "/{technicalId}/handover", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> getRepairHandover(@PathVariable UUID technicalId) {
        log.info("Generowanie potwierdzenia odbioru dla naprawy: {}", technicalId);
        byte[] pdf = service.generateHandoverPdf(technicalId);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=potwierdzenie_odbioru_" + technicalId + ".pdf")
            .contentType(MediaType.APPLICATION_PDF)
            .body(pdf);
    }

    @PostMapping("/{technicalId}/restore-to-shop")
    public ResponseEntity<Void> restoreToShop(
        @PathVariable UUID technicalId,
        @Valid @RequestBody RestoreToShopRequest request
    ) {
        log.info("Przywracanie naprawionego telefonu na sklep: {}", technicalId);
        service.restoreToShop(technicalId, request);
        return ResponseEntity.ok().build();
    }
}
