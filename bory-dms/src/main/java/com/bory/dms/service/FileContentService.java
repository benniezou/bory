package com.bory.dms.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import com.bory.dms.config.FileProperties;
import com.bory.dms.domain.entity.SysFile;
import com.bory.dms.domain.entity.SysFileBlob;
import com.bory.dms.domain.enums.BlobStatus;
import com.bory.dms.domain.enums.FileStatus;
import com.bory.dms.domain.enums.OperationType;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;
import com.bory.dms.mapper.SysFileBlobMapper;
import com.bory.dms.mapper.SysFileMapper;
import com.bory.dms.security.FileNameSanitizer;
import com.bory.dms.security.FileTypeRegistry;
import com.bory.dms.storage.FileStorageProvider;
import com.bory.dms.storage.StorageMetadata;
import com.bory.dms.support.FileOperator;
import com.bory.dms.support.FileOperatorProvider;

/**
 * 文件内容输出服务：下载与预览分开授权，流式输出并支持 HTTP Range；所有权限校验不通过均记录失败审计。
 */
@Service
public class FileContentService
{
    private static final Logger log = LoggerFactory.getLogger(FileContentService.class);

    private static final int BUFFER_SIZE = 8192;

    private final FileProperties properties;

    private final FileOperatorProvider operatorProvider;

    private final FileAccessService accessService;

    private final SysFileMapper fileMapper;

    private final SysFileBlobMapper blobMapper;

    private final FileStorageProvider storageProvider;

    private final FileAuditService auditService;

    private final FileVersionService versionService;

    public FileContentService(FileProperties properties, FileOperatorProvider operatorProvider,
            FileAccessService accessService, SysFileMapper fileMapper, SysFileBlobMapper blobMapper,
            FileStorageProvider storageProvider, FileAuditService auditService, FileVersionService versionService)
    {
        this.properties = properties;
        this.operatorProvider = operatorProvider;
        this.accessService = accessService;
        this.fileMapper = fileMapper;
        this.blobMapper = blobMapper;
        this.storageProvider = storageProvider;
        this.auditService = auditService;
        this.versionService = versionService;
    }

    public void download(Long fileId, HttpServletRequest request, HttpServletResponse response)
    {
        serve(fileId, null, request, response, false);
    }

    public void preview(Long fileId, HttpServletRequest request, HttpServletResponse response)
    {
        serve(fileId, null, request, response, true);
    }

    /**
     * 下载指定历史版本：鉴权对象仍是锚点文件，仅把读取的物理对象换成版本行的 blob_id。
     */
    public void downloadVersion(Long fileId, Integer versionNo, HttpServletRequest request,
            HttpServletResponse response)
    {
        serve(fileId, versionNo, request, response, false);
    }

    private void serve(Long fileId, Integer versionNo, HttpServletRequest request, HttpServletResponse response,
            boolean preview)
    {
        requireEnabled();
        FileOperator operator = operatorProvider.current();
        Long companyId = properties.getCompanyId();
        OperationType opType = preview ? OperationType.PREVIEW : OperationType.DOWNLOAD;
        Long userId = operator.getUserId();
        if (fileId == null)
        {
            fail(opType, companyId, null, null, userId, new FileException(FileErrorCode.FILE_NOT_FOUND));
        }
        SysFile file = fileMapper.selectByIdAndCompany(fileId, companyId);
        if (file == null)
        {
            fail(opType, companyId, null, null, userId, new FileException(FileErrorCode.FILE_NOT_FOUND));
        }
        if (!accessService.canAccess(file, userId, companyId, operator.isAdmin()))
        {
            fail(opType, companyId, file.getId(), file.getBlobId(), userId, new FileException(FileErrorCode.ACCESS_DENIED));
        }
        String fileStatus = file.getFileStatus();
        if (FileStatus.QUARANTINED.name().equals(fileStatus))
        {
            fail(opType, companyId, file.getId(), file.getBlobId(), userId,
                    new FileException(FileErrorCode.SECURITY_CHECK_FAILED, "文件已被隔离，禁止访问"));
        }
        if (FileStatus.DELETING.name().equals(fileStatus))
        {
            fail(opType, companyId, file.getId(), file.getBlobId(), userId, new FileException(FileErrorCode.FILE_DELETING));
        }
        if (FileStatus.TEMPORARY.name().equals(fileStatus))
        {
            if (file.getTempExpireTime() != null && file.getTempExpireTime().getTime() <= System.currentTimeMillis())
            {
                fail(opType, companyId, file.getId(), file.getBlobId(), userId, new FileException(FileErrorCode.FILE_EXPIRED));
            }
        }
        else if (!FileStatus.ACTIVE.name().equals(fileStatus))
        {
            fail(opType, companyId, file.getId(), file.getBlobId(), userId, new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED));
        }
        SysFileBlob blob = blobMapper.selectByIdAndCompany(resolveTargetBlobId(file, versionNo, opType, companyId,
                userId), companyId);
        if (blob == null)
        {
            fail(opType, companyId, file.getId(), file.getBlobId(), userId,
                    new FileException(FileErrorCode.STORAGE_OBJECT_NOT_FOUND));
        }
        String blobStatus = blob.getBlobStatus();
        if (BlobStatus.QUARANTINED.name().equals(blobStatus))
        {
            fail(opType, companyId, file.getId(), blob.getId(), userId,
                    new FileException(FileErrorCode.SECURITY_CHECK_FAILED, "文件已被隔离，禁止访问"));
        }
        if (BlobStatus.DELETING.name().equals(blobStatus))
        {
            fail(opType, companyId, file.getId(), blob.getId(), userId, new FileException(FileErrorCode.FILE_DELETING));
        }
        if (!BlobStatus.ACTIVE.name().equals(blobStatus))
        {
            fail(opType, companyId, file.getId(), blob.getId(), userId,
                    new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED));
        }

        String ext = file.getFileExt() == null ? "" : file.getFileExt().toLowerCase(Locale.ROOT);
        if (ext.isEmpty())
        {
            ext = FileNameSanitizer.extensionOf(file.getOriginalName());
        }
        String contentType = resolveContentType(file, ext);
        if (preview)
        {
            checkPreviewCapability(ext, opType, companyId, file, blob, userId);
            if (FileTypeRegistry.isTxt(ext))
            {
                contentType = "text/plain;charset=UTF-8";
            }
        }

        String storageKey = blob.getStorageKey();
        // 先确认物理对象存在并获取大小，再写响应头，避免响应已提交后无法返回错误码
        Path localPath = storageProvider.locate(storageKey);
        long contentLength;
        if (localPath != null)
        {
            if (!Files.isRegularFile(localPath))
            {
                fail(opType, companyId, file.getId(), blob.getId(), userId,
                        new FileException(FileErrorCode.STORAGE_OBJECT_NOT_FOUND));
            }
            try
            {
                contentLength = Files.size(localPath);
            }
            catch (IOException e)
            {
                fail(opType, companyId, file.getId(), blob.getId(), userId,
                        new FileException(FileErrorCode.STORAGE_ERROR, "文件读取失败", e));
                return;
            }
        }
        else
        {
            StorageMetadata metadata = storageProvider.getMetadata(storageKey);
            if (metadata == null || !metadata.isExists())
            {
                fail(opType, companyId, file.getId(), blob.getId(), userId,
                        new FileException(FileErrorCode.STORAGE_OBJECT_NOT_FOUND));
            }
            contentLength = metadata == null ? 0L : metadata.getSize();
        }

        RangeInfo range = parseRange(request == null ? null : request.getHeader("Range"), contentLength);
        if (range != null && range.unsatisfiable)
        {
            auditService.failure(opType, companyId, file.getId(), blob.getId(), null, userId, "Range 请求不合法");
            response.setStatus(HttpServletResponse.SC_REQUESTED_RANGE_NOT_SATISFIABLE);
            response.setHeader("Content-Range", "bytes */" + contentLength);
            response.setContentLengthLong(0);
            return;
        }
        long start = range == null ? 0L : range.start;
        long end = range == null ? contentLength - 1 : range.end;
        long length = contentLength == 0 ? 0L : end - start + 1;

        String dispositionType = preview ? "inline" : "attachment";
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Cache-Control", "private, no-store");
        response.setHeader("Content-Disposition", buildContentDisposition(dispositionType, file.getOriginalName(), ext));
        response.setContentType(contentType);
        response.setHeader("Accept-Ranges", "bytes");
        if (range != null)
        {
            response.setStatus(HttpServletResponse.SC_PARTIAL_CONTENT);
            response.setHeader("Content-Range", "bytes " + start + "-" + end + "/" + contentLength);
        }
        else
        {
            response.setStatus(HttpServletResponse.SC_OK);
        }
        response.setContentLengthLong(length);

        auditService.success(opType, companyId, file.getId(), blob.getId(), null, userId);
        try
        {
            if (contentLength == 0 || length == 0)
            {
                response.flushBuffer();
                return;
            }
            if (localPath != null)
            {
                streamLocal(localPath, start, length, response);
            }
            else
            {
                streamRemote(storageKey, start, length, response);
            }
            response.flushBuffer();
        }
        catch (IOException e)
        {
            log.warn("文件流输出中断 fileId={}: {}", file.getId(), e.getMessage());
            auditService.failure(opType, companyId, file.getId(), blob.getId(), null, userId, "文件流输出失败");
            if (!response.isCommitted())
            {
                throw new FileException(FileErrorCode.STORAGE_ERROR, "文件读取失败", e);
            }
        }
        catch (FileException e)
        {
            log.warn("文件流读取失败 fileId={}: {}", file.getId(), e.getMessage());
            auditService.failure(opType, companyId, file.getId(), blob.getId(), null, userId, e.getMessage());
            if (!response.isCommitted())
            {
                throw e;
            }
        }
    }

    private Long resolveTargetBlobId(SysFile file, Integer versionNo, OperationType opType, Long companyId,
            Long userId)
    {
        if (versionNo == null)
        {
            return file.getBlobId();
        }
        try
        {
            return versionService.resolveForRead(file.getId(), versionNo).getBlobId();
        }
        catch (FileException e)
        {
            fail(opType, companyId, file.getId(), file.getBlobId(), userId, e);
            return null;
        }
    }

    private void checkPreviewCapability(String ext, OperationType opType, Long companyId, SysFile file,
            SysFileBlob blob, Long userId)
    {
        if (!properties.getPreview().isEnabled())
        {
            fail(opType, companyId, file.getId(), blob.getId(), userId,
                    new FileException(FileErrorCode.FILE_TYPE_NOT_ALLOWED, "在线预览未启用"));
        }
        boolean direct = FileTypeRegistry.isImagePreviewable(ext) || FileTypeRegistry.isPdf(ext)
                || FileTypeRegistry.isTxt(ext);
        if (direct)
        {
            return;
        }
        if (FileTypeRegistry.isOffice(ext))
        {
            boolean officeConvertible = properties.getPreview().isOfficeConvertEnabled()
                    && properties.getPreview().getOfficeConvertServiceUrl() != null
                    && !properties.getPreview().getOfficeConvertServiceUrl().isBlank();
            if (officeConvertible)
            {
                fail(opType, companyId, file.getId(), blob.getId(), userId,
                        new FileException(FileErrorCode.FILE_TYPE_NOT_ALLOWED, "Office 在线转换服务尚未接入，请下载后查看"));
            }
            fail(opType, companyId, file.getId(), blob.getId(), userId,
                    new FileException(FileErrorCode.FILE_TYPE_NOT_ALLOWED, "Office 文档在线预览需要独立转换服务，当前未启用，请下载后查看"));
        }
        fail(opType, companyId, file.getId(), blob.getId(), userId,
                new FileException(FileErrorCode.FILE_TYPE_NOT_ALLOWED, "暂不支持在线预览该文件类型，请下载后查看"));
    }

    private String resolveContentType(SysFile file, String ext)
    {
        String stored = file.getContentType();
        String contentType = stored == null || stored.isBlank() ? FileTypeRegistry.contentTypeForExt(ext) : stored;
        String lower = contentType.toLowerCase(Locale.ROOT);
        if (lower.contains("html") || lower.contains("svg") || lower.contains("javascript") || lower.contains("xml"))
        {
            return "application/octet-stream";
        }
        return contentType;
    }

    private void streamLocal(Path path, long start, long length, HttpServletResponse response) throws IOException
    {
        try (RandomAccessFile raf = new RandomAccessFile(path.toFile(), "r"))
        {
            raf.seek(start);
            OutputStream out = response.getOutputStream();
            byte[] buffer = new byte[BUFFER_SIZE];
            long remaining = length;
            while (remaining > 0)
            {
                int toRead = (int) Math.min(buffer.length, remaining);
                int read = raf.read(buffer, 0, toRead);
                if (read == -1)
                {
                    break;
                }
                out.write(buffer, 0, read);
                remaining -= read;
            }
        }
    }

    private void streamRemote(String storageKey, long start, long length, HttpServletResponse response) throws IOException
    {
        try (InputStream in = storageProvider.get(storageKey))
        {
            OutputStream out = response.getOutputStream();
            long toSkip = start;
            while (toSkip > 0)
            {
                long skipped = in.skip(toSkip);
                if (skipped <= 0)
                {
                    if (in.read() == -1)
                    {
                        break;
                    }
                    skipped = 1;
                }
                toSkip -= skipped;
            }
            byte[] buffer = new byte[BUFFER_SIZE];
            long remaining = length;
            while (remaining > 0)
            {
                int toRead = (int) Math.min(buffer.length, remaining);
                int read = in.read(buffer, 0, toRead);
                if (read == -1)
                {
                    break;
                }
                out.write(buffer, 0, read);
                remaining -= read;
            }
        }
    }

    private void requireEnabled()
    {
        if (!properties.isEnabled())
        {
            throw new FileException(FileErrorCode.FILE_DISABLED);
        }
    }

    private void fail(OperationType opType, Long companyId, Long fileId, Long blobId, Long userId, FileException e)
    {
        auditService.failure(opType, companyId, fileId, blobId, null, userId, e.getMessage());
        throw e;
    }

    static String buildContentDisposition(String type, String originalName, String ext)
    {
        String name = originalName == null || originalName.isBlank() ? ("file" + (ext == null || ext.isEmpty() ? "" : "." + ext))
                : originalName;
        StringBuilder ascii = new StringBuilder();
        for (int i = 0; i < name.length() && ascii.length() < 150; i++)
        {
            char c = name.charAt(i);
            if (c >= 0x20 && c <= 0x7E && c != '"' && c != '\\' && c != ';')
            {
                ascii.append(c);
            }
            else
            {
                ascii.append('_');
            }
        }
        String fallback = ascii.length() == 0 ? "file" : ascii.toString();
        String encoded = URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20").replace("*", "%2A");
        return type + "; filename=\"" + fallback + "\"; filename*=UTF-8''" + encoded;
    }

    static RangeInfo parseRange(String header, long size)
    {
        if (header == null || header.isBlank() || size <= 0)
        {
            return null;
        }
        String value = header.trim();
        if (!value.startsWith("bytes="))
        {
            return null;
        }
        String spec = value.substring(6).trim();
        if (spec.isEmpty() || spec.contains(","))
        {
            return null;
        }
        int dash = spec.indexOf('-');
        if (dash < 0 || spec.indexOf('-', dash + 1) >= 0)
        {
            return null;
        }
        String startPart = spec.substring(0, dash).trim();
        String endPart = spec.substring(dash + 1).trim();
        try
        {
            long start;
            long end;
            if (startPart.isEmpty())
            {
                if (endPart.isEmpty())
                {
                    return RangeInfo.unsatisfiable();
                }
                long suffix = Long.parseLong(endPart);
                if (suffix <= 0)
                {
                    return RangeInfo.unsatisfiable();
                }
                start = suffix >= size ? 0 : size - suffix;
                end = size - 1;
            }
            else
            {
                start = Long.parseLong(startPart);
                if (start < 0 || start >= size)
                {
                    return RangeInfo.unsatisfiable();
                }
                if (endPart.isEmpty())
                {
                    end = size - 1;
                }
                else
                {
                    end = Long.parseLong(endPart);
                    if (end < start)
                    {
                        return RangeInfo.unsatisfiable();
                    }
                    end = Math.min(end, size - 1);
                }
            }
            return RangeInfo.of(start, end);
        }
        catch (NumberFormatException e)
        {
            return RangeInfo.unsatisfiable();
        }
    }

    static final class RangeInfo
    {
        final long start;

        final long end;

        final boolean unsatisfiable;

        private RangeInfo(long start, long end, boolean unsatisfiable)
        {
            this.start = start;
            this.end = end;
            this.unsatisfiable = unsatisfiable;
        }

        static RangeInfo of(long start, long end)
        {
            return new RangeInfo(start, end, false);
        }

        static RangeInfo unsatisfiable()
        {
            return new RangeInfo(0, 0, true);
        }
    }
}
