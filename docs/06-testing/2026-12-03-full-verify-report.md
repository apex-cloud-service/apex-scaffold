# 2026-12-03 全量验证报告（BE-083 收尾复验）

> 执行环境：macOS（Temurin JDK `21.0.13.0+9-tem` + mvnd `2.0.0-rc-3`，`scripts/build/init-build-env.sh` 固定；daemon 已先 `mvnd --stop` 清理）。
> 命令：`mvnd -T4 -B clean verify`（仓库根，分支 `dev`，基线 `abdc679d` + 本轮改动）。
> 报告快照（本地构建产物，不入库）：`target/reports/summary/test-report.md` 与 `test-summary.json`，由 `scripts/test/generate-test-report.sh` 生成。

## 1. 结论

| 项 | 结果 |
| --- | --- |
| 反应堆 | **45/45 项目 BUILD SUCCESS**（`Reactor Summary` 无 FAILURE；`Apex Scaffold 1.3.1` 总根起） |
| 总耗时 | 25:32 min (Wall Clock)，完成于 2026-12-03T14:39:39+08:00 |
| 测试汇总（XML 口径，`TestReportSummary` 解析 surefire + failsafe） | **单元 6310（0 失败 / 0 错误 / 15 跳过）+ 集成 413（0 失败 / 0 错误 / 19 跳过）= 6723 用例，0 失败 / 0 错误 / 34 跳过** |
| 退出码 | 0 |

## 2. 测试汇总

| 类别 | 总数 | 失败 | 错误 | 跳过 | 通过 |
| --- | ---: | ---: | ---: | ---: | ---: |
| 单元测试（Surefire） | 6310 | 0 | 0 | 15 | 6295 |
| 集成测试（Failsafe） | 413 | 0 | 0 | 19 | 394 |
| 合计 | 6723 | 0 | 0 | 34 | 6689 |

模块级明细见构建产物 `target/reports/summary/test-report.md`（含 45 模块逐项单元/集成计数与聚合 POM 标注）；单次构建的真实计数以该快照与本报告为准。

## 3. 环境依赖跳过明细（34 项，非缺陷）

| 模块 | 范围 | Skipped | 原因 |
| --- | --- | ---: | --- |
| apex-seata-spring-boot-starter | 集成 | 9 | 需真实 TC/双库环境的四模式端到端用例 |
| apex-infrastructure-messaging | 单元 + 集成 | 10 + 3 | 真实 RocketMQ 环境用例 |
| apex-integration | 单元 | 5 | 外部环境依赖用例 |
| apex-system | 集成 | 5 | 环境/TC 依赖用例 |
| apex-auth-service | 集成 | 1 | 环境/计时敏感用例 |
| apex-office-service | 集成 | 1 | 环境依赖用例 |

按治理要求：跳过仅代表报告中明确跳过的测试，不能推断未执行用例数量，不记为通过。

## 4. 已知存量告警（不阻断）

重复 testcase 告警 4 条（按 `tests` 属性计数，去重后一致）：`apex-system` 的 `BaseEntityTest` 四个嵌套套件 XML 中 `tests=2` 与 testcase 条目数 18 不一致。该告警与 [2026-11-22 全量验证报告](./2026-11-22-full-verify-report.md) 记录的同类告警口径一致，属已知存量，不影响失败/错误为 0 的结论。

## 5. 本轮改动与门禁关系

- 本轮（BE-083）生产代码改动仅 `pom.xml` 一处 XML 注释文字（“十个运行模块”→“11 个运行模块”），无逻辑/契约/迁移变更；其余为文档与 `scripts/governance/verify-docs.sh` 图表基线门槛更新（247/68 → 271/92，实测口径）。全量 verify 为对齐收尾复验门禁。
- 配套门禁结果：`verify-docs.sh --strict` 0 项、`check-doc-refs.sh` 0 项、`check-doc-layout.sh` 0 项、`check-doc-consistency.sh` 0 错误 0 警告、`check-doc-links.sh` 908 md + 17 HTML / 4161 链接 / **断裂 0**、`git diff --check` 干净。
- 任务卡：[BE-083](../tasks/project-tasks.md)；计划：[2026-12-03 文档/脚本/配置与代码实现对齐计划](../plans/2026-12-03-docs-config-code-alignment-plan.md)；变更记录：[2026-12-03-be083-docs-config-alignment.md](../records/2026-12-03-be083-docs-config-alignment.md)。
