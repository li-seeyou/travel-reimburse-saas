package com.yuntu.expense.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * 文件存储配置
 * <p>
 * 当前使用本地文件存储（Phase 2 阶段）
 * 如需切换到 MinIO，只需修改 file-storage-type 为 minio，
 * 并在 application.yml 中配置 minio 相关参数即可
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "spring.file")
public class FileStorageConfig {

    /** 文件存储类型：local / minio */
    private String storageType = "local";

    /** 本地存储路径 */
    private String uploadDir = "/tmp/travel-reimburse/uploads";

    /** 允许的文件类型 */
    private List<String> allowedTypes = List.of(
            "image/jpeg", "image/png", "image/gif", "image/webp", "application/pdf"
    );

    /** 最大文件大小（字节） */
    private Long maxSize = 10 * 1024 * 1024L;

    /** 访问基础URL（本地存储时使用） */
    private String baseUrl = "http://localhost:8082/uploads";

    // ========== MinIO 配置（可选，Phase 3+ 使用）==========

    private String minioEndpoint = "http://localhost:9000";
    private String minioAccessKey = "minioadmin";
    private String minioSecretKey = "minioadmin";
    private String minioBucketName = "travel-reimburse";
}
