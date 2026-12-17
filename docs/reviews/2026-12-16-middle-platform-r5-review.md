# 独立 R5 复核记录：中台/DDD 模板化重构（W1/W2 + interfaces-enabled 真实化，2026-12-16）

> **复核对象**：后端仓 `apex-scaffold`（`dev @ 1e64c34fb609108f53055fe30638e403674dddc0` 未提交工作区）；前端仓 `apex-admin-web`（`dev @ 23c34b333e23fa2a329aa46102316e2ab63adbe7` 未提交工作区）。
> **复核方式**：按 `docs/specs/ai-agents/r5-reviewer.md` 角色卡，由**未参与执行的独立子代理**只读复核；执行体仅转录结论并整改，不改写 R5 判断。
> **复核时点**：后端快照 2026-12-16 13:03:33；前端快照 2026-12-16 13:00。

## 1. 结论

| 仓库 | 结论 | 必须修项摘要 |
| --- | --- | --- |
| 后端 `apex-scaffold` | **REQUEST_CHANGES** | ①交接包引用不存在的本评审文件；②日报提前宣称 R5 结论；③生成模板 `router.ftl` 缺 `GET /page` 的 `@RouterOperation`（SpringDoc 覆盖缺口）；④W1 迁移后活跃文档 22 处旧 `.java` 路径断链；⑤台账 #260/#268 未转义 `\|` 致表格列数损坏；⑥任务大盘无 W1/W2 任务卡（R0 补登） |
| 前端 `apex-admin-web` | **REQUEST_CHANGES** | ①`data/document` 的 `toggleStatus` 行操作无处理分支（归档/启用点击无效）；②文档编辑弹窗丢 `tags` 表单字段；③编辑未先拉详情回填（列表 DTO 缺 `content`）；④`select`/`switch` 新建默认值退化（document status 1→0、device-rule enabled true→false）；⑤`defaultPageSize` 首次翻页被 `Pagination` 内部 20 覆盖；⑥`check-arch-baseline.sh` 四层校验条件恒真；⑦基线 `pagesLines`/`indexInterfaces` 实测值不符与 `adr002InterfacesUnified` 自相矛盾；⑧交付记录 §1「零改动」范围声明过时、`docs/tasks/README.md` 引用不存在的评审文件；⑨台账 #193 表格竖线未转义；⑩三个名义测试（`document-migration`/`device-rule`/`types-reexport`）断言不实 |

## 2. 后端复核通过项（摘要）

- 治理脚本：`verify-docs.sh --strict` / `check-doc-refs.sh --strict` / `audit-backend-rules.sh --strict` / `check-service-data-ownership.sh --strict` 均 exit 0。
- 迁移完整性：旧删除 179 main 文件（178 Java + 1 `.gitkeep`），新落位缺失 0；规范包名后仅 17 文件有预期差异（import 重排、切点兼容双包、常量下沉）；main 源码无旧 `service.interfaces` 残留（仅 2 处带注释的双包切点）。
- `AGENTS.md` 附录 A 哈希 `2747ea02…` 一致；`mvnd -o -T2 -pl <11 变更模块> test-compile` exit 0；`apex-generator verify` BUILD SUCCESS；4 个 `*ComponentAutoConfigurationTest`、4 个 `*InterfacesSwitchContextTest`、`KnowledgeServiceSupportTest`/`KnowledgeHandlersUnitTest` 14/14 通过。
- 红线：`audit-backend-rules.sh` 0 阻断；无新增 `@Autowired`/`@Controller`/`BeanUtils`/手写 `LoggerFactory`。

## 3. 前端复核通过项（摘要）

- 红线 0 命中（无越权 Axios、无会话键直读、无 `ts-ignore`、全部 `<script setup lang="ts">`、迁移页均登记 `VIEW_REGISTRY`）。
- 治理六脚本 `--strict` 均 exit 0；`vue-tsc --noEmit` exit 0；`gen-schema-sample --check` exit 0；`check:registry` 51 项/65 视图；`vitest run` 80 文件/715 用例；`playwright test` 9 spec/24 用例；三个 selftest 10/7/8 通过。
- 工作区 88 项改动，`.zcode/plans/*.md` 均为指针文件（≤10 行），无产物（除已跟踪的 `reports/e2e/e2e-results.xml`）。

## 4. 整改（执行体修订）——复验结论：APPROVE_WITH_NITS（2026-12-16）

> 独立 R5 复验（绑定整改后快照 2026-12-16 15:18:27）：**APPROVE_WITH_NITS，无必须修项**；6 项非阻断建议修由执行体处理后见 `docs/records/2026-12-16-w2-generator-rewrite.md` §6。

**任务卡（执行体按业主 2026-12-16 授权代登，待主控追认）**：任务大盘已登记 **BE-112**（后端，`docs/tasks/project-tasks.md` 活跃表）与前端联动 **FE-037**；登记时状态「待复核」。**2026-12-16 续**：依据本记录复验结论 APPROVE_WITH_NITS（无必须修项，NITS 已处理），按业主直派代登先例将 BE-112 与 FE-037 由「待复核」置「已完成」，`### 2026-12-16 BE-112 执行租约` 补关闭行；执行体不自审自放。**业主 2026-12-16 在本会话确认关闭（追认）**，主控复核可调整。

见后端记录 `docs/records/2026-12-16-w2-generator-rewrite.md` §6 与前端执行记录 `docs/records/2026-12-14-middle-platform-review-delivery.md` §21（逐项整改证据与复验命令）。本记录结论以复验绑定为准。
