#!/usr/bin/env bash

set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT"

KEY_DIR="$(mktemp -d)"

BACKEND_PID=""
FRONTEND_PID=""

cleanup() {
    echo "Cleaning up E2E environment..."

    if [[ -n "$FRONTEND_PID" ]]; then
        kill -- "-$FRONTEND_PID" 2>/dev/null || true
    fi

    if [[ -n "$BACKEND_PID" ]]; then
        kill -- "-$BACKEND_PID" 2>/dev/null || true
    fi

    docker compose -f docker-compose.e2e.yml logs --no-color \
        > e2e-docker.log 2>&1 || true

    docker compose -f docker-compose.e2e.yml down -v \
        --remove-orphans || true

    rm -rf "$KEY_DIR"
}

trap cleanup EXIT

wait_for_url() {
    local url="$1"
    local timeout="$2"
    local deadline=$((SECONDS + timeout))

    while (( SECONDS < deadline )); do
        if curl -fsS --max-time 2 "$url" > /dev/null; then
            return 0
        fi

        sleep 2
    done

    echo "Server did not become ready: $url"
    return 1
}

echo "Starting E2E Docker containers..."

docker compose -f docker-compose.e2e.yml up -d --wait \
    --wait-timeout 180

echo "Waiting for Mailpit..."

wait_for_url "http://127.0.0.1:8026" 60

echo "Generating temporary RSA keys..."

openssl genpkey \
    -algorithm RSA \
    -out "$KEY_DIR/private.pem" \
    -pkeyopt rsa_keygen_bits:2048

openssl rsa \
    -pubout \
    -in "$KEY_DIR/private.pem" \
    -out "$KEY_DIR/public.pem"

echo "Starting Spring Boot backend..."

(
    cd "$ROOT/server"

    exec setsid ./mvnw -B spring-boot:run \
        -Dspring-boot.run.profiles=e2e \
        "-Dspring-boot.run.arguments=--app.jwt.public-key=file:$KEY_DIR/public.pem --app.jwt.private-key=file:$KEY_DIR/private.pem"
) > "$ROOT/e2e-backend.log" 2>&1 &

BACKEND_PID=$!

echo "Waiting for backend health..."

deadline=$((SECONDS + 180))
ready=false

while (( SECONDS < deadline )); do

    if curl -fsS --max-time 2 \
        http://127.0.0.1:8080/actuator/health \
        | grep -Eq '"status"[[:space:]]*:[[:space:]]*"UP"'; then

        ready=true
        break
    fi

    sleep 2
done

if [[ "$ready" != "true" ]]; then
    echo "Backend failed to become ready."
    tail -n 100 "$ROOT/e2e-backend.log"
    exit 1
fi

echo "Backend is UP."

echo "Starting Vite frontend..."

(
    cd "$ROOT/client"

    export VITE_API_BASE_URL=/api

    exec setsid npm run dev -- \
        --host 127.0.0.1 \
        --port 5174 \
        --strictPort

) > "$ROOT/e2e-frontend.log" 2>&1 &

FRONTEND_PID=$!

wait_for_url "http://127.0.0.1:5174" 60

echo "Frontend is UP."

echo "Executing Playwright tests..."

cd "$ROOT/client"

export E2E_BASE_URL="http://localhost:5174"

npx playwright test --retries=0

echo "Playwright E2E tests PASSED."