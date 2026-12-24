package com.bory.dms.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 统一文件管理配置（bory.file）。
 */
@ConfigurationProperties(prefix = "bory.file")
public class FileProperties
{
    private boolean enabled = true;

    private Long companyId = 1L;

    private Storage storage = new Storage();

    private Upload upload = new Upload();

    private Lifecycle lifecycle = new Lifecycle();

    private Security security = new Security();

    private Preview preview = new Preview();

    private Chunk chunk = new Chunk();

    public boolean isEnabled()
    {
        return enabled;
    }

    public void setEnabled(boolean enabled)
    {
        this.enabled = enabled;
    }

    public Long getCompanyId()
    {
        return companyId;
    }

    public void setCompanyId(Long companyId)
    {
        this.companyId = companyId;
    }

    public Storage getStorage()
    {
        return storage;
    }

    public void setStorage(Storage storage)
    {
        this.storage = storage;
    }

    public Upload getUpload()
    {
        return upload;
    }

    public void setUpload(Upload upload)
    {
        this.upload = upload;
    }

    public Lifecycle getLifecycle()
    {
        return lifecycle;
    }

    public void setLifecycle(Lifecycle lifecycle)
    {
        this.lifecycle = lifecycle;
    }

    public Security getSecurity()
    {
        return security;
    }

    public void setSecurity(Security security)
    {
        this.security = security;
    }

    public Preview getPreview()
    {
        return preview;
    }

    public void setPreview(Preview preview)
    {
        this.preview = preview;
    }

    public Chunk getChunk()
    {
        return chunk;
    }

    public void setChunk(Chunk chunk)
    {
        this.chunk = chunk;
    }

    public static class Storage
    {
        private String type = "LOCAL";

        private Local local = new Local();

        public String getType()
        {
            return type;
        }

        public void setType(String type)
        {
            this.type = type;
        }

        public Local getLocal()
        {
            return local;
        }

        public void setLocal(Local local)
        {
            this.local = local;
        }
    }

    public static class Local
    {
        private String rootPath = "/data/bory/files";

        public String getRootPath()
        {
            return rootPath;
        }

        public void setRootPath(String rootPath)
        {
            this.rootPath = rootPath;
        }
    }

    public static class Upload
    {
        private long maxFileSize = 104857600L;

        private long maxRequestSize = 524288000L;

        private int maxFilesPerRequest = 20;

        private List<String> allowedExtensions = new ArrayList<>(Arrays.asList(
                "jpg", "jpeg", "png", "webp", "pdf", "docx", "xlsx", "pptx", "txt"));

        public long getMaxFileSize()
        {
            return maxFileSize;
        }

        public void setMaxFileSize(long maxFileSize)
        {
            this.maxFileSize = maxFileSize;
        }

        public long getMaxRequestSize()
        {
            return maxRequestSize;
        }

        public void setMaxRequestSize(long maxRequestSize)
        {
            this.maxRequestSize = maxRequestSize;
        }

        public int getMaxFilesPerRequest()
        {
            return maxFilesPerRequest;
        }

        public void setMaxFilesPerRequest(int maxFilesPerRequest)
        {
            this.maxFilesPerRequest = maxFilesPerRequest;
        }

        public List<String> getAllowedExtensions()
        {
            return allowedExtensions;
        }

        public void setAllowedExtensions(List<String> allowedExtensions)
        {
            this.allowedExtensions = allowedExtensions;
        }
    }

    public static class Lifecycle
    {
        private int temporaryExpireHours = 24;

        private int orphanRetentionDays = 30;

        private int auditRetentionDays = 365;

        private int tempCleanupLimit = 500;

        public int getTemporaryExpireHours()
        {
            return temporaryExpireHours;
        }

        public void setTemporaryExpireHours(int temporaryExpireHours)
        {
            this.temporaryExpireHours = temporaryExpireHours;
        }

        public int getOrphanRetentionDays()
        {
            return orphanRetentionDays;
        }

        public void setOrphanRetentionDays(int orphanRetentionDays)
        {
            this.orphanRetentionDays = orphanRetentionDays;
        }

        public int getAuditRetentionDays()
        {
            return auditRetentionDays;
        }

        public void setAuditRetentionDays(int auditRetentionDays)
        {
            this.auditRetentionDays = auditRetentionDays;
        }

        public int getTempCleanupLimit()
        {
            return tempCleanupLimit;
        }

        public void setTempCleanupLimit(int tempCleanupLimit)
        {
            this.tempCleanupLimit = tempCleanupLimit;
        }
    }

    public static class Security
    {
        private boolean sha256Enabled = true;

        private boolean virusScanEnabled = true;

        private boolean rejectExecutable = true;

        public boolean isSha256Enabled()
        {
            return sha256Enabled;
        }

        public void setSha256Enabled(boolean sha256Enabled)
        {
            this.sha256Enabled = sha256Enabled;
        }

        public boolean isVirusScanEnabled()
        {
            return virusScanEnabled;
        }

        public void setVirusScanEnabled(boolean virusScanEnabled)
        {
            this.virusScanEnabled = virusScanEnabled;
        }

        public boolean isRejectExecutable()
        {
            return rejectExecutable;
        }

        public void setRejectExecutable(boolean rejectExecutable)
        {
            this.rejectExecutable = rejectExecutable;
        }
    }

    public static class Preview
    {
        private boolean enabled = true;

        private boolean officeConvertEnabled = true;

        private String officeConvertServiceUrl = "";

        private int cacheExpireHours = 24;

        public boolean isEnabled()
        {
            return enabled;
        }

        public void setEnabled(boolean enabled)
        {
            this.enabled = enabled;
        }

        public boolean isOfficeConvertEnabled()
        {
            return officeConvertEnabled;
        }

        public void setOfficeConvertEnabled(boolean officeConvertEnabled)
        {
            this.officeConvertEnabled = officeConvertEnabled;
        }

        public String getOfficeConvertServiceUrl()
        {
            return officeConvertServiceUrl;
        }

        public void setOfficeConvertServiceUrl(String officeConvertServiceUrl)
        {
            this.officeConvertServiceUrl = officeConvertServiceUrl;
        }

        public int getCacheExpireHours()
        {
            return cacheExpireHours;
        }

        public void setCacheExpireHours(int cacheExpireHours)
        {
            this.cacheExpireHours = cacheExpireHours;
        }
    }

    public static class Chunk
    {
        private boolean enabled = true;

        private long chunkSize = 10485760L;

        private int maxChunks = 1000;

        private int sessionExpireHours = 24;

        public boolean isEnabled()
        {
            return enabled;
        }

        public void setEnabled(boolean enabled)
        {
            this.enabled = enabled;
        }

        public long getChunkSize()
        {
            return chunkSize;
        }

        public void setChunkSize(long chunkSize)
        {
            this.chunkSize = chunkSize;
        }

        public int getMaxChunks()
        {
            return maxChunks;
        }

        public void setMaxChunks(int maxChunks)
        {
            this.maxChunks = maxChunks;
        }

        public int getSessionExpireHours()
        {
            return sessionExpireHours;
        }

        public void setSessionExpireHours(int sessionExpireHours)
        {
            this.sessionExpireHours = sessionExpireHours;
        }
    }
}
