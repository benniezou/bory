package com.bory.dms.security;

import java.util.Locale;

/**
 * 文件名清洗：去除路径、控制字符与非法字符，保留中文等正常字符，限制长度。
 */
public final class FileNameSanitizer
{
    private static final int MAX_NAME_LENGTH = 200;

    private FileNameSanitizer()
    {
    }

    public static String sanitize(String rawName)
    {
        if (rawName == null)
        {
            return "file";
        }
        String name = rawName;
        int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        if (slash >= 0)
        {
            name = name.substring(slash + 1);
        }
        StringBuilder sb = new StringBuilder(name.length());
        for (int i = 0; i < name.length(); i++)
        {
            char c = name.charAt(i);
            if (c < 0x20 || c == 0x7F)
            {
                continue;
            }
            if ("<>:\"|?*".indexOf(c) >= 0)
            {
                sb.append('_');
            }
            else
            {
                sb.append(c);
            }
        }
        name = sb.toString().trim();
        while (name.startsWith(".") && name.length() > 1)
        {
            name = name.substring(1);
        }
        if (name.isEmpty() || ".".equals(name) || "..".equals(name))
        {
            return "file";
        }
        if (name.length() > MAX_NAME_LENGTH)
        {
            String ext = extensionOf(name);
            int extLen = ext.isEmpty() ? 0 : ext.length() + 1;
            int baseLen = Math.max(1, MAX_NAME_LENGTH - extLen);
            String base = name.substring(0, Math.min(baseLen, name.length()));
            name = ext.isEmpty() ? base : base + "." + ext;
        }
        return name;
    }

    /**
     * 提取小写扩展名（不含点）；无扩展名或格式非法返回空串。
     */
    public static String extensionOf(String fileName)
    {
        if (fileName == null)
        {
            return "";
        }
        int dot = fileName.lastIndexOf('.');
        if (dot <= 0 || dot == fileName.length() - 1)
        {
            return "";
        }
        String ext = fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (ext.length() > 16)
        {
            return "";
        }
        for (int i = 0; i < ext.length(); i++)
        {
            char c = ext.charAt(i);
            if (!((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')))
            {
                return "";
            }
        }
        return ext;
    }
}
