-- ============================================================
-- Seata Server (TC) MySQL 建表脚本
-- ============================================================
-- 用途
--   Seata Server 2.2.0 的 `store.mode=db` 模式需要以下四张表。
--   官方发布物未在镜像内附带 SQL（2026-11-30 实测：镜像内 find *.sql 为空），
--   部署时必须预先把本脚本应用到 Seata 所在库（默认 `seata`）。
--
-- 已按 Seata 2.x 官方 schema 结构编写（对应 apache/incubator-seata
-- script/server/db/mysql.sql）。字段长度/索引与 2.2.0 的
-- db 存储实现保持一致。
--
-- 注意
--   · branch_table 的 `branch_id` 为主键；global_table 的 xid 为主键。
--   · 若从 1.x 升级，需另行执行官方升级脚本，不在本文件范围内。
-- ============================================================

CREATE DATABASE IF NOT EXISTS `seata`
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE `seata`;

-- ---------- 全局事务表 ----------
CREATE TABLE IF NOT EXISTS `global_table`
(
    `xid`                       VARCHAR(128) NOT NULL,
    `transaction_id`            BIGINT,
    `status`                    TINYINT      NOT NULL,
    `application_id`            VARCHAR(32),
    `transaction_service_group` VARCHAR(32),
    `transaction_name`          VARCHAR(128),
    `timeout`                   INT,
    `begin_time`                BIGINT,
    `application_data`          VARCHAR(2000),
    `gmt_create`                DATETIME,
    `gmt_modified`              DATETIME,
    PRIMARY KEY (`xid`),
    KEY `idx_gmt_modified_status` (`gmt_modified`, `status`),
    KEY `idx_transaction_id` (`transaction_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;

-- ---------- 分支事务表 ----------
CREATE TABLE IF NOT EXISTS `branch_table`
(
    `branch_id`         BIGINT       NOT NULL,
    `xid`               VARCHAR(128) NOT NULL,
    `transaction_id`    BIGINT,
    `resource_group_id` VARCHAR(32),
    `resource_id`       VARCHAR(256),
    `branch_type`       VARCHAR(8),
    `status`            TINYINT,
    `client_id`         VARCHAR(64),
    `application_data`  VARCHAR(2000),
    `gmt_create`        DATETIME(6),
    `gmt_modified`      DATETIME(6),
    PRIMARY KEY (`branch_id`),
    KEY `idx_xid` (`xid`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;

-- ---------- 全局锁表 ----------
CREATE TABLE IF NOT EXISTS `lock_table`
(
    `row_key`        VARCHAR(128) NOT NULL,
    `xid`            VARCHAR(96),
    `transaction_id` BIGINT,
    `branch_id`      BIGINT       NOT NULL,
    `resource_id`    VARCHAR(256),
    `table_name`     VARCHAR(32),
    `pk`             VARCHAR(36),
    `gmt_create`     DATETIME,
    `gmt_modified`   DATETIME,
    PRIMARY KEY (`row_key`),
    KEY `idx_branch_id` (`branch_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;

-- ---------- 分布式锁表（TC 集群选主/元数据） ----------
CREATE TABLE IF NOT EXISTS `distributed_lock`
(
    `lock_key`  CHAR(20) NOT NULL,
    `lock_value` VARCHAR(20) NOT NULL,
    `expire`    BIGINT,
    PRIMARY KEY (`lock_key`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;

INSERT INTO `distributed_lock` (`lock_key`, `lock_value`, `expire`)
VALUES ('AsyncCommitting', ' ', 0)
ON DUPLICATE KEY UPDATE `lock_key` = `lock_key`;

INSERT INTO `distributed_lock` (`lock_key`, `lock_value`, `expire`)
VALUES ('RetryCommitting', ' ', 0)
ON DUPLICATE KEY UPDATE `lock_key` = `lock_key`;

INSERT INTO `distributed_lock` (`lock_key`, `lock_value`, `expire`)
VALUES ('RetryRollbacking', ' ', 0)
ON DUPLICATE KEY UPDATE `lock_key` = `lock_key`;

INSERT INTO `distributed_lock` (`lock_key`, `lock_value`, `expire`)
VALUES ('TxTimeoutCheck', ' ', 0)
ON DUPLICATE KEY UPDATE `lock_key` = `lock_key`;
