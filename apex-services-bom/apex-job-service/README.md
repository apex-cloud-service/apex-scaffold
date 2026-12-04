# apex-job-service（任务代理服务）

> 模块坐标：`com.apex.scaffold:apex-job-service` · 打包：`jar` · 上级：`apex-services-bom`
> 启动类：`com.apex.scaffold.jobservice.JobServiceApplication` · 默认端口：`8095`
> 依据：本模块 `pom.xml`、`application.yml` 与 `src/main` 实际结构

## 模块定位

固定任务接口代理服务：仅代理 system 的任务接口，不做数据迁移，业务数据与权限仍由 system 保持归属。仅直接依赖 `apex-infrastructure-remote`，通过远程调用转发任务请求，是可选运行模块，不扩大标准发布集合。XXL 仅接管配置的一个 system 任务及 workflow 超时扫描，中心 cron 人工同步。

## 运行形态

| 项 | 值 |
| --- | --- |
| 启动类 | `JobServiceApplication` |
| 默认业务端口 | `8095`（`SERVER_PORT` / `APEX_JOB_PORT` 可覆盖） |
| 配置来源 | `src/main/resources/application.yml` + 环境变量（详见 docs/05-operations/configuration.md） |
| Flyway | 无 `db/migration`（无持久化） |

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-infrastructure-remote` | 远程调用能力（转发 system 任务接口） |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `jobservice` | 启动类与任务代理装配 |
| `jobservice/JobServiceApplication` | 服务启动入口 |
| `jobservice/JobProxy` | 任务接口代理 |

## 构建与运行

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-job-service -am package
java -jar apex-services-bom/apex-job-service/target/apex-job-service-1.3.1.jar
```

## 相关文档

- [根 README](../../README.md)
- [部署指南](../../docs/05-operations/deployment.md)
- [运行与配置](../../docs/05-operations/configuration.md)
- [XXL-JOB 集成](../../docs/05-operations/xxl-job-integration.md)
