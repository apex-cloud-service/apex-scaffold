# CI/CD 集成说明 - Y2038 时间戳检查

本文档说明 Y2038 时间戳问题的自动检查机制及其与 CI/CD 的关系。

> **口径说明（2026-11-11 更新）**：当前 `.github/workflows/ci-cd.yml` 仅有
> `code-quality / unit-test / integration-test / build-image / release` 五个 job，
> 此前描述的独立 `database-check` job 与 `unit-test` 中的专项 ArchUnit 步骤
> **已不存在**；本文检查脚本与 ArchUnit 测试规则本身仍有效，但属**本地检查 +
> verify 门禁间接覆盖**，未在 CI 中单独接线。

## 集成概述

1. **数据库脚本检查**（本地脚本 `scripts/dev/check/check-flyway-timestamp-usage.sh`，当前未单独接入 CI）
2. **ArchUnit 架构测试**（`TimeFieldArchTest` 等，随 `mvnd verify` 全量测试执行）

## 集成详情

### 1. 数据库脚本检查任务（本地脚本）

**脚本位置**: `scripts/dev/check/check-flyway-timestamp-usage.sh`

**检查内容**：覆盖 system、auth、workflow、file、office、integration、knowledge 的 MySQL 迁移。对冻结的历史声明按文件计数；新列即使带 `DEFAULT CURRENT_TIMESTAMP` 也不能声明为 `TIMESTAMP`。SQL 函数和 PostgreSQL 的 `TIMESTAMP` 不在禁用范围。

```bash
bash scripts/dev/check/check-flyway-timestamp-usage.sh
```

脚本通过只代表没有新增 MySQL `TIMESTAMP` 声明。system 库另有终态校验入口（需在目标库环境执行，且应同时确认 V92 已删除五张旧表）：

```bash
APEX_DT_DB_HOST=127.0.0.1:3306 APEX_DT_DB_USER=root APEX_DT_DB_PASSWORD=*** \
  bash scripts/dev/check/check-flyway-timestamp-usage.sh --verify-system-columns apex_system
```

生产执行 system V92 前须跑只读前置核查（异常非零退出，不执行迁移）：

```bash
APEX_DT_DB_HOST=<host:port> APEX_DT_DB_USER=<user> APEX_DT_DB_PASSWORD=*** \
  bash scripts/dev/check/preflight-mysql-v92.sh --database apex_system --expect pending   # 升级前
APEX_DT_DB_HOST=<host:port> APEX_DT_DB_USER=<user> APEX_DT_DB_PASSWORD=*** \
  bash scripts/dev/check/preflight-mysql-v92.sh --database apex_system --expect applied  # 升级后
```

脚本检查会话时区、Flyway 历史、旧对象/时间列、旧数据留存、表规模、锁等待与长事务、复制延迟，并在结论中提示 V92 为 `DROP TABLE`、不可用 `git revert` 回滚数据。

自动化门禁由 `SystemV92ConvergenceIntegrationTest`（真实 MySQL 9 / PostgreSQL 15，覆盖 V91→V92 与空库直达）承担。上线前仍须从隔离库的 `information_schema.columns` 验证最终列类型，并对账应用与迁移会话的 `@@session.time_zone`、精度、默认值、自动更新时间和索引。auth V65 → V66 的检查与恢复边界见 [BE-078 规格](../specs/2026-12-01-be078-datetime-migration.md)。

### 2. ArchUnit 架构测试

**测试位置**: `apex-infrastructure-persistence/src/test/java/com/apex/scaffold/arch/TimeFieldArchTest.java`

**运行时机**:
- 随 `mvnd -T4 -B clean verify` 的 test 阶段全量执行（CI 的 `unit-test` job 同样会运行）

**检查内容**:
- 检查 PO 类和领域实体中的时间字段是否使用 `LocalDateTime`
- 检查是否存在使用 32 位整数存储时间戳的情况
- 验证时间字段命名规范

**本地单独执行**:
```bash
mvnd -B -pl :apex-infrastructure-persistence -am test -Dtest=TimeFieldArchTest
```

**测试规则**:

1. **PO 层时间字段检查** (`time_fields_in_po_must_use_local_date_time`)
   - 检查 `persistence.po` 包中的时间点字段
   - 强制使用 `LocalDateTime` 类型
   - 匹配字段名: `createTime`, `updateTime`, `deletedAt`, `expireAt`, `loginTime`, `callTime` 等

2. **领域层时间字段检查** (`entity_time_fields_must_use_local_date_time`)
   - 检查 `domain` 包中的时间点字段
   - 强制使用 `LocalDateTime` 类型
   - 确保领域模型与持久化模型一致

**测试报告**:
```
[INFO] Running com.apex.scaffold.arch.TimeFieldArchTest
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
```

### 3. 任务依赖关系

CI/CD 流水线的任务依赖关系（以 `.github/workflows/ci-cd.yml` 实际定义为准）:

```yaml
build-image:
  needs: [code-quality, unit-test, integration-test]

release:
  needs: [code-quality, unit-test, integration-test]
```

**依赖链**:
```
code-quality ─────┐
unit-test ────────┼──> build-image ──> Podman 镜像发布
integration-test ┘                   或
                                     release ──> GitHub Release
```

## 本地验证

在提交代码前,建议在本地运行以下检查:

### 检查 Flyway 脚本

```bash
# 进入项目根目录
cd /Users/work/apex-scaffold

# 运行数据库脚本检查
bash scripts/dev/check/check-flyway-timestamp-usage.sh
```

### 运行 ArchUnit 测试

```bash
# 运行所有架构测试
mvnd -pl :apex-infrastructure test -Dtest=*ArchTest

# 仅运行时间字段测试
mvnd -pl :apex-infrastructure test -Dtest=TimeFieldArchTest
```

## CI/CD 执行流程

### 提交到分支时

1. **代码质量检查** (code-quality)
   - 编译检查
   - Spotless 代码格式检查
   - PMD 静态分析

2. **单元测试** (unit-test)
   - 运行所有单元测试（含 ArchUnit 架构测试）
   - 上传测试报告和覆盖率

3. **集成测试** (integration-test)
   - 启动 MySQL 和 Redis 服务
   - 运行集成测试

4. **构建镜像** (build-image, 仅 master 分支)
   - 构建 JAR 包
   - 构建 Podman 镜像
   - 推送到镜像仓库

### Pull Request 时

PR 检查会自动运行以下任务:
- ✅ Code Quality Check
- ✅ Unit Tests (含 ArchUnit)
- ✅ Integration Tests

所有检查通过后,PR 才能合并；Flyway 脚本检查须在本地或按需手动执行。

## 常见问题

### Q1: 如果 Flyway 脚本检查发现问题怎么办?

**原因**: 新增或修改的 Flyway 脚本中使用了 `TIMESTAMP` 类型。

**解决方案**:
1. 查看 CI 日志中的错误详情
2. 将 `TIMESTAMP` 改为 `DATETIME`
3. 重新提交代码

**示例**:
```sql
-- ❌ 错误
client_secret_expires_at TIMESTAMP NULL

-- ✅ 正确
client_secret_expires_at DATETIME NULL
```

### Q2: 如果 ArchUnit 测试失败怎么办?

**原因**: 代码中存在不符合时间字段使用规范的情况。

**解决方案**:
1. 查看测试报告中的具体违规字段
2. 将时间点字段改为 `LocalDateTime` 类型
3. 确保字段命名符合规范

**示例**:
```java
// ❌ 错误: 使用 Long 存储时间点
private Long createTime;

// ✅ 正确: 使用 LocalDateTime
private LocalDateTime createTime;
```

### Q3: 如何跳过某些特殊情况?

**不推荐跳过检查!** 

如果确实存在特殊情况(如第三方库要求、遗留系统兼容等),可以:

1. **数据库脚本**: 在检查脚本中添加排除规则
2. **ArchUnit 测试**: 修改测试规则,添加例外条件

但必须在 PR 中说明跳过的原因,并经过团队审查。

### Q4: 如何查看检查结果?

**GitHub Actions 页面**:
1. 进入仓库 → Actions 标签页
2. 选择对应的工作流运行记录
3. 查看 `unit-test` 等任务的日志

**本地 Flyway 脚本检查**:
- 直接运行 `bash scripts/dev/check/check-flyway-timestamp-usage.sh` 查看输出

## 最佳实践

### 1. 提交前本地检查

```bash
# 完整的提交前检查流程
mvnd spotless:check                                          # 代码格式
bash scripts/dev/check/check-flyway-timestamp-usage.sh       # 数据库脚本
mvnd -pl :apex-infrastructure test -Dtest=TimeFieldArchTest   # 架构测试
mvnd -P basic clean test                                     # 单元测试
```

### 2. 新增 Flyway 脚本规范

创建新的 Flyway 迁移脚本时:

```sql
-- ✅ 推荐: MySQL 使用 DATETIME
CREATE TABLE example (
    id BIGINT PRIMARY KEY,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    expire_at DATETIME NULL
);

-- ❌ 禁止: MySQL 使用 TIMESTAMP
CREATE TABLE example (
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP  -- 会触发 CI 失败
);
```

### 3. Java 实体类规范

```java
// ✅ 推荐: 使用 LocalDateTime
@Data
@TableName("example")
public class ExamplePO extends BasePO {
    @TableField("create_time")
    private LocalDateTime createTime;
    
    @TableField("expire_at")
    private LocalDateTime expireAt;
}

// ❌ 禁止: 使用 Integer/Long 存储时间点
private Integer createTime;  // 会触发 ArchUnit 测试失败
private Long expireAt;       // 会触发 ArchUnit 测试失败
```

### 4. 时间字段命名规范

**时间点字段**(使用 LocalDateTime):
- `createTime`, `updateTime`, `deletedAt`
- `expireAt`, `expiredAt`
- `loginTime`, `logoutTime`
- `accessTime`, `heartbeatTime`
- `callTime`, `operationTime`
- `issuedAt`, `expiresAt`

**耗时字段**(使用 Long,表示毫秒数):
- `executionTime` (执行耗时)
- `duration` (持续时长)
- `elapsedTime` (经过时间)

## 维护说明

### 更新检查脚本

如果需要修改 Flyway 脚本检查逻辑:

1. 编辑 `scripts/dev/check/check-flyway-timestamp-usage.sh`
2. 在本地测试验证
3. 提交代码后自动应用到 CI/CD

### 更新 ArchUnit 规则

如果需要修改架构测试规则:

1. 编辑 `apex-infrastructure-persistence/src/test/java/com/apex/scaffold/arch/TimeFieldArchTest.java`
2. 本地运行测试验证
3. 提交代码后自动应用到 CI/CD

### 添加新的检查

如果需要添加新的时间字段相关检查:

1. 在 `scripts/dev/check/` 目录下创建新的检查脚本
2. 在 `.github/workflows/ci-cd.yml` 中添加新的检查步骤
3. 更新本文档

## 相关文档

- **开发规范**: [AGENTS.md#持久化、迁移与租户隔离](../../AGENTS.md#持久化迁移与租户隔离)
- **Y2038 分析报告**: [Y2038-timestamp-analysis-report.md](../_archive/trae-documents/Y2038-timestamp-analysis-report.md)
- **检查脚本**: [check-flyway-timestamp-usage.sh](../../scripts/dev/check/check-flyway-timestamp-usage.sh)
- **架构测试**: [TimeFieldArchTest.java](../../apex-shared-parent/apex-infrastructure-persistence/src/test/java/com/apex/scaffold/arch/TimeFieldArchTest.java)
- **CI/CD 配置**: [ci-cd.yml](../../.github/workflows/ci-cd.yml)

---

**文档版本**: 1.0.0  
**最后更新**: 2026-09-23  
**维护者**: Apex Scaffold Team
