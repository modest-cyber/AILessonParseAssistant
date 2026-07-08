package com.example.lesson.dto.response;

import lombok.Data;

@Data
public class ParseResultVO {
    /** 文件ID */
    private Long fileId;
    /** 当前状态: PENDING / PARSING / SUCCESS / FAILED */
    private String status;
    /** 教案标题 */
    private String title;
    /** 年级学科 */
    private String gradeSubject;
    /** 教学目标 */
    private String teachingObjectives;
    /** 关键词 */
    private String keywords;
    /** 摘要 */
    private String summary;
    /** 模型名称 / Mock 标识 */
    private String modelName;
    /** 解析耗时(毫秒) */
    private Long durationMs;
    /** 失败原因（解析失败时返回） */
    private String failReason;
}
