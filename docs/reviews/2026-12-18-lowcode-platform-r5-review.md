# 低代码平台运行期元数据（BE-114）执行体自检材料

- 日期：2026-12-18
- 对象：低代码平台运行期元数据（表单/页面 Schema）与工作流表单绑定后端改动（分支 `dev`，未提交工作区）
- 性质：**执行体自检清单，非独立 R5 结论**。按治理规范 §0.9 / 角色卡，R5 必须由未参与执行的独立上下文只读复核；本文件仅记录执行体自查项与待独立复核点，不得据此关闭任务。

## 1. 评审对象与版本

| 项 | 内容 |
| --- | --- |
| 仓库 / 分支 | 后端 `apex-scaffold` / `dev`（工作区，未提交） |
| 规格 | [2026-12-18-lowcode-platform-runtime-metadata.md](../specs/2026-12-18-lowcode-platform-runtime-metadata.md) |
| 交付记录 | [2026-12-18-lowcode-platform-delivery.md](../records/2026-12-18-lowcode-platform-delivery.md) |
| 任务卡 | BE-114（P1，待复核） |
| 变更模块 | `apex-system`、`apex-workflow`、`apex-workflow-service`（迁移） |

## 2. 检查清单（执行体自查）

### 2.1 架构分层（DDD）

- [x] 低代码域全部落在 `apex-system` 业务库 `com.apex.scaffold.{domain,infrastructure,application,interfaces}` 四层；未新建 Maven 模块、未改根 POM。
- [x] domain 层（`domain/model/lowcode`、`domain/repository`、`domain/model/exception`）不依赖 MyBatis-Plus、interfaces 或具体基础设施。
- [x] infrastructure 层实现仓储端口，依赖 domain 端口与 PO/Mapper，不反向依赖 interfaces。
- [x] application 层编排用例（`FormSchemaService`/`PageSchemaService`/`SchemaJsonValidator`），通过端口访问持久化。
- [x] interfaces 层仅做协议适配：`LowCodeRouter` + `FormSchemaHandler`/`PageSchemaHandler`（继承 `BaseHandler`），不堆积持久化或核心业务规则。
- [x] workflow 域 `formCode` 沿用既有 JdbcTemplate 四层结构，未引入跨库依赖（弱校验仅字符串 + 长度）。

### 2.2 编码红线（B1–B10）

- [x] B1：全部接口为 `RouterFunction` + `Handler`，返回 `Mono`/`Flux`，Handler 无 `.block()` / 手动 `.subscribe()`。
- [x] B2：未新增 `@Controller`/`@RestController`。
- [x] B3：全构造器注入（`@RequiredArgsConstructor`），无 `@Autowired`。
- [x] B4：Entity/PO/DTO/Query 使用 Lombok，无手写存取方法。
- [x] B5：Entity↔PO/VO 转换使用 MapStruct Converter/Assembler，无 `BeanUtils`、无手写逐字段拷贝。
- [x] B6：日志统一 `@Slf4j`，未新增 `LoggerFactory.getLogger()`。
- [x] B7：新增类/接口/枚举/常量/公开方法具备 Javadoc。
- [x] B8：Handler 带 `@Tag`/`@Operation`，DTO 字段带 `@Schema`；Router `@RouterOperations` 全覆盖（纳入 OpenAPI 覆盖测试）。
- [x] B9：构建使用 `source scripts/build/init-build-env.sh` 后的 JDK `21.0.13.0+9-tem` + `mvnd 2.0.0-rc-3`，未用系统 `mvn`、未改 `maven.repo.local`。
- [x] B10：未复制安全/数据源/缓存/消息/日志/调度框架到业务库；租户隔离沿用既有拦截器。

### 2.3 迁移与数据

- [x] V93/V94（system）与 V7（workflow-service）均为追加版本，未改写历史迁移；MySQL/PostgreSQL 成对且语义一致。
- [x] 表结构含 `tenant_id`、`version` 乐观锁、`deleted` 逻辑删除，唯一索引 `(tenant_id, code, deleted)`；MySQL `DATETIME` / PG `TIMESTAMP`。
- [x] V94 权限码/菜单幂等可重入（按 code/ID 防重），管理员绑定与套餐 JSON 同步，脚本头注释含用途/幂等/风险/checksum 提示。
- [x] 既有 `SystemV92ConvergenceIntegrationTest` 通过 `.target("92")` 固定验证范围，后续迁移由空库全链与双库迁移用例覆盖。

### 2.4 文档治理

- [x] 新增规格/记录/评审三篇文档落位 `docs/{specs,records,reviews}` 并登记对应 README 与 `docs/README.md`。
- [x] 未新增或删除图表（保持 SVG 271 / MMD 92 基线）。
- [x] 未修改/覆盖他人未提交文件（`MEMORY-CARD.md`、`docs/reference/ai-knowledge/{01,02,06,README}.md`）。
- [x] 记忆台账追加条目（append-only，含 `memory:` 标记）。

### 2.5 待独立复核点（R5 重点）

- [ ] 低代码 `SchemaJsonValidator` 白名单边界是否足以防止非预期 JSON 结构入库（含 `visibleWhen`、`validator`、`rules`、`options` 等嵌套节点）。
- [ ] 发布/下线状态流转与已发布不可删除/不可直接编辑的领域约束是否有竞态隐患（`version` 乐观锁返回 0 行的处理路径）。
- [ ] V94 套餐 JSON 重算逻辑在 MySQL/PostgreSQL 下的语法与语义差异、`sys_role_permission` 限定 `role_id=1 AND code='ADMIN'` 是否与既有 V91 做法一致。
- [ ] workflow `formCode` 弱校验的语义边界（null、空串、纯空白、超长）与 `updateDraft` 校验顺序是否符合预期。
- [ ] 全量 `clean verify` 结果与 Testcontainers 双库迁移测试在 `-T4` 下的稳定性（若出现并发容器失败需按规则单独重跑并记录）。

## 3. 结论与责任人

| 项 | 内容 |
| --- | --- |
| 执行体自检结论 | 自查项全部满足；待独立 R5 复核 |
| 独立复核结论 | **待独立 R5 复核（未出结论）** |
| 执行者 | 本轮执行体（Trae 会话） |
| 独立复核者 | 待指派独立上下文（不得由执行体自审自放） |
| R0 | 待主控确认任务卡 BE-114 与集成提交 |

## 4. 后续动作与任务 ID

1. 指派独立 R5 上下文按 §2.5 复核，产出独立结论；执行体不关闭 BE-114。
2. 构建与治理门禁真实结果见交付记录 [2026-12-18-lowcode-platform-delivery.md](../records/2026-12-18-lowcode-platform-delivery.md)。
3. 运行期全栈联调与真实容器端到端验证留待环境就绪后补测并追加记录。
