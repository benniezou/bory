package com.bory.scm.supplier.change.support;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * G05 变更字段路径与 JSON 值规范化工具。
 */
public final class ScmSupplierChangeValues
{
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    public static final Set<String> SUPPORTED_FIELDS = Set.of(
            "supplierName", "supplierNameEn", "supplierShortName",
            "registrationCountryCode", "registrationType",
            "legalRepresentative", "registeredAddress", "businessAddress",
            "establishmentDate", "registeredCapital", "registeredCapitalCurrency",
            "businessScope", "remark");

    private static final List<String> SENSITIVE_TOKENS = List.of(
            "bank", "account", "idcard", "id_card", "identity", "password", "secret", "token",
            "registrationno", "registration_no", "certno", "cert_no");

    private ScmSupplierChangeValues()
    {
    }

    public static String normalizeFieldPath(String raw)
    {
        if (StringUtils.isBlank(raw))
        {
            throw new ServiceException("变更字段路径不能为空");
        }
        String path = raw.trim();
        if (path.startsWith("supplier."))
        {
            path = path.substring("supplier.".length());
        }
        String lower = path.toLowerCase(Locale.ROOT);
        for (String token : SENSITIVE_TOKENS)
        {
            if (lower.contains(token))
            {
                throw new ServiceException("变更字段涉及敏感信息，不允许直接写入变更明细：" + path);
            }
        }
        if (!SUPPORTED_FIELDS.contains(path))
        {
            throw new ServiceException("不支持的变更字段：" + path);
        }
        return path;
    }

    public static String normalizeJson(String raw)
    {
        if (StringUtils.isBlank(raw))
        {
            return null;
        }
        String trimmed = raw.trim();
        try
        {
            Object value = MAPPER.readValue(trimmed, Object.class);
            return MAPPER.writeValueAsString(value);
        }
        catch (JacksonException e)
        {
            try
            {
                return MAPPER.writeValueAsString(trimmed);
            }
            catch (JacksonException ex)
            {
                throw new ServiceException("变更明细值格式不正确");
            }
        }
    }

    public static Object readValue(String normalizedJson)
    {
        if (normalizedJson == null)
        {
            return null;
        }
        try
        {
            return MAPPER.readValue(normalizedJson, Object.class);
        }
        catch (JacksonException e)
        {
            throw new ServiceException("变更明细值格式不正确");
        }
    }

    public static String plainText(String normalizedJson)
    {
        if (normalizedJson == null)
        {
            return null;
        }
        try
        {
            Object value = MAPPER.readValue(normalizedJson, Object.class);
            if (value == null)
            {
                return null;
            }
            if (value instanceof String text)
            {
                return text;
            }
            return MAPPER.writeValueAsString(value);
        }
        catch (JacksonException e)
        {
            return normalizedJson;
        }
    }
}
