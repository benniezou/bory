package com.bory.scm.supplier.master.support;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import com.bory.common.exception.ServiceException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * SCM 档案/联系人快照序列化与摘要工具。
 */
public final class ScmSnapshotSupport
{
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private ScmSnapshotSupport()
    {
    }

    public static Snapshot build(Object snapshot)
    {
        try
        {
            String json = MAPPER.writeValueAsString(snapshot);
            return new Snapshot(json, sha256(json));
        }
        catch (JacksonException e)
        {
            throw new ServiceException("生成SCM快照失败：" + e.getOriginalMessage());
        }
    }

    public static String sha256(String text)
    {
        try
        {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(text.getBytes(StandardCharsets.UTF_8)));
        }
        catch (NoSuchAlgorithmException e)
        {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }

    public record Snapshot(String json, String digest)
    {
    }
}
