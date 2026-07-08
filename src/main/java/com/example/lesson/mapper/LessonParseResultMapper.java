package com.example.lesson.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.lesson.entity.LessonParseResult;
import org.apache.ibatis.annotations.Mapper;

/**
 * 解析结果数据访问层，继承 MyBatis-Plus 的 {@link BaseMapper}，
 * 由框架自动生成基础 CRUD，无需手写 XML。
 */
@Mapper
public interface LessonParseResultMapper extends BaseMapper<LessonParseResult> {
}
