package vn.edu.iuh.fit.thunderfood.controller;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import vn.edu.iuh.fit.thunderfood.dto.CustomerRequests.OrderStatus;
import vn.edu.iuh.fit.thunderfood.dto.OrderResponses.PageResponse;
import vn.edu.iuh.fit.thunderfood.enums.OrderStatusEnum;
import vn.edu.iuh.fit.thunderfood.exception.BusinessException;
import vn.edu.iuh.fit.thunderfood.exception.ResourceNotFoundException;
import vn.edu.iuh.fit.thunderfood.service.CheckoutService;
import vn.edu.iuh.fit.thunderfood.service.OrderService;

@WebMvcTest(OrderController.class)
class PartnerOrderControllerTest extends ControllerWebMvcTestSupport {
    @MockitoBean
    OrderService orders;

    @MockitoBean
    CheckoutService checkout;

    private static final long PARTNER_ID = 19L;
    private static final String ORDER = "/api/partner/orders/42";

    @Test
    void listsRefundsForThePartnerUsingTheRequestedPage() throws Exception {
        when(orders.partnerOrders(PARTNER_ID, null, true, 2)).thenReturn(new PageResponse<>(List.of(), 2, 0));

        mvc.perform(get("/api/partner/orders")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .param("refunds", "true")
                        .param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.items").isEmpty());
        verify(orders).partnerOrders(PARTNER_ID, null, true, 2);
    }

    @Test
    void requiresLoginBeforeOpeningThePartnerOrderStream() throws Exception {
        mvc.perform(get("/api/partner/orders/events"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        verifyNoInteractions(orders);
    }

    @Test
    void passesTheRequestedStatusAndReasonToThePartnerOrderService() throws Exception {
        mvc.perform(patch(ORDER + "/status")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"status":"REJECTED","reason":"Quán đã hết món"}
                                """))
                .andExpect(status().isOk())
                .andExpect(content().string(""));

        verify(orders).updateStatus(PARTNER_ID, 42L, new OrderStatus(OrderStatusEnum.REJECTED, "Quán đã hết món"));
    }

    @Test
    void confirmsPaymentForTheSignedInPartner() throws Exception {
        mvc.perform(post(ORDER + "/confirm-payment")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader()))
                .andExpect(status().isOk())
                .andExpect(content().string(""));

        verify(orders).confirmPayment(PARTNER_ID, 42L);
    }

    @Test
    void recordsARefundForTheSignedInPartner() throws Exception {
        mvc.perform(post(ORDER + "/refund")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader()))
                .andExpect(status().isOk())
                .andExpect(content().string(""));

        verify(orders).refund(PARTNER_ID, 42L);
    }

    @Test
    void mapsAnIneligibleRefundToTheBusinessRuleError() throws Exception {
        doThrow(new BusinessException("Đơn chưa thanh toán")).when(orders).refund(PARTNER_ID, 42L);

        mvc.perform(post(ORDER + "/refund")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE"));
    }

    @Test
    void returnsNotFoundWhenTheOrderDoesNotBelongToThePartner() throws Exception {
        doThrow(new ResourceNotFoundException("Không tìm thấy đơn hàng"))
                .when(orders)
                .confirmPayment(PARTNER_ID, 42L);

        mvc.perform(post(ORDER + "/confirm-payment")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void rejectsPaymentConfirmationFromACustomer() throws Exception {
        mvc.perform(post(ORDER + "/confirm-payment")
                        .with(account(5L, "CUSTOMER"))
                        .with(csrf().asHeader()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        verifyNoInteractions(orders);
    }

    @Test
    void rejectsRefundWithoutCsrf() throws Exception {
        mvc.perform(post(ORDER + "/refund").with(account(PARTNER_ID, "RESTAURANT_PARTNER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALID"));
        verifyNoInteractions(orders);
    }
}
