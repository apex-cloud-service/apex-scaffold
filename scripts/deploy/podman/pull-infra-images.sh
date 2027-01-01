#!/usr/bin/env bash
# 用途：拉取基础设施镜像，网络失败最多重试四次。
# 作者：Apex Team
# 拉取基础设施镜像，网络失败最多重试四次。
# 容器引擎：podman（默认）| docker，经 CONTAINER_ENGINE 环境变量指定。
# 用法：CONTAINER_ENGINE=docker bash scripts/deploy/podman/pull-infra-images.sh
set -u
CONTAINER_ENGINE="${CONTAINER_ENGINE:-podman}"
case "${CONTAINER_ENGINE}" in
  podman|docker) ;;
  *)
    echo "[ERROR] 不支持的容器引擎: ${CONTAINER_ENGINE}（支持 podman / docker）" >&2
    exit 1
    ;;
esac
if ! command -v "${CONTAINER_ENGINE}" >/dev/null 2>&1; then
  echo "[ERROR] 未找到 ${CONTAINER_ENGINE}，请先安装" >&2
  exit 1
fi
IMAGES=(
  "docker.io/library/mysql:9.0"
  "docker.io/library/redis:7-alpine"
  "docker.io/nacos/nacos-server:v2.3.2"
  "docker.io/apache/rocketmq:5.3.1"
  "registry.cn-hangzhou.aliyuncs.com/zhengqing/sentinel-dashboard:1.8.2"
  "docker.io/openzipkin/zipkin:3.4"
  "docker.io/prom/prometheus:v2.53.0"
  "docker.io/grafana/grafana:11.1.0"
  "docker.io/prom/blackbox-exporter:v0.25.0"
)
MAX_RETRY=4
for img in "${IMAGES[@]}"; do
  if "${CONTAINER_ENGINE}" image inspect "${img}" >/dev/null 2>&1; then
    echo "[SKIP] ${img} 已存在"
    continue
  fi
  ok=0
  for ((i = 1; i <= MAX_RETRY; i++)); do
    echo "[PULL ${i}/${MAX_RETRY}] ${img} ..."
    if "${CONTAINER_ENGINE}" pull "${img}" >/dev/null 2>&1; then
      echo "[OK] ${img}"
      ok=1
      break
    fi
    echo "[RETRY ${i}] ${img} 失败，5s 后重试"
    sleep 5
  done
  if [ "${ok}" = "0" ]; then
    echo "[FAIL] ${img} 多次重试仍失败，请检查网络"
  fi
done
echo "===== 拉取完成 ====="
"${CONTAINER_ENGINE}" images --format "{{.Repository}}:{{.Tag}}"
