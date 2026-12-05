# 贡献指南

感谢你对 Apex Scaffold 项目的关注！我们欢迎各种形式的贡献，包括代码、文档、测试用例和问题反馈。

## 📋 目录

- [行为准则](#行为准则)
- [如何贡献](#如何贡献)
- [治理与协作](#治理与协作)
- [开发环境搭建](#环境准备)
- [提交PR流程](#提交pr流程)
- [代码规范](#代码规范)
- [测试要求](#测试要求)
- [文档贡献](#文档贡献)
- [版本发布](#版本发布)
- [联系方式](#联系方式)

<a id="行为准则"></a>

## 行为准则

本项目采用 [Contributor Covenant](https://www.contributor-covenant.org/) 行为准则，全文见 [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)。参与即表示你同意遵守该准则。请尊重所有贡献者，保持友好和专业的交流氛围。

<a id="如何贡献"></a>

## 如何贡献

### 1. 报告 Bug

如果你发现了 Bug，请：

1. 搜索 [Issues](https://github.com/apex-cloud-service/apex-scaffold/issues) 确认是否已有人报告
2. 如果没有，创建新的 Issue，包含：
   - 清晰的标题
   - 复现步骤
   - 预期行为 vs 实际行为
   - 环境信息（JDK 版本、OS 等）
   - 相关日志或截图

**安全漏洞不要通过公开 Issue 报告**，按 [SECURITY.md](SECURITY.md) 使用 GitHub 私有漏洞报告。

### 2. 提出新功能

如果你想添加新功能：

1. 先在 [Issues](https://github.com/apex-cloud-service/apex-scaffold/issues) 或 [Discussions](https://github.com/apex-cloud-service/apex-scaffold/discussions) 中讨论
2. 说明功能的使用场景和价值
3. 等待维护者确认后再开始编码

### 3. 改进文档

文档改进随时欢迎，包括修正错别字、补充缺失的说明、添加示例代码和翻译。文档的存放位置与登记要求见[文档贡献](#文档贡献)。

### 4. 代码贡献

#### 前置条件

- JDK：SDKMAN `21.0.13.0+9-tem`（固定版本，不是「21+」）
- Maven Daemon（mvnd）`2.0.0-rc-3`
- Git
- SDKMAN（推荐，用于固定上述版本）

<a id="环境准备"></a>

#### 环境准备

项目使用 SDKMAN 管理 JDK 和构建工具。初始化脚本必须在当前 shell 中 `source`，只在子进程里执行不会切换父 shell 的环境。

```bash
# 1. 激活项目环境（必须）
cd apex-scaffold
source scripts/build/init-build-env.sh

# 2. 验证环境
java -version    # 应显示 21.0.13
mvnd --version   # 应显示 2.0.0-rc-3

# 3. 如环境未安装，执行：
sdk install java 21.0.13.0+9-tem
sdk install mvnd 2.0.0-rc-3
```

不要依赖 `~/.sdkman/candidates/java/current` 链接，它可能指向不兼容的 JDK；缺少 mvnd 时直接安装指定版本，不要回退到系统 `mvn`。

#### 开发流程

```bash
# 1. Fork 仓库（在 GitHub 上点击 Fork）
# 2. 克隆你的 Fork
git clone https://github.com/<你的账号>/apex-scaffold.git
cd apex-scaffold

# 3. 添加上游远程仓库
git remote add upstream https://github.com/apex-cloud-service/apex-scaffold.git

# 4. 基于 dev 创建特性分支（日常开发只在 dev 上进行）
git fetch upstream
git checkout -b feature/your-feature-name upstream/dev

# 5. 开发并测试
mvnd -T4 -B -pl :<受影响模块> -am test

# 6. 提交更改（一类改动一笔提交，末行带 memory: 标记，见「治理与协作」）
git commit -m "feat(scope): 简述本次改动" -m "memory: 07-change-memory.md#<条目编号>"

# 7. 同步上游最新代码
git fetch upstream
git rebase upstream/dev

# 8. 推送到你的 Fork
git push origin feature/your-feature-name

# 9. 创建 Pull Request（目标分支 dev）
```

<a id="治理与协作"></a>

## 治理与协作

项目的协作约束以仓库根的 [AGENTS.md](AGENTS.md) 为唯一权威来源，完整规则见[项目治理规范](docs/specs/project-governance.md)。开始贡献前至少了解以下几点：

- **先登记任务再动手**：任务登记在[任务大盘](docs/tasks/project-tasks.md)，任务卡须有 R0 协调者、执行者、独立复核者和可执行的验收命令。
- **改动必须登记记忆台账**：每次改动在[变更记忆台账](docs/reference/ai-knowledge/07-change-memory.md)追加一条（日期、类型、摘要、提交、证据、影响面），与改动同一次提交；提交信息末行写 `memory: 07-change-memory.md#<条目编号>`，纯机械改动写 `memory: n/a（原因）`。
- **提交前预检**：启用钩子 `git config core.hooksPath .githooks`（每人一次），再执行 `bash scripts/dev/apex-preflight.sh --commit`，`FAIL>0` 不得提交。
- **分支模型**：`dev` 为日常开发分支；`master` 为生产、`test` 为验收，仅在发布时以 `--ff-only` 从 `dev` 合入。
- **文档归位**：业务文档只放在 `docs/`，新文档同时登记 `docs/README.md` 与所在目录的 README；图表资产禁止删除、覆盖或批量移动。
- **独立复核**：复核者必须与执行者是不同的实例或会话，不得自审自放。
- **先出方案的改动**：涉及接口契约、模块坐标、parent 继承、运行模块清单、数据库迁移、网关路由的变更，先在 `docs/specs/` 出方案。
- **不得放宽门禁**：不得为通过构建而放宽检查、跳过测试或删除断言。

<a id="提交pr流程"></a>

## 提交PR流程

### PR标题规范

使用 [Conventional Commits](https://www.conventionalcommits.org/) 格式：

```
<type>(scope): <description>

[optional body]

memory: 07-change-memory.md#<条目编号>
```

**Type类型**：

- `feat`: 新功能
- `fix`: Bug修复
- `docs`: 文档更新
- `style`: 代码格式调整(不影响逻辑)
- `refactor`: 重构(不新增功能也不修复Bug)
- `test`: 测试相关
- `chore`: 构建工具、依赖更新等

**示例**：

```
feat(system): add user profile caching
fix(auth): resolve JWT token expiration issue
docs(guides): update quick start guide
```

### PR描述

PR 描述使用仓库的 Pull Request 模板，并附上任务卡编号、验证命令与原始输出、未验证项。一次提交只做一类改动，不混入无关变更或构建产物。

<a id="代码规范"></a>

## 代码规范

### Java编码规范

静态规则采用阿里巴巴 Java 编码规约（PMD p3c 规则集，在 `verify` 阶段检查）。除此之外，项目有以下硬性约束（完整说明见 [AGENTS.md](AGENTS.md) 第 0.5 节）：

1. **Web 层**：Spring WebFlux 函数式 `RouterFunction` + `Handler`，接口返回 `Mono` / `Flux`；不新增 `@Controller` / `@RestController`。
2. **依赖注入**：统一构造器注入（可用 `@RequiredArgsConstructor`）；禁止 `@Autowired`、字段注入和 setter 注入。
3. **POJO 与对象转换**：`Entity` / `DTO` / `VO` / `BO` / `Query` 统一 Lombok；对象转换统一 MapStruct；禁止 `BeanUtils` 和手写逐字段拷贝。
4. **日志**：统一 `@Slf4j`；禁止手写 `LoggerFactory.getLogger()` 和 `System.out.println`；敏感信息必须脱敏。
5. **注释**：类、接口、枚举、常量和公开方法必须有完整 Javadoc（含 `@author` / `@since`，公开方法含 `@param` / `@return` / `@throws`）。
6. **接口文档**：SpringDoc OpenAPI3；Handler 用 `@Tag` / `@Operation`，DTO 字段用 `@Schema`。
7. **阻塞 I/O**：JDBC、同步 Redis、文件与同步 HTTP 调用必须隔离到 `BlockingIoSchedulers`；请求链不使用 `.block()` 或手动 `.subscribe()`。
8. **异常与响应**：业务异常使用 `BusinessException` / `ResultCode`，不要捕获通用 `Exception` 后吞掉错误；常规 JSON 响应使用 `Result<T>`，成功业务码为 `0`。

### 提交前检查

```bash
source scripts/build/init-build-env.sh

# 1. 格式检查（应用格式化前先确认差异范围）
mvnd -T4 -B spotless:check

# 2. 受影响模块及其依赖的单元与架构测试
mvnd -T4 -B -pl :<受影响模块> -am verify

# 3. 跨模块改动或发布前：完整回归门禁
mvnd -T4 -B clean verify

# 4. 空白错误
git diff --check
```

<a id="测试要求"></a>

## 测试要求

### 单元测试

- 核心业务逻辑必须有单元测试覆盖
- 覆盖率门槛以父 POM 的 JaCoCo 配置为准：行覆盖 ≥ 60%、分支覆盖 ≥ 50%；实际生效范围与排除项以各模块有效配置和报告为准
- 使用 JUnit 5 + Mockito + AssertJ，响应式流用 Reactor `StepVerifier`

**示例**：

```java
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserService userService;

    @Test
    void testCreateUser() {
        // Given
        CreateUserRequest request = new CreateUserRequest();
        request.setUsername("testuser");

        when(userRepository.save(any()))
            .thenReturn(Mono.just(new UserEntity()));

        // When
        Mono<UserDTO> result = userService.create(request);

        // Then
        StepVerifier.create(result)
            .expectNextMatches(dto -> dto.getUsername().equals("testuser"))
            .verifyComplete();
    }
}
```

### 集成测试

- API 接口必须有集成测试
- 使用 `@SpringBootTest` + `WebTestClient`
- `*IntegrationTest`、`*E2ETest` 由 Failsafe 在 `verify` 阶段执行；`mvnd test` 不包含这部分，`-DskipTests` 打包不构成测试结果

<a id="文档贡献"></a>

## 文档贡献

- 文档只放在 `docs/` 下；新文档同时登记 `docs/README.md` 和所在目录的 README。
- 只引用真实存在的路径；未入库的日志、证据或本地配置用行内代码写文件名，不要写成链接。
- 文档中的数字与状态以代码、配置和门禁实跑结果为准，不写未经验证的结论。
- 图表：新增图必须同时提供 `.mmd` 源文件和同名 `.svg` 导出件；不删除、覆盖或批量移动既有图表。
- 改完文档后执行：

```bash
bash scripts/ci/check-doc-links.sh
bash scripts/governance/verify-docs.sh --strict
```

<a id="版本发布"></a>

## 版本发布

### 版本号规范

遵循 [Semantic Versioning](https://semver.org/lang/zh-CN/)：

- `MAJOR.MINOR.PATCH`
- MAJOR: 不兼容的API变更
- MINOR: 向后兼容的功能新增
- PATCH: 向后兼容的Bug修复

### 发布流程

发布由维护者执行，流程与[变更与配置控制](docs/08-project-management/delivery/change-control.md)一致：

1. 在 `dev` 执行完整门禁 `mvnd -T4 -B clean verify`，确认工作区干净
2. 更新根 `pom.xml` 版本号，把 [CHANGELOG.md](CHANGELOG.md) 的 `[Unreleased]` 收敛为版本号，同步 [README.md](README.md) 徽章与[交付范围与基线](docs/08-project-management/delivery/delivery-scope.md)
3. `dev` 以 `--ff-only` 合入 `master` 与 `test`
4. 在 `master` 的交付提交上打标签 `v<版本>` 并推送，触发发布流水线（三档打包与交付包完整性校验）
5. 在 GitHub Release 页面确认产物与 `.sha256` 校验文件
6. 归档发布记录

项目当前不向 Maven Central 发布构件。

<a id="联系方式"></a>

## 📞 联系方式

- 💬 讨论区: [GitHub Discussions](https://github.com/apex-cloud-service/apex-scaffold/discussions)
- 🐛 问题反馈: [GitHub Issues](https://github.com/apex-cloud-service/apex-scaffold/issues)
- 🔒 安全问题: 按 [SECURITY.md](SECURITY.md) 使用私有漏洞报告，不要公开 Issue
- 📧 邮件: [anqli@outlook.com](mailto:anqli@outlook.com)

## 🙏 致谢

感谢所有为 Apex Scaffold 做出贡献的开发者！

<a href="https://github.com/apex-cloud-service/apex-scaffold/graphs/contributors">
  <img src="https://contrib.rocks/image?repo=apex-cloud-service/apex-scaffold" />
</a>

---

**Happy Coding!** 🚀
