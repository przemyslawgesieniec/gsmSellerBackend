package pl.gesieniec.gsmseller.configuration;

import pl.gesieniec.gsmseller.common.InvalidFieldsException;
import com.fasterxml.jackson.databind.JsonMappingException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import lombok.RequiredArgsConstructor;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import pl.gesieniec.gsmseller.common.EntityNotFoundException;
import pl.gesieniec.gsmseller.common.OperationNotAllowedException;
import pl.gesieniec.gsmseller.eventlog.EndpointFailureRecorder;
import pl.gesieniec.gsmseller.reservation.ReservationConflictException;

@ControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private final EndpointFailureRecorder failures;

    @ExceptionHandler(Exception.class)
    public Object handleUnexpected(Exception error, HttpServletRequest request, HttpServletResponse response) {
        Throwable cause = error;
        while (cause instanceof CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        if (cause instanceof InvalidFieldsException invalid) {
            return respond(request, response, HttpStatus.BAD_REQUEST, new HttpHeaders(),
                invalid.getMessage(), invalid.getErrors(), error);
        }
        HttpStatus status = switch (cause) {
            case EntityNotFoundException ignored -> HttpStatus.NOT_FOUND;
            case ReservationConflictException ignored -> HttpStatus.CONFLICT;
            case AccessDeniedException ignored -> HttpStatus.FORBIDDEN;
            case IllegalArgumentException ignored -> HttpStatus.BAD_REQUEST;
            case OperationNotAllowedException ignored -> HttpStatus.FORBIDDEN;
            case DataIntegrityViolationException ignored -> HttpStatus.CONFLICT;
            default -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
        HttpHeaders headers = new HttpHeaders();
        String message = defaultMessage(status.value());
        if (cause instanceof ResponseStatusException explicit) {
            var statusCode = explicit.getStatusCode();
            headers.putAll(explicit.getHeaders());
            return respond(request, response, statusCode, headers,
                explicit.getReason() == null ? defaultMessage(statusCode.value()) : explicit.getReason(), Map.of(), error);
        }
        if (cause instanceof EntityNotFoundException || cause instanceof ReservationConflictException
            || cause instanceof IllegalArgumentException || cause instanceof OperationNotAllowedException) {
            if (cause.getMessage() != null) message = cause.getMessage();
        }
        if (cause instanceof DataIntegrityViolationException && cause.getCause() instanceof org.hibernate.JDBCException sql) {
            message = switch (java.util.Objects.toString(sql.getSQLState(), "")) {
                case "23505" -> "Zapis spowodowałby duplikat. Sprawdź, czy taki wpis już istnieje.";
                case "23503" -> "Powiązany wpis nie istnieje lub nadal korzystają z niego inne dane.";
                case "23502" -> "Brakuje danych wymaganych przez bazę.";
                case "23514" -> "Jedna z wartości jest niedozwolona dla tej operacji.";
                case "22001" -> "Jedno z pól tekstowych przekracza dopuszczalną długość.";
                case "22003" -> "Jedna z liczb przekracza dopuszczalny zakres.";
                default -> message;
            };
        }
        UUID id = failures.record(request, response, status.value(), message, error);
        if (!request.getRequestURI().startsWith("/api/") &&
            (request.getHeader(HttpHeaders.ACCEPT) == null || request.getHeader(HttpHeaders.ACCEPT).contains("text/html"))) {
            return new ModelAndView(status == HttpStatus.NOT_FOUND ? "forward:/404.html" : "forward:/500.html", status);
        }
        return jsonResponse(request, status, headers, message, Map.of(), id);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception error, Object body, HttpHeaders headers,
                                                              HttpStatusCode status, WebRequest webRequest) {
        ServletWebRequest context = (ServletWebRequest) webRequest;
        HttpServletResponse response = context.getResponse();
        if (response == null || response.isCommitted()) {
            return null;
        }

        Map<String, String> fields = new LinkedHashMap<>();
        String message = defaultMessage(status.value());
        if (error instanceof BindException binding) {
            binding.getFieldErrors().forEach(field -> fields.putIfAbsent(field.getField(), field.getDefaultMessage()));
            binding.getGlobalErrors().forEach(field -> fields.putIfAbsent("_form", field.getDefaultMessage()));
        } else if (error instanceof HandlerMethodValidationException validation && !validation.isForReturnValue()) {
            validation.getParameterValidationResults().forEach(result -> {
                if (result instanceof ParameterErrors parameterErrors) {
                    parameterErrors.getFieldErrors().forEach(field -> {
                        String prefix = result.getContainerIndex() == null ? "" : "[" + result.getContainerIndex() + "].";
                        fields.putIfAbsent(prefix + field.getField(), field.getDefaultMessage());
                    });
                } else {
                    result.getResolvableErrors().forEach(field ->
                        fields.putIfAbsent(parameterName(result.getMethodParameter()), field.getDefaultMessage()));
                }
            });
        } else if (error instanceof MethodArgumentTypeMismatchException mismatch) {
            fields.put(mismatch.getName(), "Nieprawidłowy format lub niedozwolona wartość.");
        } else if (error instanceof org.springframework.web.bind.MissingServletRequestParameterException missing) {
            fields.put(missing.getParameterName(), "Uzupełnij wymagane pole.");
        } else if (error instanceof MissingServletRequestPartException missing) {
            fields.put(missing.getRequestPartName(), "Dodaj wymagany plik.");
        } else if (error instanceof HttpMessageNotReadableException unreadable) {
            message = "Brak danych lub nieprawidłowy format JSON.";
            if (unreadable.getCause() instanceof JsonMappingException mapping && !mapping.getPath().isEmpty()) {
                StringBuilder path = new StringBuilder();
                mapping.getPath().forEach(part -> {
                    if (part.getFieldName() != null) {
                        if (!path.isEmpty()) path.append('.');
                        path.append(part.getFieldName());
                    } else if (part.getIndex() >= 0) {
                        path.append('[').append(part.getIndex()).append(']');
                    }
                });
                fields.put(path.toString(), "Nieprawidłowy format lub niedozwolona wartość.");
            }
        } else if (error instanceof ResponseStatusException explicit && explicit.getReason() != null
                   && explicit.getClass() == ResponseStatusException.class) {
            message = explicit.getReason();
        }
        if (!fields.isEmpty()) message = "Popraw wskazane pola.";
        return respond(context.getRequest(), response, status, headers, message, fields, error);
    }

    private String parameterName(MethodParameter parameter) {
        RequestParam annotation = parameter.getParameterAnnotation(RequestParam.class);
        if (annotation != null && !annotation.value().isBlank()) return annotation.value();
        if (annotation != null && !annotation.name().isBlank()) return annotation.name();
        return parameter.getParameterName() == null ? "_form" : parameter.getParameterName();
    }

    private ResponseEntity<Object> respond(HttpServletRequest request, HttpServletResponse response, HttpStatusCode status,
                                           HttpHeaders headers, String message, Map<String, String> fields, Exception error) {
        String details = fields.isEmpty() ? message : fields.entrySet().stream()
            .map(field -> field.getKey() + ": " + field.getValue()).collect(java.util.stream.Collectors.joining("; "));
        UUID id = failures.record(request, response, status.value(), details, error);
        return jsonResponse(request, status, headers, message, fields, id);
    }

    private ResponseEntity<Object> jsonResponse(HttpServletRequest request, HttpStatusCode status, HttpHeaders headers,
                                                String message, Map<String, String> fields, UUID id) {
        return ResponseEntity.status(status).headers(headers).contentType(MediaType.APPLICATION_JSON)
            .body(payload(request, status.value(), message, fields, id));
    }

    public static ApiError payload(HttpServletRequest request, int status, String message, Map<String, String> fields, UUID id) {
        return new ApiError(Instant.now(), status, message, request.getRequestURI(), id, fields);
    }

    public static String defaultMessage(int status) {
        return switch (status) {
            case 400 -> "Sprawdź dane żądania.";
            case 401 -> "Zaloguj się ponownie, aby wykonać operację.";
            case 403 -> "Brak uprawnień do wykonania operacji.";
            case 404 -> "Nie znaleziono żądanego zasobu.";
            case 405 -> "Ta metoda HTTP nie jest obsługiwana.";
            case 406 -> "Żądany format odpowiedzi jest niedostępny.";
            case 409 -> "Nie można zapisać zmiany. Dane są w konflikcie z aktualnym stanem.";
            case 413 -> "Plik lub całe żądanie jest za duże. Limit to 10 MB na plik i 100 MB na żądanie.";
            case 415 -> "Nieobsługiwany format przesłanych danych.";
            case 502 -> "Nie udało się uzyskać odpowiedzi z usługi zewnętrznej.";
            default -> status < 500 ? "Żądanie zostało odrzucone." : "Wystąpił błąd systemu. Podaj identyfikator błędu administratorowi.";
        };
    }

    public record ApiError(Instant timestamp, int status, String message, String path, UUID errorId,
                           Map<String, String> fieldErrors) {}
}
