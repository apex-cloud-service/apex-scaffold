#!/usr/bin/env bash
# 用途：mvnd 包装器：依赖下载类失败自动重试一次（CI 专用）。
# 作者：Apex Team
# mvnd 包装器：依赖下载类失败自动重试一次（CI 专用）
#
# 背景
#   CI 上偶发 repo.maven.apache.org / 镜像站不可达或超时，表现为
#   "Could not transfer" / "failed to transfer" / "Could not find artifact" 等，
#   整条流水线因外部网络问题变红，只能人工重跑。
#   更麻烦的是 Maven 会把「上次解析失败」记在构件旁的 *.lastUpdated 里，
#   actions/cache 又把 ~/.m2 整个缓存下来，于是后续运行直接报
#   "This failure was cached in the local repository and resolution is not
#   reattempted"，重跑也不会真正重新请求。
#
# 行为
#   1. 正常执行 mvnd "$@"，输出原样透传；
#   2. 失败时检查输出是否匹配「网络/仓库」类特征：
#        · 匹配 → 等待 MVND_RETRY_DELAY_SECONDS 秒（默认 30，给 429/5xx 限流与瞬时故障冷却），
#          清除 ~/.m2/repository 下所有 *.lastUpdated，加 -U 重试一次；
#        · 不匹配 → 立即以原退出码失败。
#   3. 重试仍失败则以重试的退出码失败。
#   只对网络类失败重试，编译错误、测试失败、PMD/Spotless 违规都不会被重试，
#   因此不会掩盖真实问题，也不会把真实失败的时间翻倍。
#
# 用法
#   bash scripts/ci/run-mvnd.sh -T1 clean test jacoco:report -P basic
#   环境变量 MVND_BIN 可覆盖 mvnd 可执行文件（仅用于测试本脚本）。
set -uo pipefail

MVND_BIN="${MVND_BIN:-mvnd}"
MVND_RETRY_DELAY_SECONDS="${MVND_RETRY_DELAY_SECONDS:-30}"

# 依赖下载类失败特征。
# 判定原则：只认 Maven 解析阶段的报错措辞，不认裸的异常类名。
#   · 编译错误、测试断言失败、PMD/Spotless 违规都不匹配，因此不会被重试；
#   · 尤其不能用裸 ConnectException / Connection refused——本仓
#     CircuitBreakerRouteIntegrationTest 与 JobProxyTest 的断言消息里就含这些字样，
#     用裸类名会让真实断言失败被误判成网络问题、白跑一遍整个 integration job；
#     这里统一加 [ERROR] / WARNING 前缀或 Maven 专有措辞来锚定。
#   · 429 是 Maven Central / 镜像的限流，属于可重试的瞬时错误。
NET_PATTERN='\[ERROR\] Could not transfer|\[ERROR\] Failed to transfer|\[ERROR\] Could not find artifact|\[ERROR\] Could not resolve dependencies|Non-resolvable (parent )?POM|\[ERROR\] Failed to read artifact descriptor|HTTP Status: (429|5[0-9][0-9])|status code: (429|5[0-9][0-9])|Temporary failure in name resolution|Network is unreachable|UnknownHostException: (repo|maven|repo1)\.'

LOG=""
RC=0

run_once() {
  LOG="$(mktemp "${TMPDIR:-/tmp}/mvnd-run.XXXXXX")" || { RC=1; return 1; }
  # 用 tee 透传输出到日志；PIPESTATUS[0] 是 mvnd 的真实退出码
  "$MVND_BIN" "$@" 2>&1 | tee "$LOG"
  RC=${PIPESTATUS[0]}
  [ "$RC" -eq 0 ]
}

if run_once "$@"; then
  rm -f "$LOG"
  exit 0
fi

if ! grep -qE "$NET_PATTERN" "$LOG" 2>/dev/null; then
  echo "::error::失败原因不匹配依赖下载类特征，不重试（避免掩盖真实问题）"
  rm -f "$LOG"
  exit "$RC"
fi

echo "::warning::检测到依赖下载类失败，等待 ${MVND_RETRY_DELAY_SECONDS}s 后清除 *.lastUpdated 并用 -U 重试一次"
echo "--- 匹配到的特征 ---"
grep -oE "$NET_PATTERN" "$LOG" 2>/dev/null | sort -u | sed 's/^/  /'
if [ "${MVND_RETRY_DELAY_SECONDS}" -gt 0 ] 2>/dev/null; then
  sleep "${MVND_RETRY_DELAY_SECONDS}"
fi
find "${HOME}/.m2/repository" -name '*.lastUpdated' -delete 2>/dev/null || true
rm -f "$LOG"

if run_once -U "$@"; then
  echo "::notice::重试后成功（首次失败属仓库网络波动）"
  rm -f "$LOG"
  exit 0
fi

echo "::error::重试后仍失败，按真实失败处理"
rm -f "$LOG"
exit "$RC"
