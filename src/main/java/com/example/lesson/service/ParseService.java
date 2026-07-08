package com.example.lesson.service;

import com.example.lesson.dto.response.ParseResultVO;
import com.example.lesson.dto.response.StatusVO;

public interface ParseService {

    /**
     * 触发解析：状态 PENDING/FAILED -> PARSING -> SUCCESS/FAILED。
     * 同步模式下，方法返回时已是终态。
     */
    StatusVO parse(Long id);

    /** 获取解析结果（按状态分流：未完成返回状态，成功返回结构化字段，失败返回失败原因） */
    ParseResultVO getParseResult(Long id);
}
