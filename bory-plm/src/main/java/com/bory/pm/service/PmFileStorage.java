package com.bory.pm.service;

import com.bory.common.config.BoryConfig;
import com.bory.common.constant.Constants;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.DateUtils;
import com.bory.common.utils.file.FileUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

/**
 * 项目文件中心本地存储
 * <p>
 * 与物料图纸存储（MaterialDrawingStorage）同口径：当前只落地本地磁盘（storage_provider=LOCAL），
 * storage_key 形如 /profile/pm-file/{projectId}/yyyy/MM/dd/{uuid}.{ext}，可由 ResourcesConfig 的
 * /profile/** 静态映射预览。差异点：摘要算法用 SHA-256（pm_file_object.sha256 为 char(64)）。
 * MINIO/OSS/S3 分支预留：按 storage_provider 分发即可，业务表已存 storage_key，不需要改结构。
 * </p>
 *
 * @author bory
 * @date 2026-12-08
 */
@Service
public class PmFileStorage
{
    private static final Logger log = LoggerFactory.getLogger(PmFileStorage.class);

    /** 当前唯一实现的存储方式（pm_file_object.storage_provider） */
    public static final String STORAGE_LOCAL = "LOCAL";

    /** 本地存储的桶标识，便于换存储后区分来源 */
    public static final String BUCKET_LOCAL = "pm-file";

    /** 单文件上限 100MB，与物料图纸一致 */
    private static final long MAX_FILE_SIZE = 100L * 1024 * 1024;

    /** 无扩展名时的兜底后缀，保证 storage_key 始终带后缀 */
    private static final String DEFAULT_EXT = "bin";

    /** 文件名长度上限（pm_file_object.file_name varchar(255)） */
    private static final int MAX_FILE_NAME_LENGTH = 255;

    /**
     * 保存上传文件并返回落盘信息（不写数据库）。
     * 调用方负责在入库失败时回滚调用 {@link #deleteQuietly(String)}。
     */
    public StoredFile store(Long projectId, MultipartFile file)
    {
        if (projectId == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        if (file == null || file.isEmpty())
        {
            throw new ServiceException("请选择要上传的文件");
        }
        if (file.getSize() > MAX_FILE_SIZE)
        {
            throw new ServiceException("文件不能超过 100MB");
        }
        String originalName = safeOriginalName(file.getOriginalFilename());
        if (originalName.length() > MAX_FILE_NAME_LENGTH)
        {
            throw new ServiceException("文件名不能超过 255 个字符");
        }
        String ext = normalizeExt(originalName);

        String relativeDir = "pm-file/" + projectId + "/" + DateUtils.datePath();
        String storedName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        File dest = new File(BoryConfig.getProfile() + File.separator + relativeDir, storedName);
        File parent = dest.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs())
        {
            throw new ServiceException("文件存储目录创建失败");
        }
        try
        {
            file.transferTo(dest);
        }
        catch (IOException e)
        {
            log.error("项目文件保存失败: {}", dest.getAbsolutePath(), e);
            throw new ServiceException("文件保存失败，请稍后重试");
        }

        return new StoredFile(originalName, Constants.RESOURCE_PREFIX + "/" + relativeDir + "/" + storedName,
                ext, file.getSize(), sha256(dest));
    }

    /** 按 storage_key 定位本地文件，供下载/预览流式输出 */
    public Path resolve(String storageKey)
    {
        if (StringUtils.isEmpty(storageKey))
        {
            throw new ServiceException("文件存储记录缺失，请重新上传");
        }
        File file = new File(BoryConfig.getProfile() + FileUtils.stripPrefix(storageKey));
        if (!file.exists() || !file.isFile())
        {
            throw new ServiceException("文件已丢失，请联系管理员");
        }
        return file.toPath();
    }

    /** 入库失败或重复上传时清理已落盘文件，不向外抛异常 */
    public void deleteQuietly(String storageKey)
    {
        if (StringUtils.isEmpty(storageKey))
        {
            return;
        }
        try
        {
            File file = new File(BoryConfig.getProfile() + FileUtils.stripPrefix(storageKey));
            if (file.exists() && !file.delete())
            {
                log.warn("项目临时文件删除失败: {}", file.getAbsolutePath());
            }
        }
        catch (Exception e)
        {
            log.warn("项目临时文件删除异常: {}", storageKey, e);
        }
    }

    /** 只保留文件名部分，避免带路径的上传名造成目录穿越 */
    private String safeOriginalName(String originalFilename)
    {
        String name = StringUtils.trimWhitespace(StringUtils.hasText(originalFilename) ? originalFilename : null);
        if (!StringUtils.hasText(name))
        {
            throw new ServiceException("上传文件缺少文件名");
        }
        int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        return slash >= 0 ? name.substring(slash + 1) : name;
    }

    /** 扩展名只保留字母数字，空则兜底 bin */
    private String normalizeExt(String originalName)
    {
        int dot = originalName.lastIndexOf('.');
        if (dot < 0 || dot == originalName.length() - 1)
        {
            return DEFAULT_EXT;
        }
        String ext = originalName.substring(dot + 1).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        return StringUtils.hasText(ext) ? ext : DEFAULT_EXT;
    }

    /** SHA-256 十六进制摘要（小写，64 位） */
    private String sha256(File file)
    {
        try (InputStream in = Files.newInputStream(file.toPath()))
        {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1)
            {
                digest.update(buffer, 0, read);
            }
            return HexFormat.of().formatHex(digest.digest());
        }
        catch (IOException | NoSuchAlgorithmException e)
        {
            throw new ServiceException("文件校验失败，请重新上传");
        }
    }

    /** 落盘结果，字段与 pm_file_object / pm_file_version 的文件列一一对应 */
    public static class StoredFile
    {
        private final String fileName;
        private final String fileKey;
        private final String ext;
        private final long size;
        private final String sha256;

        public StoredFile(String fileName, String fileKey, String ext, long size, String sha256)
        {
            this.fileName = fileName;
            this.fileKey = fileKey;
            this.ext = ext;
            this.size = size;
            this.sha256 = sha256;
        }

        public String getFileName() { return fileName; }
        public String getFileKey() { return fileKey; }
        public String getExt() { return ext; }
        public long getSize() { return size; }
        public String getSha256() { return sha256; }
    }
}
