# ============================================================
# Seata Server（TC）派生镜像 — 补齐 MySQL JDBC 驱动（BE-074 缺陷⑭）
# ============================================================
# 为什么需要本文件
#   apache/seata-server:2.2.0 的官方镜像**不带 MySQL JDBC 驱动**，而
#   `store.mode=db` 必须能在 classpath 上 `Class.forName("com.mysql.cj.jdbc.Driver")`。
#   2026-11-30 实测：
#     · 镜像 classpath = /seata-server/resources:/seata-server/classes:/seata-server/libs/*
#     · `-Dloader.path` 仅用于错误文案（AbstractDataSourceProvider 反编译确认），
#       把驱动放进 resources/jdbc/ 或调整 LOADER_PATH **都不能**让类加载成功。
#   因此唯一可靠做法是把驱动放进 /seata-server/libs/（libs/* 才在 classpath 通配符上）。
#
# 用法
#   podman-compose.yml 中 seata-tc 服务的 `build` 字段引用本文件；
#   也可手动：podman build -t apex/seata-server:2.2.0-mysql config/seata
#
# 说明
#   · 构建期从 Maven Central 拉取驱动，不把二进制 jar 提交进仓库。
#   · 版本与业务侧 mysql-connector-j 对齐（8.0.33）。
# ============================================================
FROM docker.io/apache/seata-server:2.2.0

USER root

ARG MYSQL_DRIVER_VERSION=8.0.33
ARG MYSQL_DRIVER_URL=https://repo1.maven.org/maven2/com/mysql/mysql-connector-j/${MYSQL_DRIVER_VERSION}/mysql-connector-j-${MYSQL_DRIVER_VERSION}.jar

# 放到 libs/（classpath 通配符命中），而非 resources/jdbc/（仅供错误文案）
ADD ${MYSQL_DRIVER_URL} /seata-server/libs/mysql-connector-j-${MYSQL_DRIVER_VERSION}.jar
RUN set -eux; \
    f="/seata-server/libs/mysql-connector-j-${MYSQL_DRIVER_VERSION}.jar"; \
    test -s "$f"; \
    chmod 644 "$f"; \
    ls -l "$f"

# 保持官方镜像默认用户（root）：logback 需写 /root/logs/seata，
# 改成非 0 uid 会导致 FileOutputStream 权限失败后 TC 直接退出（2026-11-30 实测）。