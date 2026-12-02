package pl.gesieniec.gsmseller.eventlog;

import com.google.api.gax.rpc.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.security.Principal;
import java.sql.SQLException;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.event.Level;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import org.springframework.web.servlet.HandlerMapping;

@Slf4j
@Component
@RequiredArgsConstructor
public class EndpointFailureRecorder {

    public static final String ERROR_ID_HEADER = "X-Error-Id";
    private static final String RECORDED = EndpointFailureRecorder.class.getName();

    private final EventLogService eventLogService;

    static boolean wasRecorded(HttpServletRequest request) {
        return request.getAttribute(RECORDED) != null;
    }

    public UUID record(HttpServletRequest request, HttpServletResponse response, int status, String message, Throwable error) {
        return record(request, response, status, message, error, request.getUserPrincipal());
    }

    public UUID record(HttpServletRequest request, HttpServletResponse response, int status, String message,
                       Throwable error, Principal actor) {
        if (request.getAttribute(RECORDED) instanceof UUID existingId) {
            return existingId;
        }

        // Exception messages may embed request values, provider bodies or SQL parameters.
        StringBuilder trace = new StringBuilder();
        appendTrace(trace, error, "", Collections.newSetFromMap(new IdentityHashMap<>()));
        String description = "HTTP " + status + " · " + message;
        Object routePattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        String path = routePattern == null || "/**".equals(routePattern.toString())
            ? request.getRequestURI() : routePattern.toString();
        UUID errorId = UUID.randomUUID();
        request.setAttribute(RECORDED, errorId);
        response.setHeader(ERROR_ID_HEADER, errorId.toString());

        var entry = log.atLevel(status >= 500 ? Level.ERROR : Level.WARN);
        entry.addKeyValue("errorId", errorId).addKeyValue("httpStatus", status)
            .addKeyValue("path", path).addKeyValue("stackTrace", trace.toString())
            .log("Nieudana operacja {} {} ({}): {}", request.getMethod(), path, errorId, description);
        try {
            eventLogService.recordFailure(errorId, status, actor == null ? null : actor.getName(),
                request.getMethod(), request.getRequestURI(), path, description, trace.toString());
        } catch (RuntimeException persistenceError) {
            log.error("Zapis błędu do bazy nie powiódł się, errorId={}, typ={}",
                errorId, persistenceError.getClass().getName());
        }
        return errorId;
    }

    private void appendTrace(StringBuilder trace, Throwable error, String prefix, Set<Throwable> seen) {
        if (!seen.add(error)) return;
        trace.append(prefix).append(error.getClass().getName());
        if (error instanceof WebClientResponseException upstream) {
            trace.append(" (HTTP ").append(upstream.getStatusCode().value()).append(')');
        } else if (error instanceof ApiException upstream) {
            trace.append(" (").append(upstream.getStatusCode().getCode()).append(')');
        } else if (error instanceof SQLException sql) {
            trace.append(" (SQLSTATE ").append(sql.getSQLState()).append(')');
        }
        trace.append('\n');
        for (StackTraceElement frame : error.getStackTrace()) {
            trace.append("\tat ").append(frame).append('\n');
        }
        for (Throwable suppressed : error.getSuppressed()) {
            appendTrace(trace, suppressed, "Suppressed: ", seen);
        }
        if (error.getCause() != null) {
            appendTrace(trace, error.getCause(), "Caused by: ", seen);
        }
    }
}
