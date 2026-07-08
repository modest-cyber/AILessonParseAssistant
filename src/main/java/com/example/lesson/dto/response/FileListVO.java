package com.example.lesson.dto.response;

import lombok.Data;

import java.util.List;

@Data
public class FileListVO {
    private List<FileDetailVO> list;
    private long total;
}
