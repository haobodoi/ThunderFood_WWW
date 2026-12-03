package vn.edu.iuh.fit.thunderfood.controller;

import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import vn.edu.iuh.fit.thunderfood.dto.CustomerRequests.Moderate;
import vn.edu.iuh.fit.thunderfood.dto.CustomerRequests.ResolveReport;
import vn.edu.iuh.fit.thunderfood.dto.OrderResponses.PageResponse;
import vn.edu.iuh.fit.thunderfood.exception.ConcurrentUpdateException;
import vn.edu.iuh.fit.thunderfood.service.CustomerReviewService;
import vn.edu.iuh.fit.thunderfood.service.ReviewImageService;

@WebMvcTest(CustomerReviewController.class)
class AdminReviewModerationControllerTest extends ControllerWebMvcTestSupport {
    @MockitoBean
    CustomerReviewService reviews;

    @MockitoBean
    ReviewImageService images;

    private static final String VISIBILITY = "/api/admin/reviews/42/visibility";
    private static final String MODERATE = "{\"status\":\"HIDDEN\",\"reason\":\"Nội dung vi phạm\",\"version\":3}";

    @Test
    void reportListUsesTheSignedInAdminAndRequestedPage() throws Exception {
        when(reviews.reports(12, 2)).thenReturn(new PageResponse<>(List.of(), 2, 0));
        mvc.perform(get("/api/admin/review-reports").with(account(12, "ADMIN")).param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(header().string("Cache-Control", "no-store"));
        verify(reviews).reports(12, 2);
    }

    @Test
    void moderationIsNotAvailableToGuestsStaffCustomersOrPartners() throws Exception {
        mvc.perform(get("/api/admin/review-reports")).andExpect(status().isUnauthorized());
        for (String role : List.of("STAFF", "CUSTOMER", "RESTAURANT_PARTNER")) {
            mvc.perform(get("/api/admin/review-reports").with(account(12, role)))
                    .andExpect(status().isForbidden());
            mvc.perform(patch(VISIBILITY)
                            .with(account(12, role))
                            .with(csrf().asHeader())
                            .contentType(APPLICATION_JSON)
                            .content(MODERATE))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(reviews);
    }

    @Test
    void hidingAReviewRequiresCsrfAndPreservesReasonAndVersion() throws Exception {
        mvc.perform(patch(VISIBILITY)
                        .with(account(12, "ADMIN"))
                        .contentType(APPLICATION_JSON)
                        .content(MODERATE))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALID"));
        verifyNoInteractions(reviews);
        mvc.perform(patch(VISIBILITY)
                        .with(account(12, "ADMIN"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content(MODERATE))
                .andExpect(status().isOk());
        verify(reviews).moderate(12, 42, new Moderate("HIDDEN", "Nội dung vi phạm", 3L));
    }

    @Test
    void missingVersionOrReasonIsRejectedWithoutModerating() throws Exception {
        for (String payload : List.of(
                "{\"status\":\"HIDDEN\",\"reason\":\"Nội dung vi phạm\"}",
                "{\"status\":\"HIDDEN\",\"reason\":\"\",\"version\":3}")) {
            mvc.perform(patch(VISIBILITY)
                            .with(account(12, "ADMIN"))
                            .with(csrf().asHeader())
                            .contentType(APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
        verifyNoInteractions(reviews);
    }

    @Test
    void concurrentModerationReturnsStaleVersion() throws Exception {
        doThrow(new ConcurrentUpdateException())
                .when(reviews)
                .moderate(12, 42, new Moderate("HIDDEN", "Nội dung vi phạm", 3L));
        mvc.perform(patch(VISIBILITY)
                        .with(account(12, "ADMIN"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content(MODERATE))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STALE_VERSION"));
    }

    @Test
    void resolvingAReportDoesNotInvokeTheVisibilityAction() throws Exception {
        mvc.perform(patch("/api/admin/review-reports/7")
                        .with(account(12, "ADMIN"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("{\"status\":\"RESOLVED\",\"note\":\"Đã xử lý\"}"))
                .andExpect(status().isOk());
        verify(reviews).resolve(12, 7, new ResolveReport("RESOLVED", "Đã xử lý"));
        verifyNoMoreInteractions(reviews);
    }
}
