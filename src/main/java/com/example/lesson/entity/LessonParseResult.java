package com.example.lesson.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI 解析结果实体，对应数据表 {@code lesson_parse_result}。
 * 一个文件(file_id)对应一条解析结果：成功时填充结构化字段，失败时仅写入 failReason。
 * 使用 {@link com.baomidou.mybatisplus.annotation.TableLogic} 逻辑删除。
 */
@Data
@TableName("lesson_parse_result")
public class LessonParseResult {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 关联文件ID */
    private Long fileId;

    /** 教案标题 */
    private String title;

    /** 年级学科 */
    private String gradeSubject;

    /** 教学目标 */
    private String teachingObjectives;

    /** 关键词(逗号分隔) */
    private String keywords;

    /** 摘要 */
    private String summary;

    /** 模型名称 / Mock 标识 */
    private String modelName;

    /** 解析耗时(毫秒) */
    private Long durationMs;

    /** 失败原因 */
    private String failReason;

    /** 逻辑删除: 0-未删 1-已删 */
    @TableLogic
    private Integer deleted;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
