# BE-098 · 2026-12-11 未完成项验收复核

基线 `dev` `7b003c32`。ZCode 为本次唯一写者；检索、运行取证与独立 R5 分开，未改前端仓、已发布迁移、业务实现或运行配置。以下区分新实测、历史证据和发布前置。

排查起点为 6 张待复核、3 张「已完成但终审未做」和 17 张已搁置卡。搁置卡没有自动解冻：050/051/052/055/058/059/061/062 先要轮换窗口、契约或产品/安全决策；057 的写入超时已有 BE-065 的有界回归，075 的一刀切开关方案已被否定；043/049/053/054/056/063/065 有本地子项，但原排期或执行租约未恢复。它们不等于 17 个环境故障，也未算作本次完成。

## 门禁数字勘误

12-11 早间的 `mvnd -T1 -B clean verify` 是 **45/45 SUCCESS、37 分 21 秒**。旧台账 #229/#230 的 13592/68 已撤回：当时的统计命令对每一行 `Tests run:` 做正则求和，没有区分逐类结果和执行汇总，不能代表用例数。原控制台日志未保留，不能把该数字简单除二，也无法逐行核销它与 XML 的差额。按该轮留下的 `target/{surefire,failsafe}-reports/TEST-*.xml` 的 `testsuite` 根属性各加一次：

| 报告 | 文件 | tests | failures | errors | skipped（含在 tests 中） |
| --- | ---: | ---: | ---: | ---: | ---: |
| Surefire | 1335 | 6316 | 0 | 0 | 15 |
| Failsafe | 50 | 416 | 0 | 0 | 19 |
| 合计 | 1385 | 6732 | 0 | 0 | 34 |

这是**保留的 XML 口径**，不是控制台执行次数；未再相加模块汇总。同轮六个双库套件依次为 system 2、integration 2、gateway 3、workflow 8、office 4、knowledge 2，均零失败、错误和跳过。早间 `-T4` 的两个错误发生在 MySQL 容器启动/JDBC 就绪阶段；`-T1` 成功并不能证明 `-T4` 必现，未改并发门禁。`git ls-tree -r -z --name-only 7b003c32 docs` 按 `.md` 筛选为 878，12-11 日报已跟踪。

## BE-040：补上真正的持久化测试

[既有规格](../specs/2026-11-17-meta-field-fill.md)的 MF-3/MF-4 不依赖平台账号。`AuthMfaMigrationIntegrationTest` 操作 R2DBC 的 `mfa_config`，不能验证 MyBatis 写 `auth_mfa_config`、`auth_totp`。新增 `AuthAuditFillPersistenceTest` 在 H2 上扫描 auth 填充器和真实 Mapper；两张表均以 `NOT NULL` 且**无默认值**约束时间列。分别 insert 和 update 后，通过 JDBC 核对实际行中的创建、更新时间与 PO 一致。修正 auth 测试显示名和规格 §4，不改生产装配。

- `mvnd -T1 -B -pl :apex-auth -am -Dtest=AuthAuditFillPersistenceTest -Dsurefire.failIfNoSpecifiedTests=false test`：2/2 通过。仅在隔离副本去掉填充器的组件扫描，两个 insert 均报 `NULL not allowed for column "CREATED_AT"`（2 errors，非零退出）；恢复后 2/2 通过。
- `mvnd -T1 -B -pl :apex-auth -am clean verify`：首次被新文件的 Spotless 排版拦下；仅改格式后 11/11 SUCCESS，auth 1350 项、0 failures/errors/skips。指定测试的命令只用于定位，完整模块门禁未过滤测试。
- 台账 #51 的「未提交」是当时快照：原始实现提交 `5080efac`，office 的两类字段及更新修正见 `71561a5f`。不用改写旧台账，亦未据此更改多处理器装配策略。

## 办公任务：哪些能用本地证据验收

- **BE-037**：`CalendarClientContractTest` 新增上游 HTTP 成功但平台业务码非零的用例：经公开的日历详情方法断言收到业务异常，并保留上游码和消息。`-pl :apex-office -am -Dtest=CalendarClientContractTest -Dsurefire.failIfNoSpecifiedTests=false test spotless:check` 10/10；这是出站客户端契约测试，不是向真实平台创建日历。
- **BE-038**：映射表允许 `external_user_id` 为 NULL。隔离副本仅将 `OfficeCalendarEventServiceTest.createRejectsUnboundOrganizer` 的夹具由「无行」改为「本租户有行、平台 ID 为 NULL」，保留原业务错误断言。`-pl :apex-office -am -Dtest=OfficeCalendarEventServiceTest#createRejectsUnboundOrganizer -Dsurefire.failIfNoSpecifiedTests=false test` 得到 **1 failure**：`OfficeCalendarService.resolvePlatformUserId` 在过滤前用 `map` 产生 NULL，实际为 `NullPointerException`。该诊断未进入工作树，不是已修复的测试。应使空值进入已有未绑定业务错误路径，且不调用平台、不落库；本轮没有业务代码变更授权。
- **日历范围查询的租户边界**另行登记，不用 BE-036 的审批租户证明或 BE-039 的单租户 CRUD 证明覆盖它；只静态核对，没有读取其他租户数据。

### 原卡逐项终审（12-11，独立 R5）

| 卡 / 已集成代码 | 本轮证据与裁决 | 边界 |
| --- | --- | --- |
| BE-036 `3436123b`（原修复）、`102fa274`（审批响应） | `APPROVE_WITH_NITS`。隔离网关 18 个不同读取场景：普通业务身份 15 个 `200/0`、3 个 `403/403`；另用正常登录且具备对应读权限的平台身份验这 3 个，按角色合计 **18/18 `200/0`** | 初轮 13/18；修正审批枚举夹具后为上述结果。没有为消除这 3 个 403 给业务账号额外授权。运维报告 `UNKNOWN` 不是「全栈健康」 |
| BE-037 `1731b622` | `APPROVE`，含本轮新错误映射用例且 10/10 通过 | 原卡允许明确外部依赖；未做真实三方写入，新测试未集成 |
| BE-038 `12d7fdd4` | `REJECT`，空字段本地红测见上 | 能拒绝调用不代表错误类型符合契约 |
| BE-039 `cc3303e4` | `APPROVE`。真实登录、网关、office、MySQL；创建/详情/更新/范围/删除/删后范围全部 `200/0`，范围内目标由 1 变 0 | 出站为本机模拟飞书，不是供应商生产验收 |
| BE-040 `5080efac`、`71561a5f` | `APPROVE`。同一行创建时间 `07:22:05` 保持不变，更新列 `07:22:05 → :09 → :12`，逻辑删除 `0 → 0 → 1`。INSERT 摘要确认两列均在语句内；不能仅凭行值非空排除数据库默认值 | auth 两张表的 H2 补测和规格勘误尚未提交；未做真实 MFA 登录 |
| BE-078 后端 `773f59a4`、前端 `e70f1d2` | `APPROVE_WITH_NITS`，按原卡开发验收，不是生产放行 | 真实平台写入和生产库 V92 运维检查见下文 |

脱敏原始件位于本机 `apex-r4-XxvJV9/verified/public/`（`matrix-role-aware.jsonl`、`matrix.jsonl`、`calendar.jsonl`、`db.jsonl`、`outbound.jsonl`）。本轮可复跑材料 `r4-evidence.tgz` 的 SHA-256 为 `db229150ce6099cc14837d682db8f08523bc06faca28b0c12636adb810f9d188`；使用已存在的本地 JAR，已记录其哈希，未声称二进制内嵌 Git SHA。两个本轮 owner 容器复查均为 0，已清理私网及临时认证材料。只把脱敏数值入库。

## BE-078：按原始契约划界

后端 `773f59a4`、前端 `e70f1d2` 均在各自 `dev` 的历史中；不是缺前端仓。[原始规格](../specs/2026-12-01-be078-datetime-migration.md)要求关键网关链路，明确生产不在执行范围；[执行记录](./2026-12-01-be078-datetime-migration.md)记载了会话统计新旧字段同值、日志/监控读取、旧 OAuth2 路由退役、合入后前端 21/21，以及日历 GET 补验 `200/code=0`。POST 未绑定返回 400 是未验收的真实平台写入，不是 GET 失败；生产 V92 仍须在目标库核对备份、锁与复制延迟。上述为历史证据复核，不是本轮重新发布或运行生产迁移。

## BE-064 / BE-074 / BE-076：不要把历史补验和本次实跑混为一谈

基线整包独立 R5 对三卡分别为 `REJECT`（不是三处业务代码失败）。BE-064 技术内容可接受，缺任务级集成依据；BE-074 要求补四个 HTTP 响应的关联证据及十项逐项回滚；BE-076 要求区分原卡的代表业务流、独立 AT 与 db 模式，补可追溯实现与局部回滚，不能依赖吞错的集群脚本。下面保留基线裁决并分列后续证据；没有治理例外授权，不用空提交、整笔回退或重写历史关卡。

- BE-064：插件范围的 ASM 9.6 和数据源握手测试可追溯到 `4a0d6782`，两文件历史整包 R5 是 `APPROVE_WITH_NITS`。对 `git diff 4a0d6782^ 4a0d6782 -- pom.xml apex-applications-parent/apex-example/src/test/java/com/apex/example/integration/ExampleDataSourceTimeoutTest.java` 的局部逆补丁执行 `git apply --reverse --check` 退出 0，未修改文件。这不是单任务集成提交；不能撤回混提的其余改动或以空提交替代。
- BE-074：12-10 重新启动的是 basic 档；[11-30 交接 §4](./2026-11-30-be073-handover.md)另有三探针与验证码 200、prod/enterprise 的 92 条迁移和 health 200、网关直连/lb 路由实证。prod 配置在 **system 业务库资源**，本轮核对了主/从驱动及两项 R2DBC 排除，补入[原记录](./2026-12-10-be064-be074-be076-rerun-evidence.md)。
- BE-076：12-10 的证据为 TC 及锁表、Keycloak master realm 的 Admin REST、metrics-server。11-30 交接 §8 是另一批次：11 个 health、代表性网关业务、隔离双库 AT、业务 realm 同步及幂等。没有在生产开启 AT，本轮也未将默认跳过的 AT 测试算通过。`376fc4ca` 的 `config/seata/server.yml` 单文件逆补丁 `--check` 通过，不整笔回退其他任务文档。

### BE-076：补跑可选 AT，单列默认跳过与 db 模式

在基线的新副本设置 `APEX_SEATA_IT=true`，为测试提供专属、仅绑定回环地址的 MySQL；用 `-pl :apex-seata-spring-boot-starter -am` 定向执行 `SeataAtIntegrationTest,SeataAtHttpsIntegrationTest` 的 `integration-test failsafe:verify`，Maven 退出 0。Failsafe XML 分别为 **1/0/0/0（27.73 秒）**、**1/0/0/0（30.90 秒）**（tests/failures/errors/skipped）。这两项覆盖跨双库的 AT 提交与故障回滚，后一项还经过独立 JVM 和 HTTPS。夹具启动的是 **file 模式 TC**，不是 Compose 的 db 模式；专属 MySQL 已核对零残留。

11 服务代表流的部署范围与本卡不能用一个 revert 还原：`4bf696a3` 新增 TC 文件、原生/Chart metrics-server 并改 Compose；`3444bc26` 后续修改两份 metrics-server 清单。不撤 BE-073 的部署、HPA 或 BE-077 的租户修复，不卸载共享集群的 APIService。`1ad9eda0` 包含 HTTPS AT 测试及历史交接，`d253b8ed` 含配置删除审计测试；这些提交不能整笔退回。这里只实证了 `server.yml` 两段增量可逆，未声称整卡无损回滚。

11 服务代表业务流、业务 realm 首次导入两条及再次同步跳过两条，见已入 `dev` 的 `1ad9eda0` 对应交接 §8；这是可追溯的历史记录，无新逐请求回执。**续租前的记录：** db 模式四条种子与既有「启动后七行」不是同一轮前后快照。当时仅离线核对了 basic JAR（SHA-256 `f2e5caefcbfe3bd620815db75b83074eba7da98f5a0a5f3dc5ea825f99169def`）与复跑素材，**未启动用于采集 basic 四响应或 TC db 锁差值的实例**，未把可执行脚本当作实测。

### BE-074：十项回滚归属（基线 `7b003c32`）

| 原项 | 来源 / 逆向范围 |
| --- | --- |
| ①、③、⑤、⑧、⑨ | `4bf696a3` 的 system-service 主/basic 配置，仅 dynamic 主库、两项 R2DBC 排除、basic MQ 排除、basic 缓存、Nacos 开关及 discovery namespace。③⑤共用 basic 列表，只处理一次。端口、Flyway 和 bootstrap 不撤 |
| ②、⑩ | `d253b8ed` 的 system 业务库 prod 配置：主/从驱动及 R2DBC 排除，保留 Zipkin 和原连接参数 |
| ④ | `d253b8ed` 的 `MailService` 构造器与专属装配测试须和 `009dafc9` 的 `ChuanglanSmsConfig` 调用点配对；`4bedcf0f` 仅取参数注释，不撤 auth 发送器替身 |
| ⑥ | `d253b8ed` 的 `LocalCacheService` provider 与五个测试构造点配对：`LocalCacheServiceTest`、`MultiLevelCacheServiceIntegrationTest`、`UnifiedAuthorizationServiceIntegrationTest`、`RealRedisCacheIntegrationTest`、`DualServiceAuthorizationIntegrationTest`。保留该类自身的开关 |
| ⑦ | `d253b8ed` 给 `CacheConsistencyService`、`MultiLevelCacheService`、`CacheServiceImpl` 增加的三个守卫已被后继 NoOp 装配依赖（`626f1ea0`、`7748370b`、`67fae332`）。不能为撤原卡而一并撤后续契约 |

独立临时克隆中，**不含⑦的九项组合**共 12 个路径，逆补丁检查及应用成功，stable patch-id `ae4938c7a4624bd2f1e9ce2166062cc60524a64e`，候选树 `8843b1bfa93e42cdf1c00bdc18301a100ac027f3`。`-pl :apex-system-service,:apex-auth-service -am clean test-compile` **20/20**；保留的缓存测试 **7/7**。这不是九项分别可上线，更不是旧配置运行验收。仅撤⑦时，`CacheDisabledFallbackTest` 2 项中 **1 失败**；恢复后 **2/2 通过**。没有在业务仓应用逆补丁。逐 hunk 的 `card-origin.hunks` 及 `card-subset.patchids` 对应上面基线，位于本次本机 `be074-r4.jKMU6ac3` 证据目录。

## BE-090：三档实际 JAR

基线 `7b003c32`，按 `scripts/release/release.sh` 的八个服务坐标，在独立本地副本逐档执行 `mvnd -T1 -B -o -P<档位> -pl <八服务> -am -DskipTests clean package`。逐个打开可执行 JAR，再打开唯一的 `BOOT-INF/lib/apex-common-1.3.1.jar!/apex-build.properties`，不是抽查源码或单独的 common 构件。

| 档位 | system / auth / workflow / office / file / integration / aggregation / gateway | `build.version` |
| --- | --- | --- |
| basic | 8/8 为 `basic` | 全为 `1.3.1` |
| standard | 8/8 为 `standard` | 全为 `1.3.1` |
| enterprise | 8/8 为 `enterprise` | 全为 `1.3.1` |

R0 另用 ZIP 读取器复读了全部 24 件。此处 `-DskipTests` 仅用于产出并检验构件，不作为测试、完整交付包或运行验证。

## BE-100：错档时不再同时打印“与预期一致”

`scripts/release/verify-distribution.sh` 第 2 项原先能返回失败，但只要每个 JAR 都读到标识，就会打印全部一致。现在仅在 `check2_ok=1` 时打印成功提示；退出语义没有改变。`bash -n` 通过，三个隔离合成包用 `--strict` 分别得到：正确档位 10/10、exit 0；一个错档 9/10、exit 1；一个缺标识 9/10、exit 1。后两种均不再出现一致提示。未参与实现的 R5 另跑 `bash -n` 与三份夹具，结论 `APPROVE`，无必修项。未发布包或创建标签。

## BE-101：修正集群检查假绿

原脚本把四个文件放在一个 `-f` 后并忽略非零状态，只识别 `Error from server` 文本；Helm 渲染错误也能落到末尾成功。现逐份用 `kubectl apply --dry-run=server -f <file> -o name` 检查，缺清单、无资源输出、渲染失败或命令被拒均非零。没有可用集群仍明确输出「未验证」，不解释为服务端接受。离线 `bash scripts/test/test-check-k8s-cluster.sh` 七个场景退出分别为 0/1/1/1/1/0/1；同一回归在旧脚本上失败。真实 `orbstack` 上下文此时连接被拒，没有对共享集群部署资源。独立 R5 另以同一模拟拒绝返回 `19`：旧脚本退出 0 且打印通过，新脚本退出 1。**BE-101 `APPROVE`**；这不是对 BE-076 整卡或真实 apiserver 的批准。

## 本轮全仓复验

第一次在隔离副本运行 `mvnd -T1 -B clean verify` 时 18 个模块成功，`apex-system` 因 Ryuk 无法把 **macOS 主机 socket 路径**挂载进 rootless Podman VM 而失败（13 个容器初始化错误，非迁移断言失败）。保持 `DOCKER_HOST` 指向宿主机 socket，同时将 `TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE` 设为 `podman machine ssh 'readlink -f /var/run/docker.sock'` 实测的 VM 内 socket 后，system 双库测试 2/2 通过。未禁用 Ryuk，未改测试超时、生产配置或迁移。

同一隔离副本重新从零跑完整 `mvnd -T1 -B clean verify`：**45/45 SUCCESS，22 分 52 秒，exit 0**。逐份 XML：Surefire 1336 份/6319 项（15 跳过），Failsafe 50 份/416 项（19 跳过），**合计 6735 项，0 失败、0 错误、34 跳过**。与早间 6732 相差的 3 项为本轮新增测试。默认门禁中有条件的 AT 用例仍按跳过统计；单独启用的验证不叠加到此总数。新增 K8s 脚本另以离线回归和独立 R5 验证，不借用 Java 反应堆证明 apiserver 接受。

## 交接状态与回滚

终验：`verify-docs.sh --strict`、`check-doc-refs.sh --strict`、`check-doc-layout.sh --strict` 皆为 0 项，后端红线检查无阻断；全仓 976 个 Markdown、17 个 HTML、4565 条链接，0 断链。`git diff --check` 通过；以临时 Git 索引验证记忆同步为 0 项，实际暂存区为空。并发产生的日报改动未纳入临时索引，未覆盖。

独立终审认可办公六卡的逐卡记录，并以 `APPROVE_WITH_NITS` 接受 BE-064/074/076 作为**未关闭**任务交接（不批准原卡关闭）。R0 在工作区任务盘回填已集成且达到原卡条件的 BE-036、039、078。BE-037、040 新增测试及 BE-100、101 脚本已获技术批准，因本轮没有集成提交，仍待集成；BE-098 记录亦未提交。BE-038 的红测和 BE-099 的静态隔离问题均未用生产代码改动掩盖。

### 续租后的五卡修复与实测

本轮只改工作区，不暂存、不提交；以 [五卡工作区修复计划](../plans/2026-12-11-five-card-workspace-repair.md) 续租。用户已确认 BE-074/076 分项验收并保留后继任务依赖。

| 项目 | 本轮实测与边界 |
| --- | --- |
| BE-038 | NULL、空白和无绑定使用原业务错误；按事件先验归属再判断状态或发请求，有效绑定原样传平台 ID。可信租户下未知平台仍保持旧错误。独立隔离定向服务测试 21/21，全绿；不声称真实第三方创建。 |
| BE-099 | range/upcoming 共用绑定租户的查询，效力覆盖整个时间重叠判断；无效编码在数据库前拒绝。真实 Mapper 13/13，覆盖两租户、时间边界、逻辑删除、合法空列表和完整合成实体的匹配租户写入。两卡获独立 R5 `APPROVE`；`mvnd -T1 -B -pl :apex-office,:apex-office-service -am verify` 13/13 成功（10:06）。不是会议室预约全链路或存量数据归属验收；另登记存量预约问题 BE-102。 |
| BE-064 | 仅两路径历史归属获独立 R5 `APPROVE`；stable patch-id 复算一致，局部逆向 `--check` 为 0，POM 与握手源码未变。只认可限定工作区交接，不追认其余 203 个文件、不构成新集成。 |
| BE-076 db TC | 同一次启动、零重启、控制台 HTTP 200、RPC 可达。Seata 2.2.0 源码中 `UNDO_LOG_DELAY_DELETE_PERIOD` 为 180000 毫秒；第一次 95 秒观察 4→6 未达到验收，保留原结果。等待默认调度再跑，四条种子保留并新增 `Committing`、`Rollbacking`、`UndologDelete`，4→7；未开启业务 AT，专属容器、网络和临时材料已清理。 |
| BE-076 原生清单 | 独立回环 kind API server 分别接受 37 项部署清单、11 项 PDB、4 项网络策略、9 项 metrics-server，均退出 0，按资源名计数。初轮夹具把 RBAC 资源名的合法冒号误判为失败，修正核对后重跑。原闭环拒绝结论仍为历史；用户后来批准分项验收。R5 已对本次 db TC、四份清单与指定保留项给出 `APPROVE_WITH_NITS`，不等同整卡集成或生产放行。仅服务端 dry-run，无清单部署；私有 kubeconfig、节点均已清理。 |
| BE-074 构件 | 原 basic 包和仅迁移认证回调的第一候选分别在 Advice、监控采集器处缺类退出；均已实际迁至 V92，不计为启动通过。用户授权的收口范围见[规格](../specs/2026-12-11-be074-basic-sentinel-archive.md)。认证限流与 Advice 的定向验证 53/53，通过的只是 Sentinel 实际回调查找/调用逻辑及错误语义，不等同正式 HTTP 限流联调。后续隔离规则读取后，完整档规则/监控 Handler 的定向验证 4/4。 |
| BE-074 同实例实测 | 最终 `-Pbasic` 1.3.1 JAR SHA-256 `2073467663cef4a495a54ac428aef69dc4a040a2fe758824b18413e575fa208b`。空库、隔离 Redis 与同一零重启的 system：92 条迁移执行成功（V92 成功记录恰一条）；health/liveness/readiness 均 200/UP；captcha 200/code=0、ID 和图片非空。登录/刷新对同一实例的无效 JSON 均 HTTP 400 / code 400 / JSON，msg/traceId 存在、data 空。未调用真实认证渠道；专属实例与网络已清理。 |
| BE-074 指标与回退 | 用同一个 basic 包中的真实运行依赖调用 `MonitorMetricsCollector.governance()`：Sentinel `enabled=false`、四类规则空，注入的非 Sentinel 计数 `3` 原样读出。该检查不经过 HTTP，不冒认为权限接口联调。回退仅限本次 optional 类型隔离和 basic 裁剪，不撤第⑦项；完整档 Sentinel 规则使用非空规则验证字段和标签保持。独立 R5 `APPROVE_WITH_NITS`。新增十路径增量 `git apply --reverse --check` 退出 0，stable patch-id `ca6b8c38e14f07ec60acdadc89bee3921262f9c8`，未执行回退；历史九项的演练与本次新增增量分开。 |

构件回归另计：basic 确认系统服务与 example 可执行包、boot-all 薄包及其运行依赖树均未引入 Sentinel。basic 定向 3 项单测及 1 项 Failsafe 归档测试全部通过；另以 `-Pbasic -pl :apex-system-service -am test spotless:check` 不筛选单测，BUILD SUCCESS（4 分 57 秒）。enterprise 用同样的可选类型隔离代码重新打包，57 项定向单测、1 项实际归档测试全部通过；另以 `-Penterprise -pl :apex-system-service -am clean test spotless:check` 不筛选单测，BUILD SUCCESS（6 分 04 秒）。standard 和 enterprise 两份实际包的 395 个运行依赖文件名清单和两处 Advice 字节都与各自基线一致。构件比对不等同于部署验收。

**续租终验：**在隔离副本以固定 JDK 21/mvnd 运行 `mvnd -T1 -B clean verify`，反应堆 **45/45 BUILD SUCCESS**，31 分 41 秒。Surefire XML 汇总 6,348 项，Failsafe XML 汇总 417 项；合计 **6,765 项、0 失败、0 错误、34 跳过（含在总数）**。实际归档测试 1/1，日历服务 21/21、真实 Mapper 13/13；认证回调 2/2、监控规则 1/1。日志为本机 `apex-fivecards-0cn_ftkx/final-full.log`。本次经过完整标准档门禁；basic/enterprise 的定向验收和运行边界按上文，不将其写作生产部署。五卡按工作区交付留在待复核，未暂存、提交、推送或改动历史迁移；原有其他工作区内容保留。
