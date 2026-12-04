# apex-license-tools（License 发放工具）

> 模块坐标：`com.apex.scaffold:apex-license-tools` · 打包：`jar` · 上级：`apex-tools-parent`
> 依据：本模块 `pom.xml` 与 `LicenseGenerator` 源码

## 模块定位

卖方内部的 License 发放 CLI：生成 RSA 密钥对、采集机器指纹、按版本与客户签发许可证。该模块与私钥仅由卖方持有，发行源码与交付包必须剥离。

## 职责边界

- `LicenseGenerator` 提供 `gen-keys`、`gen-fingerprint`、`gen-license` 三个子命令。
- 复用 `apex-license-spring-boot-starter` 的 `RsaUtil` 等能力生成与签名许可证。
- 不负责：运行期 License 校验与功能门控（由 starter 完成）。
- 不负责：私钥托管；私钥不入库、不打包。

## 内部依赖

| 依赖 | 用途 |
| --- | --- |
| `apex-license-spring-boot-starter` | RSA 工具与 License 数据结构 |

## 代码结构

| 包/目录 | 说明 |
| --- | --- |
| `com.apex.scaffold.license.tools` | `LicenseGenerator` 命令分派与签发逻辑 |

## 使用方式

```bash
java -cp <classpath> com.apex.scaffold.license.tools.LicenseGenerator gen-keys <private.key> <public.key>
java -cp <classpath> com.apex.scaffold.license.tools.LicenseGenerator gen-fingerprint
java -cp <classpath> com.apex.scaffold.license.tools.LicenseGenerator gen-license \
     <private.key> <public.key> <output.json> <version> <customer> <days> [feature1,feature2,...] [--fingerprint <hash>]
```

`<version>` 取 BASIC / STANDARD / ENTERPRISE；无参数运行会打印完整用法。

## 构建与验证

```bash
source scripts/build/init-build-env.sh
mvnd -T4 -B -pl :apex-license-tools -am test
```

## 相关文档

- [根 README](../../README.md)
- [License 管理](../../docs/07-commercial/license-management.md)
