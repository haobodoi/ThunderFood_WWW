package vn.edu.iuh.fit.thunderfood.controller;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import vn.edu.iuh.fit.thunderfood.dto.RestaurantProfileUpdateDtos.Response;
import vn.edu.iuh.fit.thunderfood.dto.RestaurantProfileUpdateDtos.Save;
import vn.edu.iuh.fit.thunderfood.exception.ConcurrentUpdateException;
import vn.edu.iuh.fit.thunderfood.exception.FieldValidationException;
import vn.edu.iuh.fit.thunderfood.service.RestaurantProfileUpdateService;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RestaurantProfileUpdateController.class)
class RestaurantProfileUpdateControllerTest extends ControllerWebMvcTestSupport {

    @MockitoBean
    RestaurantProfileUpdateService service;

    private static final long PARTNER_ID = 2L;
    private static final long ADMIN_ID = 1L;

    private static final String VALID_SAVE_JSON = """
            {
              "version": 1,
              "payload": {
                "basic": {
                  "brandName": "Bếp Nhà Bình",
                  "specialty": "Cơm tấm",
                  "areaName": "Quận 1",
                  "phone": "0901234567",
                  "province": "Thành phố Hồ Chí Minh",
                  "ward": "Phường Bến Nghé",
                  "streetAddress": "12 Lê Lợi"
                },
                "representative": {
                  "businessType": "INDIVIDUAL",
                  "repFullName": "Nguyễn Văn Bình",
                  "repEmail": "binh@example.com",
                  "repPhone": "0901234567",
                  "idNumber": "079099001234",
                  "idIssuedDate": "2020-05-01",
                  "idIssuedPlace": "Cục CS QLHC",
                  "idFrontImage": "/uploads/private/front.jpg",
                  "idBackImage": "/uploads/private/back.jpg"
                },
                "bank": {
                  "bankName": "Vietcombank",
                  "bankBranch": "TP.HCM",
                  "bankAccountNumber": "0123456789",
                  "bankAccountHolder": "NGUYEN VAN BINH"
                },
                "details": {
                  "openingHours": [
                    {"dayOfWeek": 1, "openTime": "08:00:00", "closeTime": "22:00:00"}
                  ],
                  "serviceTypeIds": [1],
                  "cuisineIds": [2],
                  "avatarImage": "/uploads/public/avatar.jpg",
                  "coverImage": "/uploads/public/cover.jpg",
                  "description": "Mô tả quán"
                }
              }
            }
            """;

    private static Response sampleResponse(long requestId, String status, long version) {
        return new Response(requestId, 1L, "Bếp Nhà Bình", status, null, version, null, null, null, null);
    }

    @Test
    void partnerReadsSavesAndSubmitsProfileUpdateAndHandlesConflicts() throws Exception {
        when(service.mine(PARTNER_ID, 1L)).thenReturn(sampleResponse(10L, "DRAFT", 1L));
        when(service.save(eq(PARTNER_ID), eq(1L), any(Save.class))).thenReturn(sampleResponse(10L, "DRAFT", 2L));
        when(service.submit(PARTNER_ID, 1L, 2L)).thenReturn(sampleResponse(10L, "PENDING", 3L));

        mvc.perform(get("/api/partner/restaurants/1/profile-update")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestId").value(10))
                .andExpect(jsonPath("$.status").value("DRAFT"));

        mvc.perform(put("/api/partner/restaurants/1/profile-update")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content(VALID_SAVE_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(2));

        mvc.perform(post("/api/partner/restaurants/1/profile-update/submit")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader())
                        .param("version", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));

        // Thiếu tham số version bắt buộc -> 400 BAD_REQUEST
        mvc.perform(post("/api/partner/restaurants/1/profile-update/submit")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

        // Lệch version -> 409 STALE_VERSION
        when(service.save(eq(PARTNER_ID), eq(1L), any(Save.class))).thenThrow(new ConcurrentUpdateException());
        mvc.perform(put("/api/partner/restaurants/1/profile-update")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content(VALID_SAVE_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STALE_VERSION"));
    }

    @Test
    void mapsF01AndF02FieldValidationErrorsOnSave() throws Exception {
        when(service.save(eq(PARTNER_ID), eq(1L), any(Save.class)))
                .thenThrow(new FieldValidationException("Thứ 2: tối đa 3 khung giờ",
                        Map.of("openingHours", "Thứ 2: tối đa 3 khung giờ")));

        mvc.perform(put("/api/partner/restaurants/1/profile-update")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content(VALID_SAVE_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.openingHours").value("Thứ 2: tối đa 3 khung giờ"));
    }

    @Test
    void adminEndpointsEnforceAdminRoleAndValidateRejectReason() throws Exception {
        when(service.pending(ADMIN_ID)).thenReturn(List.of(sampleResponse(10L, "PENDING", 3L)));
        when(service.approve(ADMIN_ID, 10L)).thenReturn(sampleResponse(10L, "APPROVED", 4L));
        when(service.reject(ADMIN_ID, 10L, "Thông tin giấy phép mờ")).thenReturn(sampleResponse(10L, "REJECTED", 4L));

        // STAFF và PARTNER không có quyền truy cập queue duyệt cập nhật hồ sơ
        mvc.perform(get("/api/admin/restaurant-profile-updates").with(account(3L, "STAFF")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(get("/api/admin/restaurant-profile-updates").with(account(PARTNER_ID, "RESTAURANT_PARTNER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mvc.perform(get("/api/admin/restaurant-profile-updates").with(account(ADMIN_ID, "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].requestId").value(10));

        mvc.perform(post("/api/admin/restaurant-profile-updates/10/approve")
                        .with(account(ADMIN_ID, "ADMIN"))
                        .with(csrf().asHeader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        mvc.perform(post("/api/admin/restaurant-profile-updates/10/reject")
                        .with(account(ADMIN_ID, "ADMIN"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"reason":"Thông tin giấy phép mờ"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        // Lý do từ chối < 5 ký tự -> 400 VALIDATION_ERROR
        mvc.perform(post("/api/admin/restaurant-profile-updates/10/reject")
                        .with(account(ADMIN_ID, "ADMIN"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"reason":"ngắn"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.reason").exists());
    }
}
