package vn.edu.iuh.fit.thunderfood.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import vn.edu.iuh.fit.thunderfood.dto.CustomerRequests.Checkout;
import vn.edu.iuh.fit.thunderfood.dto.CustomerRequests.ExpectedCheckoutLine;
import vn.edu.iuh.fit.thunderfood.dto.OrderResponses.CheckoutLine;
import vn.edu.iuh.fit.thunderfood.dto.OrderResponses.CheckoutPreview;
import vn.edu.iuh.fit.thunderfood.dto.OrderResponses.CustomerOrder;
import vn.edu.iuh.fit.thunderfood.dto.OrderResponses.PageResponse;
import vn.edu.iuh.fit.thunderfood.enums.PaymentMethodEnum;
import vn.edu.iuh.fit.thunderfood.exception.ConcurrentUpdateException;
import vn.edu.iuh.fit.thunderfood.exception.ResourceNotFoundException;
import vn.edu.iuh.fit.thunderfood.service.CheckoutService;
import vn.edu.iuh.fit.thunderfood.service.OrderService;

@WebMvcTest(OrderController.class)
class CustomerOrderControllerTest extends ControllerWebMvcTestSupport {
    private static final String ORDERS = "/api/customer/orders";
    private static final long CUSTOMER = 4L;
    private static final BigDecimal SUBTOTAL = BigDecimal.valueOf(40000);
    private static final BigDecimal FEE = BigDecimal.valueOf(15000);
    private static final BigDecimal TOTAL = SUBTOTAL.add(FEE);
    private static final String CHECKOUT_JSON = """
            {"cartId":12,"version":3,"recipientName":"An","recipientPhone":"0901234567",
             "deliveryAddress":"12 Nguyễn Văn Bảo","paymentMethod":"COD","expectedTotal":55000,
             "expectedLines":[{"id":41,"lineTotal":40000}]}
            """;

    @MockitoBean
    OrderService orders;

    @MockitoBean
    CheckoutService checkout;

    @Test
    void previewReturnsCartVersionAvailableLinesAndTotals() throws Exception {
        var line = new CheckoutLine(41, "Cơm gà", 1, SUBTOTAL, "", true);
        when(checkout.preview(CUSTOMER, 12))
                .thenReturn(new CheckoutPreview(12, 3, "Quán cơm", List.of(line), SUBTOTAL, FEE, TOTAL, true));

        mvc.perform(get(ORDERS + "/checkout").param("cartId", "12").with(account(CUSTOMER, "CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cartId").value(12))
                .andExpect(jsonPath("$.version").value(3))
                .andExpect(jsonPath("$.items[0].id").value(41))
                .andExpect(jsonPath("$.items[0].available").value(true))
                .andExpect(jsonPath("$.totalAmount").value(55000))
                .andExpect(jsonPath("$.onlineAvailable").value(true));
        verify(checkout).preview(CUSTOMER, 12);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "e2731257-18a2-49d4-84bc-53befb684521")
    void checkoutBindsRequestAndOptionalIdempotencyKey(String key) throws Exception {
        var request = new Checkout(
                12L,
                3L,
                "An",
                "0901234567",
                "12 Nguyễn Văn Bảo",
                null,
                PaymentMethodEnum.COD,
                TOTAL,
                List.of(new ExpectedCheckoutLine(41L, SUBTOTAL)));
        UUID idempotencyKey = key == null ? null : UUID.fromString(key);
        var order = new CustomerOrder(
                23,
                "TF-20261125-ABC234",
                5,
                "Quán cơm",
                "0901234568",
                request.recipientName(),
                request.recipientPhone(),
                request.deliveryAddress(),
                null,
                "PENDING",
                "COD",
                "UNPAID",
                SUBTOTAL,
                FEE,
                TOTAL,
                null,
                LocalDateTime.of(2026, 11, 25, 18, 30),
                null,
                List.of(),
                null);
        when(checkout.checkout(CUSTOMER, idempotencyKey, request)).thenReturn(order);

        var postOrder = post(ORDERS)
                .with(account(CUSTOMER, "CUSTOMER"))
                .with(csrf().asHeader())
                .contentType(MediaType.APPLICATION_JSON)
                .content(CHECKOUT_JSON);
        if (key != null) postOrder.header("Idempotency-Key", key);

        mvc.perform(postOrder)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId").value(23))
                .andExpect(jsonPath("$.orderStatus").value("PENDING"))
                .andExpect(jsonPath("$.paymentStatus").value("UNPAID"))
                .andExpect(jsonPath("$.totalAmount").value(55000));
        verify(checkout).checkout(CUSTOMER, idempotencyKey, request);
    }

    @Test
    void malformedIdempotencyKeyReturnsBadRequest() throws Exception {
        mvc.perform(post(ORDERS)
                        .with(account(CUSTOMER, "CUSTOMER"))
                        .with(csrf().asHeader())
                        .header("Idempotency-Key", "invalid-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CHECKOUT_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
        verifyNoInteractions(checkout);
    }

    @Test
    void invalidCheckoutReturnsPerFieldErrorsBeforeCallingService() throws Exception {
        mvc.perform(post(ORDERS)
                        .with(account(CUSTOMER, "CUSTOMER"))
                        .with(csrf().asHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"cartId":0,"recipientName":" ","expectedLines":[{"id":0,"lineTotal":-1}]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.cartId").isString())
                .andExpect(jsonPath("$.errors.version").isString())
                .andExpect(jsonPath("$.errors.recipientName").isString())
                .andExpect(jsonPath("$.errors['expectedLines[0].id']").isString());
        verifyNoInteractions(checkout);
    }

    @Test
    void staleCartVersionReturnsConflict() throws Exception {
        when(checkout.checkout(eq(CUSTOMER), isNull(), any(Checkout.class))).thenThrow(new ConcurrentUpdateException());

        mvc.perform(post(ORDERS)
                        .with(account(CUSTOMER, "CUSTOMER"))
                        .with(csrf().asHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CHECKOUT_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STALE_VERSION"));
    }

    @Test
    void orderHistoryDefaultsToFirstPageAndAllGroups() throws Exception {
        when(orders.mine(CUSTOMER, "ALL", 0)).thenReturn(new PageResponse<>(List.of(), 0, 0));

        mvc.perform(get(ORDERS).with(account(CUSTOMER, "CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.total").value(0));
        verify(orders).mine(CUSTOMER, "ALL", 0);
    }

    @Test
    void inaccessibleOrderReturnsNotFound() throws Exception {
        when(orders.get(CUSTOMER, 23)).thenThrow(new ResourceNotFoundException("Không tìm thấy đơn hàng"));

        mvc.perform(get(ORDERS + "/23").with(account(CUSTOMER, "CUSTOMER")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void cancellationRequiresCsrfAndAValidReason() throws Exception {
        mvc.perform(post(ORDERS + "/23/cancel")
                        .with(account(CUSTOMER, "CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Đổi địa chỉ giao hàng\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALID"));
        mvc.perform(post(ORDERS + "/23/cancel")
                        .with(account(CUSTOMER, "CUSTOMER"))
                        .with(csrf().asHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.reason").isString());
        verifyNoInteractions(orders);
    }

    @Test
    void streamLimitReturns429WithAnEmptyBody() throws Exception {
        when(orders.customerStream(CUSTOMER)).thenReturn(Optional.empty());

        mvc.perform(get(ORDERS + "/events").with(account(CUSTOMER, "CUSTOMER")))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("X-Accel-Buffering", "no"))
                .andExpect(content().string(""));
    }
}
