-- 教案文件上传 + AI 辅助解析模块 —— 数据库初始化脚本
-- 适用 MySQL 8.0，字符集 utf8mb4
-- 执行方式：
--   mysql -uroot -proot < sql/init.sql
--   或在 MySQL 客户端中 source 该文件

CREATE DATABASE IF NOT EXISTS lesson_db
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_general_ci;

USE lesson_db;

-- 教案文件基础信息表（业务表，逻辑删除）
CREATE TABLE IF NOT EXISTS lesson_file (
  id                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '文件ID',
  original_filename VARCHAR(255) NOT NULL                COMMENT '原始文件名',
  file_type         VARCHAR(50)  NOT NULL                COMMENT '文件类型/扩展名(pdf/doc/docx)',
  file_size         BIGINT       NOT NULL                COMMENT '文件大小(字节)',
  file_path         VARCHAR(500) NOT NULL                COMMENT '本地存储相对路径',
  uploader          VARCHAR(100) NOT NULL                COMMENT '上传人',
  status            VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                                           COMMENT '状态: PENDING/PARSING/SUCCESS/FAILED',
  deleted           TINYINT      NOT NULL DEFAULT 0       COMMENT '逻辑删除: 0-未删 1-已删',
  created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                           ON UPDATE CURRENT_TIMESTAMP     COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_status (status),
  KEY idx_uploader (uploader),
  KEY idx_deleted (deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='教案文件表';

-- 教案解析结果表（业务表，逻辑删除）
CREATE TABLE IF NOT EXISTS lesson_parse_result (
  id                 BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  file_id            BIGINT       NOT NULL                COMMENT '关联文件ID',
  title              VARCHAR(255) DEFAULT NULL            COMMENT '教案标题',
  grade_subject      VARCHAR(255) DEFAULT NULL            COMMENT '年级学科',
  teaching_objectives TEXT                               COMMENT '教学目标',
  keywords           VARCHAR(500) DEFAULT NULL            COMMENT '关键词(逗号分隔)',
  summary            TEXT                               COMMENT '摘要',
  model_name         VARCHAR(100) DEFAULT NULL            COMMENT '模型名称/Mock标识',
  duration_ms        BIGINT       DEFAULT NULL            COMMENT '解析耗时(毫秒)',
  fail_reason        VARCHAR(500) DEFAULT NULL            COMMENT '失败原因',
  deleted            TINYINT      NOT NULL DEFAULT 0       COMMENT '逻辑删除: 0-未删 1-已删',
  created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                            ON UPDATE CURRENT_TIMESTAMP     COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_file_id (file_id),
  KEY idx_deleted (deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='教案解析结果表';
