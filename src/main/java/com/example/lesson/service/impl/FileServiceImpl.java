package com.example.lesson.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.lesson.config.FileStorageConfig;
import com.example.lesson.dto.response.FileDetailVO;
import com.example.lesson.dto.response.FileListVO;
import com.example.lesson.dto.response.StatusVO;
import com.example.lesson.entity.LessonFile;
import com.example.lesson.enums.FileStatus;
import com.example.lesson.exception.FileFormatException;
import com.example.lesson.exception.FileNotFoundException;
import com.example.lesson.exception.FileTooLargeException;
import com.example.lesson.mapper.LessonFileMapper;
import com.example.lesson.service.FileService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 文件业务实现类：负责教案文件的上传落盘与基础信息查询。
 * 依赖（LessonFileMapper / FileStorageConfig）通过 {@code @Autowired} 字段注入。
 */
@Service
public class FileServiceImpl implements FileService {

    private static final long MAX_SIZE = 50L * 1024 * 1024; // 50MB
    private static final Set<String> ALLOWED = Set.of("pdf", "doc", "docx");

    @Autowired
    private LessonFileMapper fileMapper;
    @Autowired
    private FileStorageConfig storageConfig;

    @Override
    public FileDetailVO upload(MultipartFile file, String uploader) {
        if (file == null || file.isEmpty()) {
            throw new FileFormatException("上传文件不能为空");
        }
        if (uploader == null || uploader.isBlank()) {
            throw new FileFormatException("上传人(uploader)不能为空");
        }
        String original = file.getOriginalFilename();
        String ext = extractExt(original);
        if (ext == null || !ALLOWED.contains(ext.toLowerCase())) {
            throw new FileFormatException("不支持的文件类型: " + ext + "，仅允许 pdf/doc/docx");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new FileTooLargeException("文件大小超过限制(50MB): 实际 " + file.getSize() + " 字节");
        }

        // 落盘：使用 UUID 文件名避免重名
        String storedName = java.util.UUID.randomUUID().toString().replace("-", "") + "." + ext;
        String absolutePath = storageConfig.resolve(storedName);
        try {
            Files.createDirectories(Path.of(absolutePath).getParent());
            file.transferTo(Path.of(absolutePath).toFile());
        } catch (IOException e) {
            throw new RuntimeException("文件保存失败: " + e.getMessage(), e);
        }

        LessonFile entity = new LessonFile();
        entity.setOriginalFilename(original);
        entity.setFileType(ext.toLowerCase());
        entity.setFileSize(file.getSize());
        entity.setFilePath(storedName); // 仅存存储文件名，读取时由 FileStorageConfig.resolve
        entity.setUploader(uploader);
        entity.setStatus(FileStatus.PENDING.name());
        entity.setDeleted(0);
        entity.setCreatedAt(LocalDateTime.now());
        entity.setUpdatedAt(LocalDateTime.now());
        fileMapper.insert(entity);

        return toVO(entity);
    }

    @Override
    public FileListVO list() {
        List<LessonFile> files = fileMapper.selectList(
                new LambdaQueryWrapper<LessonFile>().orderByDesc(LessonFile::getId));
        FileListVO vo = new FileListVO();
        vo.setList(files.stream().map(this::toVO).collect(Collectors.toList()));
        vo.setTotal(vo.getList().size());
        return vo;
    }

    @Override
    public FileDetailVO detail(Long id) {
        LessonFile f = fileMapper.selectById(id);
        if (f == null) {
            throw new FileNotFoundException("文件不存在: id=" + id);
        }
        return toVO(f);
    }

    @Override
    public StatusVO status(Long id) {
        LessonFile f = fileMapper.selectById(id);
        if (f == null) {
            throw new FileNotFoundException("文件不存在: id=" + id);
        }
        StatusVO vo = new StatusVO();
        vo.setId(f.getId());
        vo.setStatus(f.getStatus());
        return vo;
    }

    private FileDetailVO toVO(LessonFile f) {
        FileDetailVO vo = new FileDetailVO();
        vo.setId(f.getId());
        vo.setOriginalFilename(f.getOriginalFilename());
        vo.setFileType(f.getFileType());
        vo.setFileSize(f.getFileSize());
        vo.setFilePath(f.getFilePath());
        vo.setUploader(f.getUploader());
        vo.setStatus(f.getStatus());
        vo.setCreatedAt(f.getCreatedAt());
        vo.setUpdatedAt(f.getUpdatedAt());
        return vo;
    }

    private String extractExt(String filename) {
        if (filename == null) {
            return null;
        }
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return null;
        }
        return filename.substring(dot + 1);
    }
}
