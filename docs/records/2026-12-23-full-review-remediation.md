# 2026-12-23 前后端全量评审整改记录（B1–B5）

> 对应任务：`docs/tasks/project-tasks.md` BE-117；评审报告 [2026-12-23-full-repo-review.md](../reviews/2026-12-23-full-repo-review.md)；方案 [2026-12-23-full-repo-review-optimization-plan.md](../plans/2026-12-23-full-repo-review-optimization-plan.md)。

## 范围

后端 `apex-scaffold` 文档事实对齐、`.block()` 红线守卫、默认凭据加固、OpenAPI 快照刷新与低风险清理；前端配套整改记录见 `apex-admin-web/docs/records/2026-12-23-full-frontend-review-remediation.md`（FE-040）。

## 改动清单

| 批次 | 提交 | 内容 |
| --- | --- | --- |
| B2 | `1864d48e` | 新增评审报告与整改方案并登记索引；修复 `check-doc-links.sh` 23 条 `docs/archive/legacy` 断链（改行内代码保留原路径）；AI 知识快照 `apex.tenant.enabled` 缺省更正为 `true`；plans 索引 BE-044/084/087 收口为已完成；评审报告 R-04 误判按台账更正 |
| B1 | `3bcfaec2` | 删除 `SubscriptionService` 无调用的私有事件发布方法（2 处 `.block()` 死代码）；新增 `scripts/governance/block-allowlist.txt` 登记 20 文件 32 处后台/启动/消费/同步边界 `.block()`；`audit-backend-rules.sh` 新增第 1c 项未登记/超量 `.block()` 阻断；`AGENTS.md` 0.5 补充请求链禁 `.block()` 与白名单口径（附录 A 哈希不变） |
| B4 | `2d7144ac` | `start-local.sh` 凭据改为环境变量/`APEX_ENV_FILE` 显式加载，缺凭据退出，仅 `ALLOW_DEV_DEFAULTS=1` 豁免；Grafana/Kibana 密码改为 compose 强制变量，`.env.example` 补声明；6 篇运维文档去除 admin/admin 默认口令；k8s Secret 占位值经复核为既有 precheck fail-closed 设计无需改动 |
| B3 | `3d46b02e` | `archive-openapi.sh` 重新归档 `openapi-1.3.1-2d7144ac.*` 与 `openapi-latest.*`、更新 MANIFEST；`verify-docs.sh` 新增第 10 项 OpenAPI 归档版本与根 POM 版本一致性校验；清理工作区 `dist/` |
| B5 | `c20ad3c8` | `ConfigEncryptionCLI` Javadoc 明确独立 CLI 非 Spring Bean；`audit-backend-rules.sh` 第 6 项过滤 Lombok/record/enum/interface 合法载体；任务盘登记 BE-116（千行大类拆分，待规划） |

## 验证证据

| 命令 | 结果 |
| --- | --- |
| `bash scripts/governance/verify-docs.sh --strict` | 0 项问题（含新增第 10 项 OpenAPI 版本一致 OK） |
| `bash scripts/ci/check-doc-links.sh` | 1010 Markdown / 17 HTML，断裂 0，退出 0 |
| `bash scripts/governance/check-doc-refs.sh --strict` | 0 项（第 3 项仅 WARN，不阻断） |
| `bash scripts/governance/audit-backend-rules.sh --strict` | 0 阻断（含第 1c 项 `.block()` 白名单校验） |
| `mvnd -T4 -B -pl :apex-system -am test-compile` + `spotless:check` | 通过（B1 死代码清理后） |
| `mvnd -B -pl :apex-auth spotless:check` | 通过（B5 Javadoc 修改后） |
| `scripts/dev/openapi/archive-openapi.sh` | 退出 0（OpenApiExportTest BUILD SUCCESS，生成 1.3.1 快照） |
| `bash -n scripts/deploy/service/start-local.sh` + 缺凭据实测 | 语法通过；缺凭据退出并给出配置提示 |
| 附录 A 哈希 | `tail -n 306 AGENTS.md \| shasum -a 256` 保持 `2747ea02…` |
| `git tag v1.3.1` | 打在最终文档提交（tag message 记录范围） |

## 影响面

- 生产代码仅删除 `SubscriptionService` 中未被调用的私有方法与无用依赖，不改变任何接口、路由、租户或业务语义；其余批次为治理脚本、白名单、部署/监控模板、文档与快照。
- `audit-backend-rules.sh` 第 1c 项对新增未登记 `.block()` 阻断；`verify-docs.sh` 第 10 项要求版本变更同步刷新 OpenAPI 归档。

## 未验证项

- 未执行后端完整 `mvnd -T4 -B clean verify`（仅执行受影响模块 test-compile/spotless 与 OpenAPI 导出测试）；全量测试结论仍引用 `docs/06-testing/2026-12-19-full-verify-report.md`（6989 用例 0 失败）；
- B5/F4 千行大类与前端巨型 SFC 拆分按确认范围登记 BE-116、FE-041 后续迭代，本轮未改行为；
- 前端 E2E 浏览器矩阵仍仅 Chromium（FE-041）。

## 回滚方式

按批次提交分别 `git revert`：`1864d48e`（B2）、`3bcfaec2`（B1）、`2d7144ac`（B4）、`3d46b02e`（B3）、`c20ad3c8`（B5）及本记录提交；各批次独立，不涉及数据库迁移与接口契约。
