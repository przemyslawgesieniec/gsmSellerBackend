package pl.gesieniec.gsmseller.phone.scan;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import pl.gesieniec.gsmseller.configuration.GlobalExceptionHandler;
import pl.gesieniec.gsmseller.eventlog.EndpointFailureRecorder;
import pl.gesieniec.gsmseller.phone.stock.PhoneStockController;
import pl.gesieniec.gsmseller.phone.stock.PhoneStockService;

class PhoneInputValidationTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler(mock(EndpointFailureRecorder.class));

    @Test
    void reportsWhichPhoneAndFieldsInBatchAreInvalid() throws Exception {
        var stockService = mock(PhoneStockService.class);
        var mvc = MockMvcBuilders.standaloneSetup(new PhoneStockController(stockService))
            .setControllerAdvice(handler).build();

        mvc.perform(post("/api/v1/phones").principal(() -> "seller").contentType(MediaType.APPLICATION_JSON).content("""
                [
                  {"name":"iPhone","initialPrice":"250.50","sellingPrice":"300.00","purchaseType":"CASH"},
                  {"name":" ","initialPrice":"-1","sellingPrice":"100.001","purchaseType":"CASH"}
                ]
                """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors['[1].name']").exists())
            .andExpect(jsonPath("$.fieldErrors['[1].initialPrice']").exists())
            .andExpect(jsonPath("$.fieldErrors['[1].sellingPrice']").exists());
        verifyNoInteractions(stockService);
    }

    @Test
    void rejectsBadMultipartBeforeInvokingOcr() throws Exception {
        var scanService = mock(PhoneScanService.class);
        var mvc = MockMvcBuilders.standaloneSetup(new PhoneScanController(scanService))
            .setControllerAdvice(handler).build();

        mvc.perform(multipart("/api/v1/phones")
                .file(new MockMultipartFile("photos", "phone.jpg", "image/jpeg", new byte[] {1}))
                .param("name", "Test").param("initialPrice", "no-price").param("sellingPrice", "20")
                .param("purchaseType", "CASH").param("source", "").param("used", "false")
                .param("description", "").param("batteryCondition", "101"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.initialPrice").exists())
            .andExpect(jsonPath("$.fieldErrors.batteryCondition").exists());
        verifyNoInteractions(scanService);
    }
}
