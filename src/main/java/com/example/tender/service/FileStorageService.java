package com.example.tender.service;

import com.example.tender.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

/**
 * 招标文件 / 投标文件的本地磁盘存储。
 *
 * <p>目录结构：{@code <upload-dir>/<bucket>/<yyyy>/<MM>/<uuid>.<ext>}；
 * 数据库中只保存相对路径，便于整体迁移。
 */
@Service
public class FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);

    private final Path root;
    private final AppProperties properties;

    public FileStorageService(AppProperties properties) throws IOException {
        this.properties = properties;
        this.root = Paths.get(properties.getUploadDir()).toAbsolutePath().normalize();
        Files.createDirectories(this.root);
        log.info("文件上传根目录: {}", this.root);
    }

    public Path getRoot() {
        return root;
    }

    /**
     * 保存上传文件。
     *
     * @param file   前端上传的文件，可为空（表示不更新附件）
     * @param bucket 分类目录，如 {@code tender} 或 {@code bid}
     * @return 保存结果；文件为空时返回 {@code null}
     */
    public StoredFile store(MultipartFile file, String bucket) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        String originalName = StringUtils.cleanPath(
                file.getOriginalFilename() == null ? "unnamed" : file.getOriginalFilename());
        if (originalName.contains("..")) {
            throw new BusinessException("文件名非法：" + originalName);
        }
        if (file.getSize() > properties.getMaxFileSize()) {
            throw new BusinessException("文件超过大小上限 " + (properties.getMaxFileSize() / 1024 / 1024) + " MB");
        }
        String ext = extensionOf(originalName);
        if (!properties.getAllowedExtensions().contains(ext)) {
            throw new BusinessException("不支持的文件类型 ." + ext + "，允许："
                    + String.join("/", properties.getAllowedExtensions()));
        }

        LocalDate today = LocalDate.now();
        String relativeDir = bucket + "/" + today.getYear() + "/" + String.format("%02d", today.getMonthValue());
        String storedName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        String relativePath = relativeDir + "/" + storedName;

        try {
            Path target = root.resolve(relativePath).normalize();
            if (!target.startsWith(root)) {
                throw new BusinessException("文件路径非法");
            }
            Files.createDirectories(target.getParent());
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
            log.info("已保存上传文件: {} -> {}", originalName, relativePath);
            return new StoredFile(originalName, relativePath);
        } catch (IOException e) {
            throw new BusinessException("文件保存失败：" + e.getMessage());
        }
    }

    /** 按相对路径读取文件为 Spring 资源，供下载接口使用。 */
    public Resource loadAsResource(String relativePath) {
        if (!StringUtils.hasText(relativePath)) {
            throw new BusinessException("文件不存在");
        }
        try {
            Path target = root.resolve(relativePath).normalize();
            if (!target.startsWith(root)) {
                throw new BusinessException("文件路径非法");
            }
            Resource resource = new UrlResource(target.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new BusinessException("文件不存在或已丢失：" + relativePath);
            }
            return resource;
        } catch (IOException e) {
            throw new BusinessException("文件读取失败：" + e.getMessage());
        }
    }

    /** 尽力删除文件，失败只记录日志（磁盘清理不应影响业务事务）。 */
    public void deleteQuietly(String relativePath) {
        if (!StringUtils.hasText(relativePath)) {
            return;
        }
        try {
            Path target = root.resolve(relativePath).normalize();
            if (target.startsWith(root)) {
                Files.deleteIfExists(target);
            }
        } catch (IOException e) {
            log.warn("删除文件失败: {} ({})", relativePath, e.getMessage());
        }
    }

    private String extensionOf(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
