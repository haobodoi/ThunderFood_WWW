package vn.edu.iuh.fit.thunderfood.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import vn.edu.iuh.fit.thunderfood.config.BusinessClockConfig;
import vn.edu.iuh.fit.thunderfood.dto.OrderResponses.MockPaymentResult;
import vn.edu.iuh.fit.thunderfood.exception.ResourceNotFoundException;
import vn.edu.iuh.fit.thunderfood.service.OrderPaymentService;
import vn.edu.iuh.fit.thunderfood.service.SepayConfiguration;

@WebMvcTest(
        controllers = {SepayWebhookController.class, SepayMockController.class},
        properties = {"app.sepay.webhook-secret=", "app.sepay.bank-accounts=", "app.sepay.mock-token=test-mock-token"})
@ActiveProfiles("sepay-mock")
@Import({SepayConfiguration.class, BusinessClockConfig.class})
class SepayMockControllerTest extends ControllerWebMvcTestSupport {

    private static final String PATH = "/api/webhooks/sepay/mock";
    private static final String AUTHORIZATION = "Apikey test-mock-token";
    private static final String CODE = "TF20261130AB2345";
    private static final String BODY = "{\"code\":\"" + CODE + "\"}";

    @MockitoBean
    OrderPaymentService payments;

    @Test
    void simulatesPaymentWithMockApiKey() throws Exception {
        when(payments.simulateSepay(CODE))
                .thenReturn(new MockPaymentResult(true, "TF-20261130-AB2345", "CONFIRMED", "PAID"));

        mvc.perform(post(PATH)
                        .header("Authorization", AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.orderCode").value("TF-20261130-AB2345"))
                .andExpect(jsonPath("$.orderStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentStatus").value("PAID"));
        verify(payments).simulateSepay(CODE);
    }

    @Test
    void wrongKeyReturnsEmptyUnauthorizedResponse() throws Exception {
        mvc.perform(post(PATH)
                        .header("Authorization", "Apikey invalid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(""));
        verifyNoInteractions(payments);
    }

    @ParameterizedTest
    @ValueSource(strings = {" ", "TF-20261130-AB2345X"})
    void rejectsBlankOrOversizedCode(String code) throws Exception {
        mvc.perform(post(PATH)
                        .header("Authorization", AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + code + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.code").isString());
        verifyNoInteractions(payments);
    }

    @Test
    void unknownOrderReturnsNotFound() throws Exception {
        when(payments.simulateSepay(CODE)).thenThrow(new ResourceNotFoundException("Không tìm thấy đơn"));
        mvc.perform(post(PATH)
                        .header("Authorization", AUTHORIZATION)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void realWebhookIsDisabledInMockProfile() throws Exception {
        mvc.perform(post("/api/webhooks/sepay")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(payments);
    }
}
