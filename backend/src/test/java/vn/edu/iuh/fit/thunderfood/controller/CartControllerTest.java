package vn.edu.iuh.fit.thunderfood.controller;

import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import vn.edu.iuh.fit.thunderfood.dto.CartResponses.CartLine;
import vn.edu.iuh.fit.thunderfood.dto.CartResponses.CartResponse;
import vn.edu.iuh.fit.thunderfood.dto.CustomerRequests.AddItem;
import vn.edu.iuh.fit.thunderfood.dto.CustomerRequests.ChangeItem;
import vn.edu.iuh.fit.thunderfood.exception.ConcurrentUpdateException;
import vn.edu.iuh.fit.thunderfood.exception.ResourceNotFoundException;
import vn.edu.iuh.fit.thunderfood.service.CartService;

@WebMvcTest(CartController.class)
class CartControllerTest extends ControllerWebMvcTestSupport {
    private static final String CARTS = "/api/customer/carts";
    private static final long CUSTOMER = 4;
    private static final BigDecimal PRICE = BigDecimal.valueOf(25000);
    private static final CartLine LINE = new CartLine(
            15, 8, "Cơm gà", null, PRICE, PRICE, 2, "Ít cơm", PRICE.multiply(BigDecimal.TWO), true, "", false);
    private static final CartResponse CART =
            new CartResponse(7, 3, "Quán cơm", 6, List.of(LINE), LINE.lineTotal(), LINE.quantity());

    @MockitoBean
    CartService carts;

    @Test
    void listsCartsForSignedInCustomer() throws Exception {
        when(carts.list(CUSTOMER)).thenReturn(List.of(CART));
        mvc.perform(get(CARTS).with(account(CUSTOMER, "CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cartId").value(7))
                .andExpect(jsonPath("$[0].restaurantId").value(3));
    }

    @Test
    void detailIncludesVersionLineIdsAndServerPrices() throws Exception {
        when(carts.get(CUSTOMER, 7)).thenReturn(CART);
        mvc.perform(get(CARTS + "/7").with(account(CUSTOMER, "CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(6))
                .andExpect(jsonPath("$.items[0].cartItemId").value(15))
                .andExpect(jsonPath("$.items[0].itemId").value(8))
                .andExpect(jsonPath("$.items[0].unitPrice").value(25000))
                .andExpect(jsonPath("$.subtotal").value(50000));
    }

    @Test
    void addBindsMenuItemNoteQuantityAndVersion() throws Exception {
        when(carts.add(CUSTOMER, new AddItem(8L, 2, "Ít cơm", 5L))).thenReturn(CART);
        mvc.perform(post(CARTS + "/items")
                        .with(account(CUSTOMER, "CUSTOMER"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"itemId":8,"quantity":2,"note":"Ít cơm","version":5}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(6))
                .andExpect(jsonPath("$.quantity").value(2));
    }

    @Test
    void changeUsesCartLineIdAndReturnsUpdatedCart() throws Exception {
        when(carts.change(CUSTOMER, 7, 15, new ChangeItem(2, "Ít cơm", 5L))).thenReturn(CART);
        mvc.perform(put(CARTS + "/7/items/15")
                        .with(account(CUSTOMER, "CUSTOMER"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"quantity":2,"note":"Ít cơm","version":5}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].note").value("Ít cơm"));
    }

    @Test
    void removeLineAndClearCartBindDifferentTargets() throws Exception {
        var empty = new CartResponse(7, 3, "Quán cơm", 7, List.of(), BigDecimal.ZERO, 0);
        when(carts.remove(CUSTOMER, 7, 15L, 6)).thenReturn(empty);
        when(carts.remove(CUSTOMER, 7, null, 6)).thenReturn(empty);
        for (String path : List.of("/7/items/15", "/7")) {
            mvc.perform(delete(CARTS + path)
                            .param("version", "6")
                            .with(account(CUSTOMER, "CUSTOMER"))
                            .with(csrf().asHeader()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items").isEmpty())
                    .andExpect(jsonPath("$.version").value(7));
        }
        verify(carts).remove(CUSTOMER, 7, 15L, 6);
        verify(carts).remove(CUSTOMER, 7, null, 6);
    }

    @Test
    void invalidItemAndMissingVersionAreRejectedBeforeServiceCall() throws Exception {
        mvc.perform(post(CARTS + "/items")
                        .with(account(CUSTOMER, "CUSTOMER"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"itemId":0,"quantity":100}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.itemId").isString())
                .andExpect(jsonPath("$.errors.quantity").isString())
                .andExpect(jsonPath("$.errors.version").isString());
        verifyNoInteractions(carts);
    }

    @Test
    void securityRequiresCustomerSessionAndCsrfForWrites() throws Exception {
        mvc.perform(get(CARTS))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mvc.perform(get(CARTS).with(account(2, "RESTAURANT_PARTNER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(delete(CARTS + "/7").param("version", "6").with(account(CUSTOMER, "CUSTOMER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALID"));
        verifyNoInteractions(carts);
    }

    @Test
    void inaccessibleCartReturnsNotFound() throws Exception {
        when(carts.get(CUSTOMER, 9)).thenThrow(new ResourceNotFoundException("Không tìm thấy giỏ"));
        mvc.perform(get(CARTS + "/9").with(account(CUSTOMER, "CUSTOMER")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void clearingWithAnOldVersionReturnsConflict() throws Exception {
        when(carts.remove(CUSTOMER, 7, null, 3)).thenThrow(new ConcurrentUpdateException());
        mvc.perform(delete(CARTS + "/7")
                        .param("version", "3")
                        .with(account(CUSTOMER, "CUSTOMER"))
                        .with(csrf().asHeader()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STALE_VERSION"));
    }
}
