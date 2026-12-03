package vn.edu.iuh.fit.thunderfood.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import vn.edu.iuh.fit.thunderfood.dto.*;
import vn.edu.iuh.fit.thunderfood.exception.BusinessException;
import vn.edu.iuh.fit.thunderfood.exception.FieldValidationException;
import vn.edu.iuh.fit.thunderfood.exception.ResourceNotFoundException;
import vn.edu.iuh.fit.thunderfood.service.RestaurantRegistrationService;

@WebMvcTest(PartnerRestaurantController.class)
class PartnerRestaurantControllerTest extends ControllerWebMvcTestSupport {

    @MockitoBean
    RestaurantRegistrationService registrationService;

    private static final long PARTNER_ID = 2L;

    private static RestaurantRegistrationDto sampleRegistration(long id, String status, boolean open) {
        return new RestaurantRegistrationDto(
                id,
                status,
                null,
                4,
                "Bếp Nhà Bình",
                "12 Lê Lợi, Phường Bến Nghé, TP.HCM",
                null,
                null,
                null,
                PARTNER_ID,
                "Nguyễn Văn Bình",
                "partner@example.com",
                "0901234567",
                null,
                null,
                null,
                null,
                open);
    }

    @Test
    void enforcesAuthenticationAndPartnerRoleOnList() throws Exception {
        mvc.perform(get("/api/partner/restaurants"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        mvc.perform(get("/api/partner/restaurants").with(account(5L, "CUSTOMER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        verifyNoInteractions(registrationService);
    }

    @Test
    void listsOwnedRestaurantsForPartner() throws Exception {
        when(registrationService.listMine(PARTNER_ID))
                .thenReturn(List.of(new RestaurantSummaryDto(
                        1L,
                        "Bếp Nhà Bình",
                        "12 Lê Lợi",
                        "APPROVED",
                        null,
                        4,
                        null,
                        true,
                        null,
                        null,
                        null,
                        "Nguyễn Văn Bình",
                        "partner@example.com")));

        mvc.perform(get("/api/partner/restaurants").with(account(PARTNER_ID, "RESTAURANT_PARTNER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].open").value(true));
    }

    @Test
    void createsDraftRestaurantAndRejectsInvalidBasicInputOrMissingCsrf() throws Exception {
        when(registrationService.create(eq(PARTNER_ID), any(RestaurantBasicDto.class)))
                .thenReturn(sampleRegistration(10L, "DRAFT", false));

        String validBody = """
                {
                  "brandName": "Bếp Nhà Bình",
                  "specialty": "Cơm tấm",
                  "areaName": "Quận 1",
                  "phone": "0901234567",
                  "province": "Thành phố Hồ Chí Minh",
                  "ward": "Phường Bến Nghé",
                  "streetAddress": "12 Lê Lợi"
                }
                """;

        mvc.perform(post("/api/partner/restaurants")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.status").value("DRAFT"));

        mvc.perform(post("/api/partner/restaurants")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"brandName":"","phone":"123","province":"","ward":"","streetAddress":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.brandName").exists())
                .andExpect(jsonPath("$.errors.phone").exists());

        mvc.perform(post("/api/partner/restaurants")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .contentType(APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALID"));
    }

    @Test
    void returnsFieldErrorWhenBankAccountHolderMismatchesAndMapsNotFound() throws Exception {
        when(registrationService.updateBank(eq(PARTNER_ID), eq(10L), any(RestaurantBankDto.class)))
                .thenThrow(new FieldValidationException(
                        "Thông tin chưa hợp lệ",
                        Map.of("bankAccountHolder", "Tên chủ tài khoản phải trùng với tên người đại diện")));
        when(registrationService.getMine(PARTNER_ID, 99L))
                .thenThrow(new ResourceNotFoundException("Không tìm thấy hồ sơ đăng ký quán"));

        mvc.perform(put("/api/partner/restaurants/10/bank")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "bankName": "Vietcombank",
                                  "bankBranch": "TP.HCM",
                                  "bankAccountNumber": "0123456789",
                                  "bankAccountHolder": "NGUOI KHAC"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.bankAccountHolder").exists());

        mvc.perform(get("/api/partner/restaurants/99").with(account(PARTNER_ID, "RESTAURANT_PARTNER")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void submitsAndDeletesDraftOrReturnsBusinessError() throws Exception {
        when(registrationService.submit(PARTNER_ID, 10L)).thenReturn(sampleRegistration(10L, "PENDING", false));
        doThrow(new BusinessException("Chỉ có thể xóa hồ sơ đang ở trạng thái nháp"))
                .when(registrationService)
                .deleteDraft(PARTNER_ID, 11L);

        mvc.perform(post("/api/partner/restaurants/10/submit")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));

        mvc.perform(delete("/api/partner/restaurants/10")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader()))
                .andExpect(status().isNoContent());

        mvc.perform(delete("/api/partner/restaurants/11")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE"));
    }
}
