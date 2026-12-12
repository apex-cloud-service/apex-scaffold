## Context
目标是消除 BE-038、099、064、074、076 的实际阻断，不靠改状态关卡。按已确认的选择：**只改工作区，不暂存、提交、推送；BE-074/076 分项验收，不撤后续任务仍依赖的行为。** 五卡串行登记写入范围，保留已有日报、其他改动及 worktree，不修改历史 Flyway 迁移。

### 1. BE-038：空绑定走已有业务错误
在 `OfficeCalendarService.resolvePlatformUserId` 修正 Reactor 对 NULL 的处理：查不到映射、`externalUserId` 为 NULL 或空白时，均返回已有的“未绑定平台账号”错误；有效映射仍传原平台 ID，不回退到系统用户 ID。在 `OfficeCalendarEventServiceTest` 固定实际租户、用户及发给平台的 ID，验证成功分支，以及拒绝时不调平台、不写库。HTTP 路径、响应结构和三方客户端不变。

### 2. BE-099：在数据库查询边界落实租户隔离
- 先在 `docs/specs/` 固定该卡的受信来源、数值范围及兼容边界。`/range` 和 `/upcoming` 共用 `CalendarEventRepositoryImpl.findByTimeRange`，无需改变这两个 HTTP 接口。参照 `DocumentTenant.requireCurrent`，订阅时仅读已认证的 Reactor Context，在进入 JDBC 前取得可无损表示的日历租户 ID；不接受请求头覆盖、ThreadLocal 兜底或 `default → 1` 之类的猜测。
- `CalendarEventMapper.selectByTimeRange` 用绑定参数将租户条件施加到**整个**原时间重叠表达式，保留逻辑删除、排序、边界及原有事件状态语义。创建路径在调用平台前做同口径校验，防止非规范数字别名继续被写成另一编码的 BIGINT。已有数据若有证据显示历史编码发生碰撞，不擅自归属或回填，不对该数据集宣称已安全迁移。
- 沿用 `DocumentInfoTenantQueryTest` 的上下文/零 Mapper 调用断言，用本轮自有的两个合成租户及真实 Mapper 验证同一时间窗返回各自的精确事件集合。覆盖缺失、空白、别名、溢出、合法空结果及时间边界；不读取现有用户数据，不用模拟的租户插件替 SQL 补条件。

### 3. BE-074/076：一次启动、一组证据
- 核验已有 `basic_tc.py`、basic 1.3.1 JAR、Seata SQL/YAML 的摘要和本机镜像缓存。在独占 Podman 时段用**新空库、临时 Redis、内部网络**运行既有夹具，不使用常驻数据库或对外发布端口。
- **BE-074：**同一个零重启的 system 实例，从空库完成 V92；管理口 health、liveness、readiness 各 `200/UP`，业务口 captcha 为 `200/code=0` 且必要字段非空。前后核对实例 ID、构件 SHA 和迁移状态，不记录验证码或密钥。回退采用已验证的九项组合，明确保留第⑦项缓存守卫，不称作十项无损整退。
- **BE-076：**对同一临时 `seata` 库记录建表后四个种子键、db 模式 TC 启动后的实际键集合和新增键，同时核对控制台、RPC、TC 身份和重启数。与此前 file 模式 AT 的两条通过证据分列。K8s 四份原生清单逐文件做真实 apiserver `--dry-run=server`，保存退出码和返回的资源名；只用专属本地集群及私有 `KUBECONFIG`。如需一次性 kind，先核实可执行文件来源和缓存节点镜像，仅创建并清理本轮的回环集群及所需 namespace；不启停共享 OrbStack、不改当前 context、不部署清单。没有可信隔离前置时明确记未验，不用离线结果代替。

### 4. BE-064：不动功能，按两文件历史归属复核
按你委托的取舍，采用对运行影响为零的方案：绑定 `4a0d6782` 中 POM 的 PMD 插件增量和握手测试，复核两端 blob、stable patch-id 与局部逆补丁 `--check`。把此限定归属及独立 R5 结论写入该卡；不追认其余 203 个文件，不造空提交、不重写历史，也不把委托选择写成对全仓治理的豁免。

### 5. 验证与交付
开工先跑仓库预检。加载固定 JDK/mvnd，先跑 office/office-service 定向用例与 `-pl :apex-office,:apex-office-service -am verify`，再串行跑 `mvnd -T1 -B clean verify`，分别从 Surefire/Failsafe XML 汇总。运行严格文档、引用、台账及后端红线检查和 `git diff --check`。由非执行者 R5 分卡复核，更新现有任务盘、记录、索引与 append-only 台账。**明确区分技术验收通过、仍缺运行证据和待集成；需要新集成提交的卡不会因工作区测试通过就标成已完成。**