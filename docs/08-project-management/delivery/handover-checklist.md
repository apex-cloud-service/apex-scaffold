# 交付交接清单

> **版本**: v1.1
> **核对日期**: 2026-12-19
> **基线提交**: `fbcb3635`（`dev`；本轮整改工作区增量验证，提交后由 R0 回填哈希；2026-10-30 建立时为 `b8e5733`）
> **维护者**: Apex Team

本文档是交付执行清单，分为交付前、交付中、交付后三段。每项必须打勾并填写执行人或证据，未完成项必须在“例外说明”中登记。

---

## 1. 交付前：产物与基线

### 1.1 版本与提交

- [ ] 工作区干净：`git status --porcelain` 无输出（R-08）
- [ ] 根 `pom.xml` 版本与计划交付版本一致
- [ ] 已打 Git 标签 `v<版本>`，标签指向交付提交
- [ ] `CHANGELOG.md` 已记录本次版本变更
- [ ] 所有数据库迁移已提交（R-01）
- [ ] `config/license/public.key` 与 `apex-shared-parent/apex-common/src/main/resources/license/public.key` 已入库（R-03）

### 1.2 构建

- [ ] 已执行 `source scripts/build/init-build-env.sh`
- [ ] `java -version` 为 `21.0.13.0+9-tem`
- [ ] `mvnd --version` 为 `2.0.0-rc-3`
- [ ] `mvnd -T4 -B clean verify` BUILD SUCCESS
- [ ] 测试 `Failures: 0 / Errors: 0`，跳过项已登记
- [ ] Spotless / PMD / JaCoCo 无阻断项
- [ ] `bash scripts/dev/apex-preflight.sh --commit` 无 FAIL
- [ ] 三档构建各生成一次产物并核对 `build.profile.id`

### 1.3 交付物

- [ ] 八个服务 JAR 齐全且每个模块唯一（网关 + 六个业务服务 + 只读查询聚合服务）
- [ ] 发布包已生成：`dist/apex-scaffold-<版本>-<档位>.zip`
- [ ] 包内无 `private.key`、无 `.env` 与 `*.env`（如 `config/office-platforms.env`）、无真实凭据
- [ ] 包内无 `apex-license-tools`、无 `scripts/license/`
- [ ] 包内公钥存在
- [ ] 包内含 `.env.example`、`SECURITY.md`、`NOTICE`、`charts/`
- [ ] 包内文档按白名单齐全（R-02）
- [ ] 包内无构建残渣
- [ ] SHA-256 校验和已生成
- [ ] `bash scripts/release/verify-distribution.sh dist/<交付包> <档位> --strict` 通过

### 1.4 数据库

- [ ] 七个业务域（system/auth/workflow/file/office/integration/knowledge；knowledge 为可选模块）MySQL/PostgreSQL 版本集合一致
- [ ] 空库可从头执行至最新版本
- [ ] 目标环境已执行到最新版本
- [ ] 迁移脚本无本地未提交修改

### 1.5 文档

- [ ] [交付范围与基线](./delivery-scope.md) 已更新至本次版本
- [ ] [需求追踪矩阵](./requirements-traceability.md) 状态与实际一致
- [ ] [风险登记册](./risk-register.md) 高等级风险已关闭或书面接受
- [ ] `bash scripts/ci/check-doc-links.sh` 零断链
- [ ] `bash scripts/ci/check-doc-consistency.sh` 通过
- [ ] `bash scripts/governance/verify-docs.sh --strict`、`check-doc-layout.sh --strict`、`check-doc-refs.sh --strict` 均 0 项
- [ ] 旧交付清单已标注历史或更新（R-09）

---

## 2. 交付中：客户环境

### 2.1 环境确认

- [ ] JDK 21 可用（客户侧运行只需 JRE 21）
- [ ] MySQL 8.x 或 PostgreSQL 已就绪，各业务域数据库已创建
- [ ] Redis 已就绪
- [ ] 可选组件按合同确认（Nacos / RocketMQ / XXL-JOB / Seata / 对象存储 / Keycloak / Meilisearch（知识库）/ EMQX（设备接入））
- [ ] 端口规划已确认（workflow 业务端口 8093，2026-11-07 起与 system 管理端口 8083 不再冲突，R-05 已消除）
- [ ] 域名与证书已准备
- [ ] 反向代理/负载均衡已配置，可信代理网段已确定

### 2.2 配置注入

- [ ] `JWT_SECRET` 已替换为随机强密钥（≥32 字节）
- [ ] 数据库账号密码已替换
- [ ] `REDIS_PASSWORD` 已替换
- [ ] `APEX_DATA_ENCRYPTION_KEY` 已生成并妥善保存
- [ ] `APEX_TRUSTED_PROXY_CIDRS` 已按实际代理网段配置
- [ ] CORS 允许来源已收敛到客户域名
- [ ] 启用 Seata 时 `SEATA_SECURITY_SECRET_KEY`、`SEATA_DB_PASSWORD`、`SEATA_CONSOLE_PASSWORD` 已替换
- [ ] License 文件已放置，`APEX_LICENSE_ENABLED` 与文件路径正确
- [ ] Nacos 关闭时网关 `lb://` 路由已改为明确 HTTP 地址

### 2.3 部署

- [ ] 数据库迁移执行成功
- [ ] 网关启动成功
- [ ] 六个业务服务与只读查询聚合服务启动成功
- [ ] 可选服务按需启动
- [ ] 各服务健康检查返回 UP
- [ ] 网关路由各域连通
- [ ] 管理端口不对外暴露

### 2.4 功能验收

- [ ] 按 [验收方案](./acceptance-plan.md) §4 逐项执行
- [ ] 登录、刷新、登出通过
- [ ] 权限与数据权限拦截通过
- [ ] 租户隔离通过
- [ ] 核心业务功能通过
- [ ] 审计日志可查询

### 2.5 运维接入

- [ ] Prometheus 抓取正常
- [ ] 告警规则加载，通知渠道可用
- [ ] Grafana 大盘可访问
- [ ] 日志采集与检索可用
- [ ] 备份任务已配置并首次执行成功
- [ ] 恢复演练完成
- [ ] 值班联系人已确认

---

## 3. 交付后：移交与收尾

### 3.1 资料移交

- [ ] 交付包与 SHA-256 已提供
- [ ] License 文件已提供（商业版）
- [ ] 部署与配置文档已提供
- [ ] 运维手册与值班 Runbook 已提供
- [ ] 验收记录已归档
- [ ] 已知问题清单已提供

### 3.2 知识转移

- [ ] 部署架构讲解完成
- [ ] 日常运维操作演示完成
- [ ] 故障处置流程讲解完成
- [ ] 备份恢复演示完成
- [ ] 升级与回滚流程讲解完成
- [ ] 客户问题反馈渠道已确认

### 3.3 收尾确认

- [ ] 验收项全部通过或有条件通过并书面记录
- [ ] 未验证项已书面披露
- [ ] 风险登记册状态已更新
- [ ] 本次交付记录归档至 [reports](../reports/)
- [ ] 交接双方签字确认

---

## 4. 交接记录表

| 项 | 内容 |
| --- | --- |
| 交付版本 | |
| Git 提交 / 标签 | |
| 构建环境 | JDK / mvnd |
| 构建时间 | |
| 档位 | |
| 交付包文件名 | |
| SHA-256 | |
| 测试统计 | Surefire / Failsafe / 跳过 |
| 未验证项 | |
| 已知问题 | |
| 交付方负责人 | |
| 接收方负责人 | |
| 交付日期 | |

---

## 5. 例外说明

记录任何未完成项、偏离项与其影响：

| 编号 | 未完成/偏离项 | 原因 | 影响 | 处理计划 | 接受人 |
| --- | --- | --- | --- | --- | --- |
| | | | | | |

---

## 6. 签收

| 角色 | 姓名 | 签字 | 日期 |
| --- | --- | --- | --- |
| 交付方技术负责人 | | | |
| 交付方产品负责人 | | | |
| 接收方技术负责人 | | | |
| 接收方运维负责人 | | | |

---

**维护者**: Apex Team
**适用**: 每次对客交付
