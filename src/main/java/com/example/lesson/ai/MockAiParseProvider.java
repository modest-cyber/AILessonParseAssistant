package com.example.lesson.ai;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 默认 Mock 解析实现。
 * <p>
 * 设计要点（避免“把结果写死”）：
 * 1. 结构化字段依据文件名特征动态拼装（标题取文件名、年级学科按关键词推断），不同文件结果不同；
 * 2. 失败分支可配置：ai.mock.fail-keyword（文件名包含即失败）、ai.mock.fail-rate（随机失败概率）；
 * 3. 真实接入大模型时，只需新增一个实现 {@link AiParseProvider} 的 Provider（如 DeepSeekProvider），
 *    并把 ai.provider.type 改为对应 type 即可，无需改动业务代码。
 */
@Slf4j
@Component
public class MockAiParseProvider implements AiParseProvider {

    @Value("${ai.mock.fail-keyword:error}")
    private String failKeyword;

    @Value("${ai.mock.fail-rate:0.0}")
    private double failRate;

    @Override
    public String type() {
        return "mock";
    }

    @Override
    public String name() {
        return "mock-v1";
    }

    @Override
    public ParseResultDTO parse(ParseContext ctx) throws AiParseException {
        long start = System.currentTimeMillis();
        String filename = ctx.getOriginalFilename() == null ? "" : ctx.getOriginalFilename();

        // —— 失败模拟（可配置，非写死）——
        if (failKeyword != null && !failKeyword.isBlank()
                && filename.toLowerCase().contains(failKeyword.toLowerCase())) {
            throw new AiParseException("模拟解析失败：文件名包含触发关键词 '" + failKeyword + "'");
        }
        if (failRate > 0 && Math.random() < failRate) {
            throw new AiParseException("模拟解析失败：随机失败率(" + failRate + ")触发");
        }

        // —— 动态生成结构化结果（依据文件名特征，避免写死）——
        String title = deriveTitle(filename);
        String gradeSubject = deriveGradeSubject(filename);

        ParseResultDTO dto = new ParseResultDTO();
        dto.setTitle(title);
        dto.setGradeSubject(gradeSubject);
        dto.setTeachingObjectives(buildObjectives(title, gradeSubject));
        dto.setKeywords(buildKeywords(filename, gradeSubject));
        dto.setSummary(buildSummary(title, gradeSubject));
        dto.setModelName(name());
        dto.setDurationMs(System.currentTimeMillis() - start);

        log.info("[Mock AI] 解析完成 fileId={} title={} cost={}ms", ctx.getFileId(), title, dto.getDurationMs());
        return dto;
    }

    private String deriveTitle(String filename) {
        if (filename.isBlank()) {
            return "未命名教案";
        }
        int dot = filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(0, dot) : filename;
    }

    private String deriveGradeSubject(String filename) {
        String f = filename.toLowerCase();
        String subject = "通用";
        if (f.contains("数学")) subject = "数学";
        else if (f.contains("语文")) subject = "语文";
        else if (f.contains("英语") || f.contains("english")) subject = "英语";
        else if (f.contains("物理")) subject = "物理";
        else if (f.contains("化学")) subject = "化学";
        else if (f.contains("生物")) subject = "生物";
        else if (f.contains("历史")) subject = "历史";
        else if (f.contains("地理")) subject = "地理";
        else if (f.contains("政治") || f.contains("道法")) subject = "道德与法治";

        // 先匹配复合词（初一/初三...），再匹配单字，避免误判
        String grade;
        if (f.contains("初三") || f.contains("九年级") || f.contains("9")) grade = "九年级";
        else if (f.contains("初二") || f.contains("八年级") || f.contains("8")) grade = "八年级";
        else if (f.contains("初一") || f.contains("七年级") || f.contains("7")) grade = "七年级";
        else if (f.contains("六") || f.contains("6")) grade = "六年级";
        else if (f.contains("五") || f.contains("5")) grade = "五年级";
        else if (f.contains("四") || f.contains("4")) grade = "四年级";
        else if (f.contains("三") || f.contains("3")) grade = "三年级";
        else if (f.contains("二") || f.contains("2")) grade = "二年级";
        else if (f.contains("一") || f.contains("1")) grade = "一年级";
        else grade = "未知年级";

        return grade + "/" + subject;
    }

    private String buildObjectives(String title, String gradeSubject) {
        return "通过《" + title + "》一课，使" + gradeSubject + "学生掌握核心知识点，"
                + "理解基本概念，并能运用所学解决实际问题，同时培养自主学习与合作探究能力。";
    }

    private String buildKeywords(String filename, String gradeSubject) {
        List<String> kw = new ArrayList<>();
        kw.add(gradeSubject.split("/")[1]);
        String base = deriveTitle(filename);
        if (!base.isBlank()) {
            kw.add(base);
        }
        kw.add("教学设计");
        kw.add("课堂活动");
        return String.join(",", kw);
    }

    private String buildSummary(String title, String gradeSubject) {
        return "本教案《" + title + "》面向" + gradeSubject + "学生，围绕重点与难点设计教学过程，"
                + "包含情境导入、新知探究、巩固练习与小结作业等环节，注重启发式教学与分层指导。";
    }
}
