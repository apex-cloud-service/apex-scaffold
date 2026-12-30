# 双仓中台化零风险重构执行计划（BE-124）

> 方案：[2026-12-30 双仓中台化零风险重构方案](../specs/2026-12-30-two-repo-middle-platform-refactor.md)
> 前端执行清单：`apex-admin-web/docs/plans/2026-12-30-two-repo-middle-platform-refactor-frontend-execution-plan.md`
> 顺序：`W0 → W1 → W2 → W3 → W4 →（W5 按需）→ W6`；W7 不执行。

| 波次 | 范围 | 验证命令 | 回滚 |
| --- | --- | --- | --- |
| W0 | 两仓任务/方案登记；后端网关三配置源路由快照测试；前端 `VIEW_REGISTRY` 键/目标/历史别名快照测试 | `mvnd -T4 -B -pl :apex-gateway test`；前端 `npx vitest run src/router/__tests__` | 回退测试与文档提交 |
| W1 | 跨域内部契约矩阵与固定 JSON 样例测试；前端 `platform/contracts` 再导出与契约字段对拍脚本（白名单存量） | 后端受影响模块 `test`；前端契约脚本与 `vue-tsc` | 新增契约与测试均为增量，单独 revert |
| W2 | 前端 `platform/kernel` 会话/租户/权限/请求唯一入口并接到壳层/守卫/指令；后端内部端点 fail-closed 回归 | 后端 `apex-auth`/`apex-system` 相关测试；前端 `vitest` 路由/权限/请求用例 | 旧路径保留再导出；逐提交回退 |
| W3 | 后端 `LowcodeBoundaryArchTest` 固化低代码包边界；低代码已发布 schema 兼容样例测试 | `mvnd -T4 -B -pl :apex-system -am test` | 仅测试与文档，单独 revert |
| W4 | 前端按业务域拆分 `routes.ts`，`router/viewRegistry.ts` 聚合后替换 `dynamic.ts`；边界检查脚本与存量基线 | 前端 `vitest`/`check:registry`/边界脚本/`build` | 保留旧注册表测试基准，切换可回退 |
| W5 | 按需只读聚合/BFF；无满足准入条件的页面则不启动 | 按页面单独验收 | 前端切回原接口 |
| W6 | CI 接入契约/边界门禁；执行记录、文档索引与记忆台账；两仓回归与未验证项登记 | 后端 `verify-docs.sh --strict`、前端治理脚本、两仓完整门禁 | 门禁脚本与文档提交独立回退 |

## 约束

- 不改 URL、端口、数据库、Flyway、权限码、菜单组件名、响应序列化、雪花 ID 字符串化与部署拓扑。
- 不做物理拆仓/微前端；不新增运行时能力注册中心。
- 每波不改生产行为（W5 仅按需新增页面路径且不默认执行）。
