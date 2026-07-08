package com.example.lesson.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.lesson.ai.AiParseException;
import com.example.lesson.ai.AiParseProvider;
import com.example.lesson.ai.AiParseProviderFactory;
import com.example.lesson.ai.ParseContext;
import com.example.lesson.ai.ParseResultDTO;
import com.example.lesson.config.FileStorageConfig;
import com.example.lesson.dto.response.ParseResultVO;
import com.example.lesson.dto.response.StatusVO;
import com.example.lesson.entity.LessonFile;
import com.example.lesson.entity.LessonParseResult;
import com.example.lesson.enums.FileStatus;
import com.example.lesson.exception.FileNotFoundException;
import com.example.lesson.mapper.LessonFileMapper;
import com.example.lesson.mapper.LessonParseResultMapper;
import com.example.lesson.service.ParseService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * AI 解析业务实现类：驱动教案文件的解析状态机并落库解析结果。
 * 依赖通过 {@code @Autowired} 字段注入；解析能力由 providerFactory 按配置选择。
 */
@Service
public class ParseServiceImpl implements ParseService {

    @Autowired
    private LessonFileMapper fileMapper;
    @Autowired
    private LessonParseResultMapper resultMapper;
    @Autowired
    private AiParseProviderFactory providerFactory;
    @Autowired
    private FileStorageConfig storageConfig;

    @Value("${ai.provider.type:mock}")
    private String providerType;

    /**
     * 触发一次解析：校验状态 → 置 PARSING → 调用 AI Provider → 写结果 → 置 SUCCESS/FAILED。
     *
     * @param id 文件ID
     * @return 解析后的文件状态
     */
    @Override
    @Transactional
    public StatusVO parse(Long id) {
        LessonFile file = fileMapper.selectById(id);
        if (file == null) {
            throw new FileNotFoundException("文件不存在: id=" + id);
        }

        String current = file.getStatus();
        if (!(FileStatus.PENDING.name().equals(current) || FileStatus.FAILED.name().equals(current))) {
            throw new IllegalArgumentException("当前状态不可触发解析: " + current + "（仅 PENDING / FAILED 允许）");
        }

        // 进入解析中
        file.setStatus(FileStatus.PARSING.name());
        file.setUpdatedAt(LocalDateTime.now());
        fileMapper.updateById(file);

        AiParseProvider provider = providerFactory.getProvider(providerType);
        LessonParseResult result = new LessonParseResult();
        result.setFileId(id);
        result.setModelName(provider.name());

        try {
            ParseContext ctx = new ParseContext();
            ctx.setFileId(id);
            ctx.setOriginalFilename(file.getOriginalFilename());
            ctx.setStorageAbsolutePath(storageConfig.resolve(file.getFilePath()));
            ctx.setFileSize(file.getFileSize() == null ? 0 : file.getFileSize());

            ParseResultDTO dto = provider.parse(ctx);

            result.setTitle(dto.getTitle());
            result.setGradeSubject(dto.getGradeSubject());
            result.setTeachingObjectives(dto.getTeachingObjectives());
            result.setKeywords(dto.getKeywords());
            result.setSummary(dto.getSummary());
            result.setDurationMs(dto.getDurationMs());
            result.setFailReason(null);
            file.setStatus(FileStatus.SUCCESS.name());
        } catch (AiParseException e) {
            result.setFailReason(e.getMessage());
            file.setStatus(FileStatus.FAILED.name());
        }

        result.setDeleted(0);
        result.setCreatedAt(LocalDateTime.now());
        result.setUpdatedAt(LocalDateTime.now());
        upsertResult(result);

        file.setUpdatedAt(LocalDateTime.now());
        fileMapper.updateById(file);

        StatusVO vo = new StatusVO();
        vo.setId(id);
        vo.setStatus(file.getStatus());
        return vo;
    }

    @Override
    public ParseResultVO getParseResult(Long id) {
        LessonFile file = fileMapper.selectById(id);
        if (file == null) {
            throw new FileNotFoundException("文件不存在: id=" + id);
        }
        String status = file.getStatus();

        ParseResultVO vo = new ParseResultVO();
        vo.setFileId(id);
        vo.setStatus(status);

        // 未完成：仅返回状态
        if (FileStatus.PENDING.name().equals(status) || FileStatus.PARSING.name().equals(status)) {
            return vo;
        }

        LessonParseResult r = resultMapper.selectOne(
                new LambdaQueryWrapper<LessonParseResult>().eq(LessonParseResult::getFileId, id));
        if (r != null) {
            vo.setTitle(r.getTitle());
            vo.setGradeSubject(r.getGradeSubject());
            vo.setTeachingObjectives(r.getTeachingObjectives());
            vo.setKeywords(r.getKeywords());
            vo.setSummary(r.getSummary());
            vo.setModelName(r.getModelName());
            vo.setDurationMs(r.getDurationMs());
            vo.setFailReason(r.getFailReason());
        }
        return vo;
    }

    private void upsertResult(LessonParseResult r) {
        LessonParseResult existing = resultMapper.selectOne(
                new LambdaQueryWrapper<LessonParseResult>().eq(LessonParseResult::getFileId, r.getFileId()));
        if (existing != null) {
            r.setId(existing.getId());
            resultMapper.updateById(r);
        } else {
            resultMapper.insert(r);
        }
    }
}
