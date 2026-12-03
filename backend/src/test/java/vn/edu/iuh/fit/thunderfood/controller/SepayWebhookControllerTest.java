package vn.edu.iuh.fit.thunderfood.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.edu.iuh.fit.thunderfood.config.BusinessClockConfig;
import vn.edu.iuh.fit.thunderfood.dto.SepayTransfer;
import vn.edu.iuh.fit.thunderfood.service.OrderPaymentService;
import vn.edu.iuh.fit.thunderfood.service.SepayConfiguration;

@WebMvcTest(
        controllers = {SepayWebhookController.class, SepayMockController.class},
        properties = {
            "app.sepay.webhook-secret=" + SepayWebhookControllerTest.TEST_SECRET,
            "app.sepay.bank-accounts=",
            "app.sepay.mock-token="
        })
@ActiveProfiles("test")
@Import({SepayConfiguration.class, BusinessClockConfig.class})
class SepayWebhookControllerTest extends ControllerWebMvcTestSupport {

    static final String TEST_SECRET = "test-webhook-secret";
    private static final String PATH = "/api/webhooks/sepay";
    private static final String TRANSFER = """
            {
              "id": 123,
              "gateway": "MBBank",
              "transactionDate": "2026-11-30 12:34:56",
              "accountNumber": "0123456789",
              "content": "Thanh toán TF20261130AB2345",
              "transferType": "in",
              "transferAmount": 79000
            }
            """;

    @MockitoBean
    OrderPaymentService payments;

    @Test
    void acceptsSignedRawJsonAndPassesTransferToReconciliation() throws Exception {
        mvc.perform(signedRequest(TRANSFER, Instant.now().getEpochSecond()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(payments)
                .reconcileSepay(new SepayTransfer(
                        123L,
                        "MBBank",
                        LocalDateTime.of(2026, 11, 30, 12, 34, 56),
                        "0123456789",
                        null,
                        null,
                        "Thanh toán TF20261130AB2345",
                        "in",
                        new BigDecimal("79000"),
                        null));
    }

    @Test
    void rejectsUnsignedCallback() throws Exception {
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(TRANSFER))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(payments);
    }

    @Test
    void rejectsSignatureForDifferentBytesEvenIfJsonIsEquivalent() throws Exception {
        var request = signedRequest(TRANSFER, Instant.now().getEpochSecond());
        mvc.perform(request.content(TRANSFER.strip()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(payments);
    }

    @Test
    void rejectsExpiredTimestampWithValidSignature() throws Exception {
        mvc.perform(signedRequest(TRANSFER, Instant.now().minusSeconds(301).getEpochSecond()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(payments);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{", "{}", "null"})
    void rejectsMalformedOrIncompleteSignedPayload(String body) throws Exception {
        mvc.perform(signedRequest(body, Instant.now().getEpochSecond()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(payments);
    }

    @Test
    void rejectsBodyOver16KiB() throws Exception {
        mvc.perform(signedRequest(" ".repeat(16 * 1024 + 1), Instant.now().getEpochSecond()))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(payments);
    }

    @Test
    void mockRouteIsAbsentOutsideMockProfile() throws Exception {
        mvc.perform(post("/api/webhooks/sepay/mock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"TF20261130AB2345\"}"))
                .andExpect(status().isNotFound());
        verifyNoInteractions(payments);
    }

    private static MockHttpServletRequestBuilder signedRequest(String body, long timestamp) throws Exception {
        var mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(TEST_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] signature = mac.doFinal((timestamp + "." + body).getBytes(StandardCharsets.UTF_8));
        return post(PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .header("X-SePay-Timestamp", Long.toString(timestamp))
                .header("X-SePay-Signature", "sha256=" + HexFormat.of().formatHex(signature));
    }
}
