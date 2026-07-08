CREATE TABLE IF NOT EXISTS lesson_file (
  id                BIGINT       NOT NULL AUTO_INCREMENT,
  original_filename VARCHAR(255) NOT NULL,
  file_type         VARCHAR(50)  NOT NULL,
  file_size         BIGINT       NOT NULL,
  file_path         VARCHAR(500) NOT NULL,
  uploader          VARCHAR(100) NOT NULL,
  status            VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
  deleted           TINYINT      NOT NULL DEFAULT 0,
  created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS lesson_parse_result (
  id                 BIGINT       NOT NULL AUTO_INCREMENT,
  file_id            BIGINT       NOT NULL,
  title              VARCHAR(255) DEFAULT NULL,
  grade_subject      VARCHAR(255) DEFAULT NULL,
  teaching_objectives TEXT,
  keywords           VARCHAR(500) DEFAULT NULL,
  summary            TEXT,
  model_name         VARCHAR(100) DEFAULT NULL,
  duration_ms        BIGINT       DEFAULT NULL,
  fail_reason        VARCHAR(500) DEFAULT NULL,
  deleted            TINYINT      NOT NULL DEFAULT 0,
  created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE (file_id)
);
