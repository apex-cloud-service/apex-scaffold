# ============================================================
# Apex Scaffold - 多阶段构建镜像（微服务版）
# ============================================================
# 一个镜像只打包一个微服务（默认 apex-gateway，作为入口承载原单体 8080 职责）。
# 构建: podman build -f Containerfile --build-arg SERVICE_MODULE=apex-gateway -t apex-gateway:latest .
# 档位: BUILD_PROFILE = basic | standard | enterprise（默认 enterprise）
#   - basic/standard 沿用单体聚合包形态（§15.3），SERVICE_MODULE 取 apex-example；
#   - enterprise 按 §13.1 以 gateway + 各 service 镜像部署。
# 运行: podman run -p 8080:8080 \
#         -e SPRING_PROFILES_ACTIVE=prod,enterprise \
#         -e REDIS_HOST=... -e NACOS_SERVER_ADDR=... -e JWT_SECRET=... apex-gateway:latest
#       （业务服务另需 -e DB_HOST=... -e DB_PORT=3306 -e DB_NAME=apex_auth \
#         或 -e SPRING_DATASOURCE_URL=... 指向各自独立库）
# 详细说明见 docs/05-operations/deployment.md
# ============================================================

# ============================================================
# 1. Build Stage（编译 + 打包整个反应堆，按 SERVICE_MODULE 取产物）
# ============================================================
# 构建模式（BUILD_MODE）：
#   source（默认）— 容器内从源码构建。需要容器内可访问 Maven 仓库；依赖预下载
#                   （dependency:go-offline）在受限网络下可能长时间阻塞。
#   prebuilt      — 复用宿主机/CI 已构建的 <模块>/target/*.jar，容器只做运行镜像。
#                   适用于“先在 CI 里 mvnd verify，再打镜像”的流水线，构建最快且可离线。
#                   用法：podman build --build-arg BUILD_MODE=prebuilt ...
ARG BUILD_MODE=source

# 基础镜像固定 tag + digest，避免上游标签漂移破坏可复现性（P2-8）。
# JDK 必须为项目固定的 21.0.13+9（与 .sdkmanrc 的 21.0.13.0+9-tem 对应），
# 不再使用 maven:3.9-eclipse-temurin-21 浮动标签自带 Maven（构建工具改为固定版本 mvnd，
# 见下方 MVND_VERSION/MVND_SHA512；镜像 tag 精确到 21.0.13_9-jdk-jammy）。
FROM public.ecr.aws/docker/library/eclipse-temurin:21.0.13_9-jdk-jammy@sha256:a8b6e4da662e2ff710459e76be515a14746045c7a7493531d0901ca10a231501 AS builder

# 构建档位：basic / standard / enterprise
ARG BUILD_PROFILE=enterprise
# 目标微服务模块（决定运行时镜像内置哪个 fat jar；默认网关）
ARG SERVICE_MODULE=apex-gateway
# 模块物理目录（仓库根相对，第二阶段嵌套布局）。apex.sh image build 显式注入；
# 缺省按分组约定从 SERVICE_MODULE 推导（八个 service-jar 均在 apex-services-bom 下；
# apex-example 等其他分组模块需显式 --build-arg MODULE_PATH）。
ARG MODULE_PATH=apex-services-bom/${SERVICE_MODULE}
# 构建模式：source | prebuilt（见文件头说明）
ARG BUILD_MODE=source
# 项目版本（prebuilt 模式用于校验目标 JAR 是否存在）
ARG BUILD_VERSION=1.3.1

# 构建工具链固定（P2-8）：JDK 由基础镜像 tag+digest 固定为 21.0.13_9，
# 构建工具固定为 mvnd 2.0.0-rc-3（与 .sdkmanrc / AGENTS.md 第 0.5 节第 9 条一致），
# 归档下载后按 sha512 校验，校验失败或版本不符直接中止构建。
# 不走 SDKMAN（api.sdkman.io 在受限网络/CI 代理下返回 400，实测导致构建首步失败）。
ARG MVND_VERSION=2.0.0-rc-3
ARG MVND_SHA512=0ce79f554c45c8a978b48dc11d0df781395448b57294fceda97cc74d376127c3a63a1c355e8c49f0979aa8304625240def526f865ca574cf58f5e5f1052f58ae
ENV JAVA_HOME=/opt/java/openjdk
RUN apt-get update \
  && apt-get install -y --no-install-recommends curl ca-certificates zip unzip zsh \
  && rm -rf /var/lib/apt/lists/* \
  && curl -fsSL "https://github.com/mvndaemon/mvnd/releases/download/${MVND_VERSION}/maven-mvnd-${MVND_VERSION}-linux-amd64.tar.gz" \
       -o /tmp/mvnd.tar.gz \
  && printf '%s  /tmp/mvnd.tar.gz\n' "${MVND_SHA512}" | sha512sum -c - \
  && tar -xzf /tmp/mvnd.tar.gz -C /opt \
  && rm -f /tmp/mvnd.tar.gz \
  && ln -s "/opt/maven-mvnd-${MVND_VERSION}-linux-amd64" /opt/mvnd \
  && java -version 2>&1 | head -1 \
  && java -version 2>&1 | grep -F '21.0.13' >/dev/null \
  && /opt/mvnd/bin/mvnd --version | head -1 \
  && /opt/mvnd/bin/mvnd --version | grep -F "${MVND_VERSION}" >/dev/null
ENV PATH="/opt/mvnd/bin:${PATH}"

WORKDIR /app

# Maven 镜像加速。必须写到 $HOME/.m2/settings.xml：
# maven:3.9-eclipse-temurin-21 基础镜像里 MAVEN_CONFIG 为空，写在
# /usr/share/maven/ref/settings.xml 的配置只有在挂载该目录时才生效，
# 不挂载时会被完全忽略（实测：镜像内 mvn 仍从 repo.maven.apache.org 拉取，
# 表现为 master 构建里随机一个服务的 parent POM 解析失败）。
# 实测 /root/.m2/settings.xml 生效：mvn 输出 "Downloading from aliyun: …"。
RUN mkdir -p /root/.m2 && cat > /root/.m2/settings.xml <<'XML'
<?xml version="1.0" encoding="UTF-8"?>
<settings xmlns="http://maven.apache.org/SETTINGS/1.0.0">
  <mirrors>
    <mirror>
      <id>aliyun</id>
      <mirrorOf>central</mirrorOf>
      <name>Aliyun Maven Mirror</name>
      <url>https://maven.aliyun.com/repository/public</url>
    </mirror>
  </mirrors>
</settings>
XML

# 先拷贝全部模块的 pom.xml，充分利用容器层缓存（第二阶段起叶子嵌套于分组父目录）。
COPY pom.xml .
COPY apex-shared-parent/pom.xml apex-shared-parent/
COPY apex-components-parent/pom.xml apex-components-parent/
COPY apex-starters-parent/pom.xml apex-starters-parent/
COPY apex-applications-parent/pom.xml apex-applications-parent/
COPY apex-tools-parent/pom.xml apex-tools-parent/
COPY apex-business-parent/pom.xml apex-business-parent/
COPY apex-shared-parent/apex-common/pom.xml apex-shared-parent/apex-common/
COPY apex-starters-parent/apex-license-spring-boot-starter/pom.xml apex-starters-parent/apex-license-spring-boot-starter/
COPY apex-tools-parent/apex-license-tools/pom.xml apex-tools-parent/apex-license-tools/
COPY apex-shared-parent/apex-domain/pom.xml apex-shared-parent/apex-domain/
COPY apex-shared-parent/apex-infrastructure/pom.xml apex-shared-parent/apex-infrastructure/
COPY apex-components-parent/apex-workflow/pom.xml apex-components-parent/apex-workflow/
COPY apex-components-parent/apex-system/pom.xml apex-components-parent/apex-system/
COPY apex-applications-parent/apex-example/pom.xml apex-applications-parent/apex-example/
COPY apex-tools-parent/apex-generator/pom.xml apex-tools-parent/apex-generator/
COPY apex-services-bom/pom.xml apex-services-bom/
COPY apex-shared-parent/apex-api-contract/pom.xml apex-shared-parent/apex-api-contract/
COPY apex-services-bom/apex-gateway/pom.xml apex-services-bom/apex-gateway/
COPY apex-services-bom/apex-workflow-service/pom.xml apex-services-bom/apex-workflow-service/
COPY apex-components-parent/apex-file/pom.xml apex-components-parent/apex-file/
COPY apex-services-bom/apex-file-service/pom.xml apex-services-bom/apex-file-service/
COPY apex-components-parent/apex-office/pom.xml apex-components-parent/apex-office/
COPY apex-services-bom/apex-office-service/pom.xml apex-services-bom/apex-office-service/
COPY apex-services-bom/apex-system-service/pom.xml apex-services-bom/apex-system-service/
COPY apex-components-parent/apex-auth/pom.xml apex-components-parent/apex-auth/
COPY apex-services-bom/apex-auth-service/pom.xml apex-services-bom/apex-auth-service/
# 新能力模块的 POM 必须在依赖预下载阶段可见。
COPY apex-starters-parent/apex-job-spring-boot-starter/pom.xml apex-starters-parent/apex-job-spring-boot-starter/
COPY apex-starters-parent/apex-seata-spring-boot-starter/pom.xml apex-starters-parent/apex-seata-spring-boot-starter/
COPY apex-services-bom/apex-job-service/pom.xml apex-services-bom/apex-job-service/
COPY apex-services-bom/apex-masking-service/pom.xml apex-services-bom/apex-masking-service/
# 根 reactor 全部模块的 POM 都必须可见，否则 dependency:go-offline 解析反应堆失败。
COPY apex-shared-parent/apex-infrastructure-persistence/pom.xml apex-shared-parent/apex-infrastructure-persistence/
COPY apex-shared-parent/apex-infrastructure-cache/pom.xml apex-shared-parent/apex-infrastructure-cache/
COPY apex-shared-parent/apex-infrastructure-messaging/pom.xml apex-shared-parent/apex-infrastructure-messaging/
COPY apex-shared-parent/apex-infrastructure-remote/pom.xml apex-shared-parent/apex-infrastructure-remote/
COPY apex-shared-parent/apex-infrastructure-integration/pom.xml apex-shared-parent/apex-infrastructure-integration/
COPY apex-starters-parent/apex-storage-spring-boot-starter/pom.xml apex-starters-parent/apex-storage-spring-boot-starter/
COPY apex-components-parent/apex-integration/pom.xml apex-components-parent/apex-integration/
COPY apex-services-bom/apex-integration-service/pom.xml apex-services-bom/apex-integration-service/
COPY apex-services-bom/apex-aggregation-service/pom.xml apex-services-bom/apex-aggregation-service/
COPY apex-applications-parent/apex-boot-all/pom.xml apex-applications-parent/apex-boot-all/
COPY apex-tools-parent/apex-tools-deployment/pom.xml apex-tools-parent/apex-tools-deployment/
COPY apex-tools-parent/apex-tools-build/pom.xml apex-tools-parent/apex-tools-build/
COPY apex-business-parent/apex-knowledge/pom.xml apex-business-parent/apex-knowledge/
COPY apex-services-bom/apex-knowledge-service/pom.xml apex-services-bom/apex-knowledge-service/

COPY .sdkmanrc .
COPY scripts/build/init-build-env.sh scripts/build/init-build-env.sh

# 预下载依赖（仅 source 模式；prebuilt 模式直接使用宿主产物，不联网、不编译）。
# 容器内使用固定版本的 mvnd（2.0.0-rc-3，见上方安装与校验）与固定 JDK 21.0.13+9，
# 不使用 init-build-env.sh（该脚本面向开发机/CI 宿主机，依赖 SDKMAN 环境）。
# 带一次重试：公共镜像偶发 5xx/超时会让首次解析 parent POM 失败（实测 2026-12-05
# 连续多次 master 构建中各有一个服务失败在 "Non-resolvable parent POM …
# spring-boot-starter-parent"，失败与具体服务无关）。
# 重试必须清掉失败标记：Maven 3.9 把「上次解析失败」记在构件旁的 *.lastUpdated 里，
# 不清除时会直接报 "This failure was cached in the local repository" 而不重新请求
# （曾误用 rm -rf ~/.m2/repository/.cache，该目录与失败标记无关，重试实际无效）。
# 同时加 -U 强制更新，双保险。
RUN if [ "${BUILD_MODE}" = "source" ]; then \
      mvnd -B -q dependency:go-offline \
      || ( echo "首次依赖预下载失败，清除 *.lastUpdated 后强制更新重试一次"; \
           find ~/.m2/repository -name '*.lastUpdated' -delete 2>/dev/null; \
           mvnd -B -q -U dependency:go-offline ); \
    else echo "prebuilt 模式：跳过依赖预下载"; fi

# 下载 SkyWalking Java Agent（供运行时 -javaagent 接入，替代原 Zipkin/Brave）。
# 可选：BUNDLE_SKYWALKING_AGENT=false 时跳过下载与打包，运行阶段需同时设置
# SW_AGENT_ENABLED=false（默认 true 会要求探针存在）。在受限网络或不需要链路追踪时关闭。
# 下载或探针校验失败即中止构建，避免静默丢失链路追踪。
ARG SKYWALKING_AGENT_VERSION=9.7.0
ARG BUNDLE_SKYWALKING_AGENT=true
RUN if [ "${BUNDLE_SKYWALKING_AGENT}" = "true" ]; then \
      curl -fsSL "https://archive.apache.org/dist/skywalking/java-agent/${SKYWALKING_AGENT_VERSION}/apache-skywalking-java-agent-${SKYWALKING_AGENT_VERSION}.tgz" -o /tmp/skywalking-agent.tgz \
      && curl -fsSL "https://archive.apache.org/dist/skywalking/java-agent/${SKYWALKING_AGENT_VERSION}/apache-skywalking-java-agent-${SKYWALKING_AGENT_VERSION}.tgz.sha512" -o /tmp/skywalking-agent.sha512 \
      && printf '%s  /tmp/skywalking-agent.tgz\n' "$(cut -d ' ' -f 1 /tmp/skywalking-agent.sha512)" | sha512sum -c - \
      && tar -xzf /tmp/skywalking-agent.tgz -C /opt \
      && test -s /opt/skywalking-agent/skywalking-agent.jar \
      && cp /opt/skywalking-agent/optional-plugins/apm-spring-cloud-gateway-4.x-plugin-${SKYWALKING_AGENT_VERSION}.jar /opt/skywalking-agent/plugins/ \
      && cp /opt/skywalking-agent/optional-plugins/apm-spring-webflux-6.x-plugin-${SKYWALKING_AGENT_VERSION}.jar /opt/skywalking-agent/plugins/ \
      && rm -f /tmp/skywalking-agent.tgz /tmp/skywalking-agent.sha512; \
    else \
      mkdir -p /opt/skywalking-agent; \
      echo "BUNDLE_SKYWALKING_AGENT=false：镜像不内置 SkyWalking 探针，运行时请设置 SW_AGENT_ENABLED=false"; \
    fi

# 拷贝全部源码并构建（跳过测试；单元/集成测试由 CI 阶段执行）。
# 使用固定版本 mvnd；BUILD_PROFILE 通过 -P 传入，与根 POM 的 basic/standard/enterprise 对应。
# prebuilt 模式不重新编译：目标 JAR 已由 CI/宿主机构建，COPY 后直接进入运行阶段。
COPY . .
RUN if [ "${BUILD_MODE}" = "source" ]; then \
      mvnd -B -DskipTests -P "${BUILD_PROFILE}" clean package; \
    else \
      test -f "${MODULE_PATH}/target/${SERVICE_MODULE}-${BUILD_VERSION}.jar" \
        || { echo "prebuilt 模式缺少 ${MODULE_PATH}/target/${SERVICE_MODULE}-${BUILD_VERSION}.jar，请先在宿主机执行 mvnd package" >&2; exit 1; }; \
    fi

# ============================================================
# 2. Runtime Stage（仅含 JRE + 选中微服务的可执行 jar）
# ============================================================
FROM docker.io/library/eclipse-temurin:21-jre-alpine@sha256:5d7689f47d670aca766b9503a70bccc2d73b4eb9221ae8f714ae958313c4ce70

# 时区数据（alpine 精简镜像默认不含）
RUN apk add --no-cache tzdata

# 构建参数（注入运行元数据）
ARG BUILD_PROFILE=enterprise
ARG BUILD_VERSION=1.3.1
ARG SERVICE_MODULE=apex-gateway
ARG MODULE_PATH=apex-services-bom/${SERVICE_MODULE}
# 是否内置 SkyWalking 探针（与 builder 阶段同名参数保持一致，用于运行时降级判断）
ARG BUNDLE_SKYWALKING_AGENT=true
# ------------------------------------------------------------
# 端口（BE-073 S3 修复缺陷 B）
# ------------------------------------------------------------
# 背景：原实现三个端口的 ARG 默认值统一为 8080，与各服务 application.yml 中的
#   实际端口（auth 8081 / system 8082+管理8083 / office 8084 / file 8085 /
#   workflow 8093 / integration 8094+管理8097 / aggregation 8098 / masking 8096 /
#   knowledge 8100 / job 8095）不一致，导致镜像 EXPOSE 与 HEALTHCHECK 指向错误端口，
#   K8s 探针在部分服务上必然失败（2026-11-29 实跑发现）。
#
# 修复方式：按 SERVICE_MODULE 查表得出该服务的默认端口；仍允许 compose/k8s 通过
#   显式 --build-arg SERVICE_PORT / MANAGEMENT_PORT / HEALTHCHECK_PORT 覆盖，
#   以便动态端口场景（如 SERVER_PORT 注入）与镜像元数据保持一致。
# ------------------------------------------------------------
ARG SERVICE_PORT=
ARG MANAGEMENT_PORT=
ARG HEALTHCHECK_PORT=

# 按模块名映射默认端口（业务端口 / 管理端口）；未列出的模块回退 8080。
RUN set -eu; \
    case "${SERVICE_MODULE}" in \
      apex-gateway)               sp=8080; mp=8080 ;; \
      apex-auth-service)          sp=8081; mp=8081 ;; \
      apex-system-service)        sp=8082; mp=8083 ;; \
      apex-office-service)        sp=8084; mp=8084 ;; \
      apex-file-service)          sp=8085; mp=8085 ;; \
      apex-workflow-service)      sp=8093; mp=8093 ;; \
      apex-integration-service)   sp=8094; mp=8097 ;; \
      apex-job-service)           sp=8095; mp=8095 ;; \
      apex-masking-service)       sp=8096; mp=8096 ;; \
      apex-aggregation-service)   sp=8098; mp=8098 ;; \
      apex-knowledge-service)     sp=8100; mp=8100 ;; \
      *)                          sp=8080; mp=8080 ;; \
    esac; \
    effective_service="${SERVICE_PORT:-$sp}"; \
    effective_mgmt="${MANAGEMENT_PORT:-$mp}"; \
    effective_health="${HEALTHCHECK_PORT:-$effective_service}"; \
    mkdir -p /app; \
    printf 'SERVICE_PORT=%s\nMANAGEMENT_PORT=%s\nHEALTHCHECK_PORT=%s\n' \
      "$effective_service" "$effective_mgmt" "$effective_health" > /app/ports.env; \
    chmod 0644 /app/ports.env; \
    cat /app/ports.env

# EXPOSE 只接受字面量/ARG，且**不支持端口区间**：写成 `EXPOSE 8080-8100` 时
# `docker load` 会报 `invalid port '8080-8100'`（2026-11-29 实测）。
# 这里逐个列出本仓实际使用的端口；具体生效端口以 /app/ports.env 与容器内
# 实际监听为准（docker inspect / 容器内 netstat 可核对）。
# 端口清单：网关 8080、auth 8081、system 8082/8083、office 8084、file 8085、
# workflow 8093、integration 8094/8097、job 8095、masking 8096、
# aggregation 8098、knowledge 8100。
EXPOSE 8080 18080 8081 8082 8083 8084 8085 8093 8094 8095 8096 8097 8098 8100

# 创建非 root 用户
# ------------------------------------------------------------------
# 显式指定 UID/GID = 10001（BE-073 S4）。
# 原因：Alpine 的 `adduser -S` 按系统账号区间分配（实测 appuser=100 / appgroup=101），
#   而 K8s 清单统一以 runAsUser/runAsGroup/fsGroup=10001 约束。
#   两侧不一致会导致容器内 /app/logs 不可写、Pod CrashLoop。
#   此处固定 UID/GID，使镜像与 k8s/deployment.yaml、charts/values.yaml 强一致，
#   且不受 Alpine 系统账号区间变动影响。
# ------------------------------------------------------------------
ARG APP_UID=10001
ARG APP_GID=10001
RUN addgroup -g "${APP_GID}" -S appgroup \
    && adduser -u "${APP_UID}" -S appuser -G appgroup \
    && id appuser

WORKDIR /app

# 拷贝目标微服务的可执行 fat jar（无 classifier，唯一 *.jar）
COPY --from=builder /app/${MODULE_PATH}/target/${SERVICE_MODULE}-*.jar /app/app.jar

# 拷贝已校验的 SkyWalking Java Agent
COPY --from=builder /opt/skywalking-agent /app/skywalking-agent

# 预创建运行时写目录并授权给非 root 用户（日志 LOG_PATH、本地存储 STORAGE_LOCAL_BASE_PATH）
RUN mkdir -p /app/logs /app/data/storage \
    && chown -R appuser:appgroup /app/logs /app/data/storage

# Agent 日志写入 appuser 已获授权的目录，避免默认探针目录不可写。
ENV SW_LOGGING_DIR="/app/logs/skywalking"

# 运行环境变量（均可被 podman run -e / compose environment 覆盖）
# JVM 生产级调优默认（与 compose 默认值保持一致，改这里需同步 podman-compose.yml）：
#   -Xms/-Xmx            堆内存 初始(最小)512m / 最大 1024m
#   -XX:+UseG1GC          G1 垃圾回收器；-XX:MaxGCPauseMillis=200 目标最大停顿
#   -XX:MetaspaceSize/-XX:MaxMetaspaceSize  元空间初始 256m / 上限 512m
#   -XX:+HeapDumpOnOutOfMemoryError          OOM 自动堆转储到 /app/logs
#   -XX:+ExitOnOutOfMemoryError              OOM 后退出进程，便于容器/编排自动重启
#   -Xlog:gc*:file=...                       滚动 GC 日志（5 份 × 20m，/app/logs 已预创建）
#   -Dfile.encoding=UTF-8 -Djava.security.egd=file:/dev/./urandom
# 链路追踪（SkyWalking Agent，以 -javaagent 方式接入，无编译期依赖）：
#   通过 SW_AGENT_ENABLED 开关（默认 true）；SW_AGENT_JAR 指定探针路径（镜像内已 COPY 到 /app/skywalking-agent）。
#   agent 依据 SW_AGENT_NAME 上报服务名，依据 SW_AGENT_COLLECTOR_BACKEND_SERVICES 连接 OAP（默认 skywalking-oap:11800），
#   日志通过 SkyWalking Toolkit Provider 输出 TID，再由 Filebeat 转为 tid；业务 traceId 独立保留，不依赖 MDC 自动注入。
ENV SW_AGENT_ENABLED="${SW_AGENT_ENABLED:-true}"
ENV SW_AGENT_JAR="${SW_AGENT_JAR:-/app/skywalking-agent/skywalking-agent.jar}"
ENV JAVA_OPTS="-Xms512m -Xmx1024m -XX:+UseG1GC -XX:MaxGCPauseMillis=200 -XX:MetaspaceSize=256m -XX:MaxMetaspaceSize=512m -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/app/logs/heapdump.hprof -XX:+ExitOnOutOfMemoryError -Xlog:gc*:file=/app/logs/gc.log:time,uptime,level,tags:filecount=5,filesize=20m -Dfile.encoding=UTF-8 -Djava.security.egd=file:/dev/./urandom"
# SkyWalking Agent 参数（仅当 SW_AGENT_ENABLED=true 时经 ENTRYPOINT 拼接到 -javaagent）
ENV SW_AGENT_NAME="${SERVICE_MODULE}"
ENV SW_AGENT_COLLECTOR_BACKEND_SERVICES="${SW_AGENT_COLLECTOR_BACKEND_SERVICES:-skywalking-oap:11800}"
ENV SPRING_PROFILES_ACTIVE="prod,${BUILD_PROFILE}"
ENV TZ="Asia/Shanghai"
ENV LOG_PATH="/app/logs"
# 仅独立管理端口可设置 MANAGEMENT_SERVER_ADDRESS；同端口服务沿用业务监听地址。
ENV APEX_BUILD_PROFILE="${BUILD_PROFILE}"
ENV APEX_BUILD_VERSION="${BUILD_VERSION}"
ENV APEX_SERVICE_MODULE="${SERVICE_MODULE}"

# 业务端口 + 管理端口（Actuator / Prometheus）

# 健康检查：依据 readiness HTTP 状态标记健康；重启策略由编排器配置。
# 健康检查端口取自构建期解析的 /app/ports.env（BE-073 S3 缺陷 B 修复），
# 避免镜像 EXPOSE/HEALTHCHECK 与各服务真实端口不一致。
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 \
  CMD . /app/ports.env 2>/dev/null; \
      PORT="${HEALTHCHECK_PORT:-${SERVICE_PORT:-8080}}"; \
      wget -qO- "http://127.0.0.1:${PORT}/actuator/health/readiness" > /dev/null || exit 1

USER appuser

# 启用 Agent 时必须存在可读且非空的探针；显式设置 SW_AGENT_ENABLED=false 可关闭。
# 若镜像构建时 BUNDLE_SKYWALKING_AGENT=false（未内置探针），默认自动降级为不加载，
# 避免“默认 true + 探针缺失”导致容器启动即退出。
ENV BUNDLE_SKYWALKING_AGENT="${BUNDLE_SKYWALKING_AGENT}"
ENTRYPOINT ["sh", "-c", ". /app/ports.env 2>/dev/null; AGENT_OPTS=''; if [ \"${SW_AGENT_ENABLED:-true}\" = \"true\" ]; then if [ ! -r \"${SW_AGENT_JAR}\" ] || [ ! -s \"${SW_AGENT_JAR}\" ]; then if [ \"${BUNDLE_SKYWALKING_AGENT:-true}\" = \"false\" ]; then echo 'SkyWalking Agent not bundled (BUNDLE_SKYWALKING_AGENT=false), running without agent' >&2; else echo 'SkyWalking Agent is enabled but its JAR is missing, unreadable or empty' >&2; exit 1; fi; else AGENT_OPTS=\"-javaagent:${SW_AGENT_JAR}\"; fi; fi; exec java $AGENT_OPTS $JAVA_OPTS -jar /app/app.jar"]
