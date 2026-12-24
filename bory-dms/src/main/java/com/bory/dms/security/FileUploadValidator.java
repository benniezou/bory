package com.bory.dms.security;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import org.springframework.stereotype.Component;
import com.bory.dms.config.FileProperties;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;

/**
 * 上传文件安全校验：扩展名白名单、文件大小、Magic Number 文件签名、可执行文件识别、病毒特征扫描、
 * 压缩包安全检查（Zip Slip / 解压炸弹）、图片尺寸读取与 SHA-256 计算。
 * <p>
 * 禁止仅凭扩展名判断文件类型；任何不匹配、可执行文件、恶意特征均直接拒绝上传。
 * </p>
 */
@Component
public class FileUploadValidator
{
    private static final byte[] EICAR = "X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*"
            .getBytes(StandardCharsets.US_ASCII);

    private static final int HEADER_SIZE = 512;

    private static final int MAX_ZIP_ENTRIES = 10000;

    private static final long MAX_ZIP_UNCOMPRESSED = 1024L * 1024L * 1024L;

    private final FileProperties properties;

    public FileUploadValidator(FileProperties properties)
    {
        this.properties = properties;
    }

    /**
     * 校验上传文件。
     *
     * @param tempFile       临时物理文件（服务端写入的临时副本）
     * @param rawName        用户原始文件名
     * @param declaredSize   声明的文件大小（字节）
     * @param businessMaxSize 业务配置的单文件大小上限（0 或 null 表示沿用全局）
     * @param allowedCategories 业务配置允许的分类（空表示不限制）
     */
    public ValidatedFileInfo validate(Path tempFile, String rawName, long declaredSize,
            Long businessMaxSize, Set<String> allowedCategories)
    {
        String originalName = FileNameSanitizer.sanitize(rawName);
        String ext = FileNameSanitizer.extensionOf(originalName);
        if (ext.isEmpty() || !isAllowedExtension(ext))
        {
            throw new FileException(FileErrorCode.FILE_TYPE_NOT_ALLOWED, "文件类型不允许：" + ext);
        }
        long globalMax = properties.getUpload().getMaxFileSize();
        long maxSize = businessMaxSize != null && businessMaxSize > 0 ? Math.min(globalMax, businessMaxSize) : globalMax;
        long actualSize;
        try
        {
            actualSize = Files.size(tempFile);
        }
        catch (IOException e)
        {
            throw new FileException(FileErrorCode.UPLOAD_FAILED, "文件读取失败", e);
        }
        if (actualSize <= 0)
        {
            throw new FileException(FileErrorCode.FILE_TYPE_NOT_ALLOWED, "文件内容为空");
        }
        if (actualSize > maxSize || declaredSize > maxSize)
        {
            throw new FileException(FileErrorCode.FILE_SIZE_EXCEEDED,
                    "文件大小超限，最大允许 " + maxSize + " 字节");
        }
        String category = FileTypeRegistry.categoryForExt(ext);
        if (allowedCategories != null && !allowedCategories.isEmpty() && !allowedCategories.contains(category))
        {
            throw new FileException(FileErrorCode.FILE_TYPE_NOT_ALLOWED, "业务类型不允许该文件分类：" + category);
        }
        byte[] header = readHeader(tempFile);
        checkExecutable(header);
        checkMagicAndStructure(tempFile, ext, header);
        checkHtmlOrSvg(header);
        if (properties.getSecurity().isVirusScanEnabled())
        {
            scanVirus(tempFile);
        }
        Integer width = null;
        Integer height = null;
        if ("IMAGE".equals(category))
        {
            int[] dimensions = readImageDimensions(tempFile, ext);
            if (dimensions != null)
            {
                width = dimensions[0];
                height = dimensions[1];
            }
        }
        String hash = FileHashUtils.sha256(tempFile);
        return new ValidatedFileInfo(originalName, ext, FileTypeRegistry.contentTypeForExt(ext), category,
                actualSize, hash, width, height);
    }

    public boolean isAllowedExtension(String ext)
    {
        Set<String> allowed = new java.util.HashSet<>();
        for (String item : properties.getUpload().getAllowedExtensions())
        {
            if (item != null)
            {
                allowed.add(item.trim().toLowerCase(Locale.ROOT));
            }
        }
        return allowed.contains(ext);
    }

    private byte[] readHeader(Path file)
    {
        try (InputStream in = Files.newInputStream(file))
        {
            return in.readNBytes(HEADER_SIZE);
        }
        catch (IOException e)
        {
            throw new FileException(FileErrorCode.UPLOAD_FAILED, "文件读取失败", e);
        }
    }

    private void checkExecutable(byte[] header)
    {
        if (header.length < 2)
        {
            return;
        }
        boolean mz = header[0] == 'M' && header[1] == 'Z';
        boolean elf = header.length >= 4 && header[0] == 0x7F && header[1] == 'E' && header[2] == 'L' && header[3] == 'F';
        boolean machO = header.length >= 4
                && (((header[0] & 0xFF) == 0xFE && (header[1] & 0xFF) == 0xED && (header[2] & 0xFF) == 0xFA)
                        || ((header[0] & 0xFF) == 0xCF && (header[1] & 0xFF) == 0xFA && (header[2] & 0xFF) == 0xED)
                        || ((header[0] & 0xFF) == 0xCE && (header[1] & 0xFF) == 0xFA && (header[2] & 0xFF) == 0xED)
                        || ((header[0] & 0xFF) == 0xFE && (header[1] & 0xFF) == 0xED && (header[2] & 0xFF) == 0xFA && (header[3] & 0xFF) == 0xCF));
        boolean shebang = header[0] == '#' && header[1] == '!';
        if (mz || elf || machO || shebang)
        {
            throw new FileException(FileErrorCode.SECURITY_CHECK_FAILED, "检测到可执行文件特征，禁止上传");
        }
    }

    private void checkMagicAndStructure(Path tempFile, String ext, byte[] header)
    {
        switch (ext)
        {
            case "jpg":
            case "jpeg":
                require(header.length >= 3 && (header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8 && (header[2] & 0xFF) == 0xFF,
                        "文件内容与扩展名不匹配（JPEG）");
                break;
            case "png":
                require(header.length >= 8 && (header[0] & 0xFF) == 0x89 && header[1] == 'P' && header[2] == 'N' && header[3] == 'G'
                        && header[4] == 0x0D && header[5] == 0x0A && header[6] == 0x1A && header[7] == 0x0A,
                        "文件内容与扩展名不匹配（PNG）");
                break;
            case "webp":
                require(header.length >= 12 && matches(header, 0, "RIFF") && matches(header, 8, "WEBP"),
                        "文件内容与扩展名不匹配（WebP）");
                break;
            case "pdf":
                require(header.length >= 5 && matches(header, 0, "%PDF-"), "文件内容与扩展名不匹配（PDF）");
                break;
            case "docx":
                validateZipOffice(tempFile, "word/");
                break;
            case "xlsx":
                validateZipOffice(tempFile, "xl/");
                break;
            case "pptx":
                validateZipOffice(tempFile, "ppt/");
                break;
            case "txt":
                validatePlainText(header);
                break;
            default:
                throw new FileException(FileErrorCode.FILE_TYPE_NOT_ALLOWED, "文件类型不允许：" + ext);
        }
    }

    private void validateZipOffice(Path tempFile, String requiredPrefix)
    {
        require(hasZipSignature(tempFile), "文件内容与扩展名不匹配（Office 文档）");
        try (ZipFile zipFile = new ZipFile(tempFile.toFile()))
        {
            boolean hasContentTypes = false;
            boolean hasRequiredPart = false;
            int entries = 0;
            long totalUncompressed = 0L;
            var enumeration = zipFile.entries();
            while (enumeration.hasMoreElements())
            {
                ZipEntry entry = enumeration.nextElement();
                entries++;
                if (entries > MAX_ZIP_ENTRIES)
                {
                    throw new FileException(FileErrorCode.SECURITY_CHECK_FAILED, "压缩包条目数量超出安全限制");
                }
                String name = entry.getName();
                if (name.contains("..") || name.startsWith("/") || name.contains("\\"))
                {
                    throw new FileException(FileErrorCode.SECURITY_CHECK_FAILED, "压缩包包含非法路径（Zip Slip）");
                }
                if ("[Content_Types].xml".equals(name))
                {
                    hasContentTypes = true;
                }
                if (name.startsWith(requiredPrefix))
                {
                    hasRequiredPart = true;
                }
                totalUncompressed += Math.max(0L, entry.getSize());
                if (totalUncompressed > MAX_ZIP_UNCOMPRESSED)
                {
                    throw new FileException(FileErrorCode.SECURITY_CHECK_FAILED, "压缩包解压体积超出安全限制");
                }
            }
            require(hasContentTypes && hasRequiredPart, "文件内容与扩展名不匹配（Office 文档结构不完整）");
        }
        catch (IOException e)
        {
            throw new FileException(FileErrorCode.FILE_TYPE_NOT_ALLOWED, "Office 文档解析失败");
        }
    }

    private boolean hasZipSignature(Path tempFile)
    {
        try (InputStream in = Files.newInputStream(tempFile))
        {
            byte[] sig = in.readNBytes(4);
            return sig.length == 4 && sig[0] == 'P' && sig[1] == 'K' && (sig[2] == 3 || sig[2] == 5) && (sig[3] == 4 || sig[3] == 6);
        }
        catch (IOException e)
        {
            return false;
        }
    }

    private void validatePlainText(byte[] header)
    {
        for (byte b : header)
        {
            if (b == 0)
            {
                throw new FileException(FileErrorCode.FILE_TYPE_NOT_ALLOWED, "文本文件包含二进制内容");
            }
        }
        String text = new String(header, StandardCharsets.UTF_8).trim().toLowerCase(Locale.ROOT);
        if (text.startsWith("<!doctype html") || text.startsWith("<html") || text.startsWith("<script")
                || text.startsWith("<svg") || text.startsWith("<?xml"))
        {
            throw new FileException(FileErrorCode.FILE_TYPE_NOT_ALLOWED, "禁止上传 HTML/SVG/XML 内容");
        }
    }

    private void checkHtmlOrSvg(byte[] header)
    {
        String text = new String(header, StandardCharsets.ISO_8859_1).trim().toLowerCase(Locale.ROOT);
        if (text.startsWith("<!doctype html") || text.startsWith("<html") || text.startsWith("<script")
                || text.startsWith("<svg"))
        {
            throw new FileException(FileErrorCode.FILE_TYPE_NOT_ALLOWED, "禁止上传 HTML/SVG 内容");
        }
    }

    private void scanVirus(Path tempFile)
    {
        byte[] buffer = new byte[8192];
        byte[] tail = new byte[0];
        try (InputStream in = Files.newInputStream(tempFile))
        {
            int read;
            while ((read = in.read(buffer)) != -1)
            {
                byte[] combined = new byte[tail.length + read];
                System.arraycopy(tail, 0, combined, 0, tail.length);
                System.arraycopy(buffer, 0, combined, tail.length, read);
                if (indexOf(combined, combined.length, EICAR) >= 0)
                {
                    throw new FileException(FileErrorCode.SECURITY_CHECK_FAILED, "文件安全检测未通过");
                }
                int keep = Math.min(EICAR.length - 1, combined.length);
                tail = java.util.Arrays.copyOfRange(combined, combined.length - keep, combined.length);
            }
        }
        catch (IOException e)
        {
            throw new FileException(FileErrorCode.UPLOAD_FAILED, "文件读取失败", e);
        }
    }

    private static int indexOf(byte[] data, int length, byte[] pattern)
    {
        outer:
        for (int i = 0; i <= length - pattern.length; i++)
        {
            for (int j = 0; j < pattern.length; j++)
            {
                if (data[i + j] != pattern[j])
                {
                    continue outer;
                }
            }
            return i;
        }
        return -1;
    }

    private int[] readImageDimensions(Path tempFile, String ext)
    {
        if (!"jpg".equals(ext) && !"jpeg".equals(ext) && !"png".equals(ext) && !"webp".equals(ext))
        {
            return null;
        }
        try
        {
            BufferedImage image = ImageIO.read(tempFile.toFile());
            if (image == null)
            {
                if (!"webp".equals(ext))
                {
                    throw new FileException(FileErrorCode.FILE_TYPE_NOT_ALLOWED, "图片文件损坏或格式不匹配");
                }
                return null;
            }
            return new int[] { image.getWidth(), image.getHeight() };
        }
        catch (FileException e)
        {
            throw e;
        }
        catch (Exception e)
        {
            if ("webp".equals(ext))
            {
                return null;
            }
            throw new FileException(FileErrorCode.FILE_TYPE_NOT_ALLOWED, "图片文件损坏或格式不匹配");
        }
    }

    private static boolean matches(byte[] data, int offset, String ascii)
    {
        if (data.length < offset + ascii.length())
        {
            return false;
        }
        for (int i = 0; i < ascii.length(); i++)
        {
            if (data[offset + i] != (byte) ascii.charAt(i))
            {
                return false;
            }
        }
        return true;
    }

    private static void require(boolean condition, String message)
    {
        if (!condition)
        {
            throw new FileException(FileErrorCode.FILE_TYPE_NOT_ALLOWED, message);
        }
    }
}
