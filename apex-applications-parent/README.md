# apex-applications-parent（示例与组合装配聚合）

> 模块坐标：`com.apex.scaffold:apex-applications-parent` · 打包：`pom` · 上级：`apex-scaffold`
> 依据：本模块 `pom.xml` 的 `<modules>` 与各子模块实际结构

## 模块定位

示例应用与组合装配模块的聚合及构建管理入口。本组只负责把叶子模块纳入反应堆，实际打包行为由叶子 POM 自行保留。

## 聚合子模块

| 子模块 | 职责 |
| --- | --- |
| `apex-example` | 示例与聚合运行模块，含示例端点，默认端口 8080 |
| `apex-boot-all` | basic/示例/演示档单进程装配全部业务组件（仅装配，不含业务实现） |

## 继承与边界

- `packaging=pom`，不注入整套设施依赖，也不激活 Boot repackage 或 Shade。
- `apex-boot-all` 的 parent 指向 `apex-services-bom`（跨两级 `relativePath`），仅聚合归属在本组，这是既有例外。
- 叶子模块的依赖、scope 与打包方式按各自 POM 保留，本模块不做统一改写。

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-applications-parent -am test
```

## 相关文档

- [根 README](../README.md)
- [项目治理与协作规范](../AGENTS.md)
