package com.example.lesson.service;

import com.example.lesson.dto.response.FileDetailVO;
import com.example.lesson.dto.response.FileListVO;
import com.example.lesson.dto.response.StatusVO;
import org.springframework.web.multipart.MultipartFile;

public interface FileService {

    /** 上传文件（校验类型/大小，落盘，写 lesson_file，状态 PENDING） */
    FileDetailVO upload(MultipartFile file, String uploader);

    /** 文件列表 */
    FileListVO list();

    /** 单个文件详情 */
    FileDetailVO detail(Long id);

    /** 文件处理状态 */
    StatusVO status(Long id);
}
