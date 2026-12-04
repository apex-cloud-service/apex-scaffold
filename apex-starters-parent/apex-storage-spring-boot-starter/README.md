# apex-storage-spring-boot-starter（对象存储自动装配）

> 模块坐标：`com.apex.scaffold:apex-storage-spring-boot-starter` · 打包：`jar` · 上级：`apex-starters-parent`
> 依据：本模块 `pom.xml`、`src/main/java` 与 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`

## 模块定位

提供与业务域无关的对象存储策略：本地磁盘与四种云后端按开关装配，统一经 `StorageRegistry` 选择默认策略。自动配置入口为 `com.apex.scaffold.storage.autoconfigure.StorageAutoConfiguration`。

## 职责边界

- 定义 `ObjectStorage` / `BlockingObjectStorage` 策略契约与策略注册表。
- 装配 `LocalStorage`、`MinioStorage`、`TosStorage`、`OssStorage`、`QiniuStorage` 五个后端。
- 云后端 SDK 均为 optional，仅在显式启用且 classpath 存在客户端时装配。
- 通过 `StorageProviderLoader`（ServiceLoader）接入第三方后端，重复 type 严格拒绝。
- 不负责：业务对象元数据、文件权限与业务目录规则。

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-common` | 共享基础能力 |

外部依赖：`spring-boot-autoconfigure`、`spring-boot-starter-validation`、`reactor-core`；`minio`、`ve-tos-java-sdk`、`aliyun-sdk-oss`、`qiniu-java-sdk` 均为 `optional`。

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `com.apex.scaffold.storage` | 策略接口、五个后端实现、`StorageRegistry`、SPI 加载器 |
| `com.apex.scaffold.storage.autoconfigure` | `StorageAutoConfiguration` 与各后端条件装配 |
| `META-INF/spring/...AutoConfiguration.imports` | 注册自动配置类 |

## 使用方式

引入依赖：`com.apex.scaffold:apex-storage-spring-boot-starter`（版本由父 POM 统一管理）。

关键开关：`storage.local.enabled`（缺省 `true`）、`storage.minio.enabled`、`storage.volcengine.enabled`、`storage.aliyun-oss.enabled`、`storage.qiniu.enabled`；默认后端 `storage.default-type`（缺省 `local`），本地根目录 `storage.local.base-path`。

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-storage-spring-boot-starter -am test
```

## 相关文档

- [根 README](../../README.md)
- [对象存储接入](../../docs/05-operations/object-storage-integration.md)
