# lesson-parse-assistant

教案文件上传 + AI 辅助解析模块。支持 PDF/DOC/DOCX 教案上传，通过可替换的 AI 解析引擎提取标题、年级学科、教学目标、关键词、摘要等结构化信息。

## 技术栈

| 维度 | 选型 |
|------|------|
| 语言 | Java 21（兼容 Java 17） |
| 框架 | Spring Boot 3.3.5 |
| ORM | MyBatis Plus 3.5.7 |
| 数据库 | MySQL 8.0 |
| 构建 | Maven |
| 文件存储 | 本地目录（配置化路径） |
| AI 解析 | Mock 模式（可替换为 DeepSeek / 通义千问 / Ollama） |

## 快速启动

### 前置条件

- JDK 21+（Java 17 需修改 `pom.xml` 中 `java.version`）
- Maven 3.8+
- MySQL 8.0

### 步骤

```bash
# 1. 创建数据库及表
mysql -uroot -proot < sql/init.sql

# 2. 修改数据库连接配置
#    编辑 src/main/resources/application.yml，修改 spring.datasource.username/password

# 3. 启动
mvn spring-boot:run

# 或打包后运行
mvn clean package -DskipTests
java -jar target/lesson-parse-assistant-1.0.0.jar
```

## 数据库设计

执行 `sql/init.sql` 自动建库 `lesson_db`，包含两张业务表：

- **lesson_file** — 教案文件（原始文件名、类型、大小、存储路径、上传人、处理状态、逻辑删除）
- **lesson_parse_result** — 解析结果（标题、年级学科、教学目标、关键词、摘要、模型名、耗时、失败原因）

关键设计：
- 两张表均含 `deleted` 字段，由 MyBatis Plus `@TableLogic` 托管逻辑删除
- `lesson_parse_result.file_id` 唯一约束，一个文件仅保留一份解析结果
- `lesson_file.status` 状态机：`PENDING → PARSING → SUCCESS / FAILED`（FAILED 可重试）

## API 接口

统一响应格式：`{ "code": 0, "message": "ok", "data": {...} }`

### 文件上传

```
POST /api/files/upload
Content-Type: multipart/form-data

file: <二进制文件>    # 必填，仅允许 pdf/doc/docx，≤50MB
uploader: teacher_li # 必填
```

响应 `201`：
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

### 文件列表

```
GET /api/files
```

```json
{ "code": 0, "message": "ok", "data": { "list": [...], "total": 1 } }
```

### 文件详情

```
GET /api/files/{id}
```

### 文件状态

```
GET /api/files/{id}/status
```

```json
{ "code": 0, "message": "ok", "data": { "id": 1, "status": "SUCCESS" } }
```

### 触发 AI 解析

```
POST /api/files/{id}/parse
```

- 前置条件：文件状态为 `PENDING` 或 `FAILED`
- 同步模式，返回终态

```json
{ "code": 0, "message": "ok", "data": { "id": 1, "status": "SUCCESS" } }
```

### 解析结果查询

```
GET /api/files/{id}/parse-result
```

成功：
```json
{
  "code": 0, "message": "ok",
  "data": {
    "fileId": 1, "status": "SUCCESS",
    "title": "初三数学教案",
    "gradeSubject": "九年级/数学",
    "teachingObjectives": "通过《初三数学教案》一课，使九年级/数学学生掌握核心知识点……",
    "keywords": "数学,初三数学教案,教学设计,课堂活动",
    "summary": "本教案《初三数学教案》面向九年级/数学学生……",
    "modelName": "mock-v1",
    "durationMs": 5
  }
}
```

失败：
```json
{
  "code": 0, "message": "ok",
  "data": {
    "fileId": 1, "status": "FAILED",
    "failReason": "模拟解析失败：文件名包含触发关键词 'error'"
  }
}
```

未完成（PARSING / PENDING）：
```json
{
  "code": 0, "message": "ok",
  "data": { "fileId": 1, "status": "PENDING" }
}
```

## 自测记录

### 1. 正常上传 PDF

```bash
curl -X POST http://localhost:8080/api/files/upload \
  -F "file=@test.pdf" -F "uploader=teacher_li"
```
结果：HTTP 201，返回 `status: "PENDING"`，`originalFilename: "test.pdf"`

### 2. 文件格式错误

```bash
curl -X POST http://localhost:8080/api/files/upload \
  -F "file=@test.txt" -F "uploader=teacher_li"
```
结果：HTTP 400，`{ "code": 400, "message": "不支持的文件类型: txt，仅允许 pdf/doc/docx" }`

### 3a. 解析成功

```bash
# 上传文件后触发解析
curl -X POST http://localhost:8080/api/files/1/parse
```
结果：HTTP 200，返回 `status: "SUCCESS"`，然后查询解析结果可获得结构化字段

### 3b. 解析失败（文件名含 "error" 触发）

```bash
# 上传一个文件名包含 "error" 的文件
curl -X POST http://localhost:8080/api/files/upload \
  -F "file=@error_test.pdf" -F "uploader=teacher_li"
# 触发解析
curl -X POST http://localhost:8080/api/files/{id}/parse
```
结果：解析状态为 `FAILED`，`failReason: "模拟解析失败：文件名包含触发关键词 'error'"`

## AI 工具使用说明

本项目在开发过程中使用了 **Claude (opencode)** 作为 AI 辅助工具。

### AI 帮助完成的内容

- **项目脚手架**：生成 Maven `pom.xml`、`application.yml` 配置、Spring Boot 启动类及基础包结构
- **数据库 DDL**：`lesson_file` / `lesson_parse_result` 表结构设计，包含逻辑删除字段及索引
- **Mock AI 解析实现**：`MockAiParseProvider` 动态拼装逻辑（按文件名推断年级学科、标题等），配置化失败模拟（`fail-keyword` / `fail-rate`）
- **AiParseProvider 可替换架构**：接口定义、工厂类、异常类，预留 DeepSeek / 通义千问 / Ollama 扩展点
- **README 草稿**：本项目 README 的大纲与内容框架

### 自己检查与修改的部分

- **接口边界校验**：文件类型白名单校验、文件大小精确校验、uploader 非空校验
- **状态机幂等**：`parse()` 方法中校验当前状态仅允许 `PENDING` 或 `FAILED` 触发解析，避免重复解析
- **SQL 索引**：`lesson_file` 的 `status`、`uploader`、`deleted` 字段添加索引；`lesson_parse_result` 的 `file_id` 添加唯一索引
- **Mock 失败可配置**：将失败关键词和随机失败率改为配置项，而非硬编码
- **逻辑删除兼容**：确保 MyBatis Plus `@TableLogic` 配置正确，并在插入实体时显式设置 `deleted=0`
- **Tomcat maxSwallowSize**：针对大文件上传场景配置 Tomcat 的 `maxSwallowSize`，防止 `SizeLimitExceededException`

## 排错记录

### 上传大文件时 SizeLimitExceededException 未返回友好提示

**问题**：上传接近 50MB 的文件时，Spring Boot 返回默认的 Tomcat 错误页面而非 `ApiResult` 格式的提示。

**定位**：
1. Spring 的 `max-file-size` 限制对 Multipart 请求生效，但 Tomcat 容器还有额外的 `maxSwallowSize` 参数（默认 2MB）
2. 当请求体超过限制时，Tomcat 在 Servlet 层抛出 `SizeLimitExceededException`，未被 `@RestControllerAdvice` 捕获
3. 另外 `max-request-size` 需要考虑 multipart 封装开销（Headers、boundary 等），需略大于 `max-file-size`

**解决**：
1. 在 `application.yml` 中将 `max-request-size` 设为 `55MB`（> 50MB 文件上限）
2. 添加 `WebConfig.java` 配置 Tomcat 的 `maxSwallowSize=-1`（不限），确保请求被完整读取后进入 Spring 异常处理
3. 在 `FileServiceImpl.upload()` 中通过 `file.getSize() > MAX_SIZE` 做二次精确校验，确保返回 `ApiResult` 格式的错误提示
