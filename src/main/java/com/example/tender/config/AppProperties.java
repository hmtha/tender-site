package com.example.tender.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/** 绑定 application.yml 中 {@code app.*} 的业务配置。 */
@Component
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    /** 上传文件存储根目录。 */
    private String uploadDir = "./data/uploads";

    /** 单个文件允许的最大字节数。 */
    private long maxFileSize = 20L * 1024 * 1024;

    /** 允许上传的扩展名（不含点号，小写）。 */
    private List<String> allowedExtensions = new ArrayList<>(
            List.of("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "zip", "rar", "7z", "jpg", "jpeg", "png"));

    /** 启动时是否写入演示数据。 */
    private boolean seedEnabled = true;

    /** 是否启用“截止时间扫描”定时任务。 */
    private boolean deadlineScanEnabled = true;

    public String getUploadDir() {
        return uploadDir;
    }

    public void setUploadDir(String uploadDir) {
        this.uploadDir = uploadDir;
    }

    public long getMaxFileSize() {
        return maxFileSize;
    }

    public void setMaxFileSize(long maxFileSize) {
        this.maxFileSize = maxFileSize;
    }

    public List<String> getAllowedExtensions() {
        return allowedExtensions;
    }

    public void setAllowedExtensions(List<String> allowedExtensions) {
        this.allowedExtensions = allowedExtensions;
    }

    public boolean isSeedEnabled() {
        return seedEnabled;
    }

    public void setSeedEnabled(boolean seedEnabled) {
        this.seedEnabled = seedEnabled;
    }

    public boolean isDeadlineScanEnabled() {
        return deadlineScanEnabled;
    }

    public void setDeadlineScanEnabled(boolean deadlineScanEnabled) {
        this.deadlineScanEnabled = deadlineScanEnabled;
    }
}
