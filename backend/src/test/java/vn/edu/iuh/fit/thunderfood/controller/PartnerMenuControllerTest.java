package vn.edu.iuh.fit.thunderfood.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import vn.edu.iuh.fit.thunderfood.dto.*;
import vn.edu.iuh.fit.thunderfood.enums.ApprovalStatusEnum;
import vn.edu.iuh.fit.thunderfood.exception.BusinessException;
import vn.edu.iuh.fit.thunderfood.exception.ResourceNotFoundException;
import vn.edu.iuh.fit.thunderfood.service.PartnerMenuService;

@WebMvcTest(PartnerMenuController.class)
class PartnerMenuControllerTest extends ControllerWebMvcTestSupport {

    @MockitoBean
    PartnerMenuService partnerMenuService;

    private static final long PARTNER_ID = 2L;
    private static final String BASE = "/api/partner/restaurants/1";

    private static MenuItemResponseDto sampleItem(long id, boolean available) {
        return new MenuItemResponseDto(
                id,
                1L,
                5L,
                "Món chính",
                "Cơm sườn nướng",
                "Sườn cốt lết",
                new BigDecimal("45000"),
                "/uploads/public/suon.jpg",
                available,
                ApprovalStatusEnum.APPROVED,
                null,
                null,
                null);
    }

    @Test
    void updatesOpenStatusAndRejectsCustomerRole() throws Exception {
        when(partnerMenuService.updateOpenStatus(PARTNER_ID, 1L, false)).thenReturn(new RestaurantOpenStatusDto(false));

        mvc.perform(put(BASE + "/status")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"open":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.open").value(false));

        mvc.perform(put(BASE + "/status")
                        .with(account(7L, "CUSTOMER"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"open":true}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void managesCategoriesAndBlocksDeletingNonEmptyCategory() throws Exception {
        when(partnerMenuService.listCategories(PARTNER_ID, 1L))
                .thenReturn(List.of(
                        new MenuCategoryResponseDto(5L, 1L, "Món chính", 1, 3L, true),
                        new MenuCategoryResponseDto(6L, 1L, "Đồ uống ẩn", 2, 1L, false)));
        when(partnerMenuService.createCategory(eq(PARTNER_ID), eq(1L), any(MenuCategoryRequestDto.class)))
                .thenReturn(new MenuCategoryResponseDto(7L, 1L, "Tráng miệng", 3, 0L, true));
        doThrow(new BusinessException("Không thể xóa nhóm đang chứa 3 món ăn. Vui lòng chuyển hoặc xóa các món trước."))
                .when(partnerMenuService)
                .deleteCategory(PARTNER_ID, 1L, 5L);

        mvc.perform(get(BASE + "/categories").with(account(PARTNER_ID, "RESTAURANT_PARTNER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].visible").value(true))
                .andExpect(jsonPath("$[1].visible").value(false));

        mvc.perform(post(BASE + "/categories")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"categoryName":"Tráng miệng","displayOrder":3}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7));

        mvc.perform(post(BASE + "/categories")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"categoryName":"   ","displayOrder":1}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.categoryName").exists());

        mvc.perform(delete(BASE + "/categories/5")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE"));

        mvc.perform(delete(BASE + "/categories/7")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader()))
                .andExpect(status().isNoContent());
    }

    @Test
    void createsUpdatesTogglesAndDeletesMenuItemsWithValidation() throws Exception {
        when(partnerMenuService.createItem(eq(PARTNER_ID), eq(1L), any(MenuItemRequestDto.class)))
                .thenReturn(sampleItem(10L, true));
        when(partnerMenuService.toggleAvailability(PARTNER_ID, 1L, 10L, false)).thenReturn(sampleItem(10L, false));
        doThrow(new ResourceNotFoundException("Không tìm thấy món ăn"))
                .when(partnerMenuService)
                .deleteItem(PARTNER_ID, 1L, 999L);

        mvc.perform(post(BASE + "/items")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"categoryId":5,"itemName":"Cơm sườn nướng","price":45000,"available":true}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10));

        mvc.perform(post(BASE + "/items")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"itemName":"","price":-1000}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.itemName").exists())
                .andExpect(jsonPath("$.errors.price").exists());

        mvc.perform(patch(BASE + "/items/10/availability")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader())
                        .param("available", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false));

        mvc.perform(delete(BASE + "/items/10")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader()))
                .andExpect(status().isNoContent());

        mvc.perform(delete(BASE + "/items/999")
                        .with(account(PARTNER_ID, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}
