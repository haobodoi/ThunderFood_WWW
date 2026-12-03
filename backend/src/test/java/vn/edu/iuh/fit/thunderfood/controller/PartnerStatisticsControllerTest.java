package vn.edu.iuh.fit.thunderfood.controller;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import vn.edu.iuh.fit.thunderfood.dto.OrderResponses.PageResponse;
import vn.edu.iuh.fit.thunderfood.exception.BusinessException;
import vn.edu.iuh.fit.thunderfood.exception.ResourceNotFoundException;
import vn.edu.iuh.fit.thunderfood.service.AdminQueryService;

@WebMvcTest(PartnerStatisticsController.class)
class PartnerStatisticsControllerTest extends ControllerWebMvcTestSupport {
    @MockitoBean
    AdminQueryService statistics;

    private static final String BASE = "/api/partner/statistics";
    private static final long PARTNER = 19;

    @Test
    void scopesDashboardToTheSessionEvenIfClientSuppliesAnotherOwner() throws Exception {
        var from = LocalDate.of(2026, 11, 1);
        var to = LocalDate.of(2026, 11, 30);
        var range = new AdminQueryService.Range(from, to);
        when(statistics.range(from, to)).thenReturn(range);
        when(statistics.partnerDashboard(PARTNER, 5L, range, "week"))
                .thenReturn(Map.of("scope", "partner", "restaurantId", 5, "current", Map.of("orders", 3)));
        mvc.perform(get(BASE + "/dashboard")
                        .with(account(PARTNER, "RESTAURANT_PARTNER"))
                        .param("owner", "999")
                        .param("restaurantId", "5")
                        .param("group", "week")
                        .param("from", "2026-11-01")
                        .param("to", "2026-11-30"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.current.orders").value(3));
        verify(statistics).partnerDashboard(PARTNER, 5L, range, "week");
    }

    @Test
    void everyStatisticsEndpointRequiresPartnerRole() throws Exception {
        for (String path : List.of("/dashboard", "/dashboard/export", "/dashboard/insights", "/restaurants")) {
            mvc.perform(get(BASE + path)).andExpect(status().isUnauthorized());
            for (String role : List.of("CUSTOMER", "ADMIN", "STAFF")) {
                mvc.perform(get(BASE + path).with(account(12, role))).andExpect(status().isForbidden());
            }
        }
        verifyNoInteractions(statistics);
    }

    @Test
    void foreignRestaurantIsNotFoundInsteadOfLeakingStatistics() throws Exception {
        when(statistics.partnerDashboard(PARTNER, 99L, null, "day"))
                .thenThrow(new ResourceNotFoundException("Không tìm thấy quán"));
        mvc.perform(get(BASE + "/dashboard")
                        .with(account(PARTNER, "RESTAURANT_PARTNER"))
                        .param("restaurantId", "99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void exportsVietnameseUtf8CsvForTheSignedInPartner() throws Exception {
        String csv = "\uFEFFChỉ số,Kỳ này,Kỳ trước\r\nDoanh thu món,100,50\r\n";
        when(statistics.partnerCsv(PARTNER, 5L, null, "month")).thenReturn(csv);
        mvc.perform(get(BASE + "/dashboard/export")
                        .with(account(PARTNER, "RESTAURANT_PARTNER"))
                        .param("restaurantId", "5")
                        .param("group", "month"))
                .andExpect(status().isOk())
                .andExpect(content().string(csv))
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(
                        header().string("Content-Disposition", "attachment; filename=thunderfood-partner-report.csv"))
                .andExpect(header().string("Cache-Control", "no-store"));
        verify(statistics).partnerCsv(PARTNER, 5L, null, "month");
    }

    @Test
    void insightsAndRestaurantPickerUseSessionOwnerAndRequestedFilters() throws Exception {
        when(statistics.partnerInsights(PARTNER, null, null)).thenReturn(Map.of("heatmap", List.of()));
        when(statistics.partnerRestaurants(PARTNER, "Bếp", 2)).thenReturn(new PageResponse<>(List.of(), 2, 0));
        mvc.perform(get(BASE + "/dashboard/insights").with(account(PARTNER, "RESTAURANT_PARTNER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.heatmap").isEmpty());
        mvc.perform(get(BASE + "/restaurants")
                        .with(account(PARTNER, "RESTAURANT_PARTNER"))
                        .param("q", "Bếp")
                        .param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(2));
        verify(statistics).partnerInsights(PARTNER, null, null);
        verify(statistics).partnerRestaurants(PARTNER, "Bếp", 2);
    }

    @Test
    void malformedParametersAndUnsupportedGroupingReturnBadRequest() throws Exception {
        mvc.perform(get(BASE + "/dashboard")
                        .with(account(PARTNER, "RESTAURANT_PARTNER"))
                        .param("restaurantId", "invalid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
        verifyNoInteractions(statistics);
        when(statistics.partnerDashboard(PARTNER, null, null, "invalid"))
                .thenThrow(new BusinessException("Cách nhóm không hợp lệ"));
        mvc.perform(get(BASE + "/dashboard")
                        .with(account(PARTNER, "RESTAURANT_PARTNER"))
                        .param("group", "invalid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE"));
    }
}
