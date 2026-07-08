package com.example.lesson.config;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 本地文件存储配置。文件保存在 file.storage.dir 指定的目录（相对或绝对路径）。
 */
@Data
@Component
@ConfigurationProperties(prefix = "file.storage")
public class FileStorageConfig {

    /** 本地存储根目录，默认 ./uploads */
    private String dir = "./uploads";

    /** 解析为绝对目录路径 */
    public String absoluteDir() {
        return Path.of(dir).toAbsolutePath().toString();
    }

    /** 将存储文件名解析为绝对路径 */
    public String resolve(String storedName) {
        return Path.of(dir).toAbsolutePath().resolve(storedName).toString();
    }

    @PostConstruct
    public void init() throws Exception {
        Files.createDirectories(Path.of(dir).toAbsolutePath());
    }
}
