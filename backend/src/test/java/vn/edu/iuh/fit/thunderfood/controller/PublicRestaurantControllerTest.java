package vn.edu.iuh.fit.thunderfood.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import vn.edu.iuh.fit.thunderfood.dto.*;
import vn.edu.iuh.fit.thunderfood.dto.RestaurantMenuResponseDto.CategoryWithItemsDto;
import vn.edu.iuh.fit.thunderfood.enums.ApprovalStatusEnum;
import vn.edu.iuh.fit.thunderfood.exception.ResourceNotFoundException;
import vn.edu.iuh.fit.thunderfood.service.PublicRestaurantService;

@WebMvcTest(PublicRestaurantController.class)
class PublicRestaurantControllerTest extends ControllerWebMvcTestSupport {

    @MockitoBean
    PublicRestaurantService publicRestaurantService;

    private static RestaurantPublicDto sampleRestaurant(long id) {
        return new RestaurantPublicDto(
                id,
                "Bếp Nhà Bình - Cơm tấm",
                "Bếp Nhà Bình",
                "Cơm tấm",
                "Quận 1",
                "0901234567",
                "Thành phố Hồ Chí Minh",
                "Phường Bến Nghé",
                "12 Lê Lợi",
                "12 Lê Lợi, Phường Bến Nghé, Thành phố Hồ Chí Minh",
                "Quán cơm tấm truyền thống",
                "/uploads/public/avatar.jpg",
                "/uploads/public/cover.jpg",
                new BigDecimal("15000"),
                true,
                new BigDecimal("4.8"),
                12L,
                List.of(),
                List.of());
    }

    @Test
    void listsApprovedRestaurantsPubliclyWithKeywordAndProvince() throws Exception {
        when(publicRestaurantService.search("cơm", "Thành phố Hồ Chí Minh")).thenReturn(List.of(sampleRestaurant(1L)));

        mvc.perform(get("/api/restaurants").param("keyword", "cơm").param("province", "Thành phố Hồ Chí Minh"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].open").value(true))
                .andExpect(jsonPath("$[0].restaurantName").value("Bếp Nhà Bình - Cơm tấm"));

        verify(publicRestaurantService).search("cơm", "Thành phố Hồ Chí Minh");
    }

    @Test
    void returnsSearchSuggestionsPublicly() throws Exception {
        when(publicRestaurantService.suggestions("phở"))
                .thenReturn(List.of(
                        new RestaurantSuggestionDto("RESTAURANT", 2L, "Phở Thìn", null, null, true),
                        new RestaurantSuggestionDto("ITEM", 2L, "Phở Thìn", 10L, "Phở bò tái lăn", true)));

        mvc.perform(get("/api/restaurants/suggestions").param("keyword", "phở"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].type").value("RESTAURANT"))
                .andExpect(jsonPath("$[1].itemName").value("Phở bò tái lăn"));
    }

    @Test
    void returnsRestaurantDetailAndMapsMissingRestaurantToNotFound() throws Exception {
        when(publicRestaurantService.getDetail(1L)).thenReturn(sampleRestaurant(1L));
        when(publicRestaurantService.getDetail(999L))
                .thenThrow(new ResourceNotFoundException("Không tìm thấy nhà hàng hoặc nhà hàng chưa được kích hoạt"));

        mvc.perform(get("/api/restaurants/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.deliveryFee").value(15000));

        mvc.perform(get("/api/restaurants/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void returnsPublicMenuAndRejectsInvalidIdFormat() throws Exception {
        var item = new MenuItemResponseDto(
                10L,
                1L,
                3L,
                "Món chính",
                "Cơm sườn bì chả",
                "Sườn nướng than",
                new BigDecimal("55000"),
                "/uploads/public/item.jpg",
                true,
                ApprovalStatusEnum.APPROVED,
                null,
                null,
                null);
        when(publicRestaurantService.getMenu(1L))
                .thenReturn(new RestaurantMenuResponseDto(
                        sampleRestaurant(1L), List.of(new CategoryWithItemsDto(3L, "Món chính", 1, List.of(item)))));

        mvc.perform(get("/api/restaurants/1/menu"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.restaurant.id").value(1))
                .andExpect(jsonPath("$.menu[0].categoryName").value("Món chính"))
                .andExpect(jsonPath("$.menu[0].items[0].itemName").value("Cơm sườn bì chả"));

        mvc.perform(get("/api/restaurants/khong-hop-le"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }
}
