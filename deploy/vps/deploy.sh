#!/usr/bin/env bash
# Chạy trên VPS trong /opt/thunderfood sau khi workflow deploy-demo chép images.tar.gz và file compose lên.
# Nạp image mới, khởi động lại, kiểm tra sức khỏe; lỗi thì quay về image trước đó.
# .env chỉ nằm trên VPS (mật khẩu DB, khóa SePay, khóa Anthropic), không bao giờ commit.
set -euo pipefail
cd /opt/thunderfood

APPS=(thunderfood-backend thunderfood-frontend)

for app in "${APPS[@]}"; do
  if docker image inspect "$app:demo" >/dev/null 2>&1; then
    docker tag "$app:demo" "$app:previous"
  fi
done

gunzip -c images.tar.gz | docker load
rm -f images.tar.gz
docker compose config -q

healthy() {
  for _ in $(seq 1 45); do
    status=$(docker inspect -f '{{.State.Health.Status}}' thunderfood-backend-1 2>/dev/null || echo missing)
    if [ "$status" = healthy ] \
      && docker compose exec -T frontend wget -qO /dev/null http://127.0.0.1/ \
      && docker compose exec -T frontend wget -qO /dev/null http://127.0.0.1/api/restaurants; then
      return 0
    fi
    sleep 4
  done
  return 1
}

docker compose up -d --remove-orphans
if healthy; then
  echo "Triển khai thành công"
  docker image prune -f >/dev/null
  exit 0
fi

echo "Bản mới không khỏe, quay về image trước đó" >&2
docker compose logs --tail 80 backend >&2 || true
for app in "${APPS[@]}"; do
  if docker image inspect "$app:previous" >/dev/null 2>&1; then
    docker tag "$app:previous" "$app:demo"
  fi
done
docker compose up -d
healthy && echo "Đã quay về bản trước" >&2
exit 1
