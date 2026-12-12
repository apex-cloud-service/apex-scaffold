## Context
当前工作区仍在 `dev@7b003c32`，原有改动已保留，仓库预检无失败。BE-038/064/074/076/099 已有技术验收和独立复核，未关闭是因为仅交付工作区，不需要重复修复。**确认仍有可本地解决的非环境阻断：BE-102 的会议室预约，以及通知、同步向导、已办审批三个同根因入口。** 不自动恢复已搁置的任务，不把真实平台凭据或生产联调假定为可用。

## 实施范围
1. **认证主体：BE-102 与同根因补项。** 在 `apex-office-service` 的 `interfaces/security` 增加一个窄的身份读取方法，沿用 `OfficeCalendarHandler` 和 `MessageWebSocketConfig` 的现有解包模式：从 Reactor 安全上下文取已认证的 `Authentication`，读取内层本地 `AuthenticatedUser`、校验有效用户和租户。`OfficeMeetingRoomHandler` 的预约、取消各读一次身份，其他会议室方法复用可信租户。单独登记接口同类缺陷，串行对齐 `OfficeNotifyHandler`、`OfficeSyncWizardHandler`、`OfficeApprovalHandler.getCompletedApprovals`。保留各入口既有拒绝与响应映射，不改 JWT 验签、权限注解、路由、DTO，不从请求头或请求体接受身份覆盖。
2. **预约写入与取消：BE-102。** 在 `OfficeMeetingRoomService.buildBooking` 保留 `INTERNAL` 平台和 `eventId` 主键口径，补每笔服务端生成的本地事件标识、`MEETING` 类型和非空组织者显示值。当前可信主体没有真实姓名字段，用已验证用户 ID 作为显示兜底，不查外部档案。创建、可用性及取消访问日历表前复用 `CalendarTenantScope`，核对原始可信租户与入参一致，不转写上下文或折叠租户别名。取消仅处理所属会议室的本地预约，保留仅本人可取消和重复取消幂等；外部日历占用仍参加现有冲突判断，不改通用日历 CRUD、数据库结构、历史迁移或数据。

## 验证与交付
- 先按任务分别登记范围和租约，保持单写者。补使用真实 Spring Security 包装主体的回归，覆盖合法身份、缺失或未认证身份；通知、同步向导和审批的测试使用本地业务替身，不发第三方请求。
- 复用 `CalendarTenantRangeTest` 的 `db/basic-schema.sql` 与真实 Mapper 装配，新增进程内 WebFlux + H2 预约回归：使用合成认证账号走现有 Router、Handler、Service 及 Mapper，验证预约返回主键、回读三项必填列、时段被占用、所有权拒绝、本地取消后释放时段、重复取消与重订；不把合成身份写成真实 JWT 或厂商联调。
- 用固定 JDK 21/mvnd，在隔离副本先跑定向测试和 `mvnd -T1 -B -pl :apex-office,:apex-office-service -am verify`，再串行跑 `mvnd -T1 -B clean verify`。实报模块、XML 测试结果与跳过项；不放宽门禁。运行文档治理及 `git diff --check`，由未参与实现的 R5 独立复核，并更新任务盘、执行记录索引和台账。
- **只改工作区。** 不暂存、提交、推送，不覆盖原有改动或碰他人 worktree；技术验收后按治理留待复核和集成。