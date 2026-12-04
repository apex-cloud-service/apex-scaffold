# apex-license-spring-boot-starter（License 授权校验与功能门控）

> 模块坐标：`com.apex.scaffold:apex-license-spring-boot-starter` · 打包：`jar` · 上级：`apex-starters-parent`
> 依据：本模块 `pom.xml`、`src/main/java` 与 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`

## 模块定位

脚手架内置的 License 授权组件：加载并校验 License 文件，提供 `@FeatureGate` 功能门控切面、`@ConditionalOnLicenseFeature` 商业组件条件装配，以及运行期定时重检。全部 Bean 由自动配置注册，不依赖宿主组件扫描路径。

## 职责边界

- `LicenseAutoConfiguration` 无条件装配验证器、门控切面与重检调度器。
- `LicenseValidator` / `LicenseLoader` / `RsaUtil` 完成文件加载、签名与有效期校验。
- `FeatureGateAspect` 拦截 `@FeatureGate` 方法，`LicenseFeatureCondition` 支撑商业组件条件装配。
- `LicenseRevalidationScheduler` 按间隔重检，过期即时降级、续期不重启生效。
- `MachineFingerprintCollector` 支持机器指纹绑定；`LicenseVersion` / `LicenseInfo` 描述授权内容。

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-common` | 共享基础能力 |

外部依赖：`spring-boot-starter-aop`、`jackson-databind`、`jackson-datatype-jsr310`；`lombok` 为 `provided`。

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `com.apex.scaffold.license` | 自动配置、验证器、门控切面、属性与重检调度器 |
| `META-INF/spring/...AutoConfiguration.imports` | 注册 `LicenseAutoConfiguration` |

## 使用方式

引入依赖：`com.apex.scaffold:apex-license-spring-boot-starter`（版本由父 POM 统一管理）。

属性前缀 `apex.license`：`file-path`（缺省 `classpath:license/license-basic.json`）、`public-key-file`（缺省 `classpath:license/public.key`）、`recheck-interval`（缺省 1 小时）。`apex.license.enabled=false` 仅强制降级（全部商业功能拒绝），不能用于绕过商业功能校验。

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-license-spring-boot-starter -am test
```

## 相关文档

- [根 README](../../README.md)
- [License 管理](../../docs/07-commercial/license-management.md)
