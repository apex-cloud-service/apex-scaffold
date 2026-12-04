# apex-tools-deployment（离线部署运维工具）

> 模块坐标：`com.apex.scaffold:apex-tools-deployment` · 打包：`jar`（Shade fat jar，`target/local-deployment.jar`） · 上级：`apex-tools-parent`
> 依据：本模块 `pom.xml`、`src/main/java` 与 `start-class` 配置

## 模块定位

以 fat jar 交付的离线运维工具集：部署密钥/前置配置校验、TOTP 敏感字段迁移包生成与回滚、MySQL V42 结构恢复、文档链接校验与本地文档静态服务。仅由脚本与 Compose 检查调用，不参与业务服务运行期装配。

## 职责边界

- `LocalDeployment`（`start-class`）提供 `validate`、`preflight`、`compose`、`prepare`、`rollback`、`test-report` 子命令。
- `DeploymentKeyValidator` / `ComposeConfigValidator` 校验密钥与 Compose 配置。
- `TotpMigrationBundle` / `TotpFieldCipher` 生成与回滚 TOTP 敏感字段迁移包。
- `TokenV42Recover` 提供显式离线 MySQL V42 结构恢复（不写 Flyway 历史）。
- `DocLinksChecker` 与 `DocSearchServer` 分别实现文档链接校验与仅监听回环的本地文档服务。
- 不负责：在线迁移执行与业务服务启动。

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| 无内部依赖 | 仅 Jackson、SnakeYAML、CommonMark 及 GFM 扩展 |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `com.apex.scaffold.tools.deployment` | 部署校验、TOTP 迁移、V42 恢复、文档检查与服务 |
| `html5-entities.txt` | 文档渲染所需 HTML 实体表 |

## 使用方式

```bash
java -jar target/local-deployment.jar validate
java -jar target/local-deployment.jar preflight --target compose|nacos-datasource-prod
java -jar target/local-deployment.jar compose [--env-file PATH]
java -jar target/local-deployment.jar prepare --input PATH --output PATH
java -jar target/local-deployment.jar rollback --bundle PATH --output PATH
java -jar target/local-deployment.jar test-report --root PATH --output DIR
```

其余入口按各自用法调用：`TokenV42Recover` 为 `recover --database <db> --offline [--apply]`；`DocLinksChecker <files-list> <project-root>`；`DocSearchServer <port> <doc-root> [bind-host]`。

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-tools-deployment -am test
```

## 相关文档

- [根 README](../../README.md)
- [维护脚本指南](../../docs/05-operations/maintenance-scripts-guide.md)
