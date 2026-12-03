package vn.edu.iuh.fit.thunderfood.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;
import vn.edu.iuh.fit.thunderfood.dto.SepayTransfer;
import vn.edu.iuh.fit.thunderfood.entity.OrderEntity;
import vn.edu.iuh.fit.thunderfood.entity.RestaurantEntity;
import vn.edu.iuh.fit.thunderfood.enums.OrderPaymentStatusEnum;
import vn.edu.iuh.fit.thunderfood.enums.OrderStatusEnum;
import vn.edu.iuh.fit.thunderfood.enums.PaymentMethodEnum;
import vn.edu.iuh.fit.thunderfood.repository.OrderRepository;
import vn.edu.iuh.fit.thunderfood.repository.SepayPaymentRepository;
import vn.edu.iuh.fit.thunderfood.repository.SepayPaymentRepository.Recipient;

class OrderPaymentServiceSepayTest {
    private static final String ORDER_CODE = "TF-20261202-49353P";
    private static final String TRANSFER_CODE = "TF2026120249353P";
    private static final LocalDateTime CREATED = LocalDateTime.of(2026, 12, 2, 14, 29, 28);
    private static final Recipient RECIPIENT = new Recipient("970436", "Vietcombank", "0000000002", "TRAN BINH");

    private OrderRepository orders;
    private SepayPaymentRepository sepayPayments;
    private OrderEntity order;

    @BeforeEach
    void setUp() {
        orders = mock(OrderRepository.class);
        sepayPayments = mock(SepayPaymentRepository.class);
        var restaurant = new RestaurantEntity();
        restaurant.setOwnerUserId(2L);
        order = new OrderEntity(
                ORDER_CODE,
                4L,
                restaurant,
                "Khách",
                "0900000004",
                "Địa chỉ",
                null,
                PaymentMethodEnum.ONLINE,
                new BigDecimal("272000"),
                new BigDecimal("15000"),
                new BigDecimal("287000"),
                CREATED);
        order.addPayment("SEPAY", TRANSFER_CODE, CREATED);
        ReflectionTestUtils.setField(order, "id", 30001L);
        when(orders.findWithLockByOrderCode(ORDER_CODE)).thenReturn(Optional.of(order));
        when(sepayPayments.findRecipient(30001L)).thenReturn(Optional.of(RECIPIENT));
        when(sepayPayments.recordTransfer(anyLong(), anyLong(), any(), any())).thenReturn(true);
    }

    @Test
    void ignoresVirtualAccountTransferByDefault() {
        service(false).reconcileSepay(transfer("SBSEPAY16MSYUWJVMZG"));

        assertEquals(OrderPaymentStatusEnum.UNPAID, order.getPaymentStatus());
        assertEquals(OrderStatusEnum.PENDING, order.getOrderStatus());
        verify(sepayPayments, never()).recordTransfer(anyLong(), anyLong(), any(), any());
    }

    @Test
    void acceptsVirtualAccountTransferWhenEnabled() {
        service(true).reconcileSepay(transfer("SBSEPAY16MSYUWJVMZG"));

        assertEquals(OrderPaymentStatusEnum.PAID, order.getPaymentStatus());
        assertEquals(OrderStatusEnum.CONFIRMED, order.getOrderStatus());
        verify(sepayPayments)
                .recordTransfer(30001L, 56732L, "SBB45CF22234B3", LocalDateTime.of(2026, 12, 2, 14, 34, 9));
    }

    @Test
    void acceptsMainAccountTransferWithEmptySubAccount() {
        service(false).reconcileSepay(transfer(""));

        assertEquals(OrderPaymentStatusEnum.PAID, order.getPaymentStatus());
    }

    @Test
    void stillRequiresExactAmountWhenVirtualAccountsAreAccepted() {
        var shortPaid = new SepayTransfer(
                56733L,
                "Vietcombank",
                LocalDateTime.of(2026, 12, 2, 14, 34, 9),
                "0000000002",
                "SBSEPAY16MSYUWJVMZG",
                "",
                TRANSFER_CODE,
                "in",
                new BigDecimal("286000"),
                "SBB45CF22234B4");

        service(true).reconcileSepay(shortPaid);

        assertEquals(OrderPaymentStatusEnum.UNPAID, order.getPaymentStatus());
        verify(sepayPayments, never()).recordTransfer(anyLong(), anyLong(), any(), any());
    }

    private OrderPaymentService service(boolean acceptSubAccounts) {
        var rules = mock(CustomerRules.class);
        when(rules.now()).thenReturn(LocalDateTime.of(2026, 12, 2, 14, 35));
        var sepay = new SepayConfiguration(
                Clock.systemUTC(), new MockEnvironment(), "secret", "970436:0000000002", "", acceptSubAccounts);
        return new OrderPaymentService(orders, rules, mock(ApplicationEventPublisher.class), sepay, sepayPayments);
    }

    private static SepayTransfer transfer(String subAccount) {
        return new SepayTransfer(
                56732L,
                "Vietcombank",
                LocalDateTime.of(2026, 12, 2, 14, 34, 9),
                "0000000002",
                subAccount,
                "",
                TRANSFER_CODE,
                "in",
                new BigDecimal("287000"),
                "SBB45CF22234B3");
    }
}
