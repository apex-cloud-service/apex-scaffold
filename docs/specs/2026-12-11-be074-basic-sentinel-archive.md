# BE-074 · basic 构件的 Sentinel 适配器装配

## 问题与范围

隔离空库启动使用 `-Pbasic` 实际产物（构件 SHA-256 `f2e5caefcbfe3bd620815db75b83074eba7da98f5a0a5f3dc5ea825f99169def`）。Flyway 已完成 92 条迁移，但 `apex-system` 携带的 `SentinelExceptionHandler` 对本档未发布的 Sentinel 类型有强引用；Spring 扫描实例化时缺类，业务口未就绪。运行 profile 为 `basic` 的 standard 产物不算本缺陷通过。该启动阻断经业主授权并入 BE-074，本轮只改工作区。

## 决策与兼容

独立只读检查实际 JAR 还发现 `AuthHandler` 和 `AuthService` 的方法签名依赖 `BlockException`；只排除 Advice 的方案不足，未实施。经业主追加授权，`AuthService` 的三个 Sentinel 专属回调移到非 Spring Bean 的静态适配器，原资源名、回退名和已能匹配的回调返回码保留。Sentinel 1.8.9 查找回调要求精确的原方法参数再加 `BlockException`；WebFlux `login(ServerRequest)` 过去声明的 `handleLoginBlock(LoginRequest, BlockException)` 无法命中，删除这个无效绑定，不改资源名及实际的 Advice 处理。`AuthService.login(LoginRequest, String)` 的既有签名未匹配行为不借本修复改写。

仅 `apex-system` 的 **Maven basic** profile 在制库 JAR 时排除两类 Sentinel 专用字节码（Advice 和静态回调适配器）；provided 编译/测试依赖不改，不引入基本档的 Sentinel 运行库。两处受保护 Advice 源文件保持不变；standard/enterprise 仍携带原 Advice 及 Sentinel 运行库。三档都保留 `GlobalExceptionHandler` 与公共认证 Bean。预评估 `APPROVE_WITH_NITS` 仅批准上述隔离方案，要求用真实产物确认两处历史未匹配回退与高阶档错误语义。修改不涉及模块坐标、父链、依赖版本、权限、探针、运行拓扑或迁移。

### 监控可选边界

认证回调隔离后的 basic 候选实际迁到 V92，随后在 `MonitorMetricsCollector` 的 Sentinel 类型签名处失败。只将 Sentinel 规则读取私有代码转移到独立非 Bean 适配器；运行库齐全时保留原指标映射，缺少时原 DTO 明确 `enabled=false` 且规则为空。采集器、Handler/Router、其他指标、业务与健康端点的装配不移除。

## 验收与回退

- 针对实际可执行 JAR 检查内嵌档位、`apex-system` 中两类错误适配器及 Sentinel 库。basic 无 Sentinel 依赖/Advice、保留公共 Advice；standard 与 enterprise 同基线的两处 Advice 字节及依赖列表一致。默认 Java 门禁不放宽。
- 用新 basic 构件、其对应摘要、全新临时 MySQL/Redis 完成同一 system 实例的 V92、三探针及验证码四响应验收；另用本地合成输入核对登录与刷新仍按原验证契约工作。标准/企业档的精确匹配回调、原有未匹配的回退路径和两处 Advice 的响应测试不得削弱。容器、网络、临时凭据仅本轮使用。实际状态以执行记录为准。
- 把 basic JAR 排除、认证回调迁移、监控规则读取隔离及配套测试作为一个可逆增量，回退不触及 BE-074 历史第⑦项缓存守卫或两处受保护的 Advice。回退会恢复 basic 当前缺类，不推荐上线使用。
