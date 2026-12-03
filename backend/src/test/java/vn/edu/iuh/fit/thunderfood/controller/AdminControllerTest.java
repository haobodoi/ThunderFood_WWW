package vn.edu.iuh.fit.thunderfood.controller;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import vn.edu.iuh.fit.thunderfood.dto.AdminRequests;
import vn.edu.iuh.fit.thunderfood.dto.OrderResponses.PageResponse;
import vn.edu.iuh.fit.thunderfood.enums.OrderPaymentStatusEnum;
import vn.edu.iuh.fit.thunderfood.enums.OrderStatusEnum;
import vn.edu.iuh.fit.thunderfood.exception.ConcurrentUpdateException;
import vn.edu.iuh.fit.thunderfood.service.AdminManagementService;
import vn.edu.iuh.fit.thunderfood.service.AdminQueryService;
import vn.edu.iuh.fit.thunderfood.service.FileStorageService;

@WebMvcTest(AdminController.class)
class AdminControllerTest extends ControllerWebMvcTestSupport {
    @MockitoBean
    AdminQueryService query;

    @MockitoBean
    AdminManagementService manage;

    @MockitoBean
    FileStorageService files;

    private static final String ACTION = """
            {"expectedStatus":"PENDING","expectedPayment":"UNPAID","status":"CONFIRMED"}
            """;

    @Test
    void dashboardBindsDatesAndGroupingForStaffWithoutCaching() throws Exception {
        var from = LocalDate.of(2026, 11, 1);
        var to = LocalDate.of(2026, 11, 30);
        var range = new AdminQueryService.Range(from, to);
        when(query.range(from, to)).thenReturn(range);
        when(query.dashboard(range, "month"))
                .thenReturn(Map.of("currency", "VND", "current", Map.of("revenue", 55000)));

        mvc.perform(get("/api/admin/dashboard")
                        .with(account(12, "STAFF"))
                        .param("from", "2026-11-01")
                        .param("to", "2026-11-30")
                        .param("group", "month"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.current.revenue").value(55000));
        verify(query).dashboard(range, "month");
    }

    @Test
    void exportKeepsUtf8CsvDownloadAndCacheHeaders() throws Exception {
        String csv = "\uFEFFChỉ số,Kỳ này,Kỳ trước\r\nDoanh thu món,55000,45000\r\n";
        when(query.csv(null, "day")).thenReturn(csv);
        mvc.perform(get("/api/admin/dashboard/export").with(account(12, "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(content().string(csv))
                .andExpect(header().string("Content-Disposition", "attachment; filename=thunderfood-report.csv"))
                .andExpect(header().string("Cache-Control", "no-store"));
    }

    @Test
    void requiresLoginAndRejectsNonOperationalRolesBeforeCallingServices() throws Exception {
        mvc.perform(get("/api/admin/dashboard")).andExpect(status().isUnauthorized());
        for (String role : List.of("CUSTOMER", "RESTAURANT_PARTNER")) {
            mvc.perform(get("/api/admin/orders").with(account(12, role))).andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/admin/users").with(account(12, "STAFF"))).andExpect(status().isForbidden());
        verifyNoInteractions(query, manage);
    }

    @Test
    void staffCannotReadRestrictedManagementPages() throws Exception {
        for (String path : List.of("users/42", "activity", "complaints", "restaurant-reviews")) {
            mvc.perform(get("/api/admin/" + path).with(account(12, "STAFF"))).andExpect(status().isForbidden());
        }
        verifyNoInteractions(query);
    }

    @Test
    void ordersBindAllFiltersAndPreservePagination() throws Exception {
        var from = LocalDate.of(2026, 11, 1);
        var to = LocalDate.of(2026, 11, 30);
        when(query.orders("TF", "REJECTED", "PAID", true, false, from, to, 42L, 2, "total"))
                .thenReturn(new PageResponse<>(List.of(Map.of("orderId", 99)), 2, 41));
        mvc.perform(get("/api/admin/orders")
                        .with(account(12, "STAFF"))
                        .param("q", "TF")
                        .param("status", "REJECTED")
                        .param("payment", "PAID")
                        .param("refunds", "true")
                        .param("from", "2026-11-01")
                        .param("to", "2026-11-30")
                        .param("customer", "42")
                        .param("page", "2")
                        .param("sort", "total"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.total").value(41))
                .andExpect(jsonPath("$.items[0].orderId").value(99));
        verify(query).orders("TF", "REJECTED", "PAID", true, false, from, to, 42L, 2, "total");
    }

    @Test
    void malformedDatesAreRejectedBeforeQueryingTheDashboard() throws Exception {
        mvc.perform(get("/api/admin/dashboard").with(account(12, "ADMIN")).param("from", "not-a-date"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
        verifyNoInteractions(query);
    }

    @Test
    void writesRequireCsrfBeforeInvokingManagement() throws Exception {
        mvc.perform(post("/api/admin/orders/42/status")
                        .with(account(12, "ADMIN"))
                        .contentType(APPLICATION_JSON)
                        .content(ACTION))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALID"));
        verifyNoInteractions(manage);
    }

    @Test
    void staffCanChangeOrderStatusWithExpectedStateAndAuthenticatedActor() throws Exception {
        mvc.perform(post("/api/admin/orders/42/status")
                        .with(account(12, "STAFF"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content(ACTION))
                .andExpect(status().isOk())
                .andExpect(content().string(""));
        verify(manage)
                .order(
                        12,
                        42,
                        "status",
                        new AdminRequests.OrderAction(
                                OrderStatusEnum.PENDING,
                                OrderPaymentStatusEnum.UNPAID,
                                OrderStatusEnum.CONFIRMED,
                                null));
    }

    @Test
    void financialActionsRequireAdminEvenWithValidCsrf() throws Exception {
        for (String action : List.of("confirm-payment", "refund")) {
            mvc.perform(post("/api/admin/orders/42/" + action)
                            .with(account(12, "STAFF"))
                            .with(csrf().asHeader())
                            .contentType(APPLICATION_JSON)
                            .content(ACTION))
                    .andExpect(status().isForbidden());
            mvc.perform(post("/api/admin/orders/42/" + action)
                            .with(account(12, "ADMIN"))
                            .with(csrf().asHeader())
                            .contentType(APPLICATION_JSON)
                            .content(ACTION))
                    .andExpect(status().isOk());
            verify(manage).order(eq(12L), eq(42L), eq(action), any(AdminRequests.OrderAction.class));
        }
        verifyNoMoreInteractions(manage);
    }

    @Test
    void staleOrderStateMapsToConflict() throws Exception {
        doThrow(new ConcurrentUpdateException()).when(manage).order(eq(12L), eq(42L), eq("status"), any());
        mvc.perform(post("/api/admin/orders/42/status")
                        .with(account(12, "ADMIN"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content(ACTION))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STALE_VERSION"));
    }

    @Test
    void missingExpectedOrderStateDoesNotReachTheService() throws Exception {
        mvc.perform(post("/api/admin/orders/42/status")
                        .with(account(12, "ADMIN"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("{\"status\":\"CONFIRMED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        verifyNoInteractions(manage);
    }

    @Test
    void createsInternalStaffUsingTheSignedInAdmin() throws Exception {
        when(manage.staff(eq(12L), any())).thenReturn(88L);
        mvc.perform(post("/api/admin/users/staff")
                        .with(account(12, "ADMIN"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"fullName":"Nhân viên mới","email":"staff-new@example.org","phone":"0901234567",
                                 "password":"a-long-password","role":"STAFF"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(88));
        verify(manage)
                .staff(
                        eq(12L),
                        argThat(request -> request.role().equals("STAFF")
                                && request.email().equals("staff-new@example.org")));
    }

    @Test
    void visibilityRequiresAnExplicitBoolean() throws Exception {
        mvc.perform(patch("/api/admin/catalog/1/items/42/visibility")
                        .with(account(12, "STAFF"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/admin/catalog/1/items/42/visibility")
                        .with(account(12, "STAFF"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("{\"visible\":false}"))
                .andExpect(status().isOk());
        verify(manage).itemVisible(12, 1, 42, false);
        verifyNoMoreInteractions(manage);
    }

    @Test
    void storeConfigurationIsAdminOnlyAndValidatesFees() throws Exception {
        String payload = "{\"deliveryFee\":15000,\"open\":true}";
        mvc.perform(put("/api/admin/stores/1")
                        .with(account(12, "STAFF"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/admin/stores/1")
                        .with(account(12, "ADMIN"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("{\"deliveryFee\":-1,\"open\":true}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/stores/1")
                        .with(account(12, "ADMIN"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk());
        verify(manage).store(12, 1, new AdminRequests.Store(new BigDecimal("15000"), true));
        verifyNoMoreInteractions(manage);
    }
}
