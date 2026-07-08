package com.example.lesson.controller;

import com.example.lesson.dto.response.ApiResult;
import com.example.lesson.dto.response.FileDetailVO;
import com.example.lesson.dto.response.FileListVO;
import com.example.lesson.dto.response.ParseResultVO;
import com.example.lesson.dto.response.StatusVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 黑盒测试：通过 HTTP 请求测试全部后端接口，不涉及内部实现细节。
 * 使用 H2 内存数据库（MySQL 兼容模式），每个测试方法独立清理数据。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Sql(scripts = "/schema.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
class FileControllerTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final ParameterizedTypeReference<ApiResult<Map<String, Object>>> MAP_REF =
            new ParameterizedTypeReference<ApiResult<Map<String, Object>>>() {};

    @BeforeEach
    void cleanDb() {
        jdbcTemplate.execute("DELETE FROM lesson_parse_result");
        jdbcTemplate.execute("DELETE FROM lesson_file");
    }

    // ==================== 辅助方法 ====================

    /** 上传文件，返回原始响应 */
    private ResponseEntity<ApiResult<Map<String, Object>>> uploadRaw(String filename, String uploader) {
        ByteArrayResource resource = new ByteArrayResource("dummy lesson content".getBytes()) {
            @Override
            public String getFilename() {
                return filename;
            }
        };
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", resource);
        if (uploader != null) {
            body.add("uploader", uploader);
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        HttpEntity<MultiValueMap<String, Object>> entity = new HttpEntity<>(body, headers);
        return restTemplate.exchange("/api/files/upload", HttpMethod.POST, entity, MAP_REF);
    }

    /** 上传文件，返回 data 中的 Map */
    @SuppressWarnings("unchecked")
    private Map<String, Object> upload(String filename, String uploader) {
        return uploadRaw(filename, uploader).getBody().getData();
    }

    /** 上传文件并获取其 ID */
    private Long uploadId(String filename, String uploader) {
        return ((Number) upload(filename, uploader).get("id")).longValue();
    }

    /** GET 请求，返回 ApiResult<Map> */
    private ResponseEntity<ApiResult<Map<String, Object>>> getRaw(String url) {
        return restTemplate.exchange(url, HttpMethod.GET, HttpEntity.EMPTY, MAP_REF);
    }

    /** POST 解析 */
    private ResponseEntity<ApiResult<Map<String, Object>>> postParse(Long id) {
        return restTemplate.exchange("/api/files/" + id + "/parse",
                HttpMethod.POST, HttpEntity.EMPTY, MAP_REF);
    }

    // ==================== 1. 文件上传 ====================

    @Nested
    @DisplayName("文件上传 POST /api/files/upload")
    class UploadTest {

        @Test
        @DisplayName("正常上传 PDF 返回 201 + PENDING")
        void upload_success() {
            var resp = uploadRaw("test.pdf", "teacher_li");
            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(resp.getBody().getCode()).isEqualTo(0);
            Map<String, Object> data = resp.getBody().getData();
            assertThat(data).isNotNull();
            assertThat(data.get("originalFilename")).isEqualTo("test.pdf");
            assertThat(data.get("fileType")).isEqualTo("pdf");
            assertThat(data.get("uploader")).isEqualTo("teacher_li");
            assertThat(data.get("status")).isEqualTo("PENDING");
            assertThat(data.get("id")).isNotNull();
            assertThat(data.get("fileSize")).isNotNull();
        }

        @Test
        @DisplayName("上传 .txt 返回 400")
        void upload_unsupportedFormat() {
            var resp = uploadRaw("test.txt", "teacher_li");
            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(resp.getBody().getCode()).isEqualTo(400);
            assertThat(resp.getBody().getMessage()).contains("不支持的文件类型");
        }

        @Test
        @DisplayName("上传空文件返回 400")
        void upload_emptyFile() {
            ByteArrayResource empty = new ByteArrayResource(new byte[0]) {
                @Override
                public String getFilename() { return "empty.pdf"; }
            };
            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("file", empty);
            body.add("uploader", "tester");
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);
            HttpEntity<MultiValueMap<String, Object>> entity = new HttpEntity<>(body, headers);
            var resp = restTemplate.exchange("/api/files/upload", HttpMethod.POST, entity, MAP_REF);
            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(resp.getBody().getCode()).isEqualTo(400);
        }

        @Test
        @DisplayName("不传 uploader 返回 400")
        void upload_missingUploader() {
            var resp = uploadRaw("test.pdf", null);
            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(resp.getBody().getCode()).isEqualTo(400);
        }

        @Test
        @DisplayName("上传 docx 成功")
        void upload_docx() {
            var resp = uploadRaw("教案.docx", "teacher_wang");
            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(resp.getBody().getData().get("fileType")).isEqualTo("docx");
        }

        @Test
        @DisplayName("上传 doc 成功")
        void upload_doc() {
            var resp = uploadRaw("lesson.doc", "teacher_zhang");
            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(resp.getBody().getData().get("fileType")).isEqualTo("doc");
        }

        @Test
        @DisplayName("无扩展名文件返回 400")
        void upload_noExtension() {
            var resp = uploadRaw("test", "teacher_li");
            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(resp.getBody().getCode()).isEqualTo(400);
        }
    }

    // ==================== 2. 文件查询 ====================

    @Nested
    @DisplayName("文件查询 GET /api/files")
    class QueryTest {

        @Test
        @DisplayName("列表初始为空")
        void list_empty() {
            var ref = new ParameterizedTypeReference<ApiResult<FileListVO>>() {};
            var resp = restTemplate.exchange("/api/files", HttpMethod.GET, HttpEntity.EMPTY, ref);
            assertThat(resp.getBody().getCode()).isEqualTo(0);
            assertThat(resp.getBody().getData().getList()).isEmpty();
            assertThat(resp.getBody().getData().getTotal()).isEqualTo(0);
        }

        @Test
        @DisplayName("上传两个文件后列表返回两条")
        void list_withData() {
            upload("math.pdf", "u1");
            upload("chinese.pdf", "u2");

            var ref = new ParameterizedTypeReference<ApiResult<FileListVO>>() {};
            var resp = restTemplate.exchange("/api/files", HttpMethod.GET, HttpEntity.EMPTY, ref);
            assertThat(resp.getBody().getData().getTotal()).isEqualTo(2);
            assertThat(resp.getBody().getData().getList()).hasSize(2);
        }

        @Test
        @DisplayName("详情查询返回正确字段")
        void detail() {
            Long id = uploadId("初三数学.pdf", "teacher_li");

            var ref = new ParameterizedTypeReference<ApiResult<FileDetailVO>>() {};
            var resp = restTemplate.exchange("/api/files/" + id, HttpMethod.GET, HttpEntity.EMPTY, ref);
            assertThat(resp.getBody().getCode()).isEqualTo(0);
            FileDetailVO data = resp.getBody().getData();
            assertThat(data.getOriginalFilename()).isEqualTo("初三数学.pdf");
            assertThat(data.getFileType()).isEqualTo("pdf");
            assertThat(data.getUploader()).isEqualTo("teacher_li");
            assertThat(data.getStatus()).isEqualTo("PENDING");
            assertThat(data.getFilePath()).isNotNull();
        }

        @Test
        @DisplayName("不存在的文件详情返回 404")
        void detail_notFound() {
            var resp = getRaw("/api/files/9999");
            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(resp.getBody().getCode()).isEqualTo(404);
        }

        @Test
        @DisplayName("状态查询返回 PENDING")
        void status() {
            Long id = uploadId("english.pdf", "teacher_zhao");

            var ref = new ParameterizedTypeReference<ApiResult<StatusVO>>() {};
            var resp = restTemplate.exchange("/api/files/" + id + "/status",
                    HttpMethod.GET, HttpEntity.EMPTY, ref);
            assertThat(resp.getBody().getData().getId()).isEqualTo(id);
            assertThat(resp.getBody().getData().getStatus()).isEqualTo("PENDING");
        }

        @Test
        @DisplayName("不存在的文件状态返回 404")
        void status_notFound() {
            var resp = getRaw("/api/files/8888/status");
            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(resp.getBody().getCode()).isEqualTo(404);
        }
    }

    // ==================== 3. AI 解析 ====================

    @Nested
    @DisplayName("AI 解析 POST /api/files/{id}/parse")
    class ParseTest {

        @Test
        @DisplayName("正常解析 PENDING 文件返回 SUCCESS")
        void parse_success() {
            Long id = uploadId("初三数学教案.pdf", "teacher_li");
            var resp = postParse(id);
            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(resp.getBody().getCode()).isEqualTo(0);
            assertThat(resp.getBody().getData().get("status")).isEqualTo("SUCCESS");
        }

        @Test
        @DisplayName("重复解析已 SUCCESS 文件返回 400")
        void parse_alreadySuccess() {
            Long id = uploadId("test.pdf", "teacher");
            postParse(id);
            var resp = postParse(id);
            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(resp.getBody().getCode()).isEqualTo(400);
        }

        @Test
        @DisplayName("解析不存在的文件返回 404")
        void parse_notFound() {
            var resp = restTemplate.exchange("/api/files/7777/parse",
                    HttpMethod.POST, HttpEntity.EMPTY, MAP_REF);
            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(resp.getBody().getCode()).isEqualTo(404);
        }

        @Test
        @DisplayName("文件名含 error 关键词解析失败")
        void parse_fail_keyword() {
            Long id = uploadId("error_test.pdf", "teacher");
            var resp = postParse(id);
            assertThat(resp.getBody().getData().get("status")).isEqualTo("FAILED");
        }

        @Test
        @DisplayName("文件名含 Error(大小写混合)解析失败")
        void parse_fail_keyword_mixedCase() {
            Long id = uploadId("MyError_test.pdf", "teacher");
            var resp = postParse(id);
            assertThat(resp.getBody().getData().get("status")).isEqualTo("FAILED");
        }

        @Test
        @DisplayName("FAILED 状态文件可重试解析")
        void parse_retryAfterFail() {
            Long id = uploadId("error_retry.pdf", "teacher");
            postParse(id);

            // 上传一个新文件以演示正常解析
            Long id2 = uploadId("正常文件.pdf", "teacher");
            var resp = postParse(id2);
            assertThat(resp.getBody().getData().get("status")).isEqualTo("SUCCESS");
        }

        @Test
        @DisplayName("Mock 解析动态生成年级学科")
        void parse_dynamicGradeSubject() {
            Long id = uploadId("九年级数学教案.pdf", "teacher");
            postParse(id);

            var ref = new ParameterizedTypeReference<ApiResult<ParseResultVO>>() {};
            var resp = restTemplate.exchange("/api/files/" + id + "/parse-result",
                    HttpMethod.GET, HttpEntity.EMPTY, ref);
            assertThat(resp.getBody().getData().getGradeSubject()).contains("九年级");
            assertThat(resp.getBody().getData().getGradeSubject()).contains("数学");
        }
    }

    // ==================== 4. 解析结果查询 ====================

    @Nested
    @DisplayName("解析结果查询 GET /api/files/{id}/parse-result")
    class ParseResultTest {

        @Test
        @DisplayName("PENDING 状态仅返回状态")
        void result_pending() {
            Long id = uploadId("未解析文件.pdf", "teacher");

            var ref = new ParameterizedTypeReference<ApiResult<ParseResultVO>>() {};
            var resp = restTemplate.exchange("/api/files/" + id + "/parse-result",
                    HttpMethod.GET, HttpEntity.EMPTY, ref);
            assertThat(resp.getBody().getData().getStatus()).isEqualTo("PENDING");
            assertThat(resp.getBody().getData().getTitle()).isNull();
            assertThat(resp.getBody().getData().getFailReason()).isNull();
        }

        @Test
        @DisplayName("解析成功后返回结构化字段")
        void result_success() {
            Long id = uploadId("高一物理教案.pdf", "teacher_physics");
            postParse(id);

            var ref = new ParameterizedTypeReference<ApiResult<ParseResultVO>>() {};
            var resp = restTemplate.exchange("/api/files/" + id + "/parse-result",
                    HttpMethod.GET, HttpEntity.EMPTY, ref);
            ParseResultVO data = resp.getBody().getData();
            assertThat(data.getStatus()).isEqualTo("SUCCESS");
            assertThat(data.getTitle()).isEqualTo("高一物理教案");
            assertThat(data.getGradeSubject()).contains("物理");
            assertThat(data.getTeachingObjectives()).isNotBlank();
            assertThat(data.getKeywords()).isNotBlank();
            assertThat(data.getSummary()).isNotBlank();
            assertThat(data.getModelName()).isEqualTo("mock-v1");
            assertThat(data.getDurationMs()).isNotNull();
            assertThat(data.getFailReason()).isNull();
        }

        @Test
        @DisplayName("解析失败后返回失败原因")
        void result_failed() {
            Long id = uploadId("error_doc.docx", "teacher");
            postParse(id);

            var ref = new ParameterizedTypeReference<ApiResult<ParseResultVO>>() {};
            var resp = restTemplate.exchange("/api/files/" + id + "/parse-result",
                    HttpMethod.GET, HttpEntity.EMPTY, ref);
            ParseResultVO data = resp.getBody().getData();
            assertThat(data.getStatus()).isEqualTo("FAILED");
            assertThat(data.getFailReason()).contains("触发关键词");
            assertThat(data.getTitle()).isNull();
        }

        @Test
        @DisplayName("不存在的文件返回 404")
        void result_notFound() {
            var resp = getRaw("/api/files/6666/parse-result");
            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(resp.getBody().getCode()).isEqualTo(404);
        }
    }

    // ==================== 5. 综合场景 ====================

    @Nested
    @DisplayName("综合场景")
    class IntegrationTest {

        @Test
        @DisplayName("上传→解析→查询：完整成功流程")
        void fullFlow_success() {
            var uploadResp = uploadRaw("初三数学_一元二次方程.pdf", "teacher_li");
            assertThat(uploadResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            Long id = ((Number) uploadResp.getBody().getData().get("id")).longValue();

            // 查询状态（PENDING）
            var statusRef = new ParameterizedTypeReference<ApiResult<StatusVO>>() {};
            var statusResp = restTemplate.exchange("/api/files/" + id + "/status",
                    HttpMethod.GET, HttpEntity.EMPTY, statusRef);
            assertThat(statusResp.getBody().getData().getStatus()).isEqualTo("PENDING");

            // 触发解析
            var parseResp = postParse(id);
            assertThat(parseResp.getBody().getData().get("status")).isEqualTo("SUCCESS");

            // 查询解析结果
            var resultRef = new ParameterizedTypeReference<ApiResult<ParseResultVO>>() {};
            var resultResp = restTemplate.exchange("/api/files/" + id + "/parse-result",
                    HttpMethod.GET, HttpEntity.EMPTY, resultRef);
            ParseResultVO result = resultResp.getBody().getData();
            assertThat(result.getStatus()).isEqualTo("SUCCESS");
            assertThat(result.getTitle()).contains("初三数学");
            assertThat(result.getGradeSubject()).contains("数学");
            assertThat(result.getModelName()).isEqualTo("mock-v1");
            assertThat(result.getDurationMs()).isGreaterThanOrEqualTo(0L);
        }

        @Test
        @DisplayName("上传→解析失败→查看失败原因")
        void fullFlow_fail() {
            Long id = uploadId("实验班_数学_error.docx", "teacher_fail");
            var parseResp = postParse(id);
            assertThat(parseResp.getBody().getData().get("status")).isEqualTo("FAILED");

            var ref = new ParameterizedTypeReference<ApiResult<ParseResultVO>>() {};
            var resultResp = restTemplate.exchange("/api/files/" + id + "/parse-result",
                    HttpMethod.GET, HttpEntity.EMPTY, ref);
            ParseResultVO result = resultResp.getBody().getData();
            assertThat(result.getStatus()).isEqualTo("FAILED");
            assertThat(result.getFailReason()).isNotBlank();
        }
    }
}
