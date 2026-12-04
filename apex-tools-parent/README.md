# apex-tools-parent（授权、生成与运维工具聚合）

> 模块坐标：`com.apex.scaffold:apex-tools-parent` · 打包：`pom` · 上级：`apex-scaffold`
> 依据：本模块 `pom.xml` 的 `<modules>` 与各子模块实际结构

## 模块定位

授权发放、代码生成、离线部署运维与构建管理工具的聚合及构建管理入口。工具模块不参与业务服务运行期装配，其中部分模块不进入交付发布包。

## 聚合子模块

| 子模块 | 职责 |
| --- | --- |
| `apex-license-tools` | 卖方内部 License 发放 CLI（生成密钥对/机器指纹/许可证），发行时必须剥离 |
| `apex-generator` | 按表定义生成 DDD 五层代码与前端片段、迁移片段 |
| `apex-tools-deployment` | 离线部署校验、TOTP 迁移包、MySQL V42 恢复、文档链接校验与本地文档服务 |
| `apex-tools-build` | 模块注册表 `build-manifest.yaml` 与 `bin/apex.sh` 构建编排入口（零生产依赖） |

## 继承与边界

- `packaging=pom`，只做聚合与配置，不注入整套设施依赖。
- 不激活 Boot repackage 或 Shade；`apex-tools-deployment` 由自身 POM 以 Shade 产出 fat jar。
- `apex-license-tools` 为卖方内部工具，发布脚本与源码交付清单负责剥离。

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-tools-parent -am test
```

## 相关文档

- [根 README](../README.md)
- [项目治理与协作规范](../AGENTS.md)
