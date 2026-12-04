# apex-boot-all（单进程组合部署装配包）

> 模块坐标：`com.apex.scaffold:apex-boot-all` · 打包：`jar` · 上级：`apex-services-bom`（聚合归属 `apex-applications-parent`）
> 依据：本模块 `pom.xml`、`src/main/java` 与测试结构

## 模块定位

basic/示例/演示档的组合部署包：在单进程内容纳多个业务域，每个启用的域拥有独立子上下文、数据源、事务、MapperScan、安全链与端口；父上下文只装配 JVM 级共享资源。单进程不等于单上下文，也不承诺单端口。

## 职责边界

- `BootAllApplication` 为入口，按 `apex.boot-all.domains` 逐个创建子上下文。
- `BootAllParentConfiguration` 只装配阻塞 I/O 调度器等 JVM 级共享资源。
- `BootAllDomainConfiguration` 以 `@EnableAutoConfiguration` 承载单域装配，域之间以 `apex.component.<domain>.enabled` 互斥选定。
- `BootAllDomains` 定义 system/auth/workflow/file/office/integration 六个域及默认端口。
- 仅装配，不含业务实现；企业生产仍为拆分服务形态。

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-common`、`apex-domain`、`apex-api-contract` | 共享基础、领域契约与内部 API |
| `apex-system`、`apex-auth`、`apex-workflow`、`apex-file`、`apex-office`、`apex-integration` | 六个业务组件的自动装配来源 |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `com.apex.scaffold.bootall` | 启动类、父子上下文配置与域解析 |

## 使用方式

```bash
java -Dapex.boot-all.domains=system,auth \
     -jar apex-applications-parent/apex-boot-all/target/apex-boot-all-<version>.jar
```

`apex.boot-all.domains` 为 JVM 系统属性（逗号分隔，缺省不启动任何域），未声明时启动即失败；各域默认端口依次为 system 8082、auth 8081、workflow 8093、file 8085、office 8084、integration 8094。

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-boot-all -am test
```

## 相关文档

- [根 README](../../README.md)
- [部署说明](../../docs/05-operations/deployment.md)
