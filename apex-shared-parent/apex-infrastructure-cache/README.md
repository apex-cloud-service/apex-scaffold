# apex-infrastructure-cache（共享缓存与 Redis 支撑能力）

> 模块坐标：`com.apex.scaffold:apex-infrastructure-cache` · 打包：`jar` · 上级：`apex-shared-parent`
> 依据：本模块 `pom.xml`（description：共享基础设施能力：cache）与 `src/main` 实际结构

## 模块定位

面向各业务库与运行模块的共享缓存能力模块，提供 Caffeine 本地缓存与 Redis / Redisson 远程缓存的多级组合，并沉淀缓存锁、布隆过滤、缓存预热与一致性等通用实现。

## 职责边界

- 多级缓存装配与配置：`MultiLevelCacheConfig`、`CacheProperties`、`RedissonConfig`、Caffeine 指标绑定。
- 缓存使用侧能力：`@CacheLock` 注解与切面、本地/多级缓存服务、请求合并（`InFlightRequestMerge`）、逻辑过期包装。
- 布隆过滤：命名空间配置、预热与重建任务、重建指标。
- 缓存支撑的通用实现：缓存一致性、限流（自适应 / 分布式令牌桶）、分布式 Bulkhead、令牌黑名单与令牌服务、本地幂等缓存。
- 不负责：具体业务缓存键语义与业务用例；不得反向依赖业务库。

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-domain` | 复用共享领域契约与端口定义 |
| `apex-common` | 复用共享上下文、常量与工具约定 |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `com/apex/scaffold/infrastructure/cache/{annotation,aspect}` | `@CacheLock` 声明与切面实现 |
| `com/apex/scaffold/infrastructure/cache/config` | 多级缓存、缓存属性、Redisson 与清理任务的自动配置 |
| `com/apex/scaffold/infrastructure/cache/{service,support,wrapper,key}` | 缓存服务、请求合并、逻辑过期包装与租户缓存键 |
| `com/apex/scaffold/infrastructure/{ratelimit,resilience}` | 限流与分布式舱壁实现 |
| `com/apex/scaffold/infrastructure/{persistence/security,security,mq,metrics}` | 令牌黑名单/令牌服务、本地幂等缓存与 Redisson 指标等 Redis 支撑实现 |

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-infrastructure-cache -am test
```

## 相关文档

- [根 README](../../README.md)
- [Redis Watchdog 机制](../../docs/02-architecture/legacy/redis-watchdog-mechanism.md)
