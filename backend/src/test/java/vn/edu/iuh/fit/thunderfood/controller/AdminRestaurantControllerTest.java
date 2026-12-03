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
import vn.edu.iuh.fit.thunderfood.enums.RestaurantStatusEnum;
import vn.edu.iuh.fit.thunderfood.exception.BusinessException;
import vn.edu.iuh.fit.thunderfood.exception.ResourceNotFoundException;
import vn.edu.iuh.fit.thunderfood.service.RestaurantReviewService;

@WebMvcTest(AdminRestaurantController.class)
class AdminRestaurantControllerTest extends ControllerWebMvcTestSupport {
    @MockitoBean
    RestaurantReviewService reviewService;

    private static final String BASE = "/api/admin/restaurants";

    @Test
    void listUsesRequestedStatusAndRequiresAdmin() throws Exception {
        when(reviewService.list(RestaurantStatusEnum.PENDING)).thenReturn(List.of());
        mvc.perform(get(BASE)).andExpect(status().isUnauthorized());
        mvc.perform(get(BASE).with(account(12, "STAFF"))).andExpect(status().isForbidden());
        mvc.perform(get(BASE).with(account(12, "ADMIN")).param("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
        verify(reviewService).list(RestaurantStatusEnum.PENDING);
        verifyNoMoreInteractions(reviewService);
    }

    @Test
    void approvalRequiresCsrfAndPassesTheSessionAdmin() throws Exception {
        mvc.perform(post(BASE + "/42/approve").with(account(12, "ADMIN"))).andExpect(status().isForbidden());
        verifyNoInteractions(reviewService);
        mvc.perform(post(BASE + "/42/approve").with(account(12, "ADMIN")).with(csrf().asHeader()))
                .andExpect(status().isOk());
        verify(reviewService).approve(12L, 42L);
    }

    @Test
    void rejectionRequiresAReasonAndDoesNotAllowStaff() throws Exception {
        mvc.perform(post(BASE + "/42/reject")
                        .with(account(12, "STAFF"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("{\"reason\":\"Thiếu giấy phép\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post(BASE + "/42/reject")
                        .with(account(12, "ADMIN"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("{\"reason\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        verifyNoInteractions(reviewService);
        mvc.perform(post(BASE + "/42/reject")
                        .with(account(12, "ADMIN"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("{\"reason\":\"Thiếu giấy phép\"}"))
                .andExpect(status().isOk());
        verify(reviewService).reject(12L, 42L, "Thiếu giấy phép");
    }

    @Test
    void missingAndAlreadyReviewedRegistrationsHaveJsonErrors() throws Exception {
        when(reviewService.get(999L)).thenThrow(new ResourceNotFoundException("Không tìm thấy quán"));
        when(reviewService.approve(12L, 42L)).thenThrow(new BusinessException("Hồ sơ không còn chờ duyệt"));
        mvc.perform(get(BASE + "/999").with(account(12, "ADMIN")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(post(BASE + "/42/approve").with(account(12, "ADMIN")).with(csrf().asHeader()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE"));
    }
}
