# BE-090 构建档位标识覆盖面补齐方案

> 登记：2026-12-08 · 任务卡 [BE-090](../tasks/project-tasks.md) · 状态：待业主裁决 · R0/执笔：ZCode

## 1. 问题

`apex-build.properties` 只在 `apex-system` 模块的资源里（`apex-components-parent/apex-system/src/main/resources/apex-build.properties`），且依赖该模块在 `pom.xml` 里显式开启资源过滤（`filtering=true`）才能把 `@build.profile.id@` 替换为实际档位。

因此 8 个标准服务 JAR 里**只有 `apex-system-service` 能读到档位标识**（因为它嵌套依赖 `apex-system`），其余 7 个服务 JAR 都没有该文件。`verify-distribution.sh` 第 2 项「档位标识正确」实际只校验了 1/8，且如实打印了覆盖面。

**后果**：basic/standard/enterprise 三档包中，只有 `apex-system-service` 能自证档位，其余服务无法从包内容判断构建档位，校验脚本形同虚设。

## 2. 事实

| 项 | 实测证据 |
| --- | --- |
| 标识文件位置 | 仅 `apex-system/src/main/resources/apex-build.properties` |
| 生成机制 | Maven 资源过滤（`@build.profile.id@` → `basic/standard/enterprise`） |
| 触发条件 | 模块需在 `pom.xml` 显式开启 `<filtering>true</filtering>` |
| 覆盖面 | 8 个服务 JAR 中仅 `apex-system-service` 含（经 `BOOT-INF/lib/apex-system-*.jar`） |
| 校验现状 | `verify-distribution.sh` 第 2 项打印「8 个中 1 个读到」，并注明其余未校验 |

## 3. 候选方案

### 方案 A：apex-common 提供统一资源（推荐）

在 `apex-shared-parent/apex-common/src/main/resources/apex-build.properties` 放同一份模板，并在 `apex-common` 的 `pom.xml` 开启资源过滤。所有服务都依赖 `apex-common`，因此全部 JAR 都能读到。

- 新增 `apex-shared-parent/apex-common/src/main/resources/apex-build.properties`（内容同 system 的模板）
- `apex-shared-parent/apex-common/pom.xml` 的 `<build>` 里加 `<resources>` 配置（`<filtering>true</filtering>` + include `apex-build.properties`）
- 删除 `apex-system` 里那份重复的（避免两处维护）
- `verify-distribution.sh` 第 2 项改为「任一服务 JAR 读不到即不通过」（从「全部读不到才失败」收紧）

**优点**：一处定义、全服务生效；彻底关闭覆盖面缺口；与现有机制同构（仍是资源过滤）。
**代价**：需改 `apex-common` 的 `pom.xml` 和新增资源文件；任务卡把 `pom.xml` 列为禁止触碰，需业主授权。

### 方案 B：各服务模块各自生成

在 8 个运行模块各自的 `src/main/resources/` 放 `apex-build.properties` 并各自开启过滤。

**优点**：不动 `apex-common`。
**代价**：8 处重复维护（改模板要改 8 次）；仍要改 8 个 `pom.xml`；无收益。

### 方案 C：保持现状，仅如实披露

不改代码，`verify-distribution.sh` 第 2 项保持「如实打印覆盖面」，文档中明确写「仅 system-service 可自证」。

**优点**：零改动。
**代价**：校验项实际无效，交付物档位自证能力缺失。

## 4. 影响面

| 维度 | 方案 A | 方案 B | 方案 C |
| --- | --- | --- | --- |
| 改动范围 | apex-common（资源 + pom） | 8 个运行模块（资源 + pom） | 无 |
| 重复维护 | 无 | 8 处 | — |
| 校验有效性 | 全量 | 全量 | 1/8 |
| 需动 pom.xml | 是（1 处） | 是（8 处） | 否 |
| 与任务卡约束 | 需授权 | 需授权 | 不冲突 |

## 5. 建议

推荐 **方案 A**，因为：
- 一处定义、全服务生效，避免 8 处重复；
- 与现有机制同构，无新引入的构建逻辑；
- 彻底关闭「校验形同虚设」的缺口。

但**方案 C 可作为当前快照**：在业主授权动 `pom.xml` 之前，先如实披露覆盖面缺口（`verify-distribution.sh` 已如实打印），文档中注明「仅 system-service 可自证」。

请业主裁决：**A（apex-common 统一提供）**、**B（各服务各自生成）** 或 **C（保持现状仅披露）**。

## 6. 验收与回滚

- 验收：8 个服务 JAR 均能读到 `build.profile.id`；`verify-distribution.sh` 第 2 项改为「任一读不到即不通过」后仍通过；三档包（basic/standard/enterprise）各自档位正确
- 回滚：`git revert` 撤销资源与 pom 改动；`apex-system` 的原有资源与过滤配置保留不动（作为兜底）
