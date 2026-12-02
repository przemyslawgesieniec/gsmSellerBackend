package pl.gesieniec.gsmseller.configuration;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import pl.gesieniec.gsmseller.eventlog.EndpointFailureRecorder;

@Component
@RequiredArgsConstructor
public class EndpointErrorResponse {

    private final EndpointFailureRecorder failures;
    private final ObjectMapper mapper;

    public void write(HttpServletRequest request, HttpServletResponse response, int status, Throwable error) throws IOException {
        write(request, response, status, GlobalExceptionHandler.defaultMessage(status), error, request.getUserPrincipal());
    }

    public void write(HttpServletRequest request, HttpServletResponse response, int status, String message,
                      Throwable error, java.security.Principal actor) throws IOException {
        var id = failures.record(request, response, status, message, error, actor);
        if (response.isCommitted()) return;

        response.resetBuffer();
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        byte[] body = mapper.writeValueAsBytes(GlobalExceptionHandler.payload(request, status, message, Map.of(), id));
        response.setContentLength(body.length);
        response.getOutputStream().write(body);
    }
}
