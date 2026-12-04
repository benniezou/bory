package com.bory.material.service;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Set;
import java.util.UUID;

import com.bory.common.config.BoryConfig;
import com.bory.common.constant.Constants;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.DateUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.file.FileUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;
import org.springframework.web.multipart.MultipartFile;

/**
 * 物料图纸文件存储
 * <p>
 * 当前只落地本地磁盘（storage_type=LOCAL），file_key 形如
 * /profile/drawing/{materialId}/yyyy/MM/dd/{uuid}.{ext}，可直接由 ResourcesConfig 的
 * /profile/** 静态映射预览。MINIO/OSS/S3 分支预留：按 storage_type 分发即可，业务表
 * 已存 bucket_name/file_key，不需要改结构。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@Service
public class MaterialDrawingStorage
{
    private static final Logger log = LoggerFactory.getLogger(MaterialDrawingStorage.class);

    /** 当前唯一实现的存储方式 */
    public static final String STORAGE_LOCAL = "LOCAL";

    /** 本地存储的桶标识，写入 bucket_name 便于换存储后区分来源 */
    public static final String BUCKET_LOCAL = "material-drawing";

    /** 单文件上限 100MB */
    private static final long MAX_FILE_SIZE = 100L * 1024 * 1024;

    /** 图纸允许的扩展名（小写） */
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "dwg", "dxf", "step", "stp", "stpz", "igs", "iges",
            "x_t", "x_b", "prt", "sldprt", "sldasm", "ipt", "iam",
            "jpg", "jpeg", "png", "tif", "tiff", "bmp",
            "zip", "rar", "7z", "doc", "docx", "xls", "xlsx");

    /**
     * 保存上传文件并返回落盘信息（不写数据库）。
     * 调用方负责在入库失败时回滚调用 {@link #deleteQuietly(String)}。
     */
    public StoredFile store(Long materialId, MultipartFile file)
    {
        if (file == null || file.isEmpty())
        {
            throw new ServiceException("请选择要上传的图纸文件");
        }
        if (file.getSize() > MAX_FILE_SIZE)
        {
            throw new ServiceException("图纸文件不能超过 100MB");
        }
        String originalName = safeOriginalName(file.getOriginalFilename());
        String ext = StringUtils.substringAfterLast(originalName, ".").toLowerCase();
        if (StringUtils.isEmpty(ext) || !ALLOWED_EXTENSIONS.contains(ext))
        {
            throw new ServiceException("不支持的图纸文件类型【" + StringUtils.nvl(ext, "无扩展名")
                    + "】，允许上传 pdf/dwg/dxf/step/stp/igs/图片/压缩包/Office 文档");
        }

        String relativeDir = "drawing/" + materialId + "/" + DateUtils.datePath();
        String storedName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        File dest = new File(BoryConfig.getProfile() + File.separator + relativeDir, storedName);
        File parent = dest.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs())
        {
            throw new ServiceException("图纸存储目录创建失败");
        }
        try
        {
            file.transferTo(dest);
        }
        catch (IOException e)
        {
            log.error("图纸文件保存失败: {}", dest.getAbsolutePath(), e);
            throw new ServiceException("图纸文件保存失败，请稍后重试");
        }

        return new StoredFile(originalName, ext, file.getSize(), md5(dest),
                Constants.RESOURCE_PREFIX + "/" + relativeDir + "/" + storedName);
    }

    /** 按业务记录定位本地文件；文件缺失时给出明确业务提示 */
    public File load(String storageType, String fileKey)
    {
        if (StringUtils.isNotEmpty(storageType) && !STORAGE_LOCAL.equals(storageType))
        {
            throw new ServiceException("暂不支持该存储方式【" + storageType + "】，请先将文件迁移到本地存储");
        }
        if (StringUtils.isEmpty(fileKey))
        {
            throw new ServiceException("图纸文件记录缺失，请重新上传");
        }
        File file = new File(BoryConfig.getProfile() + FileUtils.stripPrefix(fileKey));
        if (!file.exists() || !file.isFile())
        {
            throw new ServiceException("图纸文件已丢失，请重新上传");
        }
        return file;
    }

    /** 入库失败或重复上传时清理已落盘文件，不向外抛异常 */
    public void deleteQuietly(String fileKey)
    {
        if (StringUtils.isEmpty(fileKey))
        {
            return;
        }
        try
        {
            File file = new File(BoryConfig.getProfile() + FileUtils.stripPrefix(fileKey));
            if (file.exists() && !file.delete())
            {
                log.warn("图纸临时文件删除失败: {}", file.getAbsolutePath());
            }
        }
        catch (Exception e)
        {
            log.warn("图纸临时文件删除异常: {}", fileKey, e);
        }
    }

    /** 只保留文件名部分，避免带路径的上传名造成目录穿越 */
    private String safeOriginalName(String originalFilename)
    {
        String name = StringUtils.trimToEmpty(originalFilename);
        if (StringUtils.isEmpty(name))
        {
            throw new ServiceException("上传文件缺少文件名");
        }
        int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        return slash >= 0 ? name.substring(slash + 1) : name;
    }

    private String md5(File file)
    {
        try (InputStream in = new FileInputStream(file))
        {
            return DigestUtils.md5DigestAsHex(in);
        }
        catch (IOException e)
        {
            throw new ServiceException("图纸文件校验失败，请重新上传");
        }
    }

    /** 落盘结果，字段与 material_drawing 的文件列一一对应 */
    public static class StoredFile
    {
        private final String fileName;
        private final String fileExt;
        private final long fileSize;
        private final String fileMd5;
        private final String fileKey;

        public StoredFile(String fileName, String fileExt, long fileSize, String fileMd5, String fileKey)
        {
            this.fileName = fileName;
            this.fileExt = fileExt;
            this.fileSize = fileSize;
            this.fileMd5 = fileMd5;
            this.fileKey = fileKey;
        }

        public String getFileName() { return fileName; }
        public String getFileExt() { return fileExt; }
        public long getFileSize() { return fileSize; }
        public String getFileMd5() { return fileMd5; }
        public String getFileKey() { return fileKey; }
    }
}
