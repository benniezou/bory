package com.bory.dms.config;

import java.util.Locale;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.bory.dms.storage.DisabledFileStorageProvider;
import com.bory.dms.storage.FileStorageHealthChecker;
import com.bory.dms.storage.FileStorageProvider;
import com.bory.dms.storage.LocalFileStorageProvider;

/**
 * 统一文件管理模块装配：按 bory.file.storage.type 选择存储实现，bory.file.enabled=false 时使用禁用占位实现。
 */
@Configuration
@EnableConfigurationProperties(FileProperties.class)
public class FileConfiguration
{
    @Bean
    public FileStorageProvider fileStorageProvider(FileProperties properties)
    {
        if (!properties.isEnabled())
        {
            return new DisabledFileStorageProvider();
        }
        String type = properties.getStorage() == null || properties.getStorage().getType() == null
                ? "LOCAL"
                : properties.getStorage().getType().toUpperCase(Locale.ROOT);
        switch (type)
        {
            case "LOCAL":
                return new LocalFileStorageProvider(properties.getStorage().getLocal().getRootPath());
            case "MINIO":
            case "OSS":
                throw new IllegalStateException("bory.file.storage.type=" + type + " 尚未实现，当前仅支持 LOCAL");
            default:
                throw new IllegalStateException("不支持的 bory.file.storage.type: " + type);
        }
    }

    @Bean
    public FileStorageHealthChecker fileStorageHealthChecker(FileProperties properties,
            FileStorageProvider fileStorageProvider)
    {
        return new FileStorageHealthChecker(properties, fileStorageProvider);
    }
}
