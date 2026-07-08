# 教案文件上传 + AI 辅助解析模块 — 实现计划文档

> 本文档为 **计划阶段（Plan）** 产出物。目标：在动手写代码前，把技术选型、数据库设计、接口契约、AI 解析可替换架构、实现步骤与交付物（README/自测/排错）全部敲定，供评审与后续执行（Execute）使用。

---

## 1. 文档目标与范围

- 设计一个后端模块，支持 **教案文件上传** 与 **AI 辅助结构化解析**。
- 本期不强制接入真实大模型 API，使用 **Mock 模式**，但接口、表结构、状态机必须完整且可替换。
- 交付物：可运行的 Spring Boot 工程 + 完整 README + GitHub/Gitee 仓库。

**范围边界**
- 仅后端，不含前端页面（可用 curl/Postman 自测）。
- 文件存储使用本地目录，不接入云存储。
- AI 解析本期为 Mock，但必须预留真实模型（DeepSeek / 通义千问 / Ollama）切换扩展点。

---

## 2. 技术选型（含理由）

| 维度 | 选择 | 理由 |
|------|------|------|
| 语言 | **Java 21** | 当前 LTS，Spring Boot 3 推荐；如环境限制可降到 Java 17（计划兼容） |
| 框架 | **Spring Boot 3.3.x** | 生态成熟、starter 完善 |
| ORM | **MyBatis Plus 3.5.x** | 比原生 MyBatis 少写样板 SQL，比 JPA 对复杂查询更可控 |
| 数据库 | **MySQL 8.0** | 通用、稳定 |
| 构建 | **Maven** | 比 Gradle 在企业环境更普遍，CI 友好 |
| 文件存储 | 本地目录（配置化路径） | 满足"不接入云存储"要求 |
| 校验 | spring-boot-starter-validation | 入参与文件类型校验 |

> 说明：若评审环境只有 Java 17，仅需将 `pom.xml` 的 `<java.version>` 改为 17 即可，无其他破坏性改动。

---

## 3. 项目结构（目录树）

```
lesson-parse-assistant/
├── pom.xml
├── README.md
├── PLAN.md                      # 本计划文档
├── sql/
│   └── init.sql                 # 建表 + 初始化 SQL
├── src/main/java/com/example/lesson/
│   ├── LessonParseApplication.java
│   ├── config/
│   │   ├── FileStorageConfig.java      # 本地存储路径配置
│   │   ├── AiProviderConfig.java       # provider 注入/工厂
│   │   └── WebConfig.java              # 文件大小上限等
│   ├── controller/
│   │   └── FileController.java
│   ├── service/
│   │   ├── FileService.java
│   │   ├── ParseService.java
│   │   └── impl/
│   │       ├── FileServiceImpl.java
│   │       └── ParseServiceImpl.java
│   ├── ai/
│   │   ├── AiParseProvider.java        # 解析能力接口（扩展点）
│   │   ├── ParseContext.java           # 传给 provider 的上下文
│   │   ├── ParseResultDTO.java         # provider 返回的结构化结果
│   │   ├── AiParseException.java
│   │   ├── MockAiParseProvider.java    # 默认 Mock 实现
│   │   └── AiParseProviderFactory.java # 按配置选择 provider
│   ├── mapper/
│   │   ├── LessonFileMapper.java
│   │   └── LessonParseResultMapper.java
│   ├── entity/
│   │   ├── LessonFile.java          # 含 @TableLogic deleted 逻辑删除
│   │   └── LessonParseResult.java   # 含 @TableLogic deleted 逻辑删除
│   ├── dto/
│   │   ├── request/UploadRequest.java
│   │   └── response/FileDetailVO.java, ParseResultVO.java, StatusVO.java, ApiResult.java
│   ├── enums/
│   │   └── FileStatus.java             # PENDING/PARSING/SUCCESS/FAILED
│   └── exception/
│       └── GlobalExceptionHandler.java
├── src/main/resources/
│   ├── application.yml
│   └── application-dev.yml
└── uploads/                        # 本地存储目录（运行时生成）
```

---

## 4. 数据库设计（DDL）

> 文件：`sql/init.sql`。MySQL 8.0，字符集 `utf8mb4`。

```sql
CREATE DATABASE IF NOT EXISTS lesson_db
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_general_ci;
USE lesson_db;

CREATE TABLE lesson_file (
  id                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '文件ID',
  original_filename VARCHAR(255) NOT NULL                COMMENT '原始文件名',
  file_type         VARCHAR(50)  NOT NULL                COMMENT '文件类型/扩展名(pdf/doc/docx)',
  file_size         BIGINT       NOT NULL                COMMENT '文件大小(字节)',
  file_path         VARCHAR(500) NOT NULL                COMMENT '本地存储相对路径',
  uploader          VARCHAR(100) NOT NULL                COMMENT '上传人',
  status            VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                                           COMMENT 'PENDING/PARSING/SUCCESS/FAILED',
  deleted           TINYINT      NOT NULL DEFAULT 0       COMMENT '逻辑删除: 0-未删 1-已删',
  created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                           ON UPDATE CURRENT_TIMESTAMP     COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_status (status),
  KEY idx_uploader (uploader),
  KEY idx_deleted (deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='教案文件表';

CREATE TABLE lesson_parse_result (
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
  deleted           TINYINT      NOT NULL DEFAULT 0       COMMENT '逻辑删除: 0-未删 1-已删',
  created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                            ON UPDATE CURRENT_TIMESTAMP     COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_file_id (file_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='教案解析结果表';
```

**设计要点**
- `lesson_file.status` 用字符串枚举，便于直接观测与扩展。
- `lesson_parse_result.file_id` 唯一，保证一个文件一份解析结果。
- 失败时不写结构化字段，仅写 `fail_reason` + `model_name`，`status` 置为 `FAILED`。
- **逻辑删除（软删除）**：两张表均含 `deleted` 字段（0 未删 / 1 已删），由 MyBatis Plus `@TableLogic` 托管。所有列表/详情查询自动附加 `deleted = 0` 条件；"删除"操作只置位标记、不物理移除行，保证业务数据可审计、可恢复。

---

## 5. API 设计（契约先行）

统一响应包装：`{ "code": 0, "message": "ok", "data": {...} }`，`code != 0` 表示错误。

### 5.1 文件上传
`POST /api/files/upload` — `multipart/form-data`

- 表单字段：`file`（二进制）、`uploader`（上传人，字符串）
- 校验：扩展名 ∈ {pdf, doc, docx}；大小 ≤ 50MB；`uploader` 必填
- 成功响应 `201`：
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
    "createdAt": "2026-07-08T11:00:00"
  }
}
```
- 失败示例（格式错误 `400`）：
```json
{ "code": 400, "message": "不支持的文件类型: txt，仅允许 pdf/doc/docx", "data": null }
```

### 5.2 文件查询
- `GET /api/files` → `{ "data": { "list": [ ... ], "total": 1 } }`
- `GET /api/files/{id}` → 单条 `FileDetailVO`（含路径、状态等）
- `GET /api/files/{id}/status` → `{ "data": { "id": 1, "status": "SUCCESS" } }`

### 5.3 AI 辅助解析
`POST /api/files/{id}/parse`

- 触发前校验：文件存在；状态必须为 `PENDING` 或 `FAILED`（避免重复解析）
- 流程：状态 `PENDING → PARSING`（落库）→ 调用 `AiParseProvider` → `SUCCESS/FAILED`（写 `lesson_parse_result`）
- 响应（同步）：
```json
{ "code": 0, "message": "ok", "data": { "id": 1, "status": "SUCCESS" } }
```

### 5.4 解析结果查询
`GET /api/files/{id}/parse-result`

- 未完成（PARSING）→ `{ "data": { "status": "PARSING" } }`
- 成功 →
```json
{
  "data": {
    "fileId": 1,
    "title": "一元二次方程",
    "gradeSubject": "初三/数学",
    "teachingObjectives": "掌握求根公式与配方法",
    "keywords": "一元二次方程,判别式,配方法",
    "summary": "本教案围绕一元二次方程的解法展开……",
    "modelName": "mock-v1",
    "durationMs": 137,
    "status": "SUCCESS"
  }
}
```
- 失败 →
```json
{ "data": { "fileId": 1, "status": "FAILED", "failReason": "文档内容为空或无法识别" } }
```

---

## 6. AI 解析可替换架构（核心设计）

**目标**：不写死结果，预留真实模型扩展点。

```
                ┌─────────────────────┐
                │  AiParseProvider    │  ← 接口（扩展点）
                │  + name()           │
                │  + parse(ctx)       │
                └─────────┬───────────┘
                          │ implements
        ┌─────────────────┼──────────────────┐
        │                 │                  │
┌───────┴──────┐ ┌────────┴────────┐ ┌────────┴────────┐
│MockAiParse   │ │DeepSeekProvider │ │TongyiProvider /  │  ← 后续接入
│Provider      │ │(预留)           │ │OllamaProvider    │
└──────────────┘ └─────────────────┘ └─────────────────┘
        ▲
        │ 由工厂按配置选择
┌───────┴──────────────────────────┐
│ AiParseProviderFactory            │
│  type=mock → MockAiParseProvider  │
│  type=deepseek → DeepSeekProvider │
└───────────────────────────────────┘
```

**`AiParseProvider` 接口**
```java
public interface AiParseProvider {
    String name();                       // 如 "mock-v1" / "deepseek"
    ParseResultDTO parse(ParseContext ctx) throws AiParseException;
}
```

**Mock 实现（关键：不写死，可变化）**
- 输入：`ParseContext`（含文件名、文件本地路径、字节数）
- 行为：
  - 从文件名推断"年级学科/标题"片段，拼接生成合理结构化文本（非固定值）。
  - 关键词、摘要用模板 + 文件特征动态拼装。
  - **失败模拟可配置**：`ai.mock.fail-keyword`（默认 `error`）——若文件名包含该关键词，则抛出 `AiParseException("模拟解析失败：包含触发关键词")`，用于验证"解析失败"分支；另预留 `ai.mock.fail-rate`（0~1）随机失败开关（默认 0）。
- 返回 `ParseResultDTO` 并填充 `durationMs`（实际耗时）。

**真实模型扩展点**
- 新增 `DeepSeekProvider implements AiParseProvider`，在 `application.yml` 配置 `ai.provider.type=deepseek` 与密钥。
- 工厂按 `type` 注入对应 Bean，业务代码零改动。

---

## 7. 状态机与并发

```
        upload
          │
          ▼
      [PENDING] ──POST /parse──▶ [PARSING] ──success──▶ [SUCCESS]
                                       │
                                       └──fail──▶ [FAILED] ──POST /parse(重试)──▶ [PARSING]
```
- Mock 为同步解析：请求内完成 PARSING→终态，接口即时返回终态。
- 真实模型若耗时较长，可改为 `@Async` + 轮询 `/status`，本期代码结构已为此预留（状态字段已存在）。

---

## 8. 配置与启动说明（写进 README）

`application.yml` 关键项：
```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/lesson_db?useSSL=false&serverTimezone=Asia/Shanghai
    username: root
    password: root
  servlet:
    multipart:
      max-file-size: 50MB
      max-request-size: 50MB
ai:
  provider:
    type: mock            # mock | deepseek | tongyi | ollama
  mock:
    fail-keyword: error   # 文件名含此词则模拟失败
    fail-rate: 0.0
file:
  storage:
    dir: ./uploads        # 本地存储根目录

mybatis-plus:
  global-config:
    db-config:
      logic-delete-field: deleted        # 逻辑删除字段名
      logic-delete-value: 1              # 已删除值
      logic-not-delete-value: 0          # 未删除值
```

启动步骤（README 将逐条给出）：
1. 安装 JDK 21 + Maven + MySQL 8。
2. 执行 `sql/init.sql` 建库建表。
3. 修改 `application.yml` 数据库连接信息。
4. `mvn spring-boot:run` 或 `mvn clean package && java -jar target/lesson-parse-assistant.jar`。
5. 用 curl/Postman 按第 5 节自测。

---

## 9. 实现步骤（Execute 阶段任务拆解）

1. **脚手架**：Maven 工程、`pom.xml`、主启动类、基础包结构。
2. **配置层**：`application.yml`、`FileStorageConfig`、`WebConfig`、全局异常处理。
3. **数据层**：`entity` + `mapper`（MyBatis Plus）+ `sql/init.sql`。
4. **文件上传**：`FileService`/`FileController`，落盘 + 写 `lesson_file` + 类型/大小校验。
5. **文件查询**：列表/详情/状态三个接口。
6. **AI 解析核心**：`AiParseProvider` 接口 + `MockAiParseProvider` + `AiParseProviderFactory` + `ParseService`（状态机）。
7. **解析结果查询**：`/parse-result` 接口（按状态分流）。
8. **统一响应与校验**：`ApiResult`、`@Valid`、异常映射。
9. **README**：按第 10 节大纲编写，含 3+ 自测记录与 1+ 排错记录。
10. **自测 & 提交**：跑通自测，推送到 GitHub/Gitee。

---

## 10. README 大纲（对照交付必含项）

1. 项目目标与业务场景
2. 技术栈（第 2 节）
3. 启动方式（含数据库初始化，第 8 节）
4. 数据库建表 SQL 或迁移说明（第 4 节）
5. 接口说明（含请求/响应示例，第 5 节）
6. **至少 3 条自测记录**：
   - 正常上传 PDF（返回 201 + PENDING）
   - 文件格式错误（上传 .txt → 400 提示仅允许 pdf/doc/docx）
   - 解析成功 / 解析失败（用文件名含 `error` 触发失败分支验证）
7. **AI 工具使用说明**：
   - 使用的 AI 工具（如：ChatGPT / Claude / 豆包 MarsCode / DeepSeek / 本助手 WorkBuddy 等）
   - AI 帮助完成的内容（脚手架、DDL、Mock 解析模板、README 草稿等）
   - 自己检查/修改的部分（接口边界校验、状态机幂等、SQL 索引、Mock 失败可配置而非写死）
8. **至少 1 条真实排错记录**：问题 → 定位过程 → 解决方案（示例预案见第 11 节）。

---

## 11. 排错预案（README 至少 1 条，示例）

> 以下为计划阶段预置的"高概率真实排错"候选，Execute 阶段将记录实际遇到的那条。

- **问题**：上传 50MB 边界文件报 `SizeLimitExceededException`，但配置已是 50MB。
- **定位**：Spring 默认 `max-file-size` 与实际请求头 `Content-Length` 含 multipart 封装开销；且 Tomcat 另有 `max-swallow-size` 限制。
- **解决**：将 `max-request-size` 设为略大于 `max-file-size`（如 55MB），并在 `WebConfig`/`application.yml` 中显式配置，同时在应用层再做一次 `file.getSize()` 精确校验，返回友好提示。

---

## 12. 提交与评审要点

- 仓库：`github.com/<org>/lesson-parse-assistant` 或 `gitee.com/<org>/lesson-parse-assistant`。
- README 必须能在 **10 分钟内** 让评审理解：目标 / 启动 / 库表 / 接口 / 自测。
- 不接受截图、压缩包、网盘或聊天附件，仅仓库地址。
- 建议仓库根目录包含：`README.md`、`PLAN.md`、`sql/init.sql`、`pom.xml`。

---

## 13. 风险与后续扩展

- **风险**：Mock 与真实模型返回结构可能不一致 → 用 `ParseResultDTO` 统一契约，provider 内部适配。
- **扩展**：真实模型接入只需新增 `XxxProvider` + 改 `ai.provider.type`，无需改动 Controller/Service。
- **扩展**：高并发解析可将 `ParseService` 改为 `@Async` + 消息队列，状态轮询接口已就绪。
- **扩展**：文件类型校验可后续加文件头（magic number）二次校验，防伪造扩展名。
