package com.apex.scaffold.interfaces.monitor.dashboard;

/**
 * 监控大盘指标名与标签值常量目录。
 *
 * <p>集中声明 JVM、系统、连接池、Redis、安全、API/网关与核心业务指标的 Micrometer 名称，
 * 以及阻塞 IO 线程池分类名，供 {@link MonitorMetricsCollector}、
 * {@link MonitorHostMetrics} 与 {@link MonitorMiddlewareMetrics} 共享。</p>
 *
 * @author Apex Team
 * @version 1.2.0
 * @since 1.0.0
 */
final class MonitorMetricNames {

    /* ==================== JVM 与系统 ==================== */

    static final String M_JVM_MEMORY_USED = "jvm.memory.used";
    static final String M_JVM_MEMORY_COMMITTED = "jvm.memory.committed";
    static final String M_JVM_MEMORY_MAX = "jvm.memory.max";
    static final String M_JVM_THREADS_LIVE = "jvm.threads.live";
    static final String M_JVM_THREADS_PEAK = "jvm.threads.peak";
    static final String M_JVM_THREADS_DAEMON = "jvm.threads.daemon";
    static final String M_JVM_GC_PAUSE = "jvm.gc.pause";
    static final String M_JVM_CLASSES_LOADED = "jvm.classes.loaded";
    static final String M_JVM_CLASSES_UNLOADED = "jvm.classes.unloaded";
    static final String M_JVM_BUFFER_MEMORY = "jvm.buffer.memory.used";
    static final String M_SYSTEM_CPU = "system.cpu.usage";
    static final String M_PROCESS_CPU = "process.cpu.usage";
    static final String M_SYSTEM_CPU_COUNT = "system.cpu.count";
    static final String M_PROCESS_UPTIME = "process.uptime";
    static final String M_PROCESS_START_TIME = "process.start.time";
    static final String M_PROCESS_FILES_OPEN = "process.files.open.files";
    static final String M_PROCESS_FILES_MAX = "process.files.max.files";
    static final String M_PROCESS_RESIDENT = "process.resident.memory.bytes";
    static final String M_PROCESS_VIRTUAL = "process.virtual.memory.bytes";

    /* ==================== 连接池 ==================== */

    static final String M_DRUID_ACTIVE = "druid.connections.active";
    static final String M_DRUID_MAX = "druid.connections.max";
    static final String M_DRUID_IDLE = "druid.connections.idle";
    static final String M_HIKARI_ACTIVE = "hikaricp.connections.active";
    static final String M_HIKARI_MAX = "hikaricp.connections.max";
    static final String M_HIKARI_IDLE = "hikaricp.connections.idle";

    /* ==================== Redis 与安全 ==================== */

    static final String M_REDISSON_NODES = "redisson.nodes.total";
    static final String M_REDISSON_HEALTHY = "redisson.healthy";
    static final String M_REDIS_UP = "apex.security.redis.metrics.up";
    static final String M_REDIS_LAST_SUCCESS = "apex.security.redis.metrics.last.success.timestamp";
    static final String M_ACTIVE_SESSIONS = "apex.security.active.sessions";
    static final String M_IP_BLACKLIST = "apex.security.ip.blacklist.size";
    static final String M_TOKEN_BLACKLIST = "apex.security.token.blacklist.size";

    static final String M_RATE_LIMIT_REJECTED = "apex.security.rate.limit.rejected";
    static final String M_CIRCUIT_OPENED = "apex.security.circuit.breaker.opened";
    static final String M_IP_BLOCKED = "apex.security.ip.blocked";
    static final String M_LOGIN_FAILED = "apex.security.login.failed";
    static final String M_XSS_INTERCEPTED = "apex.security.xss.intercepted";
    static final String M_ANTI_REPLAY = "apex.security.anti.replay.rejected";
    static final String M_REPEAT_SUBMIT = "apex.security.repeat.submit.rejected";

    /* ==================== API 与网关 ==================== */

    static final String M_API_REQUEST_COUNT = "apex.api.request.count";
    static final String M_API_RESPONSE_TIME = "apex.api.response.time";
    static final String M_GATEWAY_REQUEST_COUNT = "apex.gateway.request.count";
    static final String M_GATEWAY_RESPONSE_TIME = "apex.gateway.response.time";

    /* ==================== 核心业务 ==================== */

    static final String M_BUSINESS_LOGIN_SUCCESS = "apex.business.login.success";
    static final String M_BUSINESS_REGISTER = "apex.business.register";
    static final String M_BUSINESS_UPLOAD = "apex.business.upload";
    static final String M_BUSINESS_CREDIT_CHANGE = "apex.business.credit.change";

    /* ==================== 阻塞 IO 线程池分类 ==================== */

    static final String POOL_TYPE_JDBC = "jdbc";
    static final String POOL_TYPE_CACHE = "cache";
    static final String POOL_TYPE_STORAGE = "storage";
    static final String POOL_TYPE_EVENT = "event";
    static final String POOL_TYPE_REMOTE = "remote";
    static final String POOL_TYPE_GENERAL = "general";

    /** 禁止外部实例化常量目录。 */
    private MonitorMetricNames() {}
}
