<!--
感谢提交 Pull Request！请在合并前完成以下检查清单。
规则依据：仓库根 AGENTS.md 与 docs/specs/project-governance.md。
-->

## 变更信息

- 任务卡编号：BE-____（在 `docs/tasks/project-tasks.md` 登记；纯机械改动写「无」并说明原因）
- 变更类型（勾选一项，一次提交只做一类改动）：
  - [ ] Bug 修复
  - [ ] 新功能
  - [ ] 重构
  - [ ] 文档更新
  - [ ] 构建、脚本或 CI
  - [ ] 其他（请说明）：

## 变更说明

<!-- 简要描述本次变更的目的和内容 -->

## 接口文档检查清单（新增或修改 HTTP 接口时必填）

- [ ] 路由经 `RouterFunction` 注册，Handler 返回 `Mono` / `Flux`，未新增 `@Controller` / `@RestController`
- [ ] Router 的 `@RouterOperation` / `@RouterOperations` 与实际路径、方法、参数一致，并绑定了 `operation`
- [ ] Handler 方法有 `@Tag` / `@Operation`；`@Operation.operationId` 与 Router 声明一致
- [ ] DTO 类与字段有 `@Schema`；请求体、查询参数、路径参数与响应类型在文档中可见
- [ ] SSE、文件上传、文件下载接口的媒体类型声明正确
- [ ] system 模块走集中式文档配置（`RouterOpenApiConfig`、`OpenApiDocumentationCustomizer`）的接口已在对应位置登记
- [ ] Handler 方法已补充 Javadoc（`@param`、`@return`）
- [ ] `RouterOpenApiCoverageTest` 全部通过

## 编码约束

- [ ] 依赖注入使用构造器注入（可用 `@RequiredArgsConstructor`），未使用 `@Autowired`、`@Resource` 字段注入或 setter 注入
- [ ] POJO 统一 Lombok，对象转换统一 MapStruct，未使用 `BeanUtils` 或手写逐字段拷贝
- [ ] 日志统一 `@Slf4j`，未手写 Logger，未输出密钥、令牌或敏感个人数据
- [ ] 类、接口、枚举、常量、公开方法有完整 Javadoc
- [ ] 阻塞 I/O 已隔离到 `BlockingIoSchedulers`，请求链未使用 `.block()` 或手动 `.subscribe()`
- [ ] 新增面向用户的消息已同步所属模块 i18n 资源
- [ ] 权限与菜单变更同步维护两套种子数据

## 治理检查

- [ ] 改动已在 `docs/reference/ai-knowledge/07-change-memory.md` 追加一条，提交信息末行带 `memory: 07-change-memory.md#<条目编号>`
- [ ] `bash scripts/dev/apex-preflight.sh --commit` 无 FAIL
- [ ] 新增文档已归位 `docs/` 并登记 `docs/README.md` 与所在目录 README
- [ ] 未删除、覆盖或移动任何图表文件；新增图同时提供 `.mmd` 与同名 `.svg`
- [ ] 未触碰他人未提交的改动、worktree 或运行中的服务
- [ ] 复核者与执行者不是同一实例或会话

## 验证

<!-- 写明实际执行的命令与原始结果；未验证项如实列出，不要用「已验证」代替证据 -->

```bash
source ./scripts/build/init-build-env.sh
mvnd -T4 -B -pl :<受影响模块> -am verify
mvnd -T4 -B spotless:check
bash scripts/ci/check-springdoc-coverage.sh
git diff --check
```

文档类改动另需执行：

```bash
bash scripts/ci/check-doc-links.sh
bash scripts/governance/verify-docs.sh --strict
```

- [ ] 本地已运行相关测试并通过
- [ ] `git diff --check` 无空白错误
- [ ] 未验证项与环境依赖已列出
