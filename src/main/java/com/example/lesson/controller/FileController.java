package com.example.lesson.controller;

import com.example.lesson.dto.response.ApiResult;
import com.example.lesson.dto.response.FileDetailVO;
import com.example.lesson.dto.response.FileListVO;
import com.example.lesson.dto.response.ParseResultVO;
import com.example.lesson.dto.response.StatusVO;
import com.example.lesson.service.FileService;
import com.example.lesson.service.ParseService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
public class FileController {

    private final FileService fileService;
    private final ParseService parseService;

    /** 文件上传 */
    @PostMapping("/upload")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResult<FileDetailVO> upload(@RequestParam("file") MultipartFile file,
                                          @RequestParam("uploader") String uploader) {
        return ApiResult.ok(fileService.upload(file, uploader));
    }

    /** 文件列表 */
    @GetMapping
    public ApiResult<FileListVO> list() {
        return ApiResult.ok(fileService.list());
    }

    /** 单个文件详情 */
    @GetMapping("/{id}")
    public ApiResult<FileDetailVO> detail(@PathVariable Long id) {
        return ApiResult.ok(fileService.detail(id));
    }

    /** 文件处理状态 */
    @GetMapping("/{id}/status")
    public ApiResult<StatusVO> status(@PathVariable Long id) {
        return ApiResult.ok(fileService.status(id));
    }

    /** 触发 AI 解析 */
    @PostMapping("/{id}/parse")
    public ApiResult<StatusVO> parse(@PathVariable Long id) {
        return ApiResult.ok(parseService.parse(id));
    }

    /** 解析结果查询 */
    @GetMapping("/{id}/parse-result")
    public ApiResult<ParseResultVO> parseResult(@PathVariable Long id) {
        return ApiResult.ok(parseService.getParseResult(id));
    }
}
