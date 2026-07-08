package com.example.lesson.ai;

import lombok.Data;

/** Provider 返回的结构化解析结果（与 lesson_parse_result 表字段对应）。 */
@Data
public class ParseResultDTO {
    private String title;
    private String gradeSubject;
    private String teachingObjectives;
    private String keywords;
    private String summary;
    private String modelName;
    private long durationMs;
}
