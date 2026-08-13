package com.yuntu.expense.service;

import com.yuntu.common.exception.BusinessException;
import com.yuntu.expense.config.FileStorageConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/**
 * 文件存储服务
 * <p>
 * Phase 2 默认使用本地文件系统存储发票文件
 * 后续如需切换 MinIO，只需修改 storageType 配置并补充 MinIO 实现即可
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileStorageService {

    private final FileStorageConfig config;

    /**
     * 上传发票文件
     * @param file 上传的文件
     * @param tenantId 租户ID（用于目录隔离）
     * @return 存储后的相对路径（用于数据库保存和预览）
     */
    public String uploadInvoiceFile(MultipartFile file, Long tenantId) {
        validateFile(file);

        String originalFilename = file.getOriginalFilename();
        String extension = getFileExtension(originalFilename);
        String newFilename = UUID.randomUUID().toString().replace("-", "") + "." + extension;

        // 路径: {tenantId}/invoices/{filename}
        String relativePath = String.format("%d/invoices/%s", tenantId, newFilename);

        Path targetDir = Paths.get(config.getUploadDir(), String.valueOf(tenantId), "invoices");
        Path targetFile = targetDir.resolve(newFilename);

        try {
            // 确保目录存在
            Files.createDirectories(targetDir);

            // 保存文件
            Files.copy(file.getInputStream(), targetFile, StandardCopyOption.REPLACE_EXISTING);

            log.info("文件上传成功: path={}, size={}", relativePath, file.getSize());

            return relativePath;

        } catch (IOException e) {
            log.error("文件上传失败: {}", e.getMessage(), e);
            throw new BusinessException("文件上传失败: " + e.getMessage());
        }
    }

    /**
     * 获取文件的绝对路径（用于读取）
     */
    public String getAbsolutePath(String relativePath) {
        return Paths.get(config.getUploadDir(), relativePath).toString();
    }

    /**
     * 获取文件的访问URL
     */
    public String getAccessUrl(String relativePath) {
        return config.getBaseUrl() + "/" + relativePath;
    }

    /**
     * 删除文件
     */
    public void deleteFile(String relativePath) {
        if (relativePath == null || relativePath.isEmpty()) {
            return;
        }
        try {
            Path filePath = Paths.get(config.getUploadDir(), relativePath);
            Files.deleteIfExists(filePath);
            log.info("文件删除成功: {}", relativePath);
        } catch (IOException e) {
            log.error("文件删除失败: {}", e.getMessage());
        }
    }

    /**
     * 检查文件是否存在
     */
    public boolean fileExists(String relativePath) {
        if (relativePath == null || relativePath.isEmpty()) {
            return false;
        }
        Path filePath = Paths.get(config.getUploadDir(), relativePath);
        return Files.exists(filePath);
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("上传文件不能为空");
        }

        long maxBytes = config.getMaxSize() != null ? config.getMaxSize() : 10 * 1024 * 1024;
        if (file.getSize() > maxBytes) {
            throw new BusinessException("文件大小不能超过10MB");
        }

        String contentType = file.getContentType();
        if (contentType == null || !config.getAllowedTypes().contains(contentType)) {
            throw new BusinessException("仅支持上传 JPG、PNG、GIF、WebP 图片或 PDF 文件");
        }
    }

    private String getFileExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "jpg";
        }
        return filename.substring(filename.lastIndexOf(".") + 1).toLowerCase();
    }
}
