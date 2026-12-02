# Triển khai demo lên VPS

Bản demo chạy ở `/opt/thunderfood` trên VPS dùng chung với MobiMart. Caddy của MobiMart (mạng `mobimart_default`) nhận HTTPS cho tên miền demo và proxy vào container `thunderfood-frontend-1`; ThunderFood không mở cổng nào ra host.

| File | Vai trò |
|---|---|
| `docker-compose.override.yml` | Ghi đè `docker-compose.yml` gốc cho VPS: dùng image build sẵn, không build trên VPS, giới hạn RAM, bật Qdrant + Ollama cho RAG, nối frontend vào mạng của Caddy |
| `deploy.sh` | Chạy trên VPS: nạp `images.tar.gz`, `docker compose up -d`, kiểm tra backend + frontend; lỗi thì quay về image `:previous` |

`.env` chỉ nằm trên VPS (mật khẩu DB, khóa SePay, khóa Anthropic, `AI_RAG_ENABLED`, `SEPAY_ACCEPT_SUB_ACCOUNTS`), không commit.

## CI/CD

- `.github/workflows/ci.yml`: mỗi PR chạy `mvn test` (JDK 21) và `node --test` + `npm run build` cho frontend.
- `.github/workflows/deploy-demo.yml`: mỗi push lên `main` (hoặc chạy tay) chạy lại CI, build image `linux/amd64`, chép lên VPS bằng SSH rồi chạy `deploy.sh`.

Cần tạo environment `demo` trong GitHub (Settings → Environments) với các secret:

| Secret | Giá trị |
|---|---|
| `VPS_HOST` | IP VPS |
| `VPS_USER` | user SSH có quyền docker |
| `VPS_SSH_KEY` | private key ed25519 riêng cho CI; public key thêm vào `~/.ssh/authorized_keys` trên VPS |
| `VPS_KNOWN_HOSTS` | kết quả `ssh-keyscan -t ed25519 <VPS_HOST>` |

Variable tùy chọn `DEMO_URL` (ví dụ `https://thunderfood.cunpoi.tech`) để workflow kiểm tra trang sau khi triển khai.

Workflow chỉ thay backend và frontend. Dữ liệu DB giữ nguyên; migration SQL mới (`backend/database/migrations/V9…`) chạy tay trên VPS trước khi merge code cần migration đó.

## Quay về bản trước bằng tay

```bash
cd /opt/thunderfood
docker tag thunderfood-backend:previous thunderfood-backend:demo
docker tag thunderfood-frontend:previous thunderfood-frontend:demo
docker compose up -d
```
