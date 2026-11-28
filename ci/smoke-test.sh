#!/usr/bin/env bash
# Boots the freshly built image next to a throw-away MySQL, checks /health, then logs in as the admin.
# Usage: bash ci/smoke-test.sh evexa-backend:42
set -euo pipefail

IMAGE="${1:?Usage: smoke-test.sh <image:tag>}"
SUFFIX="${BUILD_NUMBER:-local}"
NET="evexa-smoke-net-${SUFFIX}"
DB="evexa-smoke-db-${SUFFIX}"
APP="evexa-smoke-app-${SUFFIX}"

cleanup() {
  docker rm -f "$APP" "$DB" >/dev/null 2>&1 || true
  docker network rm "$NET" >/dev/null 2>&1 || true
}
trap cleanup EXIT

fail() {
  echo "SMOKE TEST FAILED: $1"
  echo "---- last 80 lines of the application log ----"
  docker logs --tail 80 "$APP" 2>&1 || true
  exit 1
}

# Remove leftovers from an earlier crashed run, then start fresh.
cleanup
docker network create "$NET" >/dev/null

echo "Starting MySQL..."
# The data directory lives in RAM (--tmpfs) and MySQL skips forced disk syncs: this database is thrown away,
# and a slow disk would otherwise make every start take minutes.
docker run -d --name "$DB" --network "$NET" \
  --tmpfs /var/lib/mysql:rw \
  -e MYSQL_ROOT_PASSWORD=smoke_root \
  -e MYSQL_DATABASE=evexa_db \
  -e MYSQL_USER=evexa \
  -e MYSQL_PASSWORD=smoke_pass \
  mysql:8.4 \
  --skip-log-bin \
  --innodb-flush-log-at-trx-commit=0 \
  --innodb-doublewrite=OFF \
  --innodb-redo-log-capacity=33554432 >/dev/null

echo "Waiting for MySQL to accept connections..."
ready=0
for i in $(seq 1 60); do
  if docker exec "$DB" mysqladmin ping -h 127.0.0.1 -uroot -psmoke_root --silent >/dev/null 2>&1; then
    ready=1
    break
  fi
  sleep 2
done
[ "$ready" = "1" ] || fail "MySQL did not become ready in time"

echo "Starting the application image: $IMAGE"
docker run -d --name "$APP" --network "$NET" \
  -e SPRING_PROFILES_ACTIVE=prod \
  -e "DB_URL=jdbc:mysql://${DB}:3306/evexa_db?useSSL=false&allowPublicKeyRetrieval=true" \
  -e DB_USERNAME=evexa \
  -e DB_PASSWORD=smoke_pass \
  -e JWT_SECRET=smoke-test-secret-0123456789-abcdefghijklmnopqrstuvwxyz \
  -e CORS_ALLOWED_ORIGINS=http://localhost:3000 \
  -e EVEXA_BOOTSTRAP_ADMIN_ENABLED=true \
  -e EVEXA_BOOTSTRAP_ADMIN_EMAIL=admin@smoke.local \
  -e EVEXA_BOOTSTRAP_ADMIN_PASSWORD=Smoke@12345 \
  -e "EVEXA_BOOTSTRAP_ADMIN_FULL_NAME=Smoke Admin" \
  -e EVEXA_PAYHERE_MERCHANT_ID=smoke \
  -e EVEXA_PAYHERE_MERCHANT_SECRET=smoke \
  -e EVEXA_PAYHERE_RETURN_URL=http://localhost:8080/dev/return.html \
  -e EVEXA_PAYHERE_CANCEL_URL=http://localhost:8080/dev/return.html \
  -e EVEXA_PAYHERE_NOTIFY_URL=http://localhost:8080/api/v1/payments/payhere/notify \
  "$IMAGE" >/dev/null

echo "Waiting for the application to report UP..."
up=0
for i in $(seq 1 90); do
  if [ "$(docker inspect -f '{{.State.Running}}' "$APP" 2>/dev/null)" != "true" ]; then
    fail "the application container stopped unexpectedly"
  fi
  if docker exec "$APP" curl -fsS http://localhost:8080/actuator/health 2>/dev/null | grep -q '"status":"UP"'; then
    up=1
    break
  fi
  sleep 2
done
[ "$up" = "1" ] || fail "the application did not report UP in time"
echo "Health check: UP"

echo "Logging in as the bootstrap admin..."
RESPONSE=$(docker exec "$APP" curl -fsS -X POST http://localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"admin@smoke.local","password":"Smoke@12345"}') || fail "login request failed"
echo "$RESPONSE" | grep -q '"accessToken"' || fail "login response had no accessToken"

echo "SMOKE TEST PASSED"