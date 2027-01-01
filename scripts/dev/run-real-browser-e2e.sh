#!/usr/bin/env bash
# 作者：Apex Team
###############################################################################
# run-real-browser-e2e.sh - 低代码真实后端浏览器 E2E 一键运行
#
# 自动完成：
#   1. 启动临时 MySQL 9 与 Redis 容器（随机宿主端口，不占用本地端口）
#   2. 使用固定 JDK/mvnd 打包并启动真实 apex-system-service（Flyway 全量迁移）
#   3. 以 VITE_API_PROXY_TARGET 指向真实服务，执行 gated Playwright 用例
#   4. 退出时清理服务进程与临时容器
#
# 用法：
#   bash scripts/dev/run-real-browser-e2e.sh
#   APEX_ADMIN_WEB_DIR=/path/to/apex-admin-web bash scripts/dev/run-real-browser-e2e.sh
#
# 依赖：docker、sdk env 可用的 JDK 21.0.13.0+9-tem 与 mvnd 2.0.0-rc-3、node/npx。
###############################################################################
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "${SCRIPT_DIR}/../.." && pwd)"
# shellcheck disable=SC1091
source "${PROJECT_ROOT}/scripts/lib/common.sh"

WEB_DIR="${APEX_ADMIN_WEB_DIR:-${PROJECT_ROOT}/../apex-admin-web}"
JWT_SECRET="${REAL_BACKEND_JWT_SECRET:-apex-real-browser-e2e-secret-32-bytes-minimum}"
MYSQL_CONTAINER="apex-real-e2e-mysql-$$"
REDIS_CONTAINER="apex-real-e2e-redis-$$"
SERVICE_PID=""
LOG_FILE="$(mktemp "${TMPDIR:-/tmp}/apex-real-e2e-service.XXXXXX")"

cleanup() {
    local exit_code=$?
    if [[ -n "${SERVICE_PID}" ]] && kill -0 "${SERVICE_PID}" 2>/dev/null; then
        kill "${SERVICE_PID}" 2>/dev/null || true
        wait "${SERVICE_PID}" 2>/dev/null || true
    fi
    docker rm -f "${MYSQL_CONTAINER}" "${REDIS_CONTAINER}" >/dev/null 2>&1 || true
    if [[ ${exit_code} -ne 0 ]]; then
        log_error "真实后端浏览器 E2E 失败，服务日志末尾："
        tail -40 "${LOG_FILE}" >&2 || true
        log_error "完整日志保留在：${LOG_FILE}"
    else
        rm -f "${LOG_FILE}"
    fi
}
trap cleanup EXIT

if ! command -v docker >/dev/null 2>&1; then
    log_error "缺少 docker，无法启动真实 MySQL/Redis 容器"
    exit 1
fi
if [[ ! -d "${WEB_DIR}" ]]; then
    log_error "前端目录不存在：${WEB_DIR}（可用 APEX_ADMIN_WEB_DIR 指定）"
    exit 1
fi
if [[ ! -f "${WEB_DIR}/e2e/lowcode-real-backend.spec.ts" ]]; then
    log_error "前端缺少真实后端 E2E 用例：${WEB_DIR}/e2e/lowcode-real-backend.spec.ts"
    exit 1
fi
if ! command -v zsh >/dev/null 2>&1; then
    log_error "缺少 zsh（scripts/build/init-build-env.sh 需要 zsh 以加载 SDKMAN 环境）"
    exit 1
fi
if python3 -c "import socket,sys; s=socket.socket(); s.settimeout(0.5); sys.exit(0 if s.connect_ex(('127.0.0.1',5173))==0 else 1)"; then
    log_error "端口 5173 已被占用，请先停止已有 Vite 服务（需由 Playwright 启动带正确代理的 Vite）"
    exit 1
fi

BACKEND_PORT="${APEX_REAL_E2E_PORT:-$(python3 - <<'PY'
import socket
s = socket.socket()
s.bind(('127.0.0.1', 0))
print(s.getsockname()[1])
s.close()
PY
)}"
JAVA_BIN="${HOME}/.sdkman/candidates/java/21.0.13.0+9-tem/bin/java"
if [[ ! -x "${JAVA_BIN}" ]]; then
    JAVA_BIN="$(command -v java || true)"
fi
if [[ -z "${JAVA_BIN}" ]]; then
    log_error "未找到可用的 JDK 21（需 21.0.13.0+9-tem）"
    exit 1
fi

log_info "启动临时 MySQL 9 与 Redis 容器..."
docker run -d --name "${MYSQL_CONTAINER}" -p 127.0.0.1::3306 \
    -e MYSQL_ROOT_PASSWORD=apex-root -e MYSQL_DATABASE=apex_test mysql:9.0 >/dev/null
docker run -d --name "${REDIS_CONTAINER}" -p 127.0.0.1::6379 redis:7-alpine >/dev/null

for _ in $(seq 1 60); do
    if docker exec "${MYSQL_CONTAINER}" mysqladmin ping -h127.0.0.1 -uroot -papex-root --silent >/dev/null 2>&1; then
        break
    fi
    sleep 2
done
if ! docker exec "${MYSQL_CONTAINER}" mysqladmin ping -h127.0.0.1 -uroot -papex-root --silent >/dev/null 2>&1; then
    log_error "MySQL 容器未就绪"
    exit 1
fi
MYSQL_PORT="$(docker port "${MYSQL_CONTAINER}" 3306/tcp | head -1 | awk -F: '{print $NF}')"
REDIS_PORT="$(docker port "${REDIS_CONTAINER}" 6379/tcp | head -1 | awk -F: '{print $NF}')"
log_info "MySQL 宿主端口 ${MYSQL_PORT}，Redis 宿主端口 ${REDIS_PORT}"

log_info "打包 apex-system-service（固定 JDK 21 + mvnd）..."
zsh -c 'cd "$1" && source scripts/build/init-build-env.sh >/dev/null && mvnd -T4 -B -pl :apex-system-service -am -DskipTests package >/dev/null' _ "${PROJECT_ROOT}"

JAR_PATH="$(ls "${PROJECT_ROOT}"/apex-services-bom/apex-system-service/target/apex-system-service-*.jar 2>/dev/null | head -1)"
if [[ -z "${JAR_PATH}" || ! -f "${JAR_PATH}" ]]; then
    log_error "未找到 system-service 可执行 JAR"
    exit 1
fi

DB_URL="jdbc:mysql://127.0.0.1:${MYSQL_PORT}/apex_test?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false"
log_info "启动真实 apex-system-service（端口 ${BACKEND_PORT}）..."
JWT_SECRET="${JWT_SECRET}" SERVER_PORT="${BACKEND_PORT}" \
    DB_MASTER_URL="${DB_URL}" DB_MASTER_USERNAME=root DB_MASTER_PASSWORD=apex-root \
    DB_SLAVE_URL="${DB_URL}" DB_SLAVE_USERNAME=root DB_SLAVE_PASSWORD=apex-root \
    SECURITY_CONFIG_ENCRYPTION_KEY=01234567890123456789012345678901 \
    APEX_SECURITY_DATA_ENCRYPTION_KEY=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA= \
    SECURITY_ENCRYPTION_KEY=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA= \
    "${JAVA_BIN}" -jar "${JAR_PATH}" \
    --spring.data.redis.host=127.0.0.1 --spring.data.redis.port="${REDIS_PORT}" \
    --spring.flyway.enabled=true --spring.flyway.locations=classpath:db/migration/mysql \
    --spring.flyway.baseline-on-migrate=true >"${LOG_FILE}" 2>&1 &
SERVICE_PID=$!

READY=0
for _ in $(seq 1 90); do
    if ! kill -0 "${SERVICE_PID}" 2>/dev/null; then
        log_error "system-service 提前退出"
        exit 1
    fi
    CODE="$(curl -s -m 3 -o /dev/null -w '%{http_code}' "http://127.0.0.1:${BACKEND_PORT}/api/v1/auth/captcha" || true)"
    if [[ "${CODE}" == "200" ]]; then
        READY=1
        break
    fi
    sleep 2
done
if [[ "${READY}" != "1" ]]; then
    log_error "system-service 未在预期时间内就绪（端口 ${BACKEND_PORT}）"
    exit 1
fi

log_info "执行真实后端浏览器 E2E..."
cd "${WEB_DIR}"
VITE_API_PROXY_TARGET="http://127.0.0.1:${BACKEND_PORT}" \
    REAL_BACKEND_E2E=1 \
    REAL_BACKEND_BASE_URL="http://127.0.0.1:${BACKEND_PORT}" \
    REAL_BACKEND_JWT_SECRET="${JWT_SECRET}" \
    npx playwright test e2e/lowcode-real-backend.spec.ts --project=chromium --reporter=list
