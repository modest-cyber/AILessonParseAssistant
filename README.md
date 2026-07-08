# lesson-parse-assistant

教案文件上传 + AI 辅助解析模块。

## 1. 项目目标与业务场景

**目标**：提供一个后端服务，支持教师上传教案文件（PDF/DOC/DOCX），通过 AI 引擎自动提取教案中的结构化信息（标题、年级学科、教学目标、关键词、摘要），减少教师手动录入工作量，为后续教案库检索与推荐提供数据基础。

**业务场景**：
- 教师在备课完成后，将教案上传至平台，系统自动解析并归档
- 教务管理人员批量导入教案，系统统一提取结构化标签便于检索
- 对接下游系统（如教案推荐、教案质量评估）时，可通过 API 获取结构化数据

**本期交付范围**：仅后端 API，AI 解析为 Mock 模式，但架构已预留真实模型扩展点（DeepSeek / 通义千问 / Ollama）。

## 2. 技术栈

| 维度 | 选型 |
|------|------|
| 语言 | Java 21（兼容 Java 17） |
| 框架 | Spring Boot 3.3.5 |
| ORM | MyBatis Plus 3.5.7 |
| 数据库 | MySQL 8.0 |
| 构建 | Maven |
| 文件存储 | 本地目录（配置化路径） |
| AI 解析 | Mock 模式（可替换为 DeepSeek / 通义千问 / Ollama） |
| 测试 | JUnit 5 + H2 + TestRestTemplate（黑盒测试） |

**依赖注入**：Controller、Service 实现类等 Spring Bean 统一使用 `@Autowired` 字段注入（已在源码中补充类级 / 方法级 JavaDoc 注解）。

## 3. 启动方式（含数据库初始化说明）

### 前置条件

- JDK 21+（Java 17 需修改 `pom.xml` 中 `java.version` 为 17）
- Maven 3.8+
- MySQL 8.0

### 步骤

```bash
# 1. 创建数据库及表
#    执行 sql/init.sql 会自动建库 lesson_db 并创建两张业务表
mysql -uroot -proot < sql/init.sql

# 2. （可选）修改数据库连接配置
#    编辑 src/main/resources/application.yml，修改 spring.datasource.username/password

# 3. 启动服务
mvn spring-boot:run

#    或打包后运行
mvn clean package -DskipTests
java -jar target/lesson-parse-assistant-1.0.0.jar

# 4. 验证服务是否启动成功
curl http://localhost:8080/api/files
# 返回: {"code":0,"message":"ok","data":{"list":[],"total":0}}
```

### 使用内存数据库（无需 MySQL，用于测试）

```bash
# 使用 test profile 启动，自动切换 H2 内存数据库
set SPRING_PROFILES_ACTIVE=test
mvn spring-boot:run
```

## 4. 数据库建表 SQL 说明

建表脚本见 `sql/init.sql`，执行后创建 `lesson_db` 数据库及两张业务表。

### lesson_file（教案文件表）

```sql
CREATE TABLE lesson_file (
  id                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '文件ID',
  original_filename VARCHAR(255) NOT NULL                COMMENT '原始文件名',
  file_type         VARCHAR(50)  NOT NULL                COMMENT '文件类型(pdf/doc/docx)',
  file_size         BIGINT       NOT NULL                COMMENT '文件大小(字节)',
  file_path         VARCHAR(500) NOT NULL                COMMENT '本地存储相对路径',
  uploader          VARCHAR(100) NOT NULL                COMMENT '上传人',
  status            VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                                       COMMENT 'PENDING/PARSING/SUCCESS/FAILED',
  deleted           TINYINT      NOT NULL DEFAULT 0       COMMENT '逻辑删除: 0-未删 1-已删',
  created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_status (status),
  KEY idx_uploader (uploader),
  KEY idx_deleted (deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='教案文件表';
```

### lesson_parse_result（教案解析结果表）

```sql
CREATE TABLE lesson_parse_result (
  id                 BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  file_id            BIGINT       NOT NULL                COMMENT '关联文件ID',
  title              VARCHAR(255) DEFAULT NULL            COMMENT '教案标题',
  grade_subject      VARCHAR(255) DEFAULT NULL            COMMENT '年级学科',
  teaching_objectives TEXT                               COMMENT '教学目标',
  keywords           VARCHAR(500) DEFAULT NULL            COMMENT '关键词(逗号分隔)',
  summary            TEXT                               COMMENT '摘要',
  model_name         VARCHAR(100) DEFAULT NULL            COMMENT '模型名称',
  duration_ms        BIGINT       DEFAULT NULL            COMMENT '解析耗时(毫秒)',
  fail_reason        VARCHAR(500) DEFAULT NULL            COMMENT '失败原因',
  deleted            TINYINT      NOT NULL DEFAULT 0       COMMENT '逻辑删除: 0-未删 1-已删',
  created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_file_id (file_id),
  KEY idx_deleted (deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='教案解析结果表';
```

### 关键设计说明

- **逻辑删除（软删除）**：两张表均含 `deleted` 字段（0 未删 / 1 已删），由 MyBatis Plus `@TableLogic` 托管。所有查询自动附加 `deleted = 0` 条件；删除操作只置位标记、不物理移除行，保证业务数据可审计、可恢复。
- **状态机**：`PENDING → PARSING → SUCCESS / FAILED`（`FAILED` 可重试回到 `PARSING`）
- **唯一约束**：`lesson_parse_result.file_id` 唯一，保证一个文件仅保留一份解析结果

### 字段严格对照（按需求规范）

下表逐字段对照需求规范，确保数据库字段与接口返回严格一致。

**lesson_file（教案文件表）**

| 需求字段 | 数据库列 | 类型 | 说明 |
|----------|----------|------|------|
| 文件基础信息 | `id` | BIGINT | 文件ID（主键自增） |
| 原始文件名 | `original_filename` | VARCHAR(255) | 上传时的原文件名 |
| 文件类型 | `file_type` | VARCHAR(50) | 扩展名 pdf/doc/docx |
| 文件大小 | `file_size` | BIGINT | 字节数 |
| 路径 | `file_path` | VARCHAR(500) | 本地存储相对路径 |
| 上传人 | `uploader` | VARCHAR(100) | 上传人标识 |
| 状态 | `status` | VARCHAR(20) | PENDING/PARSING/SUCCESS/FAILED |
| 创建时间 | `created_at` | DATETIME | 创建时间 |
| 更新时间 | `updated_at` | DATETIME | 更新时间 |
| （逻辑删除） | `deleted` | TINYINT | 0-未删 / 1-已删 |

**lesson_parse_result（教案解析结果表）**

| 需求字段 | 数据库列 | 类型 | 说明 |
|----------|----------|------|------|
| 关联文件 | `file_id` | BIGINT | 关联 lesson_file.id（唯一） |
| 教案标题 | `title` | VARCHAR(255) | 教案标题 |
| 年级学科 | `grade_subject` | VARCHAR(255) | 年级学科 |
| 教学目标 | `teaching_objectives` | TEXT | 教学目标 |
| 关键词 | `keywords` | VARCHAR(500) | 关键词（逗号分隔） |
| 摘要 | `summary` | TEXT | 摘要 |
| 模型名称 / Mock 标识 | `model_name` | VARCHAR(100) | 模型名称 / Mock 标识 |
| 解析耗时 | `duration_ms` | BIGINT | 解析耗时（毫秒） |
| 失败原因 | `fail_reason` | VARCHAR(500) | 失败原因 |
| 时间字段 | `created_at` / `updated_at` | DATETIME | 创建 / 更新时间 |
| （逻辑删除） | `deleted` | TINYINT | 0-未删 / 1-已删 |

## 5. 接口说明

### 接口地址一览（按需求规范）

| 需求 | 方法 | 路径 | 说明 |
|------|------|------|------|
| 文件上传 | POST | `/api/files/upload` | 上传 PDF/DOC/DOCX（≤50MB） |
| 文件列表 | GET | `/api/files` | 获取文件列表 |
| 文件详情 | GET | `/api/files/{id}` | 获取单个文件详情 |
| 文件状态 | GET | `/api/files/{id}/status` | 获取文件处理状态 |
| AI 辅助解析 | POST | `/api/files/{id}/parse` | 触发解析，状态 PENDING→PARSING→SUCCESS/FAILED |
| 解析结果查询 | GET | `/api/files/{id}/parse-result` | 未完成返回状态；失败返回原因 |

统一响应格式：

```json
{ "code": 0, "message": "ok", "data": { ... } }
```

`code = 0` 表示成功，非 0 表示错误。所有时间字段格式为 `yyyy-MM-dd HH:mm:ss`。

### 5.1 文件上传

统一响应格式：

```json
{ "code": 0, "message": "ok", "data": { ... } }
```

`code = 0` 表示成功，非 0 表示错误。所有时间字段格式为 `yyyy-MM-dd HH:mm:ss`。

### 5.1 文件上传

```
POST /api/files/upload
Content-Type: multipart/form-data

file:     <二进制文件>    必填，仅允许 pdf/doc/docx，≤50MB
uploader: teacher_li    必填，上传人标识
```

成功响应 `201 Created`：

```json
{
  "code": 0, "message": "ok",
  "data": {
    "id": 1,
    "originalFilename": "初三数学教案.pdf",
    "fileType": "pdf",
    "fileSize": 123456,
    "uploader": "teacher_li",
    "status": "PENDING",
    "createdAt": "2026-07-08 11:00:00"
  }
}
```

格式错误响应 `400 Bad Request`：

```json
{ "code": 400, "message": "不支持的文件类型: txt，仅允许 pdf/doc/docx", "data": null }
```

### 5.2 文件列表

```
GET /api/files
```

```json
{
  "code": 0, "message": "ok",
  "data": { "list": [ ... ], "total": 2 }
}
```

### 5.3 文件详情

```
GET /api/files/{id}
```

```json
{
  "code": 0, "message": "ok",
  "data": {
    "id": 1, "originalFilename": "初三数学教案.pdf",
    "fileType": "pdf", "fileSize": 123456,
    "filePath": "uuid-filename.pdf",
    "uploader": "teacher_li", "status": "PENDING",
    "createdAt": "2026-07-08 11:00:00", "updatedAt": "2026-07-08 11:00:00"
  }
}
```

### 5.4 文件状态

```
GET /api/files/{id}/status
```

```json
{ "code": 0, "message": "ok", "data": { "id": 1, "status": "PENDING" } }
```

### 5.5 触发 AI 解析

```
POST /api/files/{id}/parse
```

前置条件：文件状态为 `PENDING` 或 `FAILED`（否则返回 400）。

```json
{ "code": 0, "message": "ok", "data": { "id": 1, "status": "SUCCESS" } }
```

### 5.6 解析结果查询

```
GET /api/files/{id}/parse-result
```

解析成功：

```json
{
  "code": 0, "message": "ok",
  "data": {
    "fileId": 1, "status": "SUCCESS",
    "title": "初三数学教案",
    "gradeSubject": "九年级/数学",
    "teachingObjectives": "通过《初三数学教案》一课...",
    "keywords": "数学,初三数学教案,教学设计,课堂活动",
    "summary": "本教案《初三数学教案》面向九年级/数学学生...",
    "modelName": "mock-v1",
    "durationMs": 5,
    "failReason": null
  }
}
```

解析失败：

```json
{
  "code": 0, "message": "ok",
  "data": {
    "fileId": 1, "status": "FAILED",
    "failReason": "模拟解析失败：文件名包含触发关键词 'error'"
  }
}
```

未完成（PENDING / PARSING）：
```json
{
  "code": 0, "message": "ok",
  "data": { "fileId": 1, "status": "PENDING" }
}
```

## 6. 自测记录

以下为使用 `curl` 对本地运行的服务进行的真实自测记录。

### 6.1 正常上传 PDF（4MB）

```bash
curl -X POST http://localhost:8080/api/files/upload \
  -F "file=@素材/1_lecture1_预备知识.pdf" \
  -F "uploader=teacher_li"
```

**结果**：HTTP `201 Created`
```json
{
  "code": 0, "message": "ok",
  "data": {
    "id": 3, "originalFilename": "1_lecture1_预备知识.pdf",
    "fileType": "pdf", "fileSize": 4138656,
    "uploader": "teacher_li", "status": "PENDING"
  }
}
```

### 6.2 文件格式错误（上传 .txt）

```bash
curl -X POST http://localhost:8080/api/files/upload \
  -F "file=@素材/ces.txt" \
  -F "uploader=teacher_li"
```

**结果**：HTTP `400 Bad Request`
```json
{
  "code": 400,
  "message": "不支持的文件类型: txt，仅允许 pdf/doc/docx",
  "data": null
}
```

### 6.3 解析成功（上传 → 解析 → 查询结果）

```bash
# 上传
curl -X POST http://localhost:8080/api/files/upload \
  -F "file=@素材/test.docx" -F "uploader=teacher_wang"
# 记录返回的 id（假设为 4）

# 触发解析
curl -X POST http://localhost:8080/api/files/4/parse

# 查询解析结果
curl http://localhost:8080/api/files/4/parse-result
```

**结果**：解析返回 `status: "SUCCESS"`，查询结果获得完整结构化字段：
```json
{
  "code": 0, "message": "ok",
  "data": {
    "fileId": 4, "status": "SUCCESS",
    "title": "test", "gradeSubject": "未知年级/通用",
    "keywords": "通用,test,教学设计,课堂活动",
    "modelName": "mock-v1", "durationMs": 0
  }
}
```

### 6.4 解析失败（文件名含 error 关键词触发）

```bash
# 创建一个文件名包含 error 的文件
echo "test content" > /tmp/error_test.pdf

# 上传
curl -X POST http://localhost:8080/api/files/upload \
  -F "file=@/tmp/error_test.pdf" -F "uploader=teacher"
# 记录返回的 id（假设为 5）

# 触发解析（应失败）
curl -X POST http://localhost:8080/api/files/5/parse

# 查询失败原因
curl http://localhost:8080/api/files/5/parse-result
```

**结果**：解析状态为 `FAILED`，失败原因：
```json
{
  "code": 0, "message": "ok",
  "data": {
    "fileId": 5, "status": "FAILED",
    "failReason": "模拟解析失败：文件名包含触发关键词 'error'"
  }
}
```

## 7. AI 工具使用说明

### 使用的 AI 工具

本项目在开发过程中使用了 **Claude (opencode)** 作为主要 AI 辅助工具。

### AI 帮助完成的内容

- **项目脚手架**：生成 Maven `pom.xml` 配置、`application.yml` 配置、Spring Boot 启动类及完整包结构
- **数据库 DDL**：`lesson_file` / `lesson_parse_result` 表结构设计，包含逻辑删除字段及索引
- **Mock AI 解析实现**：`MockAiParseProvider` 动态拼装逻辑（按文件名推断年级学科、标题等），配置化失败模拟（`fail-keyword` / `fail-rate`）
- **AiParseProvider 可替换架构**：接口定义、工厂类、异常类，预留 DeepSeek / 通义千问 / Ollama 扩展点
- **全局异常处理**：统一响应格式 `ApiResult`，各类异常到 HTTP 状态码的映射
- **黑盒测试**：26 个测试用例覆盖全部 6 个 API 端点，使用 H2 内存数据库 + TestRestTemplate
- **README 文档**：本文档的初稿框架

### 自己检查与修改的部分

- **接口边界校验**：文件类型白名单校验、文件大小精确校验、uploader 非空校验——手动补全了缺失的校验逻辑
- **状态机幂等**：`ParseServiceImpl.parse()` 中校验当前状态仅允许 `PENDING` 或 `FAILED` 触发解析，避免重复解析
- **SQL 索引**：`lesson_file` 的 `status`、`uploader`、`deleted` 字段添加索引；`lesson_parse_result` 的 `file_id` 添加唯一索引
- **Mock 失败可配置**：将失败关键词和随机失败率改为配置项（`ai.mock.fail-keyword`、`ai.mock.fail-rate`），而非硬编码
- **逻辑删除兼容**：确保 MyBatis Plus `@TableLogic` 配置正确，并在插入实体时显式设置 `deleted=0`
- **Tomcat maxSwallowSize**：针对大文件上传场景配置 Tomcat 的 `maxSwallowSize`，防止 `SizeLimitExceededException`
- **201 状态码**：上传接口添加 `@ResponseStatus(HttpStatus.CREATED)` 以符合 REST 规范
- **CORS 配置**：添加 `WebConfig.corsFilter()` 支持跨域调用
- **测试排错**：发现 `MissingServletRequestParameterException` 未被 `GlobalExceptionHandler` 捕获（返回 500 而非 400），手动添加该异常到 bad request 处理器

## 8. 排错记录

### 8.1 上传大文件时 SizeLimitExceededException 未返回友好提示

**问题**：上传接近 50MB 的文件时，服务返回默认的 Tomcat 错误页面而非 `ApiResult` 格式的提示。

**定位过程**：
1. Spring 的 `spring.servlet.multipart.max-file-size` 限制为 50MB，但对 Multipart 请求体校验通过后，Tomcat 容器还有额外的 `maxSwallowSize` 参数（默认 2MB）
2. 当请求体超过限制时，Tomcat 在 Servlet 处理层抛出 `SizeLimitExceededException`，未被 `@RestControllerAdvice` 捕获，导致返回 HTML 错误页
3. 此外，`max-request-size` 需考虑 multipart 封装开销（Headers、boundary 等），应略大于 `max-file-size`

**解决方案**：
1. 在 `application.yml` 中将 `max-request-size` 设为 `55MB`（> 50MB 文件上限，留出封装开销余地）
2. 添加 `WebConfig.java`，配置 Tomcat 连接器的 `maxSwallowSize=-1`（不限），确保异常请求体被完整读取后进入 Spring 异常处理流程
3. 在 `FileServiceImpl.upload()` 中通过 `file.getSize() > MAX_SIZE` 做二次精确校验，确保返回 `ApiResult` 格式的友好提示

### 8.2 黑盒测试中缺少请求参数导致 500 而非 400

**问题**：测试用例 `upload_missingUploader`（不传 uploader 参数）期望返回 400，实际返回 500。

**定位过程**：
1. `GlobalExceptionHandler` 只处理了 `FileFormatException`、`FileTooLargeException`、`IllegalArgumentException`，未包含 `MissingServletRequestParameterException`
2. Spring 在缺少必需 `@RequestParam` 参数时抛出 `MissingServletRequestParameterException`，被全局的 `Exception` 处理器捕获后返回 500

**解决方案**：在 `GlobalExceptionHandler` 的 bad request 处理器中添加 `MissingServletRequestParameterException.class`，确保参数缺失也返回 400。
