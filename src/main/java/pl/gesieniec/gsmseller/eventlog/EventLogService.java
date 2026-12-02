package pl.gesieniec.gsmseller.eventlog;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import pl.gesieniec.gsmseller.common.EntityNotFoundException;

@Slf4j
@Service
@RequiredArgsConstructor
public class EventLogService {

    static final int RETENTION_DAYS = 30;

    private final EventLogRepository eventLogRepository;
    private final ObjectMapper objectMapper;
    private final EntityManager entityManager;
    private final EventLogTypeResolver typeResolver;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(UUID reference, int status, String actor, String method, String requestUri,
                              String path, String details, String stackTrace) {
        EventLogType type = "/login".equals(path) ? EventLogType.AUTHENTICATION_FAILED : typeResolver.resolve(method, requestUri);
        var event = new EventLogRecordedEvent(Instant.now(), type, EventLogOutcome.FAILURE,
            EventLogPublisher.trim(actor, 255), null, EventLogPublisher.trim(method, 10),
            EventLogPublisher.trim(path, 500), EventLogPublisher.trim(details, 1000), null);
        EventLogEntry entry = eventLogRepository.save(EventLogEntry.failure(reference, status, event));
        entityManager.persist(new SystemErrorEntry(entry, details, stackTrace));
    }

    @Transactional(readOnly = true)
    public ErrorDetails readErrorDetails(UUID eventId) {
        SystemErrorEntry error = entityManager.find(SystemErrorEntry.class, eventId);
        if (error == null) {
            throw new EntityNotFoundException("Szczegóły tego błędu są niedostępne.");
        }
        return new ErrorDetails(error.getDetails(), error.getStackTrace());
    }

    public record ErrorDetails(String details, String stackTrace) {}

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordRepairDeletion(String actor, UUID technicalId, String imei, String rma, Object snapshot) {
        EventLogRecordedEvent event = new EventLogRecordedEvent(
            Instant.now(), EventLogType.REPAIR_UPDATED, EventLogOutcome.SUCCESS, actor, imei,
            "DELETE", "/api/v1/repairs/" + technicalId, rma, technicalId
        );
        try {
            eventLogRepository.save(EventLogEntry.repairDeletion(event, objectMapper.writeValueAsString(snapshot)));
        } catch (JsonProcessingException e) {
            throw new UncheckedIOException("Nie udało się zapisać danych usuwanej naprawy w audycie", e);
        }
    }

    @Transactional(readOnly = true)
    public Page<EventLogDto> search(
        EventLogType eventType, String imei, String actorUsername, UUID errorId, Instant from, Instant to, Pageable pageable
    ) {
        return eventLogRepository.findAll(EventLogSpecifications.matches(eventType, imei, actorUsername, errorId, from, to), pageable)
            .map(EventLogDto::from);
    }

    /** Removes data older than the required 30-day retention period every night. */
    @Scheduled(cron = "${event-log.retention-cron:0 10 0 * * *}")
    @Transactional
    public void purgeExpiredEntries() {
        long removed = eventLogRepository.deleteByOccurredAtBefore(Instant.now().minus(RETENTION_DAYS, ChronoUnit.DAYS));
        if (removed > 0) {
            log.info("Deleted {} expired event-log entries", removed);
        }
    }
}
