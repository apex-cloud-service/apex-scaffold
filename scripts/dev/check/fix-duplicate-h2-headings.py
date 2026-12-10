#!/usr/bin/env python3
"""BE-097 修正 Javadoc 重复 <h2> 标题。

用法：
  python3 -I scripts/dev/check/fix-duplicate-h2-headings.py --list [--module <前缀>]
  python3 -I scripts/dev/check/fix-duplicate-h2-headings.py --dry-run [--module <前缀>]
  python3 -I scripts/dev/check/fix-duplicate-h2-headings.py            # 实际写入

设计原则
--------
重复标题无法靠统一规则可靠改写（实测 416 处中仅 13 处能用关键词可靠归类）。
因此本脚本**不做语义猜测**，只按人工审读后登记的映射逐处改写：

  TITLE_MAP[源码根相对路径] = [该文件每个 <h2> 的新标题，按出现顺序，长度须等于 h2 总数]

  - 列表长度与文件实际 <h2> 数量不一致时，该文件**整份跳过**并在 stderr 报告，
    绝不做部分改写（宁可少改，不可改错）。
  - 只替换 `<h2>` 内的文字，不动正文、不增删段落。
  - 未登记的文件一律不碰。

新增模块流程
------------
1. `--list --module <前缀>` 列出该模块含重复标题的文件及其标题序列；
2. 人工逐个读 javadoc 内容，为每处确定贴合内容的标题；
3. 把「路径 -> 标题列表」追加进 TITLE_MAP；
4. `--dry-run` 确认长度全部匹配后，再实际执行。
"""
import argparse
import collections
import re
import sys
from pathlib import Path

SCAN_GLOBS = (
    "apex-*/apex-*/src/main/java/**/*.java",
    "apex-*/src/main/java/**/*.java",
)
H2_RE = re.compile(r"(<h2>)([^<]+)(</h2>)")

TITLE_MAP = {
    # ── apex-common（2026-12-10 人工审读） ────────────────────────────────
    "common/annotation/AntiReplay.java": ["设计说明", "职责范围", "请求头约定", "Nonce 缓存要求"],
    "common/annotation/IdempotentApi.java": ["设计说明", "键生成规则", "严格模式与兼容模式"],
    "common/annotation/RateLimiter.java": ["职责范围", "限流粒度", "使用示例", "与用户维度限流的关系"],
    "common/audit/SecurityAuditService.java": ["事件类型", "字段约定", "历史沿革"],
    "common/audit/SecurityAuditServiceImpl.java": ["事件类型", "字段约定", "实现方式"],
    "common/config/ApexBlockingIoProperties.java": ["线程安全性", "六类调度器", "使用约束"],
    "common/config/RedisKeyPrefix.java": ["使用示例", "前缀拼接规则"],
    "common/config/RedissonProperties.java": ["看门狗机制", "配置项", "配置示例"],
    "common/constant/SystemConstants.java": ["设计说明", "常量分组"],
    "common/dto/TokenStoreEntry.java": ["字段说明", "格式兼容"],
    "common/id/MessageIdGenerator.java": ["ID 结构", "时间戳位", "生成能力", "节点标识", "使用示例"],
    "common/scheduler/BlockingIoSchedulers.java": [
        "设计说明", "线程池配置", "线程安全性", "虚拟线程", "使用约束"],
    "common/scheduler/VirtualThreadBoundedExecutor.java": ["线程安全性", "职责范围", "并发控制"],
    "common/security/ConfigEncryptionService.java": ["职责范围", "加密方案", "使用示例", "密钥来源"],
    "common/util/HttpStatusUtil.java": ["错误码映射表", "分段约定", "使用示例"],
    "common/util/JwtUtil.java": ["密钥来源", "安全校验", "配置覆盖", "异常约定"],
    "common/util/ratelimit/LocalRateLimiter.java": ["设计说明", "版本演进", "并发与清理"],
    "common/util/ratelimit/algorithm/LeakyBucket.java": [
        "实现要点", "与令牌桶的对比", "线程安全性", "使用示例"],
    "common/util/ratelimit/algorithm/RateLimitAlgorithmFactory.java": [
        "工厂职责", "参数适用性", "使用示例"],
    "common/util/ratelimit/algorithm/SlidingWindow.java": [
        "实现要点", "与朴素实现的对比", "线程安全性", "使用示例"],
    # ── apex-domain ──────────────────────────────────────────────────────
    "domain/gateway/ChuanglanGateway.java": ["职责范围", "使用场景"],
    "domain/model/entity/BaseEntity.java": ["字段说明", "可变性约束"],
    "domain/service/CacheService.java": ["职责范围", "典型场景", "类型安全与序列化"],
    "domain/service/TokenBlacklistService.java": ["职责范围", "典型场景", "实现方式与过期策略"],
    # ── apex-infrastructure-persistence ──────────────────────────────────
    "infrastructure/persistence/datapermission/DefaultTenantLineHandler.java": [
        "租户 ID 来源", "豁免表", "开关控制"],
    # ── apex-infrastructure-remote ───────────────────────────────────────
    "infrastructure/circuitbreaker/CircuitBreakerService.java": ["状态机", "设计目标", "使用示例"],
    "infrastructure/logging/LogSampler.java": ["采样策略", "典型场景", "使用示例"],
    "infrastructure/remote/config/RemoteApiConnectionConfig.java": ["连接参数", "后台清理"],
    "infrastructure/remote/filter/ApiCallLogFilter.java": ["处理流程", "启用条件", "使用示例"],
    # ── apex-license-spring-boot-starter ─────────────────────────────────
    "license/MachineFingerprintCollector.java": ["采集维度", "指纹生成", "容器环境注意"],
    # ── apex-system-service ──────────────────────────────────────────────
    "systemservice/SystemServiceApplication.java": ["装配方式", "Mapper 扫描"],
    # ── apex-workflow ────────────────────────────────────────────────────
    "workflow/application/dto/WorkflowTaskDTO.java": ["用途", "任务类型", "任务状态"],
    "workflow/application/service/WorkflowService.java": ["职责范围", "使用示例", "响应式约束", "流程定义校验"],
    "workflow/domain/model/Task.java": ["任务状态", "超时策略"],
    "workflow/domain/model/WorkflowDefinition.java": ["字段说明", "版本管理"],
    # ── apex-file ────────────────────────────────────────────────────────
    "file/application/service/FileService.java": ["职责范围", "上传校验", "分层定位"],
    "file/domain/model/entity/DocumentEntity.java": ["文档状态流转", "工厂方法", "使用约束"],
    "file/domain/service/StorageService.java": ["支持的存储后端", "实现获取方式", "各后端 URL 形态"],
    "file/infrastructure/persistence/po/DocumentPO.java": ["字段说明", "通用字段"],
    "file/infrastructure/storage/service/AbstractStorageService.java": [
        "存储后端", "支持的文件类型", "核心能力", "响应式约定"],
    # ── apex-infrastructure-cache ────────────────────────────────────────
    "infrastructure/cache/annotation/CacheLock.java": [
        "锁键结构", "参数含义", "降级策略", "使用示例"],
    "infrastructure/cache/aspect/CacheLockAspect.java": [
        "拦截流程", "锁键结构", "降级策略", "使用示例"],
    "infrastructure/cache/config/BloomFilterNamespaceProperties.java": [
        "按域配置的原因", "使用示例", "数据量与推荐配置"],
    "infrastructure/cache/config/MultiLevelCacheConfig.java": [
        "读取策略", "适用数据", "Spring 缓存注解说明"],
    "infrastructure/cache/config/RedissonConfig.java": [
        "看门狗机制", "参数说明", "使用示例", "注意事项"],
    "infrastructure/cache/filter/BloomFilterService.java": [
        "职责范围", "使用场景", "工作流程", "空间效率", "启用方式", "限制"],
    "infrastructure/cache/loader/BloomFilterCacheWarmer.java": [
        "职责范围", "各域预热内容", "启用配置", "性能参考"],
    "infrastructure/cache/metrics/BloomFilterMetrics.java": [
        "指标列表", "误判率计算", "启用配置"],
    "infrastructure/cache/prewarm/CachePrewarmStrategy.java": [
        "典型预热数据", "实现约定", "启用配置", "使用示例"],
    "infrastructure/cache/service/BloomFilterService.java": [
        "结构特性", "假阳性说明", "职责范围", "配置示例", "使用示例", "限制"],
    "infrastructure/cache/service/CacheConsistencyService.java": [
        "设计目标", "写入策略", "典型场景"],
    "infrastructure/cache/service/CachePrewarmService.java": [
        "触发时机", "启用配置", "配置示例", "策略发现", "执行特性", "监控指标", "幂等要求"],
    "infrastructure/cache/service/MultiLevelCacheService.java": [
        "读取流程", "写入策略", "读降级", "一致性权衡"],
    "infrastructure/cache/support/InFlightRequestMerge.java": [
        "合并流程", "事件处理", "作用范围"],
    "infrastructure/cache/task/BloomFilterRebuildTask.java": [
        "执行时间", "重建步骤", "启用配置", "运维建议"],
    "infrastructure/ratelimit/adaptive/AdaptiveRateLimiter.java": ["调节依据", "使用示例", "采样流程"],
    "infrastructure/ratelimit/distributed/DistributedTokenBucketRateLimiter.java": [
        "职责范围", "令牌补充流程", "配置示例", "使用示例", "性能特征", "前置要求"],
    "infrastructure/resilience/service/DistributedBulkheadService.java": [
        "实现方式", "典型场景", "与断路器配合"],
    "infrastructure/security/service/TokenServiceImpl.java": [
        "存储模型", "键结构", "格式兼容", "旧格式检测"],
    # ── apex-infrastructure-messaging ────────────────────────────────────
    "infrastructure/event/DomainEventOutboxDispatcher.java": ["非阻塞改造", "单批在途约束"],
    "infrastructure/event/EnhancedDomainEventPublisherImpl.java": [
        "发布模式", "可靠性保障", "使用示例"],
    "infrastructure/mq/alert/MqAlertManager.java": ["告警条件", "告警级别", "告警去向"],
    "infrastructure/mq/aspect/IdempotentAspect.java": ["拦截流程", "幂等键结构", "键取值规则"],
    "infrastructure/mq/handler/UserMessageDlqHandler.java": ["处理流程", "重试策略"],
    "infrastructure/mq/listener/DeadLetterQueueProcessor.java": ["处理流程", "触发条件"],
    "infrastructure/mq/listener/NotificationBroadcastListener.java": ["消息格式", "幂等保证"],
    "infrastructure/mq/monitor/MqLagMonitor.java": ["职责范围", "告警分级", "调节能力"],
    "infrastructure/mq/protocol/ServiceMessage.java": ["字段说明", "典型场景", "投递模式", "使用示例"],
    "infrastructure/mq/service/MqConsumerService.java": [
        "职责范围", "幂等模式", "幂等实现", "幂等键结构"],
    "infrastructure/outbox/dispatcher/MessageOutboxDispatcher.java": [
        "调度策略", "重试与锁", "CAS 加锁流程", "配置示例"],
    "infrastructure/outbox/entity/MessageOutboxEntity.java": ["字段说明", "状态流转"],
    "infrastructure/outbox/mapper/MessageOutboxMapper.java": ["职责范围", "CAS 加锁流程"],
    "infrastructure/outbox/service/MessageOutboxService.java": [
        "职责范围", "典型场景", "事务边界"],
    # ── apex-infrastructure-integration ──────────────────────────────────
    "infrastructure/chuanglan/config/ChuanglanProperties.java": [
        "配置分组", "使用示例", "环境变量映射"],
    "infrastructure/chuanglan/config/ChuanglanWebClientConfig.java": [
        "连接池参数", "重试策略", "超时设置", "连接回收"],
    "infrastructure/chuanglan/gateway/ChuanglanGatewayImpl.java": [
        "设计要点", "对外能力", "使用示例"],
    "infrastructure/chuanglan/service/ChuanglanApiService.java": [
        "短信能力", "异常映射", "一键登录接口", "使用示例"],
    "infrastructure/chuanglan/service/ChuanglanSmsCodeServiceImpl.java": [
        "存储改造", "验证码生成"],
    "infrastructure/wechat/config/WeChatWebClientConfig.java": [
        "客户端统一", "连接池参数", "重试策略", "超时设置", "连接复用策略", "日志接入"],
    "infrastructure/wechat/service/WeChatMiniProgramService.java": ["与其他微信客户端的区别", "错误处理"],
    "infrastructure/wechat/service/WeChatMpService.java": ["与其他微信客户端的区别", "错误处理"],
    # ── apex-workflow-service ────────────────────────────────────────────
    "workflowservice/WorkflowServiceApplication.java": ["服务注册", "Mapper 扫描"],
    "workflowservice/interfaces/dto/workflow/DelegateTaskRequest.java": [
        "适用场景", "字段说明", "与转办的区别"],
    "workflowservice/interfaces/dto/workflow/ResumeInstanceRequest.java": [
        "适用场景", "字段说明", "前置条件"],
    "workflowservice/interfaces/dto/workflow/SuspendInstanceRequest.java": [
        "适用场景", "字段说明", "后续操作"],
    "workflowservice/interfaces/dto/workflow/TransferTaskRequest.java": [
        "适用场景", "字段说明", "与委派的区别"],
    "workflowservice/interfaces/handler/WorkflowHandler.java": ["职责范围", "接口清单"],
    # ── apex-auth ────────────────────────────────────────────────────────
    "auth/application/service/RefreshTokenRotationService.java": ["Token Family 机制", "轮换流程"],
    "auth/domain/model/entity/JwtKeyEntity.java": ["密钥状态流转", "密钥约束"],
    "auth/domain/model/entity/TokenEntity.java": ["职责范围", "有效期策略"],
    "auth/domain/model/entity/UserEntity.java": ["职责范围", "登录安全策略"],
    "auth/domain/service/JwtKeyMaterialService.java": ["职责分离", "与其他服务的关系"],
    "auth/infrastructure/security/ConfigEncryptionService.java": [
        "加密算法", "使用示例", "生产部署建议"],
    # ── apex-auth-service ───────────────────────────────────────────────
    "authservice/AuthServiceApplication.java": ["职责范围", "服务注册", "Mapper 与仓储扫描"],
    "authservice/interfaces/handler/AuthenticationHandler.java": [
        "对外能力", "安全机制"],
    "authservice/interfaces/handler/OauthAuthorizationHandler.java": [
        "端点职责", "安全约束"],
    "authservice/interfaces/handler/OauthTokenHandler.java": [
        "处理流程", "响应约束"],
    "authservice/interfaces/handler/RoleHandler.java": [
        "对外能力", "字段说明", "业务约束"],
    # ── apex-gateway ────────────────────────────────────────────────────
    "gateway/ratelimit/TokenBucketRateLimitFilter.java": [
        "限流实现", "降级策略", "异常传播边界"],
    # ── apex-office（off 子域：组织架构/站内信） ──────────────────────────
    "office/off/application/dto/DepartmentDTO.java": [
        "字段说明", "典型场景", "树形结构", "数据来源", "唯一性约束"],
    "office/off/application/dto/EmployeeDTO.java": [
        "字段说明", "典型场景", "业务含义", "数据来源", "唯一性约束", "不可变字段"],
    "office/off/application/service/OffMessageTemplateService.java": [
        "职责范围", "占位符变量", "响应式约定"],
    "office/off/application/service/OrgSyncService.java": [
        "职责范围", "同步模式", "同步内容", "响应式约定"],
    "office/off/domain/repository/OffDepartmentRepository.java": ["职责范围", "典型场景", "响应式约定"],
    "office/off/domain/repository/OffEmployeeRepository.java": ["职责范围", "典型场景", "响应式约定"],
    "office/off/domain/repository/OffMessageRecipientRepository.java": [
        "职责范围", "典型场景", "响应式约定"],
    "office/off/domain/repository/OffMessageRepository.java": ["职责范围", "典型场景", "响应式约定"],
    "office/off/domain/repository/OffMessageTemplateRepository.java": [
        "职责范围", "典型场景", "响应式约定"],
    "office/off/domain/repository/OffSyncHistoryRepository.java": ["职责范围", "典型场景", "响应式约定"],
    "office/off/infrastructure/persistence/mapper/OffDepartmentMapper.java": [
        "表与实体", "字段说明", "树形结构", "数据来源", "职责范围", "继承方法"],
    "office/off/infrastructure/persistence/mapper/OffEmployeeMapper.java": [
        "表与实体", "字段说明", "数据来源", "职责范围", "继承方法"],
    "office/off/infrastructure/persistence/mapper/OffMessageMapper.java": [
        "表与实体", "字段说明", "职责范围", "继承方法"],
    "office/off/infrastructure/persistence/mapper/OffMessageRecipientMapper.java": [
        "表与实体", "字段说明", "职责范围", "状态字段", "继承方法"],
    "office/off/infrastructure/persistence/mapper/OffMessageTemplateMapper.java": [
        "表与实体", "字段说明", "占位符变量", "模板类型", "职责范围", "继承方法"],
    "office/off/infrastructure/persistence/mapper/OffSyncHistoryMapper.java": [
        "表与实体", "字段说明", "同步类型", "状态字段", "职责范围", "继承方法"],
    "office/off/infrastructure/persistence/po/OffDepartmentPO.java": [
        "字段说明", "树形结构", "职责范围", "数据来源", "唯一性约束"],
    "office/off/infrastructure/persistence/po/OffEmployeePO.java": [
        "字段说明", "职责范围", "数据来源", "唯一性约束"],
    "office/off/infrastructure/persistence/po/OffMessagePO.java": [
        "字段说明", "消息类型", "状态流转", "关联关系", "职责范围", "唯一性约束"],
    "office/off/infrastructure/persistence/po/OffSyncHistoryPO.java": [
        "字段说明", "同步类型", "状态字段", "职责范围", "成功率口径", "留存策略"],
    # ── apex-system / interfaces.handler ────────────────────────────────
    "interfaces/handler/AdminUserManagementHandler.java": ["职责范围", "接口清单"],
    "interfaces/handler/AuditLogHandler.java": ["职责范围", "接口清单"],
    "interfaces/handler/AuthConfigHandler.java": ["职责范围", "接口清单"],
    "interfaces/handler/AuthHandler.java": ["职责范围", "安全机制"],
    "interfaces/handler/BaseHandler.java": [
        "工具方法", "模板方法", "使用约定", "依赖注入"],
    "interfaces/handler/ConfigHandler.java": ["职责范围", "接口清单"],
    "interfaces/handler/DeptHandler.java": ["职责范围", "接口清单"],
    "interfaces/handler/ExcelExportHandler.java": ["职责范围", "接口清单"],
    "interfaces/handler/HealthHandler.java": ["职责范围", "接口清单"],
    "interfaces/handler/KeycloakAdminHandler.java": [
        "职责范围", "典型场景", "启用条件", "权限要求"],
    "interfaces/handler/LoginLogHandler.java": ["职责范围", "接口清单"],
    "interfaces/handler/OAuth2AuthorizationHandler.java": ["接口清单", "支持的授权类型"],
    "interfaces/handler/OAuth2DiscoveryHandler.java": [
        "职责范围", "元数据字段", "使用示例", "遵循标准"],
    "interfaces/handler/OAuth2JwksHandler.java": ["职责范围", "接口清单"],
    "interfaces/handler/OnlineUserHandler.java": ["职责范围", "接口清单"],
    "interfaces/handler/RuntimeLogHandler.java": ["接口清单", "查询参数"],
    "interfaces/handler/SocialLoginHandler.java": ["接口清单", "支持的提供商"],
    "interfaces/handler/SsoAuditLogHandler.java": ["职责范围", "操作类型", "接口清单"],
    "interfaces/handler/SsoAuthHandler.java": ["职责范围", "认证流程", "接口清单"],
    "interfaces/handler/SsoProviderHandler.java": ["职责范围", "接口清单"],
    "interfaces/handler/SsoSessionHandler.java": ["职责范围", "接口清单"],
    "interfaces/handler/UnifiedBusinessLogHandler.java": ["接口清单", "日志类型"],
    "interfaces/handler/UserHandler.java": ["职责范围", "接口清单"],
    # ── apex-system / application.service ───────────────────────────────
    "application/service/AuthRegistrationService.java": ["职责范围", "调用链", "安全约束"],
    "application/service/AuthService.java": ["职责范围", "设计要点", "安全机制"],
    "application/service/DataSourceManagementService.java": ["职责范围", "关键约束", "指标限制"],
    "application/service/ModerationService.java": ["职责范围", "业务规则", "审核对象"],
    "application/service/PermissionSyncService.java": ["职责范围", "差异类型", "典型场景"],
    "application/service/SysJwtConfigService.java": [
        "职责范围", "支持的签名算法", "测试 Token 生成流程", "测试 Token 使用约束",
        "支持的签名算法（生成侧）", "密钥要求"],
    "application/service/SysSsoAuditLogService.java": ["职责范围", "租户隔离", "操作类型"],
    "application/service/SysSsoProviderService.java": ["职责范围", "租户隔离", "适配器获取"],
    "application/service/SysSsoSessionService.java": ["职责范围", "租户隔离", "会话状态"],
    # ── apex-system / infrastructure.persistence ────────────────────────
    "infrastructure/persistence/converter/UserPoConverter.java": [
        "映射策略", "职责范围", "实现方式", "限制"],
    "infrastructure/persistence/mapper/DeptMapper.java": [
        "表名", "继承方法", "自定义方法", "树形组装", "SQL 定义位置", "业务约束", "实现说明"],
    "infrastructure/persistence/mapper/RoleMapper.java": [
        "表名", "自定义方法", "SQL 定义位置", "业务约束", "实现说明"],
    "infrastructure/persistence/mapper/SysDatasourceMapper.java": ["继承方法", "关键约束"],
    "infrastructure/persistence/mapper/SysSsoAuditLogMapper.java": [
        "表名", "操作类型", "用途", "继承方法", "职责范围"],
    "infrastructure/persistence/mapper/SysSsoProviderMapper.java": [
        "表名", "支持的协议", "继承方法", "职责范围", "继承方法（补充）"],
    "infrastructure/persistence/mapper/SysSsoSessionMapper.java": [
        "表名", "会话生命周期", "与 SSO 提供商的联动", "继承方法", "职责范围"],
    "infrastructure/persistence/mapper/UserMapper.java": ["职责范围", "典型场景", "使用约束"],
    "infrastructure/persistence/po/DeptPO.java": [
        "表名", "典型场景", "数据权限口径", "继承方法", "职责范围"],
    "infrastructure/persistence/po/OAuth2AuthorizationConsentPO.java": ["字段说明", "唯一性约束"],
    "infrastructure/persistence/po/PermissionPO.java": [
        "表名", "权限码格式", "权限类型", "继承方法", "职责范围"],
    "infrastructure/persistence/po/RolePO.java": [
        "表名", "角色编码格式", "数据权限类型", "继承方法", "职责范围"],
    "infrastructure/persistence/po/SysDatasourcePO.java": [
        "字段说明", "敏感字段保护", "唯一性约束", "职责范围"],
    "infrastructure/persistence/po/SysSsoAuditLogPO.java": [
        "字段说明", "操作类型", "用途", "审计字段", "留存策略"],
    "infrastructure/persistence/po/SysSsoProviderPO.java": [
        "字段说明", "支持的协议", "协议配置项", "典型场景", "敏感字段保护"],
    "infrastructure/persistence/po/SysSsoSessionPO.java": [
        "字段说明", "会话状态", "职责范围", "敏感字段保护", "唯一性约束"],
    "infrastructure/persistence/po/UserPO.java": ["表名", "登录方式", "安全约束"],
    "infrastructure/persistence/repository/BlacklistRepositoryImpl.java": ["职责范围", "典型场景"],
    "infrastructure/persistence/repository/GenHistoryRepositoryImpl.java": ["职责范围", "典型场景"],
    "infrastructure/persistence/repository/SysJwtConfigRepositoryImpl.java": [
        "职责范围", "租户隔离", "敏感字段处理"],
    # ── apex-system / interfaces.config ─────────────────────────────────
    "interfaces/config/ApiVersionConfig.java": ["路径匹配规则", "版本控制方式", "方式对比"],
    "interfaces/config/AsyncConfig.java": ["职责范围", "与 ThreadPoolConfig 的关系", "参数配置", "缩容说明"],
    "interfaces/config/CoreModuleStartupLogger.java": [
        "职责范围", "触发时机", "输出内容", "敏感信息保护", "使用示例", "扩展方式"],
    "interfaces/config/CorsConfig.java": ["配置项", "空来源校验", "允许的请求头", "暴露的响应头", "说明"],
    "interfaces/config/FeatureMatrixLogger.java": ["功能开关", "典型场景", "输出矩阵"],
    "interfaces/config/I18nConfig.java": ["职责范围", "支持的语言", "MessageSource 参数", "校验器集成", "扩展方式"],
    "interfaces/config/KeycloakConfig.java": ["配置项", "Bean 说明", "使用示例"],
    "interfaces/config/KeycloakRouterConfig.java": ["职责范围", "路由清单", "启用条件", "说明"],
    "interfaces/config/MetricsConfig.java": [
        "职责范围", "刷新间隔", "指标清单", "阻塞隔离", "黑名单扫描", "阻塞池采集"],
    "interfaces/config/NettyConfig.java": ["网络优化", "超时策略", "连接策略"],
    "interfaces/config/OAuth2RouterConfig.java": ["职责范围", "端点清单"],
    "interfaces/config/SecurityConfig.java": [
        "职责范围", "功能开关", "错误映射", "实现模式", "公开路径"],
    "interfaces/config/SentinelConfig.java": [
        "规则类型", "流控规则", "熔断规则", "系统保护规则", "兼容性说明", "异常处理"],
    "interfaces/config/SentinelDynamicRulesLoader.java": [
        "设计要点", "规则文件格式", "配置项", "加载顺序"],
    "interfaces/config/SentinelNacosDataSourceConfig.java": [
        "与静态规则的关系", "配置项", "规则格式"],
    "interfaces/config/SentinelRuleFileWatcher.java": [
        "监听机制", "关注的事件", "典型场景", "失败处理", "限制"],
    "interfaces/config/ThreadPoolConfig.java": [
        "设计模式", "与 AsyncConfig 的关系", "线程安全", "队列策略", "拒绝策略"],
    # ── apex-system / domain.model ──────────────────────────────────────
    "domain/model/entity/SysJwtConfigEntity.java": [
        "职责范围", "签名算法", "敏感字段保护", "租户隔离", "有效期建议"],
    "domain/model/entity/SysSecurityPolicyEntity.java": [
        "职责范围", "密码策略字段", "登录锁定", "IP 访问控制", "典型配置", "参数建议"],
    "domain/model/entity/SysSessionConfigEntity.java": [
        "职责范围", "并发控制", "记住我", "参数建议", "设计说明"],
    "domain/model/generator/DbType.java": ["支持的数据库", "使用场景"],
    "domain/model/generator/GenArtifactEntity.java": ["产物状态", "路径安全"],
    "domain/model/generator/GenConfigEntity.java": [
        "职责范围", "核心字段", "安全约束", "生命周期", "关联关系"],
    "domain/model/generator/GenDatasourceEntity.java": [
        "职责范围", "安全约束", "生命周期", "关联关系"],
    "domain/model/generator/GenHistoryEntity.java": [
        "职责范围", "执行状态", "产物字段", "典型场景", "生命周期", "关联关系"],
    "domain/model/generator/GenTemplateEntity.java": [
        "职责范围", "模板类型", "支持的变量", "内置与自定义", "生命周期", "关联关系"],
    "domain/model/sso/SsoProtocolType.java": ["支持的协议", "协议说明", "使用场景"],
    "domain/model/sso/SsoSessionStatus.java": ["状态说明", "状态流转", "使用场景"],
    "domain/model/system/SysDatasource.java": ["职责范围", "安全约束", "生命周期"],
    # ── apex-system / domain.repository ─────────────────────────────────
    "domain/repository/GenHistoryRepository.java": ["职责范围", "典型场景"],
    "domain/repository/SysDatasourceRepository.java": ["职责范围", "租户隔离", "加密边界"],
    "domain/repository/SysJwtConfigRepository.java": ["职责范围", "租户隔离", "敏感字段处理"],
    "domain/repository/SysSecurityPolicyRepository.java": ["职责范围", "租户隔离", "业务约束"],
    "domain/repository/SysSessionConfigRepository.java": ["职责范围", "租户隔离", "业务约束"],
    "domain/repository/SysSsoAuditLogRepository.java": ["职责范围", "典型场景", "实现约定"],
    "domain/repository/SysSsoProviderRepository.java": [
        "职责范围", "典型场景", "支持的协议", "实现约定"],
    "domain/repository/SysSsoSessionRepository.java": ["职责范围", "典型场景", "实现约定"],
    # ── apex-system / application.service.login 策略 ────────────────────
    "application/service/login/ChuanglanPhoneLoginStrategy.java": ["登录流程", "失败处理"],
    "application/service/login/ChuanglanSmsLoginStrategy.java": ["登录流程", "验证码校验"],
    "application/service/login/LoginStrategy.java": ["实现约定", "现有实现"],
    "application/service/login/LoginStrategyProvider.java": ["注册机制", "初始化流程"],
    "application/service/login/PasswordLoginStrategy.java": ["认证流程", "安全约束"],
    "application/service/login/SmsLoginStrategy.java": ["登录流程", "验证码规则"],
    "application/service/login/WeChatMiniProgramLoginStrategy.java": ["用户匹配顺序", "配置依赖"],
    "application/service/login/WeChatMpAuthLoginStrategy.java": [
        "用户匹配顺序", "state 校验", "配置依赖"],
    "application/service/login/WeChatPhoneLoginStrategy.java": ["手机号获取", "令牌复用"],
    # ── apex-system / interfaces.filter ─────────────────────────────────
    "interfaces/filter/ApiGatewayFilter.java": ["职责范围", "指标定义", "实现方式"],
    "interfaces/filter/GlobalGuardWebFilter.java": [
        "职责范围", "执行顺序", "存储结构", "阻塞隔离"],
    "interfaces/filter/GlobalResponseTimeoutWebFilter.java": ["设计目标", "生效条件", "执行顺序"],
    "interfaces/filter/IpRateLimitWebFilter.java": [
        "限流实现", "违规计数口径", "封禁策略", "白名单", "空 User-Agent 处理"],
    "interfaces/filter/LocaleWebFilter.java": [
        "与 Spring MVC 的区别", "支持的语言", "解析流程", "执行顺序"],
    "interfaces/filter/MetricsWebFilter.java": ["采集指标", "采集范围", "使用示例"],
    "interfaces/filter/ScanTrafficGuardProperties.java": ["配置项", "匹配规则"],
    "interfaces/filter/ScanTrafficGuardWebFilter.java": [
        "职责范围", "拦截时机", "实现方式", "路径模式"],
    "interfaces/filter/TraceFilter.java": ["职责范围", "响应式适配", "说明"],
    # ── apex-system / application.dto ───────────────────────────────────
    "application/dto/AccountDeletionRequest.java": ["使用流程", "安全约束", "请求示例"],
    "application/dto/LoginRequest.java": ["字段校验", "请求示例", "安全说明"],
    "application/dto/RoleRequest.java": ["使用场景", "角色编码格式", "状态取值", "请求示例"],
    "application/dto/admin/AuditLogDTO.java": ["典型场景", "记录的操作类型"],
    "application/dto/admin/DataSourceMetricsResponse.java": [
        "指标构成", "健康判断", "告警阈值", "使用场景"],
    "application/dto/admin/DataSourceRequest.java": [
        "使用场景", "字段说明", "参数建议", "安全约束"],
    "application/dto/admin/DataSourceResponse.java": [
        "脱敏规则", "状态取值", "字段说明", "使用场景"],
    # ── apex-system / interfaces.aspect ────────────────────────────────
    "interfaces/aspect/AntiReplayAspect.java": [
        "校验流程", "响应式兼容", "存储结构", "Nonce 路径", "使用示例"],
    "interfaces/aspect/AutoRetryAspect.java": ["配置项", "适用范围", "实现说明"],
    "interfaces/aspect/HotSpotRateLimitAspect.java": [
        "限流流程", "Redisson 实现", "线程安全性"],
    "interfaces/aspect/IdempotentApiAspect.java": ["幂等键结构", "并发保护", "端点兼容"],
    "interfaces/aspect/OptimisticLockRetryAspect.java": ["重试策略", "触发条件"],
    # ── apex-system / application.assembler ───────────────────────────
    "application/assembler/GenConfigAssembler.java": ["职责范围", "映射规则", "设计要点"],
    "application/assembler/GenDatasourceAssembler.java": ["职责范围", "映射规则", "设计要点"],
    "application/assembler/GenTemplateAssembler.java": ["职责范围", "映射规则", "设计要点"],
    # ── apex-system / interfaces.security ─────────────────────────────
    "interfaces/security/JwtAuthenticationFilter.java": [
        "设计模式", "职责范围", "消息解析", "缓存策略"],
    "interfaces/security/OAuth2ResourceServerFilter.java": ["认证流程", "权限映射"],
    "interfaces/security/OidcAuthenticationSuccessHandler.java": [
        "职责范围", "认证流程", "启用条件", "响应式实现"],
    # ── apex-system / interfaces.exception ────────────────────────────
    "interfaces/exception/DegradeFallbackService.java": ["降级策略", "快照保存", "写入节流"],
    "interfaces/exception/GlobalExceptionHandler.java": ["异常映射", "实现模式"],
    "interfaces/exception/SentinelExceptionHandler.java": [
        "异常映射表", "降级策略", "消息解析"],
    # ── apex-system / 其余单文件包 ────────────────────────────────────
    "application/job/CronExpression.java": ["字段取值", "周字段约定", "解析实现"],
    "application/job/SearchIndexReconciliationJob.java": ["执行时机", "对账范围", "启用开关"],
    "application/listener/ResourceIndexEventListener.java": ["执行方式", "事件映射"],
    "application/support/sso/SamlProtocolAdapter.java": [
        "登录流程", "登出流程", "SAML 配置项", "实现要点"],
    "application/event/JwtConfigUpdatedEvent.java": ["触发场景", "订阅方行为"],
    "infrastructure/mq/listener/UserMessageListener.java": ["消息标签", "职责范围", "一致性说明"],
    "interfaces/util/ResponseUtil.java": ["职责范围", "实现模式", "响应格式"],
    "interfaces/service/KeycloakUserSyncService.java": [
        "职责范围", "同步规则", "阻塞隔离", "典型场景"],
}


def iter_sources(root: Path, module_filter: str):
    seen = set()
    for pattern in SCAN_GLOBS:
        for p in root.glob(pattern):
            if p in seen or not p.is_file():
                continue
            seen.add(p)
            rel = p.relative_to(root).as_posix()
            if module_filter and not rel.startswith(module_filter):
                continue
            yield p, rel


def h2_titles(src: str):
    return [m.group(2) for m in H2_RE.finditer(src)]


def apply_titles(src: str, titles):
    idx = [0]
    changed = [0]

    def repl(m):
        i = idx[0]
        idx[0] += 1
        new = titles[i]
        if new == m.group(2):
            return m.group(0)
        changed[0] += 1
        return m.group(1) + new + m.group(3)

    return H2_RE.sub(repl, src), changed[0]


def cmd_list(root: Path, module_filter: str) -> int:
    n = 0
    for p, rel in sorted(iter_sources(root, module_filter), key=lambda x: x[1]):
        try:
            src = p.read_text(encoding="utf-8")
        except (OSError, UnicodeDecodeError):
            continue
        titles = h2_titles(src)
        dups = {k: v for k, v in collections.Counter(titles).items() if v > 1}
        if not dups:
            continue
        n += 1
        print(f"{rel}\n    {titles}")
    print(f"\n含重复 <h2> 的文件：{n} 个", file=sys.stderr)
    return 0


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--dry-run", action="store_true")
    ap.add_argument("--module", default="", help="只处理该仓库相对路径前缀")
    ap.add_argument("--list", action="store_true", help="列出含重复标题的文件及标题序列")
    args = ap.parse_args()

    root = Path(__file__).resolve().parents[3]
    if not (root / "pom.xml").is_file():
        print(f"未能定位仓库根（{root}）", file=sys.stderr)
        return 2

    if args.list:
        return cmd_list(root, args.module)

    files_changed = titles_changed = skipped = 0
    for p, rel in sorted(iter_sources(root, args.module), key=lambda x: x[1]):
        key = next((k for k in TITLE_MAP if rel.endswith("/scaffold/" + k)), None)
        if key is None:
            continue
        titles = TITLE_MAP[key]
        try:
            src = p.read_text(encoding="utf-8")
        except (OSError, UnicodeDecodeError):
            print(f"  [SKIP] 读取失败: {rel}", file=sys.stderr)
            skipped += 1
            continue
        actual = len(h2_titles(src))
        if actual != len(titles):
            print(
                f"  [SKIP] {rel}: h2 实际 {actual} 个，映射 {len(titles)} 个，长度不匹配（不做部分改写）",
                file=sys.stderr,
            )
            skipped += 1
            continue
        new_src, n = apply_titles(src, titles)
        if n == 0:
            continue
        if not args.dry_run:
            p.write_text(new_src, encoding="utf-8")
        files_changed += 1
        titles_changed += n
        print(f"  [{'DRY' if args.dry_run else 'OK'}] {rel}: 改 {n} 处")

    verb = "将修改" if args.dry_run else "已修改"
    print(f"\n{verb} {files_changed} 个文件、{titles_changed} 处标题（跳过 {skipped} 个）")
    return 0


if __name__ == "__main__":
    sys.exit(main())
