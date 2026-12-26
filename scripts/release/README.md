# `scripts/release`

## 子目录（2026-12-26 迁入）

- `license/` — 授权签发工具（原 `scripts/license/`，不进发行包）

发版脚本：版本推进、产物归档与发布前检查。

## 目录清单

| 脚本 | 用途 | 用法 |
| --- | --- | --- |
| `scripts/release/release.sh` | Apex Scaffold 发布产物打包脚本（shebang 为 zsh，须直接执行，不能用 `bash` 调起） | `./scripts/release/release.sh <basic\|standard\|enterprise> [版本号]` |
| `scripts/release/verify-distribution.sh` | 交付包完整性校验：交付物清单 §5 的 10 项（JAR 唯一、档位标识、无私钥与卖方工具、公钥、迁移双库、关键文档、SHA-256、无残渣、无凭据文件） | `bash scripts/release/verify-distribution.sh dist/apex-scaffold-<版本>-<档位> [档位] [--strict]` |

## 约定

- 「用法」列的 `{p}` 指同一行「脚本」列的仓库相对路径；`bash {p}` 可直接执行（`release.sh` 例外，见该行说明）。
- 脚本从仓库根解析路径，不依赖开发机绝对路径；需要环境变量的脚本在头注释中列明。
- 退出码：`0` 成功，非 `0` 失败并在 stderr 说明原因；CI 脚本以退出码阻断合并。
- `verify-distribution.sh` 默认只警告，`--strict` 有问题时退出码 1；输入可以是包目录或同名 `.zip`（解压到临时目录，退出时清理）。它只扫描包内容；迁移双库比对以仓库迁移目录为准。
- 新增脚本须先在 `docs/tasks/project-tasks.md` 立卡，再在本 README 登记用途，保持单一职责。
