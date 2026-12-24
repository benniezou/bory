package com.bory.dms.security;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 文件扩展名 → MIME / 分类 / 预览能力映射。
 */
public final class FileTypeRegistry
{
    private static final Map<String, String> CONTENT_TYPES = new LinkedHashMap<>();

    private static final Set<String> IMAGE_EXTENSIONS = new HashSet<>(Arrays.asList("jpg", "jpeg", "png", "webp", "bmp", "gif"));

    private static final Set<String> IMAGE_PREVIEW_EXTENSIONS = new HashSet<>(Arrays.asList("jpg", "jpeg", "png", "webp"));

    private static final Set<String> OFFICE_EXTENSIONS = new HashSet<>(Arrays.asList("docx", "xlsx", "pptx"));

    private static final Set<String> SPREADSHEET_EXTENSIONS = new HashSet<>(Arrays.asList("xls", "xlsx", "csv"));

    private static final Set<String> DOCUMENT_EXTENSIONS = new HashSet<>(Arrays.asList("doc", "docx", "txt", "md", "rtf", "ppt", "pptx"));

    private static final Set<String> VIDEO_EXTENSIONS = new HashSet<>(Arrays.asList("mp4", "mov", "avi", "mkv", "webm"));

    private static final Set<String> AUDIO_EXTENSIONS = new HashSet<>(Arrays.asList("mp3", "wav", "flac", "aac", "ogg"));

    private static final Set<String> ARCHIVE_EXTENSIONS = new HashSet<>(Arrays.asList("zip", "rar", "7z", "tar", "gz"));

    static
    {
        CONTENT_TYPES.put("jpg", "image/jpeg");
        CONTENT_TYPES.put("jpeg", "image/jpeg");
        CONTENT_TYPES.put("png", "image/png");
        CONTENT_TYPES.put("webp", "image/webp");
        CONTENT_TYPES.put("pdf", "application/pdf");
        CONTENT_TYPES.put("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document");
        CONTENT_TYPES.put("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        CONTENT_TYPES.put("pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation");
        CONTENT_TYPES.put("txt", "text/plain; charset=UTF-8");
    }

    private FileTypeRegistry()
    {
    }

    public static String contentTypeForExt(String ext)
    {
        String key = ext == null ? "" : ext.toLowerCase(Locale.ROOT);
        return CONTENT_TYPES.getOrDefault(key, "application/octet-stream");
    }

    public static String categoryForExt(String ext)
    {
        String key = ext == null ? "" : ext.toLowerCase(Locale.ROOT);
        if (IMAGE_EXTENSIONS.contains(key))
        {
            return "IMAGE";
        }
        if ("pdf".equals(key))
        {
            return "PDF";
        }
        if (SPREADSHEET_EXTENSIONS.contains(key))
        {
            return "SPREADSHEET";
        }
        if (DOCUMENT_EXTENSIONS.contains(key))
        {
            return "DOCUMENT";
        }
        if (VIDEO_EXTENSIONS.contains(key))
        {
            return "VIDEO";
        }
        if (AUDIO_EXTENSIONS.contains(key))
        {
            return "AUDIO";
        }
        if (ARCHIVE_EXTENSIONS.contains(key))
        {
            return "ARCHIVE";
        }
        return "OTHER";
    }

    public static boolean isImagePreviewable(String ext)
    {
        return IMAGE_PREVIEW_EXTENSIONS.contains(ext == null ? "" : ext.toLowerCase(Locale.ROOT));
    }

    public static boolean isPdf(String ext)
    {
        return "pdf".equalsIgnoreCase(ext);
    }

    public static boolean isTxt(String ext)
    {
        return "txt".equalsIgnoreCase(ext);
    }

    public static boolean isOffice(String ext)
    {
        return OFFICE_EXTENSIONS.contains(ext == null ? "" : ext.toLowerCase(Locale.ROOT));
    }

    /**
     * 预览能力判定：图片（jpg/jpeg/png/webp）、PDF、TXT；Office 需转换服务启用；压缩包/可执行文件不可预览。
     */
    public static boolean isPreviewable(String ext, boolean officeConvertEnabled)
    {
        String key = ext == null ? "" : ext.toLowerCase(Locale.ROOT);
        if (IMAGE_PREVIEW_EXTENSIONS.contains(key) || "pdf".equals(key) || "txt".equals(key))
        {
            return true;
        }
        return OFFICE_EXTENSIONS.contains(key) && officeConvertEnabled;
    }

    public static Set<String> allKnownExtensions()
    {
        return Collections.unmodifiableSet(CONTENT_TYPES.keySet());
    }
}
