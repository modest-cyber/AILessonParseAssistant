package com.example.lesson.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("lesson_file")
public class LessonFile {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 原始文件名 */
    private String originalFilename;

    /** 文件类型/扩展名: pdf / doc / docx */
    private String fileType;

    /** 文件大小(字节) */
    private Long fileSize;

    /** 本地存储相对路径 */
    private String filePath;

    /** 上传人 */
    private String uploader;

    /** 状态: PENDING / PARSING / SUCCESS / FAILED */
    private String status;

    /** 逻辑删除: 0-未删 1-已删 (MyBatis Plus 托管) */
    @TableLogic
    private Integer deleted;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
