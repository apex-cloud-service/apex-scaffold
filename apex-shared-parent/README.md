# apex-shared-parent（共享基础聚合）

> 模块坐标：`com.apex.scaffold:apex-shared-parent` · 打包：`pom` · 上级：`apex-scaffold`
> 依据：本模块 `pom.xml` 的 `<modules>` 与根 `pom.xml`；模块清单以根 POM 为准

## 模块定位
共享基础分组的管理入口，直接继承根 POM，聚合共享 SDK、共享领域、跨服务契约、五个基础设施能力 JAR 与旧坐标兼容 JAR。只负责聚合与构建管理，不产出运行代码。

## 聚合子模块
| 子模块 | 职责 |
| --- | --- |
| `apex-common` | 共享 SDK：结果模型、异常体系、上下文、注解、工具与阻塞 IO 调度约定 |
| `apex-domain` | 共享领域模型、领域事件基类与服务端口 / Gateway 契约 |
| `apex-api-contract` | 跨服务内部 DTO 与领域事件契约；聚合在此、parent 为 `apex-services-bom` 的例外 |
| `apex-infrastructure-persistence` | 持久化能力：MyBatis-Plus、数据权限、租户隔离、分页与慢 SQL 监控 |
| `apex-infrastructure-cache` | 缓存能力：多级缓存、布隆过滤、缓存一致性及依赖 Redis 的限流 / 隔离支撑 |
| `apex-infrastructure-messaging` | 消息能力：RocketMQ 收发、领域事件、Outbox 可靠投递与通知 |
| `apex-infrastructure-remote` | 远程调用能力：受管 WebClient、调用日志、熔断与混沌注入 |
| `apex-infrastructure-integration` | 第三方集成能力：短信、微信 / 企业微信、邮件、Excel、加密与审计 |
| `apex-infrastructure` | 旧坐标兼容 JAR，仅聚合五个能力模块，不承载实现源码 |

## 继承与构建
- `packaging=pom`，只做聚合与构建管理，不注入业务依赖，也不激活 Boot repackage / Shade；叶子依赖与打包行为仍由各自 POM 决定。
- 聚合不等于继承：`apex-api-contract` 物理位于本目录，parent 却是 `apex-services-bom`（`relativePath` 跨两级）。

## 构建与验证
```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B clean verify                 # 从根构建全量反应堆
mvnd -T4 -B -pl :<artifactId> -am test   # 按坐标构建所需子模块；-pl :apex-shared-parent -am 只校验本 POM
```

## 相关文档
- [根 README](../README.md)
- [AGENTS.md](../AGENTS.md)
