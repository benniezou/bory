package com.bory.gad.resource.category.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.resource.category.constants.ResourceAttributeConstants;
import com.bory.gad.resource.category.constants.ResourceCategoryConstants;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * 办公资源分类配置公共支撑：JSON 校验/序列化、枚举归一、标记位与生效区间校验。
 */
final class ResourceSupport {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {
    };

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private ResourceSupport() {
    }

    static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    static String upperOrNull(String value) {
        String trimmed = trimToNull(value);
        return trimmed == null ? null : trimmed.toUpperCase();
    }

    static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    static String firstNonBlank(String first, String second) {
        if (StringUtils.hasText(first)) {
            return first.trim();
        }
        if (StringUtils.hasText(second)) {
            return second.trim();
        }
        return null;
    }

    static Long requireCompany(Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    static String normalizeScopeType(String value, List<String> allowed) {
        String normalized = upperOrNull(value);
        if (normalized == null) {
            return ResourceCategoryConstants.SCOPE_GROUP;
        }
        if (!allowed.contains(normalized)) {
            throw new ServiceException("适用范围不正确：" + normalized);
        }
        return normalized;
    }

    static String normalizeStatus(String value, List<String> allowed, String label) {
        String normalized = upperOrNull(value);
        if (normalized == null) {
            throw new ServiceException(label + "不能为空");
        }
        if (!allowed.contains(normalized)) {
            throw new ServiceException(label + "不正确：" + normalized);
        }
        return normalized;
    }

    static int normalizeFlag(Integer value, int defaultValue, String fieldName) {
        if (value == null) {
            return defaultValue;
        }
        if (value != 0 && value != 1) {
            throw new ServiceException(fieldName + "只能为 0 或 1");
        }
        return value;
    }

    static String normalizePriorityLevel(String value) {
        String normalized = upperOrNull(value);
        if (normalized == null) {
            return ResourceAttributeConstants.DEFAULT_PRIORITY;
        }
        if (!ResourceAttributeConstants.PRIORITY_LEVELS.contains(normalized)) {
            throw new ServiceException("优先级不正确：" + normalized);
        }
        return normalized;
    }

    static List<String> normalizeManagementModes(List<String> modes) {
        if (modes == null || modes.isEmpty()) {
            throw new ServiceException("管理形态不能为空");
        }
        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        for (String mode : modes) {
            String value = upperOrNull(mode);
            if (value == null) {
                continue;
            }
            if (!ResourceCategoryConstants.MANAGEMENT_MODES.contains(value)) {
                throw new ServiceException("管理形态不正确：" + value);
            }
            normalized.add(value);
        }
        if (normalized.isEmpty()) {
            throw new ServiceException("管理形态不能为空");
        }
        return new ArrayList<>(normalized);
    }

    static void validateEffectiveRange(LocalDateTime from, LocalDateTime to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ServiceException("生效时间不能晚于失效时间");
        }
    }

    static String toJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new ServiceException("配置内容序列化失败");
        }
    }

    static String requireJson(String value, String fieldName) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            throw new ServiceException(fieldName + "不能为空");
        }
        return validateJson(trimmed, fieldName);
    }

    static String normalizeJsonOrNull(String value, String fieldName) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return null;
        }
        return validateJson(trimmed, fieldName);
    }

    private static String validateJson(String value, String fieldName) {
        try {
            JsonNode node = MAPPER.readTree(value);
            if (node == null || node.isNull() || node.isMissingNode()) {
                throw new ServiceException(fieldName + "必须是合法的 JSON");
            }
            return value;
        } catch (JacksonException ex) {
            throw new ServiceException(fieldName + "必须是合法的 JSON");
        }
    }

    static List<String> parseStringList(String json, String fieldName) {
        if (!StringUtils.hasText(json)) {
            return new ArrayList<>();
        }
        try {
            List<String> parsed = MAPPER.readValue(json, STRING_LIST);
            return parsed == null ? new ArrayList<>() : new ArrayList<>(parsed);
        } catch (JacksonException ex) {
            throw new ServiceException(fieldName + "格式不正确");
        }
    }

    static Map<String, Object> parseJsonMap(String json, String fieldName) {
        String trimmed = trimToNull(json);
        if (trimmed == null) {
            throw new ServiceException(fieldName + "格式不正确");
        }
        try {
            Map<String, Object> parsed = MAPPER.readValue(trimmed, MAP_TYPE);
            if (parsed == null) {
                throw new ServiceException(fieldName + "格式不正确");
            }
            return parsed;
        } catch (JacksonException ex) {
            throw new ServiceException(fieldName + "格式不正确");
        }
    }

    static String mapText(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    static Long mapLong(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return Long.valueOf(text);
        } catch (NumberFormatException ex) {
            throw new ServiceException("分类版本快照格式不正确");
        }
    }

    static Integer mapInteger(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return Integer.valueOf(text);
        } catch (NumberFormatException ex) {
            throw new ServiceException("分类版本快照格式不正确");
        }
    }

    static List<String> mapStringList(Map<String, Object> map, String key, String fieldName) {
        Object value = map.get(key);
        if (!(value instanceof List<?> list) || list.isEmpty()) {
            throw new ServiceException(fieldName + "格式不正确");
        }
        List<String> items = new ArrayList<>();
        for (Object item : list) {
            if (item != null) {
                items.add(String.valueOf(item));
            }
        }
        return normalizeManagementModes(items);
    }
}
