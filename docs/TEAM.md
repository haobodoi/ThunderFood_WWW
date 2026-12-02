# Phân công và bản đồ mã nguồn

Phân công chức năng của Nhóm 12. Các đường dẫn bên dưới giúp tìm điểm bắt đầu khi phát triển, học mã và báo cáo.

| Thành viên | Phần đảm nhiệm |
| --- | --- |
| QAnh | Tài khoản, xác thực, CSDL và tích hợp chat AI |
| Minh | Giỏ hàng và đánh giá |
| Hoàng | Đặt hàng và thanh toán |
| Công | Nhà hàng và món ăn |
| Hảo | Quản trị và thống kê |

## QAnh - Tài khoản, xác thực, CSDL và chat AI

- API: [AuthController](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/controller/AuthController.java), [AccountController](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/controller/AccountController.java), [AssistantChatController](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/controller/AssistantChatController.java), [PolicyChatController](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/controller/PolicyChatController.java).
- Nghiệp vụ: [AuthService](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/service/AuthService.java), [AccountService](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/service/AccountService.java), [ShoppingAssistantService](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/service/ShoppingAssistantService.java), [PolicyAssistantService](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/service/PolicyAssistantService.java).
- Bảo mật: [SecurityConfig](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/config/SecurityConfig.java), [LiveAccountFilter](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/config/LiveAccountFilter.java).
- Dữ liệu và tài liệu chính sách: [database](../backend/database/), [documents](../backend/src/main/resources/documents/).
- Frontend: [AuthContext](../frontend/src/context/AuthContext.jsx), [AccountSettingsPage](../frontend/src/pages/AccountSettingsPage.jsx).

## Minh - Giỏ hàng và đánh giá

- API: [CartController](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/controller/CartController.java), [CustomerReviewController](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/controller/CustomerReviewController.java).
- Nghiệp vụ: [CartService](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/service/CartService.java), [CustomerReviewService](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/service/CustomerReviewService.java).
- Frontend: [CartContext](../frontend/src/context/CartContext.jsx), [CartPage](../frontend/src/pages/customer/CartPage.jsx), [OrderReviewPage](../frontend/src/pages/customer/OrderReviewPage.jsx).

## Hoàng - Đặt hàng và thanh toán

- API: [OrderController](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/controller/OrderController.java), [SepayWebhookController](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/controller/SepayWebhookController.java).
- Nghiệp vụ: [CheckoutService](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/service/CheckoutService.java), [OrderService](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/service/OrderService.java), [OrderPaymentService](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/service/OrderPaymentService.java).
- Frontend: [CheckoutPage](../frontend/src/pages/customer/CheckoutPage.jsx), [MultiCheckoutPage](../frontend/src/pages/customer/MultiCheckoutPage.jsx), [OrderDetailPage](../frontend/src/pages/customer/OrderDetailPage.jsx).

## Công - Nhà hàng và món ăn

- API: [PartnerRestaurantController](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/controller/PartnerRestaurantController.java), [PartnerMenuController](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/controller/PartnerMenuController.java), [PublicRestaurantController](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/controller/PublicRestaurantController.java).
- Nghiệp vụ: [RestaurantRegistrationService](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/service/RestaurantRegistrationService.java), [PartnerMenuService](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/service/PartnerMenuService.java), [PublicRestaurantService](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/service/PublicRestaurantService.java).
- Frontend: [MyRestaurantsPage](../frontend/src/pages/partner/MyRestaurantsPage.jsx), [RestaurantRegisterPage](../frontend/src/pages/partner/RestaurantRegisterPage.jsx), [RestaurantMenuPage](../frontend/src/pages/partner/RestaurantMenuPage.jsx).

## Hảo - Quản trị và thống kê

- API: [AdminController](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/controller/AdminController.java), [AdminRestaurantController](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/controller/AdminRestaurantController.java), [PartnerStatisticsController](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/controller/PartnerStatisticsController.java).
- Nghiệp vụ: [AdminManagementService](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/service/AdminManagementService.java), [AdminQueryService](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/service/AdminQueryService.java), [AdminAuditService](../backend/src/main/java/vn/edu/iuh/fit/thunderfood/service/AdminAuditService.java).
- Frontend: [pages/admin](../frontend/src/pages/admin/), [StatisticsCharts](../frontend/src/components/StatisticsCharts.jsx), [statisticsChart](../frontend/src/utils/statisticsChart.js).
- Quy tắc và kiểm thử: [ADMIN_HANDOVER](ADMIN_HANDOVER.md), [FINAL_SETUP](FINAL_SETUP.md).

## Cách lần một luồng xử lý

1. Bắt đầu ở route/màn hình React và adapter trong `frontend/src/api/`.
2. Tìm endpoint tương ứng trong `controller/`.
3. Đọc service để hiểu validation nghiệp vụ, quyền sở hữu và transaction.
4. Đối chiếu DTO, entity, repository và SQL khi dữ liệu được đọc/ghi.
5. Đọc test của chức năng để thấy ca hợp lệ, lỗi và giới hạn kiểm chứng.

DTO, entity, repository, các thành phần giao diện và nghiệp vụ có thể được nhiều phần dùng chung. Bảng trên phân công trách nhiệm chức năng, không xác nhận tác giả từng dòng hoặc từng commit.
