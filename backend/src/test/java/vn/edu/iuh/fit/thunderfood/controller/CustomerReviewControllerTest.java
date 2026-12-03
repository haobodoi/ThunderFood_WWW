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
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import vn.edu.iuh.fit.thunderfood.dto.CustomerRequests.EditReview;
import vn.edu.iuh.fit.thunderfood.dto.CustomerRequests.Reply;
import vn.edu.iuh.fit.thunderfood.dto.CustomerRequests.Review;
import vn.edu.iuh.fit.thunderfood.dto.ReviewResponses.*;
import vn.edu.iuh.fit.thunderfood.exception.ConcurrentUpdateException;
import vn.edu.iuh.fit.thunderfood.exception.ResourceNotFoundException;
import vn.edu.iuh.fit.thunderfood.service.CustomerReviewService;
import vn.edu.iuh.fit.thunderfood.service.ReviewImageService;

@WebMvcTest(CustomerReviewController.class)
class CustomerReviewControllerTest extends ControllerWebMvcTestSupport {
    private static final long CUSTOMER = 4;
    private static final String REVIEWS = "/api/customer/reviews";
    private static final String ORDER = "/api/customer/orders/12";
    private static final String PUBLIC = "/api/restaurants/3/reviews";
    private static final String CONTENT = "Món ngon, đóng gói cẩn thận.";

    @MockitoBean
    CustomerReviewService reviews;

    @MockitoBean
    ReviewImageService images;

    @Test
    void guestSeesPublicReviewWithoutCustomerOrOrderIds() throws Exception {
        var row = new PublicReview(9, 5, CONTENT, null, null, "An", null, false, List.of(), 0, List.of());
        when(reviews.list(3, 0, null, false, "newest", null, null))
                .thenReturn(new PublicReviewPage(
                        List.of(row), 1, 0, new RatingSummary(1, BigDecimal.valueOf(5), 0, 0, 0, 0, 1)));
        mvc.perform(get(PUBLIC))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.stars5").value(1))
                .andExpect(jsonPath("$.items[0].authorName").value("An"))
                .andExpect(jsonPath("$.items[0].own").value(false))
                .andExpect(jsonPath("$.items[0].customerId").doesNotExist())
                .andExpect(jsonPath("$.items[0].orderId").doesNotExist());
    }

    @Test
    void publicFiltersAndViewerArePassedToService() throws Exception {
        when(reviews.list(3, 1, 4, true, "oldest", 8L, CUSTOMER))
                .thenReturn(new PublicReviewPage(List.of(), 0, 1, RatingSummary.empty()));
        mvc.perform(get(PUBLIC)
                        .param("page", "1")
                        .param("stars", "4")
                        .param("photos", "true")
                        .param("sort", "oldest")
                        .param("itemId", "8")
                        .with(account(CUSTOMER, "CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1));
    }

    @Test
    void eligibilityListsOrdersAndOrderStateDistinguishesAnUnwrittenReview() throws Exception {
        when(reviews.eligibility(CUSTOMER, 3))
                .thenReturn(new Eligibility(List.of(new EligibleOrder(12, "TF-12", null)), ""));
        when(reviews.orderReviewState(CUSTOMER, 12)).thenReturn(new OrderReviewState(null, true, ""));
        mvc.perform(get(REVIEWS + "/eligibility").param("restaurantId", "3").with(account(CUSTOMER, "CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orders[0].orderId").value(12));
        mvc.perform(get(ORDER + "/review-state").with(account(CUSTOMER, "CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canCreate").value(true));
        mvc.perform(get(ORDER + "/review").with(account(CUSTOMER, "CUSTOMER")))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        verify(reviews).ownForOrder(CUSTOMER, 12);
    }

    @Test
    void anotherCustomersOrderReturnsNotFound() throws Exception {
        when(reviews.orderReviewState(CUSTOMER, 12)).thenThrow(new ResourceNotFoundException("Không tìm thấy đơn"));
        mvc.perform(get(ORDER + "/review-state").with(account(CUSTOMER, "CUSTOMER")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void createReturnsIdOfReviewForSubmittedOrder() throws Exception {
        when(reviews.create(CUSTOMER, new Review(12L, 5, CONTENT))).thenReturn(new CreatedReview(9));
        mvc.perform(post(REVIEWS)
                        .with(account(CUSTOMER, "CUSTOMER"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"orderId":12,"rating":5,"content":"Món ngon, đóng gói cẩn thận."}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewId").value(9));
    }

    @Test
    void validationRejectsInvalidOrderRatingAndBlankContent() throws Exception {
        mvc.perform(post(REVIEWS)
                        .with(account(CUSTOMER, "CUSTOMER"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"orderId":0,"rating":6,"content":" "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.orderId").isString())
                .andExpect(jsonPath("$.errors.rating").isString())
                .andExpect(jsonPath("$.errors.content").isString());
        verifyNoInteractions(reviews);
    }

    @Test
    void editAndDeleteForwardReviewIdAndVersion() throws Exception {
        mvc.perform(put(REVIEWS + "/9")
                        .with(account(CUSTOMER, "CUSTOMER"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"rating":4,"content":"Món ngon, đóng gói cẩn thận.","version":2}
                                """))
                .andExpect(status().isOk());
        verify(reviews).edit(CUSTOMER, 9, new EditReview(4, CONTENT, 2L));
        mvc.perform(delete(REVIEWS + "/9")
                        .param("version", "3")
                        .with(account(CUSTOMER, "CUSTOMER"))
                        .with(csrf().asHeader()))
                .andExpect(status().isOk());
        verify(reviews).delete(CUSTOMER, 9, 3);
    }

    @Test
    void staleDeletionReturnsConflict() throws Exception {
        doThrow(new ConcurrentUpdateException()).when(reviews).delete(CUSTOMER, 9, 1);
        mvc.perform(delete(REVIEWS + "/9")
                        .param("version", "1")
                        .with(account(CUSTOMER, "CUSTOMER"))
                        .with(csrf().asHeader()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STALE_VERSION"));
    }

    @Test
    void uploadBindsFileAndVersionAndGuestImageResponseDisablesCaching() throws Exception {
        byte[] bytes = {1, 2, 3};
        var file = new MockMultipartFile("file", "mon.png", "image/png", bytes);
        mvc.perform(multipart(REVIEWS + "/9/images")
                        .file(file)
                        .param("version", "2")
                        .with(account(CUSTOMER, "CUSTOMER"))
                        .with(csrf().asHeader()))
                .andExpect(status().isOk());
        verify(images).upload(CUSTOMER, 9, 2, file);
        when(images.load(15, null)).thenReturn(new ByteArrayResource(bytes));
        mvc.perform(get("/api/restaurants/review-images/15"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().bytes(bytes));
    }

    @Test
    void onlyPartnersCanReplyAndMustSendCsrfToken() throws Exception {
        String path = "/api/partner/reviews/9/reply";
        mvc.perform(get(REVIEWS)).andExpect(status().isUnauthorized());
        mvc.perform(put(path).with(account(CUSTOMER, "CUSTOMER")).with(csrf().asHeader()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(put(path).with(account(2, "RESTAURANT_PARTNER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALID"));
        verifyNoInteractions(reviews);
        mvc.perform(put(path)
                        .with(account(2, "RESTAURANT_PARTNER"))
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"content":"Cảm ơn bạn!","version":0}
                                """))
                .andExpect(status().isOk());
        verify(reviews).reply(2, 9, new Reply("Cảm ơn bạn!", 0L), false);
    }
}
