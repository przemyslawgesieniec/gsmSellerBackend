package pl.gesieniec.gsmseller.repair;

import pl.gesieniec.gsmseller.common.OperationNotAllowedException;
import pl.gesieniec.gsmseller.common.InvalidFieldsException;
import pl.gesieniec.gsmseller.common.EntityNotFoundException;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import org.springframework.util.StringUtils;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import pl.gesieniec.gsmseller.eventlog.EventLogService;
import pl.gesieniec.gsmseller.location.LocationEntity;
import pl.gesieniec.gsmseller.location.LocationRepository;
import pl.gesieniec.gsmseller.phone.stock.PhoneStock;
import pl.gesieniec.gsmseller.phone.stock.PhoneStockRepository;
import pl.gesieniec.gsmseller.repair.client.RepairClient;
import pl.gesieniec.gsmseller.repair.client.RepairClientRepository;
import pl.gesieniec.gsmseller.repair.model.RepairDto;
import pl.gesieniec.gsmseller.repair.model.RepairStatus;
import pl.gesieniec.gsmseller.repair.model.RestoreToShopRequest;
import pl.gesieniec.gsmseller.repair.servicepoint.RepairServicePoint;
import pl.gesieniec.gsmseller.repair.servicepoint.RepairServicePointService;
import pl.gesieniec.gsmseller.user.AdminAccess;
import pl.gesieniec.gsmseller.user.User;
import pl.gesieniec.gsmseller.user.UserRepository;

@Slf4j
@Service
@RequiredArgsConstructor
public class RepairService {

    private final RepairRepository repository;
    private final EventLogService eventLogService;
    private final RepairMapper mapper;
    private final RepairPdfService pdfService;
    private final RepairHandoverPdfService handoverPdfService;
    private final PhoneStockRepository phoneStockRepository;
    private final LocationRepository locationRepository;
    private final RepairClientRepository clientRepository;
    private final RepairServicePointService servicePointService;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public Page<RepairDto> getHistory(Specification<Repair> spec, Pageable pageable) {
        return repository.findAll(spec, pageable)
            .map(mapper::toDto);
    }

    @Transactional(readOnly = true)
    public List<RepairDto> getAllRepairs(String requestedLocation) {
        String userLocation = null;
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean isAdmin = false;
        if (auth != null && auth.isAuthenticated()) {
            userLocation = userRepository.findByUsername(auth.getName())
                    .map(User::getLocation)
                    .map(LocationEntity::getName)
                    .orElse(null);
            isAdmin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        }

        final String finalUserLocation = userLocation;
        final boolean finalIsAdmin = isAdmin;

        return repository.findAll().stream()
            .filter(r -> !r.isArchived())
            .filter(r -> {
                // Jeśli Admin prosi o konkretną lokalizację (lub puste = wszystkie)
                if (finalIsAdmin) {
                    return requestedLocation == null || requestedLocation.isBlank() || requestedLocation.equals(r.getLocation());
                }
                // Jeśli zwykły użytkownik prosi o lokalizację, może prosić tylko o swoją lub dostanie swoją domyślnie
                String filterLocation = (requestedLocation != null && !requestedLocation.isBlank()) ? requestedLocation : finalUserLocation;
                return filterLocation == null || filterLocation.equals(r.getLocation());
            })
            .map(mapper::toDto)
            .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public byte[] generateReceiptPdf(UUID technicalId) {
        Repair repair = repository.findByTechnicalId(technicalId)
            .orElseThrow(() -> new EntityNotFoundException("Nie znaleziono naprawy."));
        if (!repair.isForCustomer()) {
            throw new OperationNotAllowedException("Receipts are only available for customer repairs");
        }
        return pdfService.generateRepairReceiptPdf(repair);
    }

    @Transactional
    public byte[] generateHandoverPdf(UUID technicalId) {
        Repair repair = repository.findForUpdate(technicalId)
            .orElseThrow(() -> new EntityNotFoundException("Nie znaleziono naprawy."));
        if (!repair.isForCustomer()) {
            throw new OperationNotAllowedException("Handover documents are only available for customer repairs");
        }
        
        if (List.of(RepairStatus.NAPRAWIONY, RepairStatus.ANULOWANY, RepairStatus.NIE_DO_NAPRAWY).contains(repair.getStatus())) {
            repair.archive();
        }
        
        return handoverPdfService.generateRepairHandoverPdf(repair);
    }

    @Transactional
    public RepairDto addRepair(RepairDto dto) {
        String location = null;
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()) {
            location = userRepository.findByUsername(auth.getName())
                    .map(User::getLocation)
                    .map(LocationEntity::getName)
                    .orElse(null);
        }

        validateClientDetails(dto, dto.isForCustomer());
        RepairClient client = null;
        if (dto.getClientTechnicalId() != null) {
            client = clientRepository.findByTechnicalId(dto.getClientTechnicalId())
                .orElseThrow(() -> new EntityNotFoundException("Nie znaleziono klienta naprawy."));
        } else if (dto.isAnonymous()) {
            // Anonymous client, only phone number is required
            client = RepairClient.create("Klient", "Anonimowy", dto.getClientPhoneNumber());
            client = clientRepository.save(client);
        } else if (dto.getClientName() != null && !dto.getClientName().isBlank()) {
            client = RepairClient.create(dto.getClientName(), dto.getClientSurname(), dto.getClientPhoneNumber());
            client = clientRepository.save(client);
        }

        Repair repair = Repair.create(
            client,
            dto.getManufacturer(),
            dto.getModel(),
            dto.getImei(),
            dto.getDeviceType(),
            dto.getColor(),
            dto.getDeviceCondition(),
            dto.getProblemDescription(),
            dto.getRemarks(),
            dto.isMoistureTraces(),
            dto.isWarrantyRepair(),
            dto.isTurnsOn(),
            dto.isAnonymous(),
            dto.getLockCode(),
            dto.getReceiptDate(),
            dto.getEstimatedRepairDate(),
            dto.getEstimatedCost(),
            dto.getAdvancePayment(),
            dto.getPhoneTechnicalId(),
            dto.getPurchasePrice(),
            dto.getRepairPrice(),
            generateBusinessId(),
            location,
            dto.getRepairDescription()
        );
        if (dto.getServicePointTechnicalId() != null
            || (dto.getServicePointName() != null && !dto.getServicePointName().isBlank())) {
            repair.assignServicePoint(servicePointService.resolve(
                dto.getServicePointTechnicalId(),
                dto.getServicePointName()
            ));
        }
        Repair saved = repository.save(repair);
        return mapper.toDto(saved);
    }

    private String generateBusinessId() {
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        int currentYear = now.getYear();
        try {
            List<String> businessIds = repository.findBusinessIdsByYear(Integer.toString(currentYear));

            int nextNumber = 1;
            if (!businessIds.isEmpty()) {
                nextNumber = businessIds.stream()
                    .map(id -> {
                        try {
                            String[] parts = id.split("/");
                            return Integer.parseInt(parts[1]);
                        } catch (Exception e) {
                            return getRandomRmaNumber();
                        }
                    })
                    .max(Integer::compareTo)
                    .orElse(getRandomRmaNumber()) + 1;
            }

            return String.format("RMA/%d/%d", nextNumber, currentYear);
        } catch (Exception e) {
            log.error("Nie udało się wygenerować poprawnego numeru RMA. Wybieranie losowego 5 cyfrowego numeru.", e);
            int randomNumber = getRandomRmaNumber();
            return String.format("RMA/%d/%d", randomNumber, currentYear);
        }
    }

    private static int getRandomRmaNumber() {
       return (int) (Math.random() * 90000) + 10000;
    }

    public String getNextBusinessId() {
        return generateBusinessId();
    }

    @Transactional
    public RepairDto updateRepair(UUID technicalId, RepairDto dto) {
        Repair repair = repository.findForUpdate(technicalId)
            .orElseThrow(() -> new EntityNotFoundException("Nie znaleziono naprawy."));

        validateClientDetails(dto, repair.isForCustomer());
        RepairClient client = null;
        if (dto.getClientTechnicalId() != null) {
            client = clientRepository.findByTechnicalId(dto.getClientTechnicalId())
                .orElseThrow(() -> new EntityNotFoundException("Nie znaleziono klienta naprawy."));
        } else if (dto.isAnonymous()) {
            client = clientRepository.save(RepairClient.create("Klient", "Anonimowy", dto.getClientPhoneNumber()));
        } else if (dto.getClientName() != null && !dto.getClientName().isBlank()) {
            client = RepairClient.create(dto.getClientName(), dto.getClientSurname(), dto.getClientPhoneNumber());
            client = clientRepository.save(client);
        }

        String location = null;
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"))) {
            location = dto.getLocation();
        }

        repair.update(
            client,
            dto.getManufacturer(),
            dto.getModel(),
            dto.getImei(),
            dto.getDeviceType(),
            dto.getColor(),
            dto.getDeviceCondition(),
            dto.getProblemDescription(),
            dto.getRemarks(),
            dto.isMoistureTraces(),
            dto.isWarrantyRepair(),
            dto.isTurnsOn(),
            dto.isAnonymous(),
            dto.getLockCode(),
            dto.getReceiptDate(),
            dto.getEstimatedRepairDate(),
            dto.getEstimatedCost(),
            dto.getAdvancePayment(),
            dto.getPhoneTechnicalId(),
            dto.getPurchasePrice(),
            dto.getRepairPrice(),
            location,
            dto.getRepairDescription()
        );

        if (dto.getServicePointTechnicalId() != null
            || (dto.getServicePointName() != null && !dto.getServicePointName().isBlank())) {
            repair.assignServicePoint(servicePointService.resolve(
                dto.getServicePointTechnicalId(),
                dto.getServicePointName()
            ));
        } else if (dto.getServicePointTechnicalId() == null && dto.getServicePointName() == null) {
            repair.assignServicePoint(null);
        }

        if (dto.getStatus() != null) {
            repair.updateStatus(dto.getStatus());
        }

        return mapper.toDto(repair);
    }

    @Transactional
    public RepairDto updateStatus(
        UUID technicalId,
        RepairStatus status,
        UUID servicePointTechnicalId,
        String servicePointName
    ) {
        Repair repair = repository.findForUpdate(technicalId)
            .orElseThrow(() -> new EntityNotFoundException("Nie znaleziono naprawy."));

        if (status == RepairStatus.W_NAPRAWIE) {
            if (servicePointTechnicalId != null || (servicePointName != null && !servicePointName.isBlank())) {
                RepairServicePoint servicePoint = servicePointService.resolve(
                    servicePointTechnicalId,
                    servicePointName
                );
                repair.assignServicePoint(servicePoint);
            }
        }

        repair.updateStatus(status);
        return mapper.toDto(repair);
    }

    @Transactional
    public RepairDto unarchiveRepair(UUID technicalId) {
        Repair repair = repository.findForUpdate(technicalId)
            .orElseThrow(() -> new EntityNotFoundException("Nie znaleziono naprawy."));
        repair.unarchive();
        return mapper.toDto(repair);
    }

    @Transactional
    public void deleteRepair(UUID technicalId, String rma) {
        String actor = AdminAccess.requireAdmin();
        Repair repair = repository.findForUpdate(technicalId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nie znaleziono naprawy"));
        if (!repair.getBusinessId().equals(rma)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Numer RMA jest nieprawidłowy");
        }

        eventLogService.recordRepairDeletion(actor, technicalId, repair.getImei(), repair.getBusinessId(),
            RepairDeletionSnapshot.from(repair));
        repository.delete(repair);
    }

    @Transactional(readOnly = true)
    public RepairDto getRepair(UUID technicalId) {
        return repository.findByTechnicalId(technicalId)
            .map(mapper::toDto)
            .orElseThrow(() -> new EntityNotFoundException("Nie znaleziono naprawy."));
    }

    private void validateClientDetails(RepairDto repair, boolean forCustomer) {
        if (repair.getClientTechnicalId() != null) return;
        boolean anonymous = repair.isAnonymous();
        boolean newClient = StringUtils.hasText(repair.getClientName())
            || StringUtils.hasText(repair.getClientSurname())
            || StringUtils.hasText(repair.getClientPhoneNumber());
        if (!forCustomer && !anonymous && !newClient) return;

        var fields = new java.util.LinkedHashMap<String, String>();
        if (!anonymous && !StringUtils.hasText(repair.getClientName())) {
            fields.put("clientName", "Wybierz klienta lub podaj imię.");
        }
        if (!anonymous && !StringUtils.hasText(repair.getClientSurname())) {
            fields.put("clientSurname", "Podaj nazwisko klienta.");
        }
        if (!StringUtils.hasText(repair.getClientPhoneNumber())) {
            fields.put("clientPhoneNumber", "Podaj numer telefonu klienta.");
        }
        if (!fields.isEmpty()) throw new InvalidFieldsException(fields);
    }

    @Transactional
    public void restoreToShop(UUID technicalId, RestoreToShopRequest request) {
        Repair repair = repository.findForUpdate(technicalId)
            .orElseThrow(() -> new EntityNotFoundException("Nie znaleziono naprawy."));

        if (repair.isForCustomer() || repair.getPhoneTechnicalId() == null) {
            throw new OperationNotAllowedException("This repair is not linked to a shop phone");
        }

        PhoneStock phone = phoneStockRepository.findByTechnicalId(repair.getPhoneTechnicalId())
            .orElseThrow(() -> new EntityNotFoundException("Nie znaleziono telefonu powiązanego z naprawą."));

        LocationEntity location = locationRepository.findByTechnicalId(request.getLocationTechnicalId())
            .orElseThrow(() -> new EntityNotFoundException("Nie znaleziono docelowej lokalizacji."));

        // Update phone
        phone.acceptAtLocation(location);
        phone.markAsAfterService();

        BigDecimal currentPurchasePrice = phone.getPurchasePrice() != null ? phone.getPurchasePrice() : BigDecimal.ZERO;
        BigDecimal repairPrice = request.getRepairPrice() != null ? request.getRepairPrice() : BigDecimal.ZERO;
        BigDecimal newPurchasePrice = currentPurchasePrice.add(repairPrice);

        phone.update(
            null, // model
            null, // ram
            null, // memory
            null, // color
            null, // simCardType
            null, // imei
            null, // name
            null, // source
            request.getSellingPrice(),
            newPurchasePrice,
            null, // description
            null, // isUsed
            null, // batteryCondition
            null  // comment
        );

        repository.save(repair);
        phoneStockRepository.save(phone);
        repair.archive();
    }
}
