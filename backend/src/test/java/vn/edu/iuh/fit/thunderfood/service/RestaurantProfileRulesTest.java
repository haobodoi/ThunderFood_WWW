package vn.edu.iuh.fit.thunderfood.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Query;
import org.springframework.test.util.ReflectionTestUtils;
import vn.edu.iuh.fit.thunderfood.dto.*;
import vn.edu.iuh.fit.thunderfood.dto.RestaurantProfileUpdateDtos.Payload;
import vn.edu.iuh.fit.thunderfood.dto.RestaurantProfileUpdateDtos.Save;
import vn.edu.iuh.fit.thunderfood.entity.*;
import vn.edu.iuh.fit.thunderfood.enums.BusinessTypeEnum;
import vn.edu.iuh.fit.thunderfood.enums.RestaurantStatusEnum;
import vn.edu.iuh.fit.thunderfood.enums.TagTypeEnum;
import vn.edu.iuh.fit.thunderfood.exception.BusinessException;
import vn.edu.iuh.fit.thunderfood.exception.FieldValidationException;
import vn.edu.iuh.fit.thunderfood.repository.*;

class RestaurantProfileRulesTest {

    private RestaurantRepository restaurantRepository;
    private RestaurantProfileUpdateRepository updateRepository;
    private RestaurantProfileUpdateReviewLogRepository logRepository;
    private TagRepository tagRepository;
    private FileStorageService fileStorageService;
    private CustomerRules customerRules;
    private AdminAuditService adminAuditService;
    private ObjectMapper objectMapper;
    private RestaurantProfileUpdateService updateService;

    @BeforeEach
    void setup() {
        restaurantRepository = mock(RestaurantRepository.class);
        updateRepository = mock(RestaurantProfileUpdateRepository.class);
        logRepository = mock(RestaurantProfileUpdateReviewLogRepository.class);
        tagRepository = mock(TagRepository.class);
        fileStorageService = mock(FileStorageService.class);
        customerRules = mock(CustomerRules.class);
        adminAuditService = mock(AdminAuditService.class);
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

        when(fileStorageService.isStoredFile(anyString(), eq(2L), anyBoolean())).thenReturn(true);
        when(customerRules.now()).thenReturn(LocalDateTime.of(2026, 11, 30, 9, 0));

        TagEntity serviceTag = new TagEntity();
        ReflectionTestUtils.setField(serviceTag, "id", 1);
        ReflectionTestUtils.setField(serviceTag, "tagType", TagTypeEnum.SERVICE_TYPE);
        ReflectionTestUtils.setField(serviceTag, "tagName", "Nhà hàng");

        TagEntity cuisineTag = new TagEntity();
        ReflectionTestUtils.setField(cuisineTag, "id", 2);
        ReflectionTestUtils.setField(cuisineTag, "tagType", TagTypeEnum.CUISINE);
        ReflectionTestUtils.setField(cuisineTag, "tagName", "Món Việt");

        when(tagRepository.findAllById(any())).thenReturn(List.of(serviceTag, cuisineTag));

        updateService = new RestaurantProfileUpdateService(
                restaurantRepository,
                updateRepository,
                logRepository,
                tagRepository,
                fileStorageService,
                objectMapper,
                customerRules,
                adminAuditService);
    }

    private Payload payload(
            BusinessTypeEnum type, String repName, String bizName, String bankHolder, List<OpeningHourDto> hours) {
        return new Payload(
                new RestaurantBasicDto(
                        "Quán Bình",
                        "Cơm tấm",
                        "Quận 1",
                        "0901234567",
                        "Thành phố Hồ Chí Minh",
                        "Phường Bến Nghé",
                        "12 Lê Lợi"),
                new RestaurantRepresentativeDto(
                        type,
                        bizName,
                        type == BusinessTypeEnum.INDIVIDUAL ? null : "0312345678",
                        type == BusinessTypeEnum.INDIVIDUAL ? null : "/uploads/private/license.jpg",
                        repName,
                        "binh@example.com",
                        "0901234567",
                        null,
                        "079099001234",
                        LocalDate.of(2020, 5, 1),
                        "Cục CS QLHC",
                        "/uploads/private/front.jpg",
                        "/uploads/private/back.jpg"),
                new RestaurantBankDto("Vietcombank", "TP.HCM", "0123456789", bankHolder),
                new RestaurantDetailsDto(
                        hours,
                        List.of(1),
                        List.of(2),
                        "/uploads/public/avatar.jpg",
                        "/uploads/public/cover.jpg",
                        "Mô tả quán"));
    }

    private RestaurantEntity approvedRestaurant(long id, long ownerId) {
        RestaurantEntity r = new RestaurantEntity();
        ReflectionTestUtils.setField(r, "id", id);
        r.setOwnerUserId(ownerId);
        r.setStatus(RestaurantStatusEnum.APPROVED);
        r.setBrandName("Quán Bình");
        r.setRestaurantName("Quán Bình");
        r.setAddress("12 Lê Lợi, Phường Bến Nghé, Thành phố Hồ Chí Minh");
        r.setOpen(true);
        return r;
    }

    private List<OpeningHourDto> validHours() {
        return List.of(
                new OpeningHourDto(1, LocalTime.of(7, 0), LocalTime.of(10, 0)),
                new OpeningHourDto(1, LocalTime.of(10, 0), LocalTime.of(14, 0)),
                new OpeningHourDto(1, LocalTime.of(17, 0), LocalTime.of(22, 0)));
    }

    // ---------- F01: Chủ tài khoản ngân hàng ----------

    @Test
    void f01_bankHolderRulesMatchRegistrationLogic() {
        assertNull(RestaurantProfileRules.validateBankAccountHolder(
                BusinessTypeEnum.INDIVIDUAL, "Nguyễn Văn Bình", null, "NGUYEN VAN BINH"));
        assertNotNull(RestaurantProfileRules.validateBankAccountHolder(
                BusinessTypeEnum.INDIVIDUAL, "Nguyễn Văn Bình", null, "TRAN VAN KHAC"));
        assertNull(RestaurantProfileRules.validateBankAccountHolder(
                BusinessTypeEnum.COMPANY, "Nguyễn Văn Bình", "Công ty TNHH Bếp Bình", "CONG TY TNHH BEP BINH"));
        assertNull(RestaurantProfileRules.validateBankAccountHolder(
                BusinessTypeEnum.HOUSEHOLD, "Nguyễn Văn Bình", "HKD Bếp Bình", "NGUYEN VAN BINH"));
        assertNotNull(RestaurantProfileRules.validateBankAccountHolder(
                BusinessTypeEnum.COMPANY, "Nguyễn Văn Bình", "Công ty TNHH Bếp Bình", "NGUOI LA"));
    }

    @Test
    void f01_profileUpdateRejectsMismatchedBankHolderAtSaveSubmitAndApprove() throws Exception {
        RestaurantEntity restaurant = approvedRestaurant(1L, 2L);
        when(restaurantRepository.findWithLockById(1L)).thenReturn(Optional.of(restaurant));

        Payload invalidPayload =
                payload(BusinessTypeEnum.INDIVIDUAL, "Nguyễn Văn Bình", null, "NGUOI KHAC", validHours());
        RestaurantProfileUpdateEntity draft =
                new RestaurantProfileUpdateEntity(1L, 2L, objectMapper.writeValueAsString(invalidPayload));
        ReflectionTestUtils.setField(draft, "id", 10L);
        when(updateRepository.findOpenWithLock(eq(1L), anyList())).thenReturn(List.of(draft));

        // 1. Chặn ở bước lưu (save)
        FieldValidationException saveEx = assertThrows(
                FieldValidationException.class, () -> updateService.save(2L, 1L, new Save(invalidPayload, 0L)));
        assertTrue(saveEx.getErrors().containsKey("bankAccountHolder"));

        // 2. Chặn ở bước gửi (submit) kể cả bản ghi đã lưu sẵn sai trong DB
        FieldValidationException submitEx =
                assertThrows(FieldValidationException.class, () -> updateService.submit(2L, 1L, 0L));
        assertTrue(submitEx.getErrors().containsKey("bankAccountHolder"));

        // 3. Chặn ở bước duyệt (approve) trước khi ghi đè vào quán đang hoạt động
        draft.setStatus("PENDING");
        when(updateRepository.findWithLockById(10L)).thenReturn(Optional.of(draft));
        FieldValidationException approveEx =
                assertThrows(FieldValidationException.class, () -> updateService.approve(99L, 10L));
        assertTrue(approveEx.getErrors().containsKey("bankAccountHolder"));
        assertNotEquals("NGUOI KHAC", restaurant.getBankAccountHolder());
    }

    @Test
    void f01_profileUpdateAllowsValidPayloadAndUpdatesRestaurantOnApprove() throws Exception {
        RestaurantEntity restaurant = approvedRestaurant(1L, 2L);
        when(restaurantRepository.findWithLockById(1L)).thenReturn(Optional.of(restaurant));

        Payload validPayload =
                payload(BusinessTypeEnum.HOUSEHOLD, "Nguyễn Văn Bình", "HKD Bếp Bình", "HKD BEP BINH", validHours());
        RestaurantProfileUpdateEntity draft =
                new RestaurantProfileUpdateEntity(1L, 2L, objectMapper.writeValueAsString(validPayload));
        ReflectionTestUtils.setField(draft, "id", 11L);
        when(updateRepository.findOpenWithLock(eq(1L), anyList())).thenReturn(List.of(draft));
        when(updateRepository.findWithLockById(11L)).thenReturn(Optional.of(draft));

        var saved = updateService.save(2L, 1L, new Save(validPayload, 0L));
        assertEquals("DRAFT", saved.status());

        var submitted = updateService.submit(2L, 1L, saved.version());
        assertEquals("PENDING", submitted.status());

        var approved = updateService.approve(99L, 11L);
        assertEquals("APPROVED", approved.status());
        assertEquals("HKD BEP BINH", restaurant.getBankAccountHolder());
        assertEquals(3, restaurant.getOpeningHours().size());
    }

    @Test
    void f01_registrationSubmitAlsoBlocksMismatchedBankHolderAfterStep2Edit() {
        RestaurantRegistrationService regService =
                new RestaurantRegistrationService(restaurantRepository, tagRepository, fileStorageService);

        RestaurantEntity r = new RestaurantEntity();
        ReflectionTestUtils.setField(r, "id", 5L);
        r.setOwnerUserId(2L);
        r.setStatus(RestaurantStatusEnum.DRAFT);
        r.setRegistrationStep(4);
        r.setBrandName("Quán Test");
        r.setPhone("0901234567");
        r.setProvince("Thành phố Hồ Chí Minh");
        r.setWard("Phường 1");
        r.setStreetAddress("123 Lê Lợi");
        r.setBusinessType(BusinessTypeEnum.INDIVIDUAL);
        r.setRepFullName("Trần Văn Mới"); // Đã sửa ở bước 2 sau khi điền bước 3
        r.setRepEmail("test@example.com");
        r.setRepPhone("0901234567");
        r.setIdNumber("079099001234");
        r.setIdIssuedDate(LocalDate.of(2020, 1, 1));
        r.setIdIssuedPlace("CA TP.HCM");
        r.setIdFrontImage("/uploads/private/f.jpg");
        r.setIdBackImage("/uploads/private/b.jpg");
        r.setBankName("Vietcombank");
        r.setBankAccountNumber("0123456789");
        r.setBankAccountHolder("NGUYEN VAN CU"); // Không còn khớp repFullName
        r.setAvatarImage("/uploads/public/a.jpg");
        r.setCoverImage("/uploads/public/c.jpg");
        r.getOpeningHours().add(new OpeningHourEntity(r, 1, LocalTime.of(8, 0), LocalTime.of(22, 0)));

        TagEntity sTag = new TagEntity();
        ReflectionTestUtils.setField(sTag, "id", 1);
        ReflectionTestUtils.setField(sTag, "tagType", TagTypeEnum.SERVICE_TYPE);
        TagEntity cTag = new TagEntity();
        ReflectionTestUtils.setField(cTag, "id", 2);
        ReflectionTestUtils.setField(cTag, "tagType", TagTypeEnum.CUISINE);
        r.getTags().add(sTag);
        r.getTags().add(cTag);

        when(restaurantRepository.findByIdAndOwnerUserId(5L, 2L)).thenReturn(Optional.of(r));

        BusinessException ex = assertThrows(BusinessException.class, () -> regService.submit(2L, 5L));
        assertTrue(ex.getMessage().contains("Tên chủ tài khoản"));
        assertEquals(RestaurantStatusEnum.DRAFT, r.getStatus());
    }

    // ---------- F02: Lịch mở cửa quá 3 khung / chồng lấn ----------

    @Test
    void f02_openingHoursRejectsMoreThan3SlotsAndOverlappingSlots() {
        List<OpeningHourDto> fourSlots = List.of(
                new OpeningHourDto(1, LocalTime.of(8, 0), LocalTime.of(12, 0)),
                new OpeningHourDto(1, LocalTime.of(9, 0), LocalTime.of(13, 0)),
                new OpeningHourDto(1, LocalTime.of(10, 0), LocalTime.of(14, 0)),
                new OpeningHourDto(1, LocalTime.of(11, 0), LocalTime.of(15, 0)));
        String fourSlotsError = RestaurantProfileRules.validateOpeningHours(fourSlots);
        assertNotNull(fourSlotsError);
        assertTrue(fourSlotsError.contains("Thứ 2") && fourSlotsError.contains("3 khung giờ"));

        List<OpeningHourDto> overlapping = List.of(
                new OpeningHourDto(3, LocalTime.of(8, 0), LocalTime.of(12, 0)),
                new OpeningHourDto(3, LocalTime.of(11, 30), LocalTime.of(15, 0)));
        String overlapError = RestaurantProfileRules.validateOpeningHours(overlapping);
        assertNotNull(overlapError);
        assertTrue(overlapError.contains("Thứ 4") && overlapError.contains("chồng lên nhau"));

        assertNull(RestaurantProfileRules.validateOpeningHours(validHours()));
    }

    @Test
    void f02_profileUpdateBlocksInvalidOpeningHoursAtSaveAndApprove() throws Exception {
        RestaurantEntity restaurant = approvedRestaurant(1L, 2L);
        when(restaurantRepository.findWithLockById(1L)).thenReturn(Optional.of(restaurant));

        List<OpeningHourDto> badHours = List.of(
                new OpeningHourDto(1, LocalTime.of(8, 0), LocalTime.of(12, 0)),
                new OpeningHourDto(1, LocalTime.of(9, 0), LocalTime.of(13, 0)),
                new OpeningHourDto(1, LocalTime.of(10, 0), LocalTime.of(14, 0)),
                new OpeningHourDto(1, LocalTime.of(11, 0), LocalTime.of(15, 0)));
        Payload invalidPayload =
                payload(BusinessTypeEnum.INDIVIDUAL, "Nguyễn Văn Bình", null, "NGUYEN VAN BINH", badHours);
        RestaurantProfileUpdateEntity draft =
                new RestaurantProfileUpdateEntity(1L, 2L, objectMapper.writeValueAsString(invalidPayload));
        ReflectionTestUtils.setField(draft, "id", 12L);
        when(updateRepository.findOpenWithLock(eq(1L), anyList())).thenReturn(List.of(draft));

        FieldValidationException saveEx = assertThrows(
                FieldValidationException.class, () -> updateService.save(2L, 1L, new Save(invalidPayload, 0L)));
        assertTrue(saveEx.getErrors().containsKey("openingHours"));

        draft.setStatus("PENDING");
        when(updateRepository.findWithLockById(12L)).thenReturn(Optional.of(draft));
        assertThrows(FieldValidationException.class, () -> updateService.approve(99L, 12L));
    }

    // ---------- F06: Tìm kiếm & gợi ý bỏ qua món thuộc danh mục ẩn ----------

    @Test
    void f06_publicSearchAndSuggestionsFilterOutHiddenCategoriesWhileKeepingUncategorized() throws Exception {
        Query searchQuery = RestaurantRepository.class
                .getMethod("searchApprovedRestaurants", RestaurantStatusEnum.class, String.class, String.class)
                .getAnnotation(Query.class);
        assertNotNull(searchQuery);
        assertTrue(searchQuery.value().contains("LEFT JOIN m.category c"));
        assertTrue(searchQuery.value().contains("(m.categoryId IS NULL OR c.visible = true)"));

        Query suggestQuery = MenuItemRepository.class
                .getMethod("findPublicSuggestions", String.class, org.springframework.data.domain.Pageable.class)
                .getAnnotation(Query.class);
        assertNotNull(suggestQuery);
        assertTrue(suggestQuery.value().contains("LEFT JOIN m.category c"));
        assertTrue(suggestQuery.value().contains("(m.categoryId IS NULL OR c.visible = true)"));
    }

    // ---------- PartnerMenuService: đồng bộ danh mục và chuẩn hóa ảnh ----------

    @Test
    void partnerMenuUpdateSyncsCategoryNameAndClearsBlankImage() {
        MenuCategoryRepository catRepo = mock(MenuCategoryRepository.class);
        MenuItemRepository itemRepo = mock(MenuItemRepository.class);
        PartnerMenuService menuService = new PartnerMenuService(restaurantRepository, catRepo, itemRepo);

        RestaurantEntity r = approvedRestaurant(1L, 2L);
        when(restaurantRepository.findByIdAndOwnerUserId(1L, 2L)).thenReturn(Optional.of(r));

        MenuCategoryEntity oldCat = new MenuCategoryEntity(1L, "Nhóm cũ", 0);
        ReflectionTestUtils.setField(oldCat, "id", 10L);
        MenuItemEntity existing = new MenuItemEntity();
        ReflectionTestUtils.setField(existing, "id", 100L);
        existing.setRestaurantId(1L);
        existing.setCategoryId(10L);
        existing.setCategory(oldCat);
        existing.setItemName("Cơm tấm");
        existing.setPrice(new BigDecimal("45000"));
        existing.setImageUrl("/uploads/public/old.jpg");
        when(itemRepo.findByIdAndRestaurantIdAndDeletedFalse(100L, 1L)).thenReturn(Optional.of(existing));
        when(itemRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Chuyển về chưa phân nhóm + xóa ảnh bằng chuỗi rỗng
        MenuItemResponseDto updated = menuService.updateItem(
                2L,
                1L,
                100L,
                new MenuItemRequestDto(null, "Cơm tấm đặc biệt", "  ", new BigDecimal("50000"), "   ", true));
        assertNull(updated.categoryId());
        assertNull(updated.categoryName());
        assertNull(updated.imageUrl());
        assertNull(updated.description());
    }
}
