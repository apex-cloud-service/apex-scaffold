# BE-092 受保护接口 403：租户上下文跨调度器传播规格

> 状态：**已否证 / 不实施**（2026-12-07 R5 复核后）。本文提出的「租户上下文跨调度器传播」定位经 A/B 对照**未能证实**；403 的真正闭环点是前端联调三处前置。保留本文作为排查留痕与「被否证的假设」记录，方案 A/B/C 暂不实施。复核记录见 [2026-12-07-be092-r5-review.md](../reviews/2026-12-07-be092-r5-review.md)。

## 1. 背景

前端 `apex-admin-web` 受保护域联调（`--integration-reads`）中，`GET /integration/v1/connectors` 返回**无业务码的纯 HTTP 403**（响应体无 `code`，非 3007）。集成服务日志给出确定异常：

```
Caused by: java.lang.IllegalStateException: 租户上下文未装配，拒绝执行租户 SQL
    at com.apex.scaffold.infrastructure.persistence.datapermission.DefaultTenantLineHandler.getTenantId(...)
    at com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor.buildTableExpression(...)
    ...
    at com.github.pagehelper.PageInterceptor.intercept(...)
    at org.apache.ibatis.session.defaults.DefaultSqlSession.selectList(...)
```

已排除的假设（均有实测证据）：

| 假设 | 结论 | 证据 |
| --- | --- | --- |
| 权限码缺失 | 否 | 权限快照含 `integration:connector:read`，切面 `authorize()` 通过 |
| reader token 未重载 | 否 | 日志有 `restarted protected services to reload authorization config` |
| 权限客户端 3s 超时 | 否 | 容器内实测快照 2.0s 返回 |
| 网关闭合保护（3007） | 否 | 该问题已在 `podman-verify.yml` 修掉；本轮 403 无业务码 |

## 2. 已完成的两版修复（均失败）

| 版本 | 做法 | 单测 | 端到端 |
| --- | --- | --- | --- |
| 1 | `execute()` 末尾 `.transform(p -> withTenant(user, p))`，`TenantContext.withTenant(Mono).contextWrite(...)` 包整链（提交 `941b5b3f`） | 6/6 | **仍 403** |
| 2 | `withTenant` 移入 `authorize().then(Mono.defer(...))` 内部，紧贴 Handler 订阅 | 6/6 | **仍 403** |

**关键教训**：新增单测用 `Mono.delay` 模拟异步授权续段，`Mono.delay` 走 `Schedulers.parallel()`，会被 `TenantContext` 的 `Schedulers.onScheduleHook` 捕获，因此**测不出** `subscribeOn(自定义 Scheduler)` 的丢失场景——属**假阳性**。

## 3. 现状核对（推翻早期假设）

`ConnectorConfigRepositoryImpl.page(...)` **已经**使用正确范式：

```java
return Mono.fromCallable(() -> TenantContext.callWithTenant(tenantId, () -> {
            Page<ConnectorConfigPO> page = new Page<>(pageNum, pageSize);
            mapper.selectPage(page, ConditionUtil.lambda(...)
                    .eq(ConnectorConfigPO::getTenantId, tenantId));
            return PageResponse.of(...);
        }))
        .subscribeOn(BlockingIoSchedulers.jdbc());
```

同类的 `findActive` / `findById` / `delete` 也显式带 `tenant_id` 条件。因此**「仓库层漏装配」的早期判断不成立**。

## 3.1 2026-12-07 保留栈实测：发现一条独立的「静默 403」分支

在保留栈上手工复现时有重要发现，**必须与租户上下文问题分开**：

- 用**登录刚签发的 token** 请求 `GET /integration/v1/connectors` → 403，且集成服务 **无任何异常日志**；
- 用 `authorization.yml` 里配置的 **reader token** 请求授权中心 → **HTTP 401**；
- 解码该 reader token 的 payload：`exp = 1796570032`，早于当前时间（新登录 token 的 `iat = 1796604497`）——**reader token 已过期**。

**机制**：`IntegrationPermissionClient.permissions()` 在拿到 401 后走 `.onErrorMap(error -> denied())`，把任何错误（含 401/超时）统一转成 `AccessDeniedException("Forbidden")` 且**不打日志**。因此「reader token 过期」与「租户上下文未装配」对外表现完全相同（无业务码 403），但前者**没有堆栈**。

**触发条件（前端联调脚本侧）**：`podman-verify.sh` 的 JWKS 检查（`for check in "${checks[@]}"`）在 reader token 重载之前；JWKS 未就绪即 `exit 1`，导致 `authorization.yml` 里保留**预签的旧 token**。此时服务能正常启动，但第一次受保护调用即 403。

**排查方法**（已写入前端 `scripts/integration/README.md` 第 5 条）：取配置里的 token 解码 `exp`，或直接请求授权中心看是否 401。

**结论（2026-12-07 R5 复核后更正）**：本文第 4 节提出的「租户上下文跨调度器传播」定位**未能证实**——独立 R5 用修复前后的真实 `TokenServiceImpl` 做 A/B 对照，两版在 `findByJti` 处**都能读到租户**（`findByJti saw tenant = tenant-alpha`），且回退该改动后前端联调仍 `Connector list: passed` / `EXIT=0`。真正让 connectors 从 403 变为 200 的是前端仓的三处联调前置（JWKS 检查降级、`AUTH_CENTER_AUTHORIZATION_READER_USER_ID` 补齐、重启容器名 `_1` 后缀）。

因此：**方案 A/B/C 暂不实施**。本文档保留作为排查过程与「被否证的假设」留痕；第 3.2 节的可观测性缺陷与第 3.3 节的定时任务噪声仍成立（有代码与日志为证）。处置现状需分开看（2026-12-07 R5 S3 更正）：

- **§3.2（`onErrorMap` 静默吞掉拒绝原因）已加固**：`db798c05` 增加 `doOnError` 诊断日志，`6be51134` 再按 403/401 分流。
- **§3.3（`DeviceCommandTimeoutScanner` 定时任务无租户）未处置**：`DeviceCommandRepositoryImpl.findDueTimeout` 仍无 `callWithTenant`，该异常仍以 30 秒周期刷日志——属既有噪声，与本卡无关，可另立任务处理。

复核详情见 [评审记录](../reviews/2026-12-07-be092-r5-review.md)。

## 3.2 可观测性缺陷（已修）：`onErrorMap` 把一切拒绝原因吞成同一个 Forbidden

`IntegrationPermissionClient.permissions()` 末尾是 `.onErrorMap(error -> denied())`，**原先没有任何日志**。后果：

| 真实原因 | 对外表现 |
| --- | --- |
| reader token 过期 → 授权中心 401 | 无业务码 403，无日志 |
| 客户端 `.timeout(10s)` 超时 | 无业务码 403，无日志 |
| 快照 `userId`/`tenantId` 与请求方不匹配 | 无业务码 403，无日志 |
| WebClient 连接失败 | 无业务码 403，无日志 |

四者完全无法区分。这也是本次排障反复走弯路的直接原因之一——「无堆栈的 403」既可能是 token 过期，也可能是超时或身份不匹配。

**已加的加固**（不改变 fail-closed 语义，仅增加可观测性）：

```java
.doOnError(error -> {
    log.warn("授权快照查询失败，统一拒绝访问: tenant={} userId={} error={}",
            user.tenantId(), user.userId(), error.getClass().getSimpleName());
})
.onErrorMap(error -> denied());
```

只记录**错误类型**与租户/用户标识，不记录 reader 凭据、响应正文或堆栈——满足「凭据不得写入日志」的既有约束。

## 3.3 定时任务噪声（已确证）

`DeviceCommandRepositoryImpl.findDueTimeout(int limit)`（被 `DeviceCommandTimeoutScanner` 每 30 秒调用）**没有** `TenantContext.callWithTenant`：

```java
return Mono.fromCallable(() -> mapper
                .selectList(ConditionUtil.lambda(DeviceCommandPO.class).in(...).le(...)))
        .subscribeOn(BlockingIoSchedulers.jdbc())
        .flatMapIterable(list -> list);
```

因此它每次执行都会抛「租户上下文未装配」，在集成服务日志中以 30 秒为周期出现。**这与请求失败无关**，但极易被误读为 connector 403 的原因。排障时须用 `podman logs --since <秒>s` 对齐请求时刻，或按日志中的线程名（`apex.jdbc-*` vs `reactor-http-epoll-*`）区分。

按方案 C，该定时任务应在入口显式装配租户（按租户遍历或使用平台租户），否则持续污染日志。

## 4. 待定位项（评审后第一步）

堆栈中的 `com.github.pagehelper.PageInterceptor` 是 **PageHelper** 插件，而 `ConnectorConfigRepositoryImpl.page()` 用的是 MyBatis-Plus 的 `Page`（走 `MybatisPlusInterceptor`，非 PageHelper）。两者并存说明异常可能来自：

1. **另一条走 `BaseRepositoryImpl` 的查询**（该基类 11 处 `subscribeOn(BlockingIoSchedulers.jdbc())`，内部用 `PageHelper`，且**未**统一 `callWithTenant`）；
2. **定时任务噪声**：`DeviceCommandTimeoutScanner` 每 30 秒报同一异常，与请求日志混在一起，易被误读为请求失败原因。

**定位方法**：保留栈（`VERIFY_KEEP_STACK=1`），只发一次 `GET /integration/v1/connectors`，用 `podman logs --since 5s` 精确抓取该次请求产生的堆栈，与定时任务日志按时间戳分离；确认异常首帧的**调用方类**（`ConnectorConfigRepositoryImpl` vs `BaseRepositoryImpl` vs 其它）。

## 5. 候选方案

### 方案 A：`BaseRepositoryImpl` 统一装配（推荐）

在基类 11 个 `Mono.fromCallable(...)` 内统一包一层 `TenantContext.callWithTenant`，租户取 `TenantContext.currentTenantIdReactive()`：

```java
private <T> Mono<T> jdbc(Supplier<T> work) {
    return Mono.defer(() -> TenantContext.currentTenantIdReactive()
                    .map(t -> TenantContext.callWithTenant(t, work))
                    .switchIfEmpty(Mono.fromSupplier(work)))
            .subscribeOn(BlockingIoSchedulers.jdbc());
}
```

- 优点：一处收口，覆盖所有继承 `BaseRepositoryImpl` 的仓储；不改变各业务仓储已显式带 `tenant_id` 的语义（冗余但一致，fail-closed）。
- 风险：**改动共享持久层，影响全部 8 个服务**；需全量回归 `mvnd -T4 -B clean verify`。
- 与既有约定一致：`ConnectorConfigRepositoryImpl` 已示范该范式。

### 方案 B：为 jdbc 调度器补传播装饰

在 `BlockingIoSchedulers` 构建 jdbc 调度器时，用包装后的 `Scheduler` 在**每个任务执行前**从调用方捕获的租户安装：

- 优点：对所有 `subscribeOn(jdbc)` 生效，无需逐仓储改。
- 风险：`Schedulers.onScheduleHook` 已在用，叠加装饰易与 Reactor 内部订阅者形成循环（`TenantContext` 注释已记录过 `StackOverflowError` 历史）；调试成本高。

### 方案 C：定时任务显式装配（必须做，与 A/B 并行）

`DeviceCommandTimeoutScanner` 等定时任务无请求上下文，须在任务入口显式 `callWithTenant`（按租户遍历或使用平台租户），否则每 30 秒刷错误日志，干扰后续排障。

## 6. 影响面

- 模块：`apex-shared-parent/apex-infrastructure-persistence`（方案 A/B）、各定时任务（方案 C）。
- 接口契约：无变化（仅上下文装配）。
- 数据：无迁移。
- 行为：可能使原本因「租户未装配」而失败的查询开始正常返回——需确认这不是隐藏其它缺陷的遮罩。

## 7. 兼容性与回滚

- 单提交可回滚（`git revert`）。
- 回滚后行为回到「租户未装配即抛异常」，与现状一致。

## 8. 验收标准

1. `mvnd -T4 -B clean verify` 全绿（45/45）。
2. 新增**能覆盖 jdbc 调度路径**的测试（不能用 `Mono.delay`）：用 `BlockingIoSchedulers.jdbc()` 真实调度，断言线程内 `TenantContext.currentTenantId()` 非空。
3. 前端 `--integration-reads` 的 `GET /integration/v1/connectors` 返回 `HTTP 200` 且 `code=0`。
4. 定时任务日志不再刷「租户上下文未装配」。
5. 独立 R5 复核通过。

## 9. 不做什么

- 不改 `DefaultTenantLineHandler` 的 fail-closed 语义（缺失租户必须拒绝，不能回退默认租户）。
- 不为通过验证而关闭租户行级拦截器。
- 不在切面上继续叠加第三版补丁——前两版已证明根因不在切面。
