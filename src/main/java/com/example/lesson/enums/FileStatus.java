package com.example.lesson.enums;

/**
 * 文件处理状态机：
 * PENDING(待解析) -> PARSING(解析中) -> SUCCESS(解析成功) / FAILED(解析失败)
 */
public enum FileStatus {
    PENDING,
    PARSING,
    SUCCESS,
    FAILED
}
