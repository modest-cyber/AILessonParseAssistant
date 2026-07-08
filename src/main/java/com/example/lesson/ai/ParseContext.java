package com.example.lesson.ai;

import lombok.Data;

/** 传给 {@link AiParseProvider#parse(ParseContext)} 的上下文。 */
@Data
public class ParseContext {
    /** 文件ID */
    private Long fileId;
    /** 原始文件名 */
    private String originalFilename;
    /** 本地绝对路径（真实模型实现可读取内容） */
    private String storageAbsolutePath;
    /** 文件大小(字节) */
    private long fileSize;
}
