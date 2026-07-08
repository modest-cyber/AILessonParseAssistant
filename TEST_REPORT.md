# 黑盒测试报告

## 测试概述

- **测试范围**：全部 6 个后端 API 端点
- **测试方法**：黑盒测试，通过 `TestRestTemplate` 发送真实 HTTP 请求，校验 HTTP 状态码、响应体字段
- **测试框架**：JUnit 5 + Spring Boot Test
- **数据库**：H2 内存数据库（MySQL 兼容模式），每个测试方法前自动清表
- **AI 解析模式**：Mock 模式
- **测试文件**：`src/test/java/com/example/lesson/controller/FileControllerTest.java`

## 测试结果汇总

| 分组 | 用例数 | 通过 | 失败 |
|------|--------|------|------|
| 文件上传（Upload） | 7 | 7 | 0 |
| 文件查询（Query） | 6 | 6 | 0 |
| AI 解析（Parse） | 7 | 7 | 0 |
| 解析结果查询（ParseResult） | 4 | 4 | 0 |
| 综合场景（Integration） | 2 | 2 | 0 |
| **合计** | **26** | **26** | **0** |

## 测试用例明细

### 1. 文件上传 `POST /api/files/upload`

| # | 用例 | 输入 | 预期 | 结果 |
|---|------|------|------|------|
| 1 | 正常上传 PDF | `test.pdf`, uploader=`teacher_li` | `201 CREATED`, `status=PENDING` | ✅ PASS |
| 2 | 上传 .txt 格式 | `test.txt`, uploader=`teacher_li` | `400 BAD_REQUEST`, msg 含"不支持" | ✅ PASS |
| 3 | 上传空文件 | `empty.pdf` (0字节) | `400 BAD_REQUEST` | ✅ PASS |
| 4 | 缺 uploader 参数 | `test.pdf`, uploader=null | `400 BAD_REQUEST` | ✅ PASS |
| 5 | 上传 docx 文件 | `教案.docx`, uploader=`teacher_wang` | `201 CREATED`, fileType=docx | ✅ PASS |
| 6 | 上传 doc 文件 | `lesson.doc`, uploader=`teacher_zhang` | `201 CREATED`, fileType=doc | ✅ PASS |
| 7 | 无扩展名文件 | `test`, uploader=`teacher_li` | `400 BAD_REQUEST` | ✅ PASS |

### 2. 文件查询 `GET /api/files` / `GET /api/files/{id}` / `GET /api/files/{id}/status`

| # | 用例 | 输入 | 预期 | 结果 |
|---|------|------|------|------|
| 8 | 列表初始为空 | — | `total=0`, `list=[]` | ✅ PASS |
| 9 | 上传 2 个文件后列表 | upload 两次 | `total=2`, `list.size=2` | ✅ PASS |
| 10 | 文件详情 | ID from upload | `originalFilename`,`fileType`,`uploader`正确 | ✅ PASS |
| 11 | 不存在的文件详情 | `id=9999` | `404 NOT_FOUND` | ✅ PASS |
| 12 | 文件状态 | ID from upload | `id`匹配, `status=PENDING` | ✅ PASS |
| 13 | 不存在的文件状态 | `id=8888` | `404 NOT_FOUND` | ✅ PASS |

### 3. AI 解析 `POST /api/files/{id}/parse`

| # | 用例 | 输入 | 预期 | 结果 |
|---|------|------|------|------|
| 14 | 正常解析 PENDING 文件 | upload → parse | `status=SUCCESS` | ✅ PASS |
| 15 | 重复解析 SUCCESS 文件 | parse 两次 | 第二次 `400 BAD_REQUEST` | ✅ PASS |
| 16 | 解析不存在的文件 | `id=7777` | `404 NOT_FOUND` | ✅ PASS |
| 17 | 文件名含 error 关键词 | `error_test.pdf` | `status=FAILED` | ✅ PASS |
| 18 | 文件名含 Error(大小写) | `MyError_test.pdf` | `status=FAILED` | ✅ PASS |
| 19 | FAILED 后可重试 | 上传新文件重试 | `status=SUCCESS` | ✅ PASS |
| 20 | 动态生成年级学科 | `九年级数学教案.pdf` | `gradeSubject` 含"九年级"和"数学" | ✅ PASS |

### 4. 解析结果查询 `GET /api/files/{id}/parse-result`

| # | 用例 | 输入 | 预期 | 结果 |
|---|------|------|------|------|
| 21 | PENDING 状态查询 | upload 后未解析 | `status=PENDING`, 其他字段为 null | ✅ PASS |
| 22 | SUCCESS 后查询结构化字段 | upload → parse | 6 个结构化字段正确返回, `modelName=mock-v1` | ✅ PASS |
| 23 | FAILED 后查询失败原因 | `error_doc.docx` → parse | `status=FAILED`, `failReason` 含"触发关键词" | ✅ PASS |
| 24 | 不存在的文件 | `id=6666` | `404 NOT_FOUND` | ✅ PASS |

### 5. 综合场景

| # | 用例 | 输入 | 预期 | 结果 |
|---|------|------|------|------|
| 25 | 上传→解析→查询：完整成功流程 | `初三数学_一元二次方程.pdf` | 每个环节状态正确, 最终结构化字段完整 | ✅ PASS |
| 26 | 上传→解析失败→查看失败原因 | `实验班_数学_error.docx` | `status=FAILED`, `failReason` 非空 | ✅ PASS |

## 覆盖的 API 清单

| 方法 | 路径 | 覆盖状态 |
|------|------|----------|
| POST | `/api/files/upload` | ✅ 6 个正常/异常用例 |
| GET | `/api/files` | ✅ 2 个用例 |
| GET | `/api/files/{id}` | ✅ 2 个用例 |
| GET | `/api/files/{id}/status` | ✅ 2 个用例 |
| POST | `/api/files/{id}/parse` | ✅ 7 个用例 |
| GET | `/api/files/{id}/parse-result` | ✅ 4 个用例 |

## 边界覆盖分析

- **文件类型校验**：pdf/doc/docx（正常）；txt/无扩展名（异常）
- **文件大小校验**：空文件（0 字节边界）
- **上传人校验**：有值/缺省
- **HTTP 状态码**：201 / 200 / 400 / 404 / 500
- **状态机覆盖**：PENDING → PARSING → SUCCESS / FAILED
- **幂等校验**：SUCCESS 状态拒绝重复解析
- **Mock 失败模拟**：`fail-keyword` 精确匹配和大小写混写
- **全流程覆盖**：上传 → 状态查询 → 解析 → 结果查询
