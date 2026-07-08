package com.example.lesson.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class FileDetailVO {
    private Long id;
    private String originalFilename;
    private String fileType;
    private Long fileSize;
    private String filePath;
    private String uploader;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
