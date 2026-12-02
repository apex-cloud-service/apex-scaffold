# BE-081 SpringDoc 覆盖率整改规格（ConfigHandler 错误映射提取）

> 状态：已按业主指令执行（2026-12-02）；本规格对应提交 `5bea1c45` 的变更（契约门禁首次真实拦截后补登）。

## 1. 背景

BE-081 CI 红基线逐层清理中：spotless 清零（提交 `68902956`，台账 #167）后，code-quality 首次推进至 SpringDoc 注解覆盖率步骤并暴露既有违规——`ConfigHandler` 7 个 `public Mono<ServerResponse>` 方法仅 6 个带 `@Operation`（99% < 100% 门槛），缺失者为路由层错误映射辅助方法 `handleDetailError`。该方法非 HTTP 端点（由 `ConfigRouter` 在路由组合层 `onErrorResume` 引用），补 `@Operation` 会向 OpenAPI 文档注入虚假操作，属错误修法。

## 2. 目标

SpringDoc 覆盖率门禁恢复 100% 且语义诚实：端点类只承载端点方法，非端点的错误映射组件独立成类，门禁零放宽（不修改扫描脚本、不加排除项）。

## 3. 影响面（模块+接口+数据）

- 模块：仅 `apex-system`（interfaces 层）。
- 接口：HTTP 契约零变更——`GET /admin-api/v1/configs/{id}` 的响应、状态码、错误映射行为不变；`ConfigDetailErrorMapper` 为新增 `@Component`（非端点载体，不注册路由），`ConfigHandler` 删除非端点辅助方法后端点集合不变。
- 数据：无数据库、迁移、配置变更。
- 审计：错误映射仍发生在审计切面之外（路由组合层），`ConfigDetailRouteTest` 守护"404 + 失败审计记录 status=1"语义。

## 4. 兼容性

方法引用从 `handler::handleDetailError` 改为 `detailErrorMapper::handleDetailError`，仅影响 `ConfigRouter` 内部装配；无外部调用方、无 DTO/序列化变化、无网关路由变化。

## 5. 回滚方案

单提交 `git revert 5bea1c45` 即恢复原结构（helper 回到 ConfigHandler），回滚后 SpringDoc 门禁将再次失败（与整改前一致），无其他影响。

## 6. 验收标准

1. 本地 `check-springdoc-annotations-v2.sh`：Handler `@Operation` 缺失=0（516/516=100%）；✅ 已达成
2. `ConfigDetailRouteTest` 通过（404 + 失败审计语义守护）；✅ 已达成
3. `spotless:check` 全仓通过；✅ 已达成
4. CI code-quality job 推进过 SpringDoc 步骤且契约门禁放行；⏳ 待本轮推送验证
5. 独立 R5 复核（随 BE-081 其余项一并复核）。
