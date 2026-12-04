# apex-starters-parent（服务增强 starter 聚合）

> 模块坐标：`com.apex.scaffold:apex-starters-parent` · 打包：`pom` · 上级：`apex-scaffold`
> 依据：本模块 `pom.xml` 的 `<modules>` 与各子模块实际结构

## 模块定位

四个 Spring Boot Starter 的聚合与构建管理入口，覆盖对象存储、License 授权、XXL-JOB 任务执行器与 Seata 分布式事务。子模块以“引依赖即自动装配”的方式向业务服务提供能力，本身不承载业务实现。

## 聚合子模块

| 子模块 | 职责 |
| --- | --- |
| `apex-storage-spring-boot-starter` | 五后端对象存储自动装配（local/minio/volcengine/aliyun-oss/qiniu） |
| `apex-license-spring-boot-starter` | License 校验、`@FeatureGate` 功能门控与商业组件条件装配 |
| `apex-job-spring-boot-starter` | XXL 执行器与 system/workflow 受控任务桥接，默认关闭 |
| `apex-seata-spring-boot-starter` | 默认关闭的多模式 Seata 边界（AT/TCC/SAGA/XA）与 XID 传播 |

## 继承与边界

- `packaging=pom`，只登记 `<modules>` 与构建配置，不自动注入整套设施依赖。
- 不激活 Boot repackage 或 Shade；叶子依赖、scope 与打包行为由各子模块 POM 保留。
- 子模块 parent 统一指向本模块，构建仍按坐标 `-pl :<artifactId>` 定位。

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-starters-parent -am test
```

## 相关文档

- [根 README](../README.md)
- [项目治理与协作规范](../AGENTS.md)
