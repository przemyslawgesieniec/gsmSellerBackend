package pl.gesieniec.gsmseller.receipt;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import pl.gesieniec.gsmseller.receipt.entity.ReceiptEntity;
import pl.gesieniec.gsmseller.receipt.entity.ReceiptStatus;
import pl.gesieniec.gsmseller.receipt.model.ReceiptCreateRequest;
import pl.gesieniec.gsmseller.user.UserService;

@DataJpaTest(showSql = false, properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Import({ReceiptService.class, ReceiptMapperImpl.class})
class ReceiptNumberingTest {

    @Autowired ReceiptService service;
    @Autowired ReceiptRepository repository;

    @MockitoBean PdfGenerationService pdfService;
    @MockitoBean UserService userService;

    @Test
    void savesNextNumberForSaleMonthEvenWhenAnotherMonthWasRecordedLast() {
        saveReceipt("001/11/2026", ReceiptStatus.AKTYWNA);
        saveReceipt("090/11/2026", ReceiptStatus.WYCOFANA);
        saveReceipt("089/11/2026", ReceiptStatus.AKTYWNA);
        saveReceipt("950/11/2025", ReceiptStatus.AKTYWNA);
        saveReceipt("010/10/2026", ReceiptStatus.AKTYWNA);

        assertThat(issueReceipt(LocalDate.of(2026, 11, 27))).isEqualTo("091/11/2026");
        assertThat(issueReceipt(LocalDate.of(2026, 11, 27))).isEqualTo("092/11/2026");
    }

    @Test
    void startsNewMonthAtOneAndComparesSequencesNumerically() {
        saveReceipt("999/11/2026", ReceiptStatus.AKTYWNA);
        saveReceipt("1000/11/2026", ReceiptStatus.AKTYWNA);

        assertThat(issueReceipt(LocalDate.of(2026, 12, 1))).isEqualTo("001/12/2026");
        assertThat(issueReceipt(LocalDate.of(2026, 11, 27))).isEqualTo("1001/11/2026");
    }

    private String issueReceipt(LocalDate sellDate) {
        var request = new ReceiptCreateRequest(sellDate, "23%", List.of(), null);
        var id = service.generateAndSaveReceipt("seller", request);
        return repository.findByTechnicalId(id).orElseThrow().getNumber();
    }

    private void saveReceipt(String number, ReceiptStatus status) {
        var receipt = new ReceiptEntity();
        receipt.setNumber(number);
        receipt.setCreatedBy("seller");
        receipt.setStatus(status);
        repository.save(receipt);
    }
}
