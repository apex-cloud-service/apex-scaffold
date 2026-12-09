# 2026-12-08 OpenAPI 响应类型映射的泛型推断加固（BE-096）

## 1. 背景

推送 `be3192db`（BE-095）后，`master` 的 `CI/CD Pipeline` 中
`Build Podman Image (apex-integration-service)` 失败，其余 7 个镜像成功：

```
[ERROR] /app/apex-components-parent/apex-system/src/main/java/com/apex/scaffold/interfaces/config/OpenApiDocumentationCustomizer.java:[148,78]
        incompatible types: inference variable V has incompatible bounds
    equality constraints: java.lang.Class<com.apex.scaffold.application.dto.PermissionDTO>
    lower bounds: java.lang.Class<com.apex.scaffold.application.dto.RoleDTO>
```

第 148 行是 `RESPONSE_TYPES = Map.ofEntries(` 的起点，列 78 指向 `ofEntries`。

## 2. 关键事实与定位过程

| 观察 | 结论 |
| --- | --- |
| 同一 run 内 `apex-system-service`、`apex-gateway` 两个 job 编译同一份 `apex-system` 源码均成功 | 不是源码错误，也不是 JDK/档位不兼容 |
| `gh run rerun --failed` 重跑该 job → **成功** | **偶发**，非确定性失败 |
| 本地 `mvnd -pl :apex-system -P enterprise clean compile` 通过 | 本地环境不触发 |
| 本地 `mvn`（非 mvnd）同档位通过 | 不是 mvnd 与 mvn 的差异 |
| 在 CI 同版镜像 `maven:3.9-eclipse-temurin-21`（**JDK 21.0.12.1**，本地为 21.0.13）内 `mvn -P enterprise -pl :apex-system -am clean compile` 通过 | 不是 JDK 补丁版本差异 |
| `git show e0107cd9`（spotless 3 重排）对该文件的改动只在第 301、510 行 | 与本行无关，属基线既有代码 |

**根因**：`Map.ofEntries` 携带 61 个 `Map.entry` 时，每个 `Map.entry` 的 `V` 都要靠
「目标类型 `Map<String, Class<?>>` → `Map.Entry<String, Class<?>>`」传播下来才能确定。
条目数量大时 javac 的推断路径变长，在并发构建、不同推断顺序或缓存状态下会退化为
「按条目间的实际类型求最小上界」，于是 `Class<RoleDTO>` 与 `Class<PermissionDTO>`
互相约束，报 `incompatible bounds`。这类写法**能通过是运气，不是保证**。

## 3. 改动

`apex-components-parent/apex-system/src/main/java/com/apex/scaffold/interfaces/config/OpenApiDocumentationCustomizer.java`：

| 块 | 条目数 | 改动 |
| --- | ---: | --- |
| `JSON_REQUEST_TYPES` | 34 | `Map.entry(...)` → `Map.<String, Class<?>>entry(...)` |
| `RESPONSE_TYPES` | 61 | 同上 |
| `HEADER_PARAMETERS` | 1 | **不改**（类型是 `List<HeaderParameter>`，不是 `Class<?>`） |

共 95 处对称替换（+95 / −95），零语义变化：显式类型参数只是把原本要靠推断得出的
`V` 直接钉死，运行期行为完全相同（`Map` 内容、遍历顺序、`get` 结果均不变）。

## 4. 验证

| 检查 | 命令 | 结果 |
| --- | --- | --- |
| 本地编译（enterprise 档） | `mvnd -B -pl :apex-system -P enterprise clean compile` | BUILD SUCCESS |
| 格式 | `mvnd -B -pl :apex-system spotless:3.12.0:check` | 1157 文件 0 违规 |
| 模块测试 | `mvnd -B -pl :apex-system test` | **1826 用例 0 失败 0 错误** |
| CI 同版镜像（JDK 21.0.12.1） | 容器内 `mvn -B -o -DskipTests -P enterprise -pl :apex-system -am clean compile` | BUILD SUCCESS |
| 全量门禁 | `mvnd -T4 -B clean verify` | 见 §6 |

## 5. 为什么不只依赖「重跑就好」

重跑能过说明该失败是概率性的。但概率性失败会造成两个实际损失：

1. **发布可靠性**：每次 master 推送有概率有一个镜像失败，需要人工 `rerun`，
   发布流程不能无人值守（BE-082 曾出现同类「8 个镜像中随机一个失败」的现象）。
2. **误判成本**：失败信息指向 `apex-system` 的泛型错误，容易被当成真实代码缺陷去查，
   而实际上同一提交在别的 job 里能编译。

加显式类型参数把「靠推断」变成「写死」，从根上消除这个概率。

## 6. 全量门禁与 CI

| 检查 | 结果 |
| --- | --- |
| `mvnd -T4 -B clean verify` | **45 / 45 SUCCESS，0 FAILURE** |
| 测试用例 | **6729 个，0 失败 / 0 错误 / 34 跳过**（1384 份 surefire + failsafe XML） |
| `verify-docs.sh --strict` | 0 项问题 |
| `check-doc-links.sh` | 4495 链接 0 断裂 |
| `git diff --check` | 干净 |

**推送后 CI 实跑（`12220d4f`，修复生效的实证）**：

| 项 | 结果 |
| --- | --- |
| `dev` / `test` / `master` × 四工作流 | **12 / 12 全 success** |
| master `Build Podman Image` | **8 / 8 全 success**（含此前偶发失败的 `apex-integration-service`） |

## 7. 未验证项与复核状态

- **独立 R5 复核未完成**：本轮为执行者自查。
- **未做多次重复构建的统计验证**：只验证了单次构建通过，无法证明「偶发率为 0」；
  但显式类型参数使该处不再依赖推断，机理上不会再出现同类报错。
- **同类写法已扫描，无其他风险点**：全仓 main 源码中 `Map.ofEntries` 内 `Map.entry` ≥ 10 个的块共 3 处，
  目标类型均为具体类型、无通配符，不受同一机理影响：
  `BaiduImageModerationAdapter.SCENE_MAP`（36 个，`Map<Integer, String>`）、
  `DocSearchServer.CONTENT_TYPES`（24 个，`Map<String, String>`）、
  `CronExpression.MONTH_NAMES`（12 个）、`DAY_OF_WEEK_NAMES`（7 个），均为 `Map<String, Integer>`。
  通配符目标类型（`Class<?>`）只出现在本次已修的两个块。

## 8. 回滚方式

`git revert` 本笔提交。回滚后恢复为依赖推断的写法，偶发编译失败的概率随之回来，
但不会引入任何运行期差异。
