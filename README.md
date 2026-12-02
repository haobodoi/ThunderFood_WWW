# ThunderFood – Website đặt đồ ăn trực tuyến (Nhóm 12)

Backend dùng **Spring Boot 3.5.6 (Java 21) + Spring Security + Spring Data JPA + MariaDB**, frontend dùng **React 18 + Vite**.

**Bản cài mới đầy đủ** gộp schema v4, migration V5–V8 và dữ liệu mẫu lớn (20.001 đơn / 60.002 dòng món). Chỉ cần import [thunderfood_final.sql](backend/database/thunderfood_final.sql) trên database mới. Database hiện có chỉ áp dụng các migration còn thiếu theo thứ tự, không import lại FINAL. Xem hướng dẫn và tài khoản trong [FINAL_SETUP.md](FINAL_SETUP.md). Thống kê đối tác ở `/partner/statistics` hỗ trợ lọc quán, khoảng ngày và CSV.

Đã có:
- **Tài khoản:** đăng ký, đăng nhập (email hoặc số điện thoại), đăng xuất; bốn vai trò CUSTOMER, RESTAURANT_PARTNER, ADMIN và STAFF. Đăng ký công khai chỉ tạo khách hàng hoặc đối tác; ADMIN tạo tài khoản nội bộ ADMIN/STAFF.
- **Đăng ký quán cho đối tác:** quy trình 5 bước giống ShopeeFood, lưu nháp theo từng bước.
- **Duyệt quán cho Admin:** duyệt hoặc từ chối hồ sơ kèm lý do.

```
ThunderFood/
├── backend/                               # Spring Boot REST API – cổng 8080
│   ├── database/thunderfood_final.sql     # Cài mới: schema v4 + V5–V8 + dữ liệu demo
│   └── src/main/java/vn/edu/iuh/fit/thunderfood/
│       ├── config/       SecurityConfig, WebConfig (phục vụ ảnh công khai /uploads/public/**)
│       ├── controller/   AuthController, PartnerRestaurantController, AdminRestaurantController,
│       │                 FileController, MetaController
│       ├── dto/          RegisterRequestDto, UserResponseDto, AuthStatusDto, UserDetailsDto, ApiErrorDto,
│       │                 RestaurantBasicDto, RestaurantRepresentativeDto, RestaurantBankDto, RestaurantDetailsDto,
│       │                 OpeningHourDto, RestaurantRegistrationDto, RestaurantSummaryDto, TagDto, ...
│       ├── entity/       UserEntity, RoleEntity, RestaurantEntity, OpeningHourEntity, TagEntity
│       ├── enums/        AccountStatusEnum, RoleCodeEnum, AccountTypeEnum, RestaurantStatusEnum,
│       │                 BusinessTypeEnum, TagTypeEnum, UploadKindEnum
│       ├── exception/    FieldValidationException, BusinessException, ResourceNotFoundException
│       ├── handler/      GlobalExceptionHandler, SecurityHandler (trả JSON thay vì redirect)
│       ├── repository/   UserRepository, RoleRepository, RestaurantRepository, TagRepository
│       ├── service/      MyUserDetailsService, AuthService, RestaurantRegistrationService,
│       │                 RestaurantReviewService, FileStorageService, MetaService
│       └── util/         InputNormalizerUtil, ProvinceUtil (34 tỉnh/thành sau 01/07/2025)
└── frontend/                              # React + Vite – cổng 5173
    └── src/
        ├── api/          baseApi (axios + cookie + CSRF), authApi, partnerRestaurantApi,
        │                 adminRestaurantApi, fileApi, metaApi
        ├── components/   Navbar, Stepper, FormRow, ImageUpload, ChipSelect, OpeningHoursEditor,
        │                 RestaurantSummary, StatusBadge, Modal, ...
        ├── context/      AuthContext
        ├── hooks/        useRegistrationOptions
        ├── layouts/      PublicLayout, DashboardLayout
        ├── routes/       ProtectedRoute, GuestRoute
        ├── utils/        roleUtils, restaurantUtils, bankUtils
        └── pages/        HomePage, LoginPage, RegisterPage, customer/CustomerHomePage,
                          partner/MyRestaurantsPage, partner/RestaurantRegisterPage, partner/steps/*Step,
                          admin/AdminHomePage, admin/RestaurantReviewListPage, admin/RestaurantReviewDetailPage
```

## Chạy project

### Bằng Docker (nhanh nhất)

Chỉ cần Docker, không cần cài JDK, Node hay MariaDB:

Trên bản clone mới, sao chép `.env.example` thành `.env` rồi chỉnh cấu hình. PowerShell: `Copy-Item .env.example .env` (chỉ chạy khi chưa có `.env`). Mật khẩu `123456` trong file mẫu chỉ dành cho dữ liệu demo. Backend và Compose cùng đọc `.env`; không bọc giá trị trong dấu nháy và không commit file này.

```bash
docker compose up -d --build     # mở http://localhost:5173
docker compose logs -f backend   # xem log
docker compose down              # dừng, giữ dữ liệu
```

MariaDB mở ở `127.0.0.1:3307` (`root` / `123456`) để xem bằng HeidiSQL/DBeaver. Đổi cổng hoặc mật khẩu bằng biến `WEB_PORT`, `DB_PORT`, `DB_PASSWORD`. Sau khi sửa code, chạy lại lệnh `up -d --build`.

Volume DB mới tự nạp **một file FINAL**; volume đã có dữ liệu không tự chạy migration. Xem [hướng dẫn nâng cấp](ADMIN_HANDOVER.md#migration-trên-database-hiện-có). Đổi `DB_PASSWORD` trong `.env` không tự đổi mật khẩu tài khoản MariaDB trong volume đã tồn tại; cần dùng mật khẩu hiện có hoặc đổi bằng MariaDB trước. `docker compose down` giữ dữ liệu; không dùng `down -v` để nâng cấp.

Giỏ hàng và đặt hàng tuân theo giờ mở cửa thật của quán (giờ Việt Nam). Bản FINAL đã đặt lịch demo mở cả ngày. Chỉ trên DB demo riêng, nếu cần mở cửa cả ngày cho mọi quán:

```bash
docker compose exec db mariadb -uroot -p123456 thunderfood -e "UPDATE restaurant_opening_hours SET open_time='00:00:00', close_time='23:59:59'"
```

### Tra cứu chính sách bằng vector (RAG)

Với cấu hình mặc định `AI_RAG_ENABLED=false`, trợ lý tra cứu các tài liệu chính sách cục bộ. Để bật RAG, backend dùng Ollama để tạo vector cho các đoạn tài liệu rồi lưu vào Qdrant.

**Chạy Ollama trong Docker.** Từ thư mục gốc, chạy các lệnh sau.

```bash
docker compose -f docker-compose.yml -f docker-compose.ollama.yml up -d --build
docker compose -f docker-compose.yml -f docker-compose.ollama.yml exec ollama ollama list
```

Cấu hình này bật `AI_RAG_ENABLED=true`. Lần đầu, container `ollama-pull` tải model `nomic-embed-text` (khoảng 274 MB) vào volume `ollama-models`. Khi model sẵn sàng, backend gọi `http://ollama:11434` qua mạng nội bộ Docker để tạo vector và nạp tài liệu vào Qdrant. Phần sinh câu trả lời vẫn dùng Anthropic khi có API key. [Thông tin model](https://ollama.com/library/nomic-embed-text)

Để dừng stack và giữ model cho lần sau, chạy `docker compose -f docker-compose.yml -f docker-compose.ollama.yml down`.

**Dùng Ollama đang chạy trên máy host.** Tải model bằng `ollama pull nomic-embed-text`, đặt `AI_RAG_ENABLED=true` trong `.env`, rồi chạy `docker compose up -d --build` với cấu hình thường. Backend mặc định truy cập `http://host.docker.internal:11434`. Trên Linux, Compose ánh xạ tên này tới `host-gateway`. Đặt `OLLAMA_HOST` của dịch vụ Ollama thành địa chỉ host mà Docker truy cập được (ví dụ IP của cầu nối Docker, cổng 11434) rồi khởi động lại Ollama. Nếu Ollama chạy trên máy khác, đặt `OLLAMA_BASE_URL` trong `.env` thành URL mà container backend kết nối được.

**Trạng thái cấu hình:** Compose dùng Qdrant `v1.13.6` (F10). Việc xác minh nạp và truy vấn tài liệu RAG vẫn còn chờ. Xem [cấu hình và phần còn chờ](FINAL_SETUP.md#cấu-hình-môi-trường-và-phần-còn-chờ). Không cần key Anthropic khi chỉ dùng trả lời dự phòng; muốn sinh câu trả lời bằng model phải đặt `ANTHROPIC_API_KEY`.

### Bằng IntelliJ IDEA

Mở **thư mục gốc của repo**, không mở riêng `backend/`. IntelliJ tự nhận backend là module Maven, dùng JDK 21 (cần có sẵn JDK 21 trên máy) và bỏ qua `node_modules/`, `target/`. Nếu chưa thấy module `thunderfood-backend`, bấm **Sync** trong cửa sổ Maven.

Chạy class `ThunderFoodApplication` với JDK 21 và cấu hình DB trong `.env`/biến môi trường. Repo có Run Configuration **Backend (DB Docker)** (dùng MariaDB Docker ở cổng 3307 và mật khẩu demo `123456`. Nếu DB Docker dùng mật khẩu khác, cập nhật biến `DB_PASSWORD` trong cấu hình chạy) và **Frontend** (Vite ở cổng 5173, cần `npm ci` trong `frontend/` trước). Backend cần cổng 8080 còn trống. Nếu stack Docker đang chạy thì container `frontend` đang giữ cổng 5173, nên dừng nó trước khi chạy Frontend: `docker compose stop frontend backend`.

### Chạy thủ công

**Yêu cầu:** JDK 21, Maven (hoặc IntelliJ), Node.js 18+, MariaDB 10.6+.

1. **Cài mới.** Chạy `backend/database/thunderfood_final.sql` trong HeidiSQL, DBeaver hoặc MariaDB CLI, dừng ngay khi có lỗi. Nếu `thunderfood` đã tồn tại, áp dụng các migration còn thiếu theo thứ tự **V5 → V6 → V7 → V8**. V7 không có cơ chế chạy lại an toàn, chỉ chạy khi chưa áp dụng. Xem [migration](ADMIN_HANDOVER.md#migration-trên-database-hiện-có).
2. **Backend:** sao chép `.env.example` thành `.env` ở thư mục gốc (`cp .env.example .env`), sửa `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` theo MariaDB đang dùng, rồi chạy `ThunderFoodApplication`. `application.properties` không chứa mật khẩu mặc định nên không cần sửa source theo máy cá nhân. Với DB Docker mẫu ở 3307, chọn cấu hình **Backend (DB Docker)**.
   Ảnh tải lên được lưu trong thư mục `uploads/`, nằm trong thư mục làm việc của backend.
3. **Frontend:**
   ```bash
   cd frontend
   npm ci
   npm run dev
   ```
4. Mở **http://localhost:5173**. Vite chuyển tiếp `/api` và `/uploads` sang cổng 8080.

### Trợ lý AI và RAG (tùy chọn)

- Đặt `ANTHROPIC_API_KEY` trong `.env` để trợ lý trả lời bằng Claude. Không có key, trợ lý vẫn trả lời nhanh từ dữ liệu ThunderFood và tài liệu chính sách.
- RAG mặc định tắt (`AI_RAG_ENABLED=false`). Để bật: chạy `docker compose up -d qdrant`, chạy Ollama với model `nomic-embed-text` (`ollama pull nomic-embed-text`), đặt `AI_RAG_ENABLED=true` rồi khởi động lại backend. Backend tự tạo bộ sưu tập và nạp lại tài liệu trong `backend/src/main/resources/documents`.
- Qdrant cố định ở `qdrant/qdrant:v1.13.6` vì Spring AI 1.1.1 dùng Qdrant Java client 1.13.0. Khi nâng Spring AI, kiểm tra phiên bản client mới rồi đổi tag image cùng nhánh. Không trỏ server cũ hơn vào volume do server mới hơn tạo ra; compose dùng volume riêng `qdrant-data-v1-13`, volume `qdrant-data` cũ có thể xóa bằng `docker volume rm thunderfood_qdrant-data` khi không còn cần.

## Tài khoản demo (mật khẩu `123456`)

| Email | Vai trò | Dữ liệu mẫu |
|---|---|---|
| admin@thunderfood.vn | ADMIN | Có 1 hồ sơ quán đang chờ duyệt |
| staff@thunderfood.vn | STAFF | Vận hành đơn/thực đơn và xem thống kê; không quản lý tài khoản hoặc duyệt hồ sơ |
| partner@example.com | RESTAURANT_PARTNER | Nhiều quán đã duyệt, dữ liệu thống kê và hồ sơ nháp |
| partner.demo@example.com | RESTAURANT_PARTNER | Sở hữu quán 5 và 9, dữ liệu tách biệt với đối tác Bình |
| partner.empty@example.com | RESTAURANT_PARTNER | Chưa có quán/đơn, dùng cho trạng thái rỗng |
| partner.pending@example.com | RESTAURANT_PARTNER | 1 hồ sơ đang chờ duyệt |
| customer@example.com | CUSTOMER | |
| customer.locked@example.com | CUSTOMER | Bị khóa, báo lỗi kèm lý do |

## Quy trình đăng ký quán (Đối tác)

1. Đối tác tạo tài khoản ở `/register` (chỉ tạo tài khoản), đăng nhập, rồi vào **Kênh đối tác → Đăng ký quán mới**.
2. Điền 5 bước. Mỗi bước bấm **Lưu & tiếp tục** sẽ lưu nháp vào CSDL, nên có thể thoát ra và quay lại làm tiếp.
   - **Bước 1 – Thông tin quán cơ bản:**
     - Tên quán gồm 3 phần (*Tên quán - Món đặc trưng - Tên đường*).
     - Số điện thoại liên hệ.
     - Địa chỉ gồm Tỉnh/Thành phố, Phường/Xã, Số nhà và đường (theo mô hình 2 cấp).
   - **Bước 2 – Người đại diện:**
     - Đăng ký dưới danh nghĩa Cá nhân, Hộ kinh doanh hoặc Doanh nghiệp. Hộ kinh doanh/Doanh nghiệp phải nhập thêm tên, mã số thuế và ảnh giấy phép.
     - Họ tên, email, số điện thoại.
     - CMND/CCCD/Hộ chiếu: số, ngày cấp, nơi cấp, ảnh mặt trước và mặt sau.
   - **Bước 3 – Ngân hàng:** ngân hàng, chi nhánh, số tài khoản, chủ tài khoản. Cá nhân dùng tên người đại diện; hộ kinh doanh/doanh nghiệp dùng tên người đại diện hoặc tên đơn vị (so sánh không dấu, không phân biệt hoa thường).
   - **Bước 4 – Chi tiết:**
     - Giờ mở cửa theo từng thứ, có công tắc bật/tắt và tối đa 3 khung giờ mỗi ngày.
     - Ảnh đại diện và ảnh mặt tiền (tối đa 1MB).
     - Loại hình dịch vụ (tối đa 2), ẩm thực (tối đa 3), mô tả.
   - **Bước 5 – Xác nhận:** xem lại toàn bộ thông tin (có nút Sửa từng phần), tick cam kết rồi **Gửi đăng ký**.
3. Trang **Đăng ký quán** có 2 tab:
   - **Quán của tôi:** các quán đã duyệt.
   - **Đăng ký quán:** hồ sơ nháp, chờ duyệt hoặc bị từ chối, kèm thanh tiến độ và trạng thái.
4. Admin vào **Duyệt quán**, xem hồ sơ (bao gồm ảnh CCCD) rồi **Duyệt** hoặc **Từ chối kèm lý do**. Hồ sơ bị từ chối được mở lại để đối tác sửa và gửi lại.

Trạng thái quán: `DRAFT` (đang soạn) → `PENDING` (chờ duyệt) → `APPROVED` (đang hoạt động) hoặc `REJECTED` (bị từ chối, sửa rồi gửi lại). Ngoài ra có `LOCKED` (bị khóa).

**Bảo mật ảnh:**
- Ảnh CCCD và giấy phép kinh doanh lưu ở `uploads/private/`. Chỉ chủ hồ sơ hoặc Admin xem được, qua `/api/files/private/...`.
- Ảnh đại diện và ảnh mặt tiền lưu ở `uploads/public/`.
- Backend kiểm tra dung lượng (≤ 1MB) và định dạng thật của file (JPG/PNG/WEBP), không chỉ dựa vào đuôi file.

## API

Swagger UI đọc chung [đặc tả OpenAPI](backend/openapi.yaml): đơn hàng/thanh toán, nhà hàng và hồ sơ đối tác, quản trị và thống kê. Phần quản trị mô tả quyền ADMIN/STAFF, CSRF, trạng thái đơn cũ, kiểm duyệt và CSV; thống kê đối tác lấy phạm vi chủ quán từ phiên đăng nhập. Hai stack có thể mở Swagger UI cùng lúc.

| Stack | Lệnh chạy riêng Swagger UI từ thư mục gốc | Địa chỉ |
|---|---|---|
| Thường | `docker compose up -d swagger-ui` | [localhost:8081](http://localhost:8081/) |
| SePay mock | `docker compose -p thunderfood-sepay-mock -f docker-compose.yml -f docker-compose.sepay-mock.yml up -d swagger-ui` | [localhost:15081](http://localhost:15081/) |

Để khởi động cả ứng dụng và Swagger UI, thêm `--profile docs` trước `up -d --build` trong lệnh chạy stack tương ứng.

Phần quản trị/thống kê mới: xem [ADMIN_HANDOVER.md](ADMIN_HANDOVER.md) để chạy migration V5 **trên DB hiện có**, cấu hình DB qua biến môi trường, phân quyền ADMIN/STAFF, quy tắc doanh thu và kết quả/giới hạn kiểm thử. Không import lại schema v4 để cập nhật.

| API | Quyền | Mô tả |
|---|---|---|
| `GET /api/auth/csrf` · `GET /api/auth/me` | Mọi người | Cookie CSRF · phiên hiện tại |
| `POST /api/auth/register` · `POST /api/auth/login` · `POST /api/auth/logout` | | Tài khoản |
| `GET /api/meta/registration-options` | Đã đăng nhập | Tỉnh/thành, loại hình dịch vụ, ẩm thực |
| `GET/POST /api/partner/restaurants` | RESTAURANT_PARTNER | Danh sách hồ sơ · tạo hồ sơ (bước 1) |
| `GET/DELETE /api/partner/restaurants/{id}` | RESTAURANT_PARTNER | Xem · xóa hồ sơ nháp |
| `PUT /api/partner/restaurants/{id}/basic\|representative\|bank\|details` | RESTAURANT_PARTNER | Lưu bước 1–4 |
| `POST /api/partner/restaurants/{id}/submit` | RESTAURANT_PARTNER | Gửi duyệt |
| `POST /api/partner/uploads?kind=AVATAR\|COVER\|ID_FRONT\|ID_BACK\|BUSINESS_LICENSE` | RESTAURANT_PARTNER | Tải ảnh (multipart `file`) |
| `GET /api/files/private/{ownerId}/{file}` | Chủ hồ sơ / ADMIN | Xem ảnh riêng tư |
| `GET /api/admin/restaurants?status=PENDING\|APPROVED\|REJECTED` | ADMIN | Danh sách hồ sơ |
| `GET /api/admin/restaurants/{id}` | ADMIN | Chi tiết hồ sơ |
| `POST /api/admin/restaurants/{id}/approve` · `/reject` (`{reason}`) | ADMIN | Duyệt · từ chối |

Mã lỗi: `400` khi dữ liệu không hợp lệ (có `errors` theo từng trường) hoặc sai quy trình, `401` khi chưa đăng nhập, `403` khi không đủ quyền hoặc lỗi CSRF, `404` khi không tìm thấy (kể cả khi truy cập hồ sơ của người khác).

## Giỏ hàng và đánh giá (schema v4)

- Khách hàng: trang `/customer/cart` lưu giỏ theo từng quán, thêm/tăng/giảm/xóa, ghi chú riêng từng dòng. Giỏ đồng bộ khi reload, đổi thiết bị hoặc quay lại tab.
- Giá và tình trạng phục vụ do server quyết định. Quán phải đang được duyệt, bật phục vụ và nằm trong giờ mở cửa; món phải được duyệt, chưa xóa, còn hàng để thêm/tăng. Món không khả dụng vẫn giữ trong giỏ để giảm/xóa và không tính vào tạm tính món khả dụng.
- Mỗi món tối đa 99 phần cộng tất cả ghi chú, tối đa 50 dòng/giỏ. Ghi chú cùng nội dung sau trim + chuẩn hóa Unicode sẽ gộp dòng; khác ghi chú thì tách dòng.
- Mỗi giỏ có version. Ghi bằng version cũ trả `409 STALE_VERSION`; frontend tải lại, không tự gửi lại thao tác có thể bị nhân đôi.
- Trang quán có đánh giá công khai, thống kê, lọc sao/ảnh, sắp xếp và phân trang. Khách chỉ gửi khi sở hữu đơn COMPLETED trong 30 ngày và chưa từng đánh giá đơn đó. Không thể tự khai “đã mua hàng”. Không tạo đơn giả qua API đánh giá.
- `/customer/reviews`: sửa trong 7 ngày, bổ sung tối đa 5 ảnh JPG/PNG (1MB/ảnh), xóa mềm. Đơn đã có review bị xóa vẫn không được đánh giá lần hai.
- `/partner/reviews`: chỉ chủ quán được tạo/sửa/xóa phản hồi; có thể báo cáo vi phạm, không được xóa review của khách.
- `/admin/review-reports`: xem báo cáo, ẩn/khôi phục review có lý do và lịch sử, ghi kết quả xử lý. Báo cáo không tự động ẩn review. Đánh giá ẩn/xóa không tính vào điểm; ảnh cũng bị chặn truy cập công khai và không cache.
- Tối đa 10 review hoặc 10 báo cáo trong 24 giờ/tài khoản. Backend kiểm tra lại role/trạng thái tài khoản cho mọi thao tác có quyền dù session đã đăng nhập trước đó.

API chính: `/api/customer/carts`, `/api/customer/reviews`, `/api/partner/reviews`, `/api/admin/review-reports`, GET `/api/restaurants/{id}/reviews`. Các thao tác cập nhật cần CSRF như API hiện có. DTO không nhận giá hoặc customerId từ client.

Chi tiết schema và quy tắc: [backend/database/thunderfood_mariadb_v4_NOTES.md](backend/database/thunderfood_mariadb_v4_NOTES.md).

## Đặt hàng và thanh toán VietQR / SePay

DB đã cài cần chạy các migration còn thiếu theo thứ tự, hiện gồm [V6](backend/database/migrations/V6__sepay.sql), [V7](backend/database/migrations/V7__profile_updates.sql) và [V8](backend/database/migrations/V8__checkout_requests.sql). Cài mới dùng `backend/database/thunderfood_final.sql`.

- Khách bấm **Đặt hàng** ở giỏ (`/customer/checkout/:cartId`), nhập thông tin giao hàng, chọn VietQR hoặc thanh toán khi nhận hàng. Theo dõi đơn ở `/customer/orders`.
- Giá, phí giao và tổng tiền do server tính. Client gửi `version` của giỏ để bấm hai lần chỉ tạo một đơn, và `expectedTotal` để chặn đặt hàng khi giá vừa đổi so với màn hình đang xem. Món không khả dụng không vào đơn và được giữ lại trong giỏ.
- Mã VietQR (chuẩn EMVCo của NAPAS, `VietQrUtil`) có sẵn số tiền và nội dung là mã đơn bỏ dấu gạch. Tiền chuyển thẳng vào tài khoản ngân hàng quán khai lúc đăng ký. Quán dùng ngân hàng nằm ngoài danh sách `BANK_BINS` thì khách chỉ chọn được thanh toán khi nhận hàng.
- Với tài khoản đã liên kết SePay, giao dịch vào khớp mã đơn, số tiền, ngân hàng và số tài khoản sẽ tự chuyển đơn sang **Đã thanh toán** và **Đã xác nhận**. Tài khoản khác và đơn VietQR tạo trước khi bật SePay vẫn đối soát bằng nút **Đã nhận tiền** ở `/partner/orders`. Nếu đơn VietQR cũ chưa có bản lưu tài khoản nhận tiền, QR dùng thông tin ngân hàng hiện tại của quán.
- `POST /api/customer/orders` nhận header `Idempotency-Key` là UUID. Gửi lại cùng header và nội dung dưới cùng tài khoản sẽ trả về đơn đã tạo nếu phản hồi trước bị mất. Mỗi lần đặt đơn mới dùng UUID mới.
- Luồng đơn: `PENDING → CONFIRMED → PREPARING → DELIVERING → COMPLETED`. Khách tự hủy được khi đơn còn `PENDING` và chưa thanh toán. Quán từ chối được khi `PENDING` hoặc `CONFIRMED`; đơn đã trả tiền mà bị từ chối thì quán hoàn tiền ngoài hệ thống rồi bấm **Đã hoàn tiền**. Đơn COD được tính đã thanh toán lúc hoàn tất.
- Đơn `COMPLETED` mở quyền đánh giá theo đúng quy tắc của phần đánh giá.
- Trang đơn của khách và của quán tự cập nhật qua Server-Sent Events (`OrderEvents`). Sự kiện chỉ mang mã đơn, phát sau khi transaction commit; trình duyệt nhận được thì tải lại qua API thường. Danh sách kết nối nằm trong bộ nhớ nên chỉ đúng khi chạy một instance backend. Proxy phía trước phải không đệm phản hồi, backend đã gửi sẵn header `X-Accel-Buffering: no` cho Nginx. Mỗi tài khoản có tối đa 5 kết nối. Khi SSE gián đoạn lâu, trình duyệt tải lại đơn định kỳ cho đến khi kết nối phục hồi.

| API | Quyền | Mô tả |
|---|---|---|
| `GET /api/customer/orders/checkout?cartId=` | CUSTOMER | Xem trước tổng tiền, quán có hỗ trợ VietQR không |
| `POST /api/customer/orders` | CUSTOMER | Đặt hàng từ giỏ |
| `GET /api/customer/orders` · `GET /api/customer/orders/{id}` | CUSTOMER | Danh sách · chi tiết, kèm `qr` khi còn chờ chuyển khoản |
| `POST /api/customer/orders/{id}/cancel` (`{reason}`) | CUSTOMER | Hủy đơn |
| `GET /api/customer/orders/events` · `GET /api/partner/orders/events` | CUSTOMER · RESTAURANT_PARTNER | Luồng SSE báo đơn của mình vừa đổi |
| `GET /api/partner/orders?status=&page=&refunds=` | RESTAURANT_PARTNER | Đơn của các quán mình sở hữu, có thể lọc các đơn cần hoàn tiền |
| `PATCH /api/partner/orders/{id}/status` (`{status, reason}`) | RESTAURANT_PARTNER | Chuyển bước, từ chối kèm lý do |
| `POST /api/partner/orders/{id}/confirm-payment` · `/refund` | RESTAURANT_PARTNER | Xác nhận đã nhận tiền · đã hoàn tiền |
| `POST /api/webhooks/sepay` | Chữ ký HMAC của SePay | Nhận thông báo giao dịch ngân hàng |

### Bật xác nhận qua SePay

1. Chạy các migration còn thiếu theo thứ tự trên DB đang dùng. Với Docker Compose và volume đã có dữ liệu, có thể chạy từ thư mục gốc:

   ```bash
   docker compose exec -T db sh -c 'mariadb --user=root --password="$MARIADB_ROOT_PASSWORD" thunderfood' < backend/database/migrations/V6__sepay.sql
   docker compose exec -T db sh -c 'mariadb --user=root --password="$MARIADB_ROOT_PASSWORD" thunderfood' < backend/database/migrations/V7__profile_updates.sql
   docker compose exec -T db sh -c 'mariadb --user=root --password="$MARIADB_ROOT_PASSWORD" thunderfood' < backend/database/migrations/V8__checkout_requests.sql
   ```

2. Liên kết tài khoản nhận tiền của từng quán trong SePay. Luồng này dùng giao dịch vào tài khoản chính. Kiểm tra loại kết nối ngân hàng hỗ trợ nhận giao dịch đó. [Tài khoản ngân hàng và webhook SePay](https://developer.sepay.vn/vi/sepay-webhooks/tai-khoan-ngan-hang)
3. Trong SePay, tạo webhook cho **Có tiền vào**, định dạng **JSON**, xác thực **HMAC-SHA256**, URL công khai `https://<tên-miền>/api/webhooks/sepay`. Chọn nhóm tài khoản đã liên kết. Nếu tạo qua API, dùng `bank_account_ids` (kể cả chỉ một phần tử) hoặc `bank_mode=all` để SePay gửi HMAC. Tắt **Chỉ gửi khi có mã thanh toán** để webhook vẫn tới khi SePay chưa trích mã `TF` ra trường `code`. [Cấu hình webhook](https://docs.sepay.vn/tich-hop-webhooks.html), [API webhook](https://docs.sepay.vn/oauth2/api-webhooks.html)
4. Đặt `SEPAY_WEBHOOK_SECRET` bằng khóa HMAC của webhook. Đặt `SEPAY_BANK_ACCOUNTS` bằng danh sách `BIN:SỐ_TÀI_KHOẢN` cách nhau bằng dấu phẩy, ví dụ định dạng `970422:0123456789`. Giữ khóa trong `.env` hoặc secret của môi trường triển khai. Khởi động lại backend. Để trống hai biến để dùng VietQR đối soát thủ công. Giao dịch vào tài khoản ảo (VA, trường `subAccount`) mặc định bị bỏ qua; giả lập ở Test mode của SePay luôn gắn VA, nên khi thử bằng Test mode đặt `SEPAY_ACCEPT_SUB_ACCOUNTS=true`. Giao dịch vẫn phải khớp số tài khoản chính, ngân hàng, số tiền và mã đơn.
5. Thử bằng **Test mode** với backend và DB thử nghiệm tách riêng. Nút **Gửi thử** trên SePay cũng kiểm tra được webhook có tới endpoint. [Test mode của SePay](https://developer.sepay.vn/vi/sepay-webhooks/test-mode/bat-dau-nhanh)

Khi nhận tiền cho đơn đã hủy hoặc bị từ chối, hệ thống ghi nhận đã thanh toán và đưa vào danh sách **Cần hoàn tiền**. Quán chuyển khoản hoàn tiền rồi ghi nhận kết quả trong ứng dụng. Giao dịch thiếu hoặc thừa tiền, chuyển hai lần, sai mã hoặc sai tài khoản cần đối soát ở SePay.

### Chạy SePay mock trên máy local

Từ thư mục gốc, chạy Docker Compose với cấu hình mock:

```bash
docker compose -p thunderfood-sepay-mock -f docker-compose.yml -f docker-compose.sepay-mock.yml up -d --build
```

1. Mở `http://127.0.0.1:15173` và đăng nhập `customer@example.com` với mật khẩu `123456`.
2. Đặt món ở **Bếp Nhà Bình - Cơm gà - Lê Lợi** hoặc dùng giỏ mẫu của quán này. Chọn **Chuyển khoản VietQR**.
3. Ở trang chi tiết đơn, quét QR bằng trình đọc mã hoặc sao chép **Mã chuyển khoản**. Thay giá trị `code` bằng mã vừa lấy rồi gửi qua API:

   ```bash
   curl -X POST http://127.0.0.1:15173/api/webhooks/sepay/mock \
     -H 'Authorization: Apikey thunderfood-local' \
     -H 'Content-Type: application/json' \
     -d '{"code":"TF20261124J4A92G"}'
   ```

   Giữ trang chi tiết đơn mở để xem trạng thái tự chuyển sang **Đã thanh toán** và **Đã xác nhận**. Có thể đăng nhập `partner@example.com` với cùng mật khẩu để xem đơn ở kênh đối tác.

Profile `sepay-mock` dùng DB demo riêng ở `127.0.0.1:13318`. QR demo chứa mã chuyển khoản dạng văn bản. Backend lấy số tiền từ đơn và chỉ xử lý đơn SePay mô phỏng. Đặt `SEPAY_MOCK_TOKEN` để đổi API key mặc định của stack local.

### Kiểm thử tích hợp trên DB riêng

Script `backend/tests/customer_features_smoke.py` dùng Python standard library và MariaDB CLI, chạy qua HTTP API thật. Phải khởi tạo MariaDB riêng tại thư mục `.test-runtime/mariadb`, cổng **13317**, password thử nghiệm `local-test-only`. Không dùng DB làm việc.

Chạy backend với `SPRING_DATASOURCE_URL=jdbc:mariadb://127.0.0.1:13317/thunderfood`, `SPRING_DATASOURCE_PASSWORD=local-test-only`, `APP_UPLOAD_DIR` trỏ vào `.test-runtime/uploads` và `--server.port=18081`. Khởi tạo schema v4 trong instance thử nghiệm trước khi chạy backend lần đầu. Sau đó từ root project:

```bash
python backend/tests/customer_features_smoke.py --reset-disposable-db
```

Script kiểm tra datadir và cổng trước khi reset schema thử nghiệm. Bao gồm kiểm tra xung đột ghi đồng thời, ownership, CSRF, giới hạn số lượng, điều kiện đơn hàng, ảnh và kiểm duyệt. `MARIADB_CLIENT` cho phép cấu hình đường dẫn CLI; script mặc định đường dẫn MariaDB 12.2 trên Windows.

Đặt hàng và thanh toán có script riêng, cùng cách chuẩn bị: `python backend/tests/order_payment_smoke.py --reset-disposable-db`.

Docker đóng gói backend với `-DskipTests`. Từ thư mục `backend/`, chạy `mvn test` với JDK 21 để kiểm tra cả bộ test backend. Để chỉ chạy controller test cho đặt hàng và thanh toán, dùng `mvn "-Dtest=*OrderControllerTest,Sepay*ControllerTest" test`. Các test dùng MockMvc, cấu hình Spring Security của ứng dụng và khóa SePay thử nghiệm. Tầng nghiệp vụ được mock nên có thể chạy độc lập với MariaDB và SePay.

Để chạy riêng controller test cho giỏ hàng và đánh giá, dùng `mvn "-Dtest=CartControllerTest,CustomerReviewControllerTest" test` trong thư mục `backend/`.

Để kiểm tra webhook SePay trên DB riêng, khởi động backend với khóa thử nghiệm trong `SEPAY_WEBHOOK_SECRET` và `SEPAY_BANK_ACCOUNTS=970422:0123456789`. Chạy `python backend/tests/sepay_smoke.py --reset-disposable-db` với cùng khóa thử nghiệm. Script ký payload theo định dạng của SePay và kiểm tra cập nhật qua API thật.

### Chạy Postman Collection

Import [ThunderFood.postman_collection.json](backend/ThunderFood.postman_collection.json) vào Postman. Chọn **Run collection**, giữ thứ tự thư mục và bật cookie jar. Mỗi lượt chạy tạo một khách mới và hai đơn COD. Với đơn đầu, collection gửi lại checkout cùng `Idempotency-Key` để kiểm tra chỉ tạo một đơn, rồi đổi nội dung với cùng khóa để kiểm tra lỗi `409 STALE_VERSION`. Khách hủy đơn thứ hai. Chủ quán giao đơn đầu để khách tạo, sửa và xóa đánh giá. Các request tự lấy token CSRF, mã món, mã đơn và phiên bản từ phản hồi của API.

Dùng database thử đã nạp `backend/database/thunderfood_final.sql`. Mặc định collection gọi `http://localhost:5173` qua frontend Docker và chọn quán số 1 của `partner@example.com`. Nếu đổi `restaurantId`, chọn quán đang mở, có món còn bán và thuộc tài khoản `partnerEmail`. Có thể đổi tài khoản quản trị qua `adminEmail` và đặt mật khẩu tương ứng trong các biến collection.

Để chạy bằng Newman từ thư mục gốc khi Spring Boot nghe ở cổng 8080, dùng lệnh sau.

```bash
newman run backend/ThunderFood.postman_collection.json --env-var "baseUrl=http://localhost:8080" --bail
```

Các request lỗi kiểm tra cả HTTP status và trường `code`. Giỏ có số lượng bằng 0 và đánh giá trùng đơn trả 400, đọc giỏ sau khi đăng xuất trả 401, khách đọc đơn của đối tác trả 403 và đọc giỏ không tồn tại trả 404.

**Thanh toán VietQR và hoàn tiền.** Để chạy thêm thư mục `Payment`, đặt `paymentMode` trong **environment** của Postman rồi chạy lại toàn bộ collection. Thư mục này tạo một đơn ONLINE riêng, xác nhận tiền, kiểm tra đơn trong danh sách cần hoàn sau khi quán từ chối và đọc lại trạng thái `REFUNDED` sau khi quán ghi nhận hoàn tiền.

| `paymentMode` | Cấu hình trên môi trường thử |
|---|---|
| Để trống | Chạy luồng COD mặc định. |
| `manual` | Dùng stack thường và quán có tài khoản ngân hàng hỗ trợ VietQR. Chủ quán xác nhận qua `confirm-payment`. |
| `mock` | Đặt `baseUrl=http://127.0.0.1:15173` và `sepayMockToken` bằng `SEPAY_MOCK_TOKEN` của [stack mock](#chạy-sepay-mock-trên-máy-local). Giá trị demo mặc định là `thunderfood-local`. |
| `webhook` | Trỏ `baseUrl` vào backend thử nghiệm, đặt `sepayWebhookSecret` bằng `SEPAY_WEBHOOK_SECRET` của backend đó và thêm tài khoản của quán vào `SEPAY_BANK_ACCOUNTS`. Collection lấy mã đơn, số tiền và tài khoản từ QR, ký HMAC trên JSON gửi đến webhook rồi kiểm tra kết quả đối soát. |

Ví dụ chạy SePay mock bằng Newman 6.2.3 từ thư mục gốc:

```bash
newman run backend/ThunderFood.postman_collection.json --bail \
  --env-var "baseUrl=http://127.0.0.1:15173" --env-var "paymentMode=mock" \
  --env-var "sepayMockToken=thunderfood-local"
```

**Theo dõi đơn theo thời gian thực.** Runner mặc định bỏ qua hai request SSE để hoàn thành lượt chạy. Trong Postman, đăng nhập đúng vai trò, đặt biến môi trường `orderStream=customer` hoặc `orderStream=partner`, rồi bấm **Send** ở request SSE tương ứng trong `Order` hoặc `Partner`. Thay đổi đơn của tài khoản này từ một tab hoặc phiên khác để xem sự kiện `order` chứa `orderId` và `created`. Đóng stream và xóa biến `orderStream` trước khi chạy lại toàn bộ collection.
