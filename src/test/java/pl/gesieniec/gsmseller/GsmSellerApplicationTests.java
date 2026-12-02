package pl.gesieniec.gsmseller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pl.gesieniec.gsmseller.phone.scan.GoogleCloudVision;

@SpringBootTest(properties = "app.upload-dir=${java.io.tmpdir}/gsm-seller-test-uploads")
@AutoConfigureMockMvc
class GsmSellerApplicationTests {

    @MockitoBean GoogleCloudVision googleCloudVision;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    @Test
    @WithMockUser(roles = "ADMIN")
    void endpointFailureIsAvailableInAuditByResponseId() throws Exception {
        var response = mvc.perform(post("/api/v1/phones")
                .contentType(MediaType.APPLICATION_JSON).content("[]"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.stackTrace").doesNotExist())
            .andReturn().getResponse();

        String errorId = response.getHeader("X-Error-Id");
        var audit = mvc.perform(get("/api/v1/admin/event-log").param("errorId", errorId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].outcome").value("FAILURE"))
            .andExpect(jsonPath("$.content[0].stackTrace").doesNotExist())
            .andReturn().getResponse();

        String eventId = mapper.readTree(audit.getContentAsString()).at("/content/0/id").asText();
        mvc.perform(get("/api/v1/admin/event-log/{eventId}/error", eventId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.details").isNotEmpty())
            .andExpect(jsonPath("$.stackTrace").isNotEmpty());
    }
}
