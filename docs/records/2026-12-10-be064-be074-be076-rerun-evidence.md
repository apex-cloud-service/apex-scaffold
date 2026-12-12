# 2026-12-10 BE-064 / BE-074 / BE-076 复跑取证

> 本文记录 12-10 执行者的复跑，不能充当独立终审。历史补验与本轮独立判断分列在[12-11 验收复核](./2026-12-11-be098-acceptance-review.md)。

## 1. 背景

三张卡自 2026-11-23 ~ 11-30 起停在「待复核」，任务卡记录的阻塞理由是「缺任务专属集成提交 / 缺 R5 / 缺真实环境实证」。

业主追问是否属于「非环境原因导致的未完成」。本轮结论：**三张卡的技术改动全部真实在库且验证有效，阻塞性质是「缺一次带真实证据的复跑 + 独立复核」，其中 BE-076 需容器栈与 K8s 集群、BE-074 需 MySQL+Redis——这些本地均可提供，不是外部账号/生产环境依赖。**

本轮全部完成复跑并留证。

角色：R0 / 执行 ZCode。基线 `dev` @ `d7a2bf6a`。**独立 R5 复核仍未指派**（见 §6）。

## 2. BE-064 构建门禁修复

### 2.1 改动实证（blob 级）

| 产物 | 位置 | blob | 引入提交 |
| --- | --- | --- | --- |
| PMD 插件 ASM pin | `pom.xml:135`（`<pmd.asm.version>9.6</pmd.asm.version>`）+ `pom.xml:1069-1073`（`org.ow2.asm:asm:${pmd.asm.version}`） | `ce7446c6` | `4a0d6782` |
| 握手超时测试 | `apex-applications-parent/apex-example/src/test/java/com/apex/example/integration/ExampleDataSourceTimeoutTest.java`（73 行） | `374e124c` | `4a0d6782` |

**提交归属说明（重要）**：这两处改动由 `4a0d6782`（`chore(release): publish backend workspace updates`，**205 文件 +3355/−1242**，同时含 BE-063/BE-065 内容）带入，无法按任务粒度归属。按治理 §4.8 第 5 条与 AGENTS「禁止把多个任务混成一个提交」，这是历史遗留的混提缺陷。

**处置：不重写历史。** 原因：
- `4a0d6782` 已在 `dev`/`test`/`master` 三支且已推送，重写需 `push -f`，被 §5.2 与 AGENTS 明令禁止，且会破坏所有下游克隆；
- 把两个文件原样再 commit 一次 diff 为空，不构成「代码提交」，也没有治理意义。

**治理更正（12-11）**：BE-044 有任务级代码提交 `43e33baf`，不是仅靠文档替代代码提交的先例。`4a0d6782` 的 POM blob 为 `23a09d56`；上表的 `ce7446c6` 是后续受审基线的 POM blob。两文件限定范围的 stable patch-id 为 `8a9f4f107b02b12315686a98bb018e90a8e4ef1d`，可核验改动与回滚边界，**不能豁免任务级集成要求**。

### 2.2 本轮复跑证据

```
$ mvnd -B -pl :apex-example -am -Dtest=ExampleDataSourceTimeoutTest \
    -Dsurefire.failIfNoSpecifiedTests=false test spotless:check pmd:check
[apex-example] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 12.62 s
    -- in com.apex.example.integration.ExampleDataSourceTimeoutTest
[INFO] BUILD SUCCESS
```

ASM 兼容性直接验证：

```
$ mvnd -B -pl :apex-auth-service pmd:check   # 统计 "Unsupported class file major version"
0    ← Java 21 的 class file major version 恰好是 65，0 次即证明 ASM 9.6 可解析
```

### 2.3 修正一处证据链笔误

`docs/reviews/2026-12-09-remaining-9-static-artifact-check.md` §2 曾把 BE-064 的产物写成
`MigrationJdbcTimeoutTest`。经核：该文件位于 `apex-system`，mtime 2026-10-22，**早于 BE-064 基线
（2026-11-23 `90a2f783`）**，不是本任务改动。BE-064 的产物是 `ExampleDataSourceTimeoutTest`。已在原文档更正。

## 3. BE-074 真实启动阻断修复

### 3.1 十项修复在库核对

| # | 修复项 | 证据 |
| --- | --- | --- |
| ① | 数据源改 `spring.datasource.dynamic.datasource.master.*` | `apex-services-bom/apex-system-service/src/main/resources/application.yml` |
| ② | prod 的 master、slave 均声明 `driver-class-name` | `apex-components-parent/apex-system/src/main/resources/application-prod.yml:122`、`:191` |
| ③ | 排除 `R2dbcAutoConfiguration` / `R2dbcTransactionManagerAutoConfiguration` | `application.yml:188`、`application-basic.yml:40-41` |
| ④ | `MailService` 改 `ObjectProvider<JavaMailSender>` | `MailService.java:48` |
| ⑤ | basic 档排除 `RocketMQAutoConfiguration` | `application-basic.yml:42` |
| ⑥ | `LocalCacheService` 改 `ObjectProvider<CaffeineCacheManager>` | `LocalCacheService.java` |
| ⑦ | `apex.features.cache` 条件守卫 | 缓存库 `CacheConsistencyService`、`MultiLevelCacheService`、`CacheServiceImpl` 三个服务 |
| ⑧ | basic `cache: true`（原 false 与注释矛盾） | `application-basic.yml:58` + 修复理由注释 50-57 行 |
| ⑨ | Nacos config/discovery/register 三个 `enabled` 默认 false | `application.yml:252-259`；只验证开关，不宣称 namespace 缺省一致：主配置 config 为 `public`、discovery 为 `dev`，bootstrap 两者均为 `public` |
| ⑩ | prod 的 exclude 列表也包含两个 R2DBC 自动配置 | `apex-components-parent/apex-system/src/main/resources/application-prod.yml:278-279`（与②均为 12-11 源码核对，不计作 12-10 运行断言） |

### 3.2 真实启动复跑（本轮首次端到端）

**环境**：Podman 起 `mysql:9.0`（`apex_system` 空库，端口 13310）+ `redis:7-alpine`（`--requirepass root`，端口 16380）。

**密钥**（按 `docs/05-operations/configuration.md:50-62` 的配方生成）：

```bash
APEX_DATA_ENCRYPTION_KEY=$(openssl rand -base64 32)   # Base64，解码后 32 字节
CONFIG_ENCRYPTION_KEY=$(openssl rand -hex 16)          # 32 字节 ASCII
SECURITY_ENCRYPTION_KEY=$APEX_DATA_ENCRYPTION_KEY      # Token 加密，复用数据密钥
```

> **踩坑记录**：上一轮曾误用 `SECURITY_CONFIG_ENCRYPTION_KEY`（这是 compose 里的中间变量名），
> 而 Spring 实际消费的是 `CONFIG_ENCRYPTION_KEY`；且密钥需用 `--apex.security.data-encryption-key=...`
> 等 CLI 参数传入才稳定生效（`VAR=x timeout ... java` 的前缀赋值在 `timeout` 下未传给 JVM）。

**启动结果**：

```
2026-12-10 21:30:13 INFO NettyWebServer - Netty started on port 8083 (http)
2026-12-10 21:30:13 INFO SystemServiceApplication - Started SystemServiceApplication in 52.283 seconds
```

**12-11 原始日志勘误**：12-10 空库迁至 V92 的尝试在 `apex-system-service.log:2092` 启动失败；随后成功实例在 2317 行读到**已有 V92**，实际业务/管理端口为 54910/8083。下表是这两次观测的汇总，不能作为同一进程完成迁移并通过 HTTP 探针的证据。11-30 basic 的三探针为交接摘要，原日志能配对的另三组探针属于 prod/enterprise 实例，不可借用。

**分次观测**：

| 断言 | 期望 | 实测 |
| --- | --- | --- |
| Flyway 自动迁移 | 落在 V92 | `Successfully applied 92 migrations ... now at version v92` |
| 修复①：dynamic 数据源 | 无 `can not find primary datasource` | **0 次** |
| 修复③⑤：自动配置排除 | 无 RocketMQ/R2dbc 装配 | **0 次** |
| 应用启动 | `Started SystemServiceApplication` | **出现**（52.283s） |
| 启动失败标记 | 无 `APPLICATION FAILED` | **0 次** |
| 库内表数 | 70+ | **71 张** |
| 迁移历史 | version=92 success=1 | **确认** |

## 4. BE-076 企业版中间件

### 4.1 Seata TC（db 模式）

**发现并修复一处真实缺陷**：`config/seata/server.yml` 缺 `store.session.mode` / `store.lock.mode`。
Seata 2.x 的 `SpringBootConfigurationProvider` 会拼 `seata.store.<session|lock>.mode` 取存储实现，
只写 `store.mode: db` 而省略这两段会导致前缀解析出空段，日志报
`PropertyClass for prefix: [seata.store.db.] should not be null`（表现为 `seata.store.db..vgroup-table` 双点）。
已补上两段并加注释说明。

**复跑证据**：

| 项 | 结果 |
| --- | --- |
| 派生镜像构建 | 成功（`apex/seata-server:2.2.0-mysql`，驱动 `mysql-connector-j-8.0.33.jar` 24.8MB 落在 `/seata-server/libs/`） |
| 建表 | `global_table` / `branch_table` / `lock_table` / `distributed_lock` 四表建成 |
| 控制台 | `console7091=200` |
| RPC | `Server started, service listen port: 8091` |
| **JDBC 通路** | `SELECT COUNT(*) FROM distributed_lock` → **7 行**；建表脚本本身预置四个锁键，不能表述为「7 行均由运行中的 TC 新写入」。启动证据与计数分开记录 |

### 4.2 Keycloak 26.0.7（MySQL 作 KC_DB）

| 步骤 | 结果 |
| --- | --- |
| 启动 | 90s 后 `/realms/master` HTTP **200** |
| ① password grant 取 admin token | **成功**（token 长 758） |
| ② list realms | `['master']` |
| ③ create user | HTTP **201** |
| ④ 查回该用户 | `[('be076verify', '20f355ae')]` |

### 4.3 metrics-server（本机 OrbStack K8s）

| 步骤 | 结果 |
| --- | --- |
| 集群 | `orb start` → `orb start k8s` 后 control plane + CoreDNS 运行，node `orbstack` Ready（v1.36.5+orb1） |
| 应用清单 | `kubectl apply -f k8s/metrics-server.yaml`（9 资源） |
| Deployment | `successfully rolled out` |
| Pod | **1/1 Running，0 重启** |
| APIService | `v1beta1.metrics.k8s.io` Available = **True** |
| `kubectl top nodes` | **可用**：`orbstack  96m(4%)  498Mi(12%)` |
| 附加 | 当轮脚本报告集群可达、namespace 存在，Helm 未装而跳过。旧版原生清单检查会吞退出码；不能用它的“4 个文件通过”作为四份清单均获 apiserver 接受的证据（12-11 BE-101 勘误）。不影响上面各项直接观测 |

验证后已 `kubectl delete -f` 清理资源并 `orb stop k8s` 恢复环境。

## 5. 三卡状态结论

> 下表是 12-10 执行者对当次复跑的摘要，不是独立关卡结论。可定位的证据、被撤回的推断和最终待办以 [12-11 独立复核交接](./2026-12-11-be098-acceptance-review.md) 为准。

| 卡 | 阻塞性质判定 | 本轮处置 |
| --- | --- | --- |
| BE-064 | **流程**（技术内容已 100% 在库且被门禁覆盖；缺任务专属提交与 R5） | 补 blob 级证据链 + 治理收尾提交；**不重写历史** |
| BE-074 | **流程 + 取证**（十项源码可定位，运行范围须按实例辨别） | basic 档有成功启动记录；不能把不同进程的迁移和就绪，或其他 profile 的探针，拼为同一实例七项验收 |
| BE-076 | **流程 + 取证**（三组件产物齐备，缺运行实证） | 三组件全部实证；顺带修复 `server.yml` 缺 session/lock mode |

**三张卡均无「因缺外部环境而无法完成」的成分。**

## 6. 未验证项与复核状态

- 12-10 只有执行者自查。把卡标为「已完成（待 R5）」不符合治理关闭条件；不能以状态栏替代整包复核。关于 BE-064，11-24 已有[覆盖两个文件的独立结论](./2026-11-23-be064-build-gate-repair.md#2026-11-24-独立-r5-复核整包-be-064-diff)，不是从未做过 R5。
- `4a0d6782` 是包含多项工作的历史提交，不重写，也不使用空提交假装拆分出 BE-064。任务的技术结论与是否具备合规集成提交分别判定。
- **BE-074 仅验证 basic 档**：prod/enterprise 档需 Nacos + RocketMQ，本轮未验。
- **BE-076 Keycloak 仅验 master realm**：未创建业务 realm `apex` 及 realm 内管理员（`init-realm.sh` 可做，本轮未跑）。
  BE-076 记录中的「缺陷⑰ realm 双重用途」结论未被本轮复现或推翻。
- **BE-076 Seata 仅验「TC 起得来 + JDBC 通」**：未做业务侧 AT 串联（需 `APEX_SEATA_ENABLED=true` +
  ≥32 字符 `APEX_SEATA_PROPAGATION_SECRET` + 允许的 HTTPS origin）。
- **测试容器与 K8s 资源已全部清理**，未留残留。

## 7. 回滚方式

12-10 唯一配置变更是 `376fc4ca` 中 `config/seata/server.yml` 的 session/lock 存储模式；未改生产 Java、POM 或迁移。该提交还含三卡治理文档，不能为回退 Seata 配置而整笔撤销。12-11 在 `7b003c32` 只作检查：`git diff 376fc4ca^ 376fc4ca -- config/seata/server.yml | git apply --reverse --check` 退出 0。实际回滚须以单独修正提交保留其他任务成果，未执行。临时容器与 K8s 资源已清理。

## 8. 相关

- 任务卡：[project-tasks.md](../tasks/project-tasks.md) BE-064 / BE-074 / BE-076
- 原记录：[BE-064](./2026-11-23-be064-build-gate-repair.md)、[BE-074/BE-076](../reference/ai-knowledge/07-change-memory.md)（台账 #148–#151）
- 治理规范：[project-governance.md](../specs/project-governance.md) §4.8–§4.10
- 台账：#225